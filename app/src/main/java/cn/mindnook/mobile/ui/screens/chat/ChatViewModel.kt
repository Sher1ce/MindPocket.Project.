package cn.mindnook.mobile.ui.screens.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.RuntimeConfigSnapshot
import cn.mindnook.mobile.data.memory.MemoryEntry
import cn.mindnook.mobile.data.memory.MemoryKind
import cn.mindnook.mobile.data.memory.MemoryScope
import cn.mindnook.mobile.data.memory.MemorySecurityGuard
import cn.mindnook.mobile.data.memory.MemorySource
import cn.mindnook.mobile.data.memory.MemoryTier
import cn.mindnook.mobile.data.memory.MemoryTokenizer
import cn.mindnook.mobile.data.memory.MemoryUndoAction
import cn.mindnook.mobile.data.memory.MemoryUpsertResult
import cn.mindnook.mobile.data.mock.MockStudentFixtures
import cn.mindnook.mobile.data.network.ApiErrorParser
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.network.DirectLlmClient
import cn.mindnook.mobile.data.network.DirectLlmConfig
import cn.mindnook.mobile.data.network.DirectLlmEvent
import cn.mindnook.mobile.data.network.DirectLlmMessage
import cn.mindnook.mobile.data.network.JsonConfig
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.ChatContext
import cn.mindnook.mobile.model.ChatMessage
import cn.mindnook.mobile.model.ChatSession
import cn.mindnook.mobile.model.ChatSkill
import cn.mindnook.mobile.model.ChatStreamEvent
import cn.mindnook.mobile.model.CitationRef
import cn.mindnook.mobile.model.DocumentContextOut
import cn.mindnook.mobile.model.DrillGrade
import cn.mindnook.mobile.model.DrillSubmitRequest
import cn.mindnook.mobile.model.ResponseStyle
import cn.mindnook.mobile.model.SendMessageInput
import cn.mindnook.mobile.ui.components.FloatingToastData
import cn.mindnook.mobile.ui.components.ToastTone
import cn.mindnook.mobile.ui.screens.qa.HelpLevel
import cn.mindnook.mobile.ui.state.SubjectSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

/**
 * 按 `notebookId` 彻底物理隔离每本笔记本对话历史的 ViewModel：
 * - 内部维护 `Map<String, List<ChatMessage>>`，不同笔记本绝不串台；
 * - `DIRECT_LLM` 系统提示统一注入 `repository.buildLocalMemoryContext(subjectId, userQuery)`（仅进 system message，绝不污染 `user.content`）；
 * - 对话 `Done` 后异步无感调用 `repository.memoryExtractor.launchExtractAsync(...)` 沉淀记忆，新记忆落库时给出轻量 Toast；
 * - 兼容屏幕旋转与状态恢复，统一管控流式/初始化/引用/判分/提炼协程，防止重复启动与协程泄漏。
 */
class ChatViewModel(
    private val repository: MindNookRepository,
    private val savedStateHandle: SavedStateHandle? = null,
) : ViewModel() {

    private val _messagesByNotebook = MutableStateFlow<Map<String, List<ChatMessage>>>(
        restoreMessagesFromHandle(savedStateHandle),
    )
    val messagesByNotebook: StateFlow<Map<String, List<ChatMessage>>> = _messagesByNotebook.asStateFlow()

    private val _streamingStageByNotebook = MutableStateFlow<Map<String, String?>>(emptyMap())
    val streamingStageByNotebook: StateFlow<Map<String, String?>> = _streamingStageByNotebook.asStateFlow()

    private val _streamingNotebooks = MutableStateFlow<Set<String>>(emptySet())
    val streamingNotebooks: StateFlow<Set<String>> = _streamingNotebooks.asStateFlow()

    private val _activeSkill = MutableStateFlow<ChatSkill?>(
        restoreActiveSkillFromHandle(savedStateHandle),
    )
    val activeSkill: StateFlow<ChatSkill?> = _activeSkill.asStateFlow()

    private val _selectedHelpLevel = MutableStateFlow(
        restoreHelpLevelFromHandle(savedStateHandle),
    )
    val selectedHelpLevel: StateFlow<HelpLevel> = _selectedHelpLevel.asStateFlow()

    private val _drillGrades = MutableStateFlow<Map<String, DrillGrade>>(emptyMap())
    val drillGrades: StateFlow<Map<String, DrillGrade>> = _drillGrades.asStateFlow()

    private val _submittingDrillIds = MutableStateFlow<Set<String>>(emptySet())
    val submittingDrillIds: StateFlow<Set<String>> = _submittingDrillIds.asStateFlow()

    private val _inspectingCitation = MutableStateFlow<Pair<CitationRef, DocumentContextOut?>?>(null)
    val inspectingCitation: StateFlow<Pair<CitationRef, DocumentContextOut?>?> = _inspectingCitation.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _memoryToastEvent = MutableStateFlow<FloatingToastData?>(null)
    val memoryToastEvent: StateFlow<FloatingToastData?> = _memoryToastEvent.asStateFlow()

    private val sessionIdByNotebook = mutableMapOf<String, String>()
    private val loadedRemoteNotebooks = mutableSetOf<String>()
    private val streamingJobs = mutableMapOf<String, Job>()
    private val initJobs = mutableMapOf<String, Job>()
    private val drillJobs = mutableMapOf<String, Job>()
    private val extractionJobs = mutableListOf<Job>()
    private var citationJob: Job? = null

    fun refresh() {
        cancelStreaming()
        initJobs.values.forEach { it.cancel() }
        initJobs.clear()
        loadedRemoteNotebooks.clear()
        sessionIdByNotebook.clear()
        if (!repository.currentRuntimeConfig().useRealBackend) {
            // 切回演示/直连模式时保持已有各本子独立消息，不串台
            return
        }
    }

    /** 取消指定笔记本（或全部笔记本）正在进行的流式回复任务，并清理空占位气泡，防止切页或切模式后泄漏。 */
    fun cancelStreaming(notebookId: String? = null) {
        if (notebookId != null) {
            streamingJobs.remove(notebookId)?.cancel()
            removeTrailingEmptyAssistantMessage(notebookId)
            finishStreaming(notebookId)
        } else {
            val activeIds = streamingJobs.keys.toList()
            streamingJobs.values.forEach { it.cancel() }
            streamingJobs.clear()
            activeIds.forEach { removeTrailingEmptyAssistantMessage(it) }
            _streamingNotebooks.value = emptySet()
            _streamingStageByNotebook.value = emptyMap()
        }
    }

    override fun onCleared() {
        cancelStreaming()
        initJobs.values.forEach { it.cancel() }
        initJobs.clear()
        drillJobs.values.forEach { it.cancel() }
        drillJobs.clear()
        extractionJobs.forEach { it.cancel() }
        extractionJobs.clear()
        citationJob?.cancel()
        citationJob = null
        super.onCleared()
    }

    /** 供配置变更/旋转后由页面恢复尚未写入的对话历史，绝不覆盖已有消息。 */
    fun restoreMessagesIfEmpty(notebookId: String, restored: List<ChatMessage>) {
        if (restored.isEmpty()) return
        _messagesByNotebook.update { current ->
            if (current[notebookId].isNullOrEmpty()) {
                current + (notebookId to restored)
            } else {
                current
            }
        }
        persistMessagesToHandle()
    }

    /** 确保指定笔记本已完成会话初始化（演示模式保持干净空态，真后端模式按学科拉取对应历史，防重复启动）。 */
    fun ensureNotebookInitialized(notebook: SubjectSpace) {
        if (!repository.currentRuntimeConfig().useRealBackend) {
            _messagesByNotebook.update { current ->
                if (current.containsKey(notebook.id)) current else current + (notebook.id to emptyList())
            }
            return
        }
        if (notebook.id in loadedRemoteNotebooks) return
        if (initJobs[notebook.id]?.isActive == true) return

        val job = viewModelScope.launch {
            val selfJob = coroutineContext[Job]
            try {
                val sessionId = resolveSessionIdForNotebook(notebook)
                val msgRes = repository.listChatMessages(sessionId)
                if (msgRes is DataResult.Success) {
                    loadedRemoteNotebooks.add(notebook.id)
                    _messagesByNotebook.update { current ->
                        val existing = current[notebook.id].orEmpty()
                        if (existing.isEmpty()) current + (notebook.id to msgRes.data) else current
                    }
                    persistMessagesToHandle()
                }
            } finally {
                if (initJobs[notebook.id] === selfJob) {
                    initJobs.remove(notebook.id)
                }
            }
        }
        if (job.isActive) {
            initJobs[notebook.id] = job
        }
    }

    fun setSkill(skill: ChatSkill?) {
        _activeSkill.value = skill
        savedStateHandle?.set(KEY_ACTIVE_SKILL, skill?.name)
    }

    fun setHelpLevel(level: HelpLevel) {
        _selectedHelpLevel.value = level
        savedStateHandle?.set(KEY_HELP_LEVEL, level.name)
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun clearMemoryToastEvent() {
        _memoryToastEvent.value = null
    }

    /** 精确撤销刚写入/覆盖的本地记忆（新增 → delete；覆盖 → restore），立即同步 SQLite 与 FTS5。 */
    fun undoMemoryUpsert(result: MemoryUpsertResult) {
        viewModelScope.launch {
            val undone = withContext(Dispatchers.IO) {
                val token = result.undoToken
                if (token != null && token.action == MemoryUndoAction.OVERWRITE) {
                    repository.restoreLocalMemory(token)
                } else {
                    repository.deleteLocalMemory(result.entry.id, result.entry.profileMode) != null
                }
            }
            if (undone) {
                _toastMessage.value = "已撤销这条记忆"
            }
        }
    }

    fun openCitation(citation: CitationRef) {
        citationJob?.cancel()
        _inspectingCitation.value = citation to null
        citationJob = viewModelScope.launch {
            val res = repository.getDocumentContext(
                documentId = citation.documentId,
                page = citation.page,
                chunkId = citation.chunkId,
                quote = citation.quote,
            )
            if (res is DataResult.Success) {
                _inspectingCitation.value = citation to res.data
            }
        }
    }

    fun closeCitation() {
        citationJob?.cancel()
        citationJob = null
        _inspectingCitation.value = null
    }

    fun sendMessageForNotebook(
        notebook: SubjectSpace,
        rawContent: String,
        checkedDocumentIds: List<String> = emptyList(),
        checkedSourceTitles: List<String> = emptyList(),
        currentChapterTitle: String? = null,
    ) {
        val text = rawContent.trim()
        if (text.isEmpty()) return
        if (notebook.id in _streamingNotebooks.value || streamingJobs[notebook.id]?.isActive == true) return

        val skillToSend = _activeSkill.value
        val helpLevelToUse = _selectedHelpLevel.value
        setSkill(null)

        val now = System.currentTimeMillis()
        val userMsgId = "local-u-${notebook.id}-$now"
        val assistantPlaceholderId = "local-a-${notebook.id}-${now + 1}"
        val currentList = _messagesByNotebook.value[notebook.id].orEmpty()

        val displayUserContent = if (skillToSend != null) "${skillToSend.slashCommand} $text" else text
        val userMsg = ChatMessage(
            id = userMsgId,
            sessionId = sessionIdByNotebook[notebook.id] ?: fallbackSessionId(notebook),
            role = "user",
            content = displayUserContent,
        )
        val placeholderMsg = ChatMessage(
            id = assistantPlaceholderId,
            sessionId = userMsg.sessionId,
            role = "assistant",
            content = "",
        )

        val config = repository.currentRuntimeConfig()
        val useDirectLlm = config.connectionMode == ConnectionMode.DIRECT_LLM && config.directApiKey.isNotBlank()
        val isLocalMockReply = !useDirectLlm && !config.useRealBackend
        if (config.connectionMode == ConnectionMode.DIRECT_LLM && config.directApiKey.isBlank()) {
            _toastMessage.value = "直连模式未配置 API Key，已自动使用本地演示回复"
        }

        _messagesByNotebook.update { it + (notebook.id to (currentList + userMsg + placeholderMsg)) }
        _streamingNotebooks.update { it + notebook.id }
        _streamingStageByNotebook.update {
            it + (
                notebook.id to if (useDirectLlm) {
                    "正在直连 ${config.directModel}（${helpLevelToUse.label}）思考…"
                } else {
                    "正在以「${helpLevelToUse.label}」结合本笔记本资料思考…"
                }
            )
        }

        streamingJobs.remove(notebook.id)?.cancel()
        val job = viewModelScope.launch {
            val selfJob = coroutineContext[Job]
            val contentBuffer = StringBuilder()
            try {
                if (useDirectLlm) {
                    streamDirectLlmReply(
                        config = config,
                        notebook = notebook,
                        history = currentList,
                        userContent = displayUserContent,
                        rawQueryText = text,
                        helpLevel = helpLevelToUse,
                        checkedSourceTitles = checkedSourceTitles,
                        currentChapterTitle = currentChapterTitle,
                        assistantPlaceholderId = assistantPlaceholderId,
                        contentBuffer = contentBuffer,
                    )
                } else {
                    val resolvedSessionId = resolveSessionIdForNotebook(notebook)
                    val input = SendMessageInput(
                        content = text,
                        documentIds = checkedDocumentIds,
                        skill = skillToSend,
                        responseStyle = when (helpLevelToUse) {
                            HelpLevel.HINT_ONLY -> ResponseStyle.CONCISE
                            HelpLevel.STEP_BY_STEP -> ResponseStyle.AUTO
                            HelpLevel.FULL_SOLUTION -> ResponseStyle.DETAILED
                        },
                        context = ChatContext(
                            page = "notebook_chat",
                            subjectId = notebook.backendSubjectId.ifBlank { notebook.id },
                        ),
                    )

                    repository.streamChatMessage(resolvedSessionId, input)
                        .catch { t ->
                            if (t is CancellationException) throw t
                            val err = ApiErrorParser.fromThrowable(t)
                            _toastMessage.value = err.detail
                            updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                                if (msg.content.isBlank()) msg.copy(content = "暂时无法连接服务器：${err.detail}") else msg
                            }
                            finishStreaming(notebook.id)
                        }
                        .collect { event ->
                            when (event) {
                                is ChatStreamEvent.Stage -> {
                                    _streamingStageByNotebook.update {
                                        it + (notebook.id to (event.stage.detail ?: event.stage.stage))
                                    }
                                }
                                is ChatStreamEvent.Delta -> {
                                    contentBuffer.append(event.text)
                                    val rendered = if (isLocalMockReply) {
                                        formatMockReplyForHelpLevel(contentBuffer.toString(), helpLevelToUse)
                                    } else {
                                        contentBuffer.toString()
                                    }
                                    updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                                        msg.copy(content = rendered)
                                    }
                                }
                                is ChatStreamEvent.Citations -> {
                                    updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                                        msg.copy(citations = event.citations)
                                    }
                                }
                                is ChatStreamEvent.RetrievalSnapshotEvent -> {
                                    updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                                        msg.copy(retrievalSnapshot = event.snapshot)
                                    }
                                }
                                is ChatStreamEvent.Drills -> {
                                    updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                                        msg.copy(drills = event.items)
                                    }
                                }
                                is ChatStreamEvent.Done -> {
                                    val finalReply = if (isLocalMockReply) {
                                        val formatted = formatMockReplyForHelpLevel(
                                            rawReply = contentBuffer.toString(),
                                            helpLevel = helpLevelToUse,
                                        )
                                        updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                                            msg.copy(content = formatted)
                                        }
                                        formatted
                                    } else {
                                        contentBuffer.toString()
                                    }
                                    finishStreaming(notebook.id)
                                    triggerMemoryExtraction(
                                        config = config,
                                        subjectId = notebook.id,
                                        userMessage = text,
                                        assistantReply = finalReply,
                                        helpLevel = helpLevelToUse,
                                    )
                                }
                                is ChatStreamEvent.Error -> {
                                    _toastMessage.value = event.detail
                                    updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                                        if (msg.content.isBlank()) msg.copy(content = "回复中断：${event.detail}") else msg
                                    }
                                    finishStreaming(notebook.id)
                                }
                                else -> Unit
                            }
                        }
                }
            } finally {
                if (streamingJobs[notebook.id] === selfJob) {
                    streamingJobs.remove(notebook.id)
                }
                finishStreaming(notebook.id)
                persistMessagesToHandle()
            }
        }
        if (job.isActive) {
            streamingJobs[notebook.id] = job
        }
    }

    private suspend fun streamDirectLlmReply(
        config: RuntimeConfigSnapshot,
        notebook: SubjectSpace,
        history: List<ChatMessage>,
        userContent: String,
        rawQueryText: String,
        helpLevel: HelpLevel,
        checkedSourceTitles: List<String>,
        currentChapterTitle: String?,
        assistantPlaceholderId: String,
        contentBuffer: StringBuilder,
    ) {
        val directMessages = buildDirectLlmMessages(
            config = config,
            notebook = notebook,
            history = history,
            userContent = userContent,
            rawQueryText = rawQueryText,
            helpLevel = helpLevel,
            checkedSourceTitles = checkedSourceTitles,
            currentChapterTitle = currentChapterTitle,
        )
        DirectLlmClient.default.streamChat(config, directMessages)
            .catch { t ->
                if (t is CancellationException) throw t
                val safeMsg = AppConfig.redactApiKey(
                    t.message?.takeIf { it.isNotBlank() } ?: "直连模型请求失败，请检查网络或配置后重试。",
                    config.directApiKey,
                )
                _toastMessage.value = safeMsg
                updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                    if (msg.content.isBlank()) {
                        msg.copy(content = "直连模型暂未返回回复：$safeMsg\n\n你可以稍后重试，或在「我的」检查直连配置。")
                    } else {
                        msg.copy(content = "${msg.content}\n\n（回复中断：$safeMsg）")
                    }
                }
            }
            .collect { event ->
                when (event) {
                    is DirectLlmEvent.Delta -> {
                        if (event.text.isNotEmpty()) {
                            contentBuffer.append(event.text)
                            _streamingStageByNotebook.update { it - notebook.id }
                            updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                                msg.copy(content = contentBuffer.toString())
                            }
                        }
                    }
                    is DirectLlmEvent.Done -> {
                        val finalReply = if (contentBuffer.isEmpty() && event.fullText.isNotEmpty()) {
                            updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                                msg.copy(content = event.fullText)
                            }
                            event.fullText
                        } else {
                            contentBuffer.toString()
                        }
                        finishStreaming(notebook.id)
                        triggerMemoryExtraction(
                            config = config,
                            subjectId = notebook.id,
                            userMessage = rawQueryText,
                            assistantReply = finalReply,
                            helpLevel = helpLevel,
                        )
                    }
                    is DirectLlmEvent.Error -> {
                        val safeMsg = AppConfig.redactApiKey(event.message, config.directApiKey)
                        _toastMessage.value = safeMsg
                        updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                            if (msg.content.isBlank()) {
                                msg.copy(content = "直连模型暂未返回回复：$safeMsg\n\n你可以稍后重试，或在「我的」检查直连配置。")
                            } else {
                                msg.copy(content = "${msg.content}\n\n（回复中断：$safeMsg）")
                            }
                        }
                        finishStreaming(notebook.id)
                    }
                }
            }
    }

    private suspend fun buildDirectLlmMessages(
        config: RuntimeConfigSnapshot,
        notebook: SubjectSpace,
        history: List<ChatMessage>,
        userContent: String,
        rawQueryText: String,
        helpLevel: HelpLevel,
        checkedSourceTitles: List<String>,
        currentChapterTitle: String?,
    ): List<DirectLlmMessage> {
        val memoryBundle = repository.buildLocalMemoryContext(
            subjectId = notebook.id,
            userQuery = rawQueryText,
            profileMode = config.connectionMode,
        )
        val localSnippets = runCatching {
            repository.searchLocalSourceSnippets(
                query = rawQueryText,
                subjectId = notebook.id,
            ).take(2)
        }.getOrDefault(emptyList())
        val systemPrompt = buildString {
            append(DIRECT_SYSTEM_PROMPT)
            append("\n当前学习笔记本：${notebook.name}（${notebook.subjectType}）。")
            append("\n当前帮助程度：${helpLevel.label}。教学指令：${helpLevel.promptDirective}。")
            if (helpLevel == HelpLevel.FULL_SOLUTION) {
                append("\n学习证据要求：本轮提供了完整解答，不能据此判定学生已独立掌握，请在结尾提醒学生过两天无提示独立重做验证。")
            }
            if (!currentChapterTitle.isNullOrBlank()) {
                append("\n当前讨论章节：$currentChapterTitle。")
            }
            if (checkedSourceTitles.isNotEmpty()) {
                append("\n已勾选参考资料：${checkedSourceTitles.take(4).joinToString("、")}。")
            }
            if (localSnippets.isNotEmpty()) {
                append("\n\n<local_sources>\n以下片段来自用户已缓存在本机的课程资料，回答时请优先依据并在文末注明文件名：\n")
                localSnippets.forEachIndexed { idx, s ->
                    append("[${idx + 1}] ${s.fileName}：${s.snippet}\n")
                }
                append("</local_sources>")
            }
            if (memoryBundle.promptBlock.isNotBlank()) {
                append("\n\n")
                append(memoryBundle.promptBlock)
            }
        }

        val result = ArrayList<DirectLlmMessage>(MAX_DIRECT_HISTORY_MESSAGES + 2)
        result.add(DirectLlmMessage(role = "system", content = systemPrompt))
        history
            .asSequence()
            .filter { (it.role == "user" || it.role == "assistant") && it.content.isNotBlank() }
            .toList()
            .takeLast(MAX_DIRECT_HISTORY_MESSAGES)
            .forEach { msg ->
                result.add(DirectLlmMessage(role = msg.role, content = msg.content))
            }
        result.add(DirectLlmMessage(role = "user", content = userContent))
        return result
    }

    private fun triggerMemoryExtraction(
        config: RuntimeConfigSnapshot,
        subjectId: String?,
        userMessage: String,
        assistantReply: String,
        helpLevel: HelpLevel,
    ) {
        if (userMessage.isBlank() || assistantReply.isBlank()) return
        extractionJobs.removeAll { !it.isActive }
        var extractedFresh: MemoryUpsertResult? = null
        val extractJob = repository.memoryExtractor.launchExtractAsync(
            scope = viewModelScope,
            profileMode = config.connectionMode,
            subjectId = subjectId,
            userMessage = userMessage,
            assistantReply = assistantReply,
            directConfig = DirectLlmConfig.fromSnapshot(config),
        ) { saved ->
            val fresh = saved.firstOrNull { !it.deduplicated } ?: return@launchExtractAsync
            extractedFresh = fresh
            emitMemoryToast(fresh)
        }
        extractionJobs.add(extractJob)

        // 使用「完整解答」且本轮涉及学习/解题判断时，明确记录帮助程度语义（不算独立掌握）
        if (
            helpLevel == HelpLevel.FULL_SOLUTION &&
            config.connectionMode != ConnectionMode.BACKEND &&
            isLearningJudgmentTurn(userMessage)
        ) {
            val evidenceJob = viewModelScope.launch(Dispatchers.IO) {
                extractJob.join()
                val recorded = runCatching {
                    recordFullSolutionHelpEvidence(
                        profileMode = config.connectionMode,
                        subjectId = subjectId,
                        userMessage = userMessage,
                    )
                }.getOrNull() ?: return@launch
                if (extractedFresh == null && !recorded.deduplicated) {
                    emitMemoryToast(recorded)
                }
            }
            extractionJobs.add(evidenceJob)
        }
    }

    private fun emitMemoryToast(result: MemoryUpsertResult) {
        val clean = result.entry.content.trim()
        if (clean.isEmpty()) return
        val snippet = if (clean.length > 22) "${clean.take(22)}…" else clean
        var undoTriggered = false
        _memoryToastEvent.value = FloatingToastData(
            message = "已记住：$snippet",
            tone = ToastTone.Memory,
            actionLabel = "撤销",
            onAction = {
                if (!undoTriggered) {
                    undoTriggered = true
                    undoMemoryUpsert(result)
                }
            },
        )
    }

    private fun recordFullSolutionHelpEvidence(
        profileMode: ConnectionMode,
        subjectId: String?,
        userMessage: String,
    ): MemoryUpsertResult {
        val topic = summarizeLearningTopic(userMessage)
        val normSubject = subjectId?.trim()?.takeIf { it.isNotEmpty() }
        val slug = MemoryTokenizer.normalizeSlug(topic, fallback = "question")
        return repository.upsertLocalMemory(
            entry = MemoryEntry(
                profileMode = profileMode,
                scope = if (normSubject != null) MemoryScope.SUBJECT else MemoryScope.GLOBAL,
                scopeId = normSubject,
                subjectId = normSubject,
                slotKey = "help_level_full:$slug",
                tier = if (normSubject != null) MemoryTier.SUBJECT else MemoryTier.EVENT,
                kind = MemoryKind.WEAK_POINT,
                content = "曾借助「完整解答」查看「$topic」（不算独立掌握，待无提示复测）",
                source = MemorySource.CHAT,
            ),
        )
    }

    private fun isLearningJudgmentTurn(userMessage: String): Boolean {
        val trimmed = userMessage.trim()
        if (trimmed.isEmpty() || MemorySecurityGuard.containsSecret(trimmed)) return false
        val normalized = trimmed
            .filter { it.isLetterOrDigit() || it.code in 0x4E00..0x9FFF }
            .lowercase()
        if (normalized.length < 4 || normalized in NON_LEARNING_GREETINGS) return false
        return true
    }

    private fun summarizeLearningTopic(userMessage: String): String {
        val cleaned = userMessage
            .trim()
            .replace("\n", " ")
            .removePrefix("请问")
            .removePrefix("请帮我")
            .removePrefix("帮我")
            .removePrefix("给我")
            .trim()
            .ifEmpty { userMessage.trim() }
        return if (cleaned.length > 20) "${cleaned.take(20)}…" else cleaned
    }

    private fun formatMockReplyForHelpLevel(rawReply: String, helpLevel: HelpLevel): String {
        val clean = rawReply.trim()
        if (clean.isEmpty()) return clean
        val paragraphs = clean.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
        return when (helpLevel) {
            HelpLevel.HINT_ONLY -> {
                val hintBody = when {
                    paragraphs.size > 2 -> paragraphs.take(2).joinToString("\n\n")
                    paragraphs.size == 2 -> paragraphs.first()
                    else -> clean
                }
                "$hintBody\n\n> **只给思路**：这是思路线索，先自己试着推一步；如果卡住了，可以切到「分步提示」或把你的第一步写给我看。"
            }
            HelpLevel.STEP_BY_STEP -> {
                val stepBody = if (paragraphs.size > 2) {
                    paragraphs.take(2).joinToString("\n\n")
                } else {
                    clean
                }
                "$stepBody\n\n> **分步提示**：先确认这一步是否跟上——试着用自己的话写出下一步的关键判断，我再继续带你推进。"
            }
            HelpLevel.FULL_SOLUTION -> {
                "$clean\n\n> **完整解答**：本次参考完整解答不算独立掌握，建议过两天不看提示独立重做一遍验证理解。"
            }
        }
    }

    fun submitDrill(drillId: String, answer: String, usedHint: Boolean, usedAnswer: Boolean) {
        if (drillId in _submittingDrillIds.value || drillJobs[drillId]?.isActive == true) return
        val effectiveUsedAnswer = usedAnswer || _selectedHelpLevel.value == HelpLevel.FULL_SOLUTION
        val job = viewModelScope.launch {
            val selfJob = coroutineContext[Job]
            _submittingDrillIds.update { it + drillId }
            try {
                when (
                    val res = repository.submitDrill(
                        drillId,
                        DrillSubmitRequest(answer, usedHint, effectiveUsedAnswer),
                    )
                ) {
                    is DataResult.Success -> _drillGrades.update { it + (drillId to res.data) }
                    is DataResult.Error -> _toastMessage.value = res.error.detail
                    else -> Unit
                }
            } finally {
                _submittingDrillIds.update { it - drillId }
                if (drillJobs[drillId] === selfJob) {
                    drillJobs.remove(drillId)
                }
            }
        }
        if (job.isActive) {
            drillJobs[drillId] = job
        }
    }

    private fun updateAssistantMessage(
        notebookId: String,
        messageId: String,
        transform: (ChatMessage) -> ChatMessage,
    ) {
        _messagesByNotebook.update { current ->
            val list = current[notebookId].orEmpty()
            val updated = list.map { msg -> if (msg.id == messageId) transform(msg) else msg }
            current + (notebookId to updated)
        }
    }

    private fun removeTrailingEmptyAssistantMessage(notebookId: String) {
        _messagesByNotebook.update { current ->
            val list = current[notebookId].orEmpty()
            val last = list.lastOrNull()
            if (last != null && last.role == "assistant" && last.content.isBlank() && last.drills.isEmpty()) {
                current + (notebookId to list.dropLast(1))
            } else {
                current
            }
        }
    }

    private fun finishStreaming(notebookId: String) {
        _streamingNotebooks.update { it - notebookId }
        _streamingStageByNotebook.update { it - notebookId }
    }

    private fun persistMessagesToHandle() {
        val handle = savedStateHandle ?: return
        runCatching {
            val trimmed = _messagesByNotebook.value.mapValues { (_, msgs) ->
                msgs.takeLast(MAX_SAVED_MESSAGES_PER_NOTEBOOK)
            }
            handle[KEY_MESSAGES_JSON] = JsonConfig.instance.encodeToString(trimmed)
        }
    }

    private suspend fun resolveSessionIdForNotebook(notebook: SubjectSpace): String {
        sessionIdByNotebook[notebook.id]?.let { return it }
        if (repository.currentRuntimeConfig().useRealBackend) {
            val sessionsRes = repository.listChatSessions()
            if (sessionsRes is DataResult.Success && sessionsRes.data.isNotEmpty()) {
                val matched: ChatSession? = sessionsRes.data.firstOrNull { s ->
                    s.subjectId == notebook.backendSubjectId ||
                        s.title.contains(notebook.subjectType, ignoreCase = true)
                } ?: sessionsRes.data.firstOrNull()
                if (matched != null) {
                    sessionIdByNotebook[notebook.id] = matched.id
                    return matched.id
                }
            }
        }
        val fallback = fallbackSessionId(notebook)
        sessionIdByNotebook[notebook.id] = fallback
        return fallback
    }

    private fun fallbackSessionId(notebook: SubjectSpace): String = when (notebook.id) {
        SubjectSpace.ID_ENGLISH -> MockStudentFixtures.SESSION_ENGLISH_ID
        SubjectSpace.ID_MATH -> MockStudentFixtures.SESSION_MATH_ID
        else -> "sess-${notebook.id}"
    }

    companion object {
        private const val DIRECT_SYSTEM_PROMPT = "你是 MindPocket 伴学助手，回答清晰、克制、重在启发理解。"
        private const val MAX_DIRECT_HISTORY_MESSAGES = 12
        private const val MAX_SAVED_MESSAGES_PER_NOTEBOOK = 40
        private const val KEY_MESSAGES_JSON = "chat_messages_by_notebook_json"
        private const val KEY_ACTIVE_SKILL = "chat_active_skill"
        private const val KEY_HELP_LEVEL = "chat_help_level"

        private val NON_LEARNING_GREETINGS = setOf(
            "你好", "您好", "谢谢", "感谢", "多谢", "好的", "好哒", "收到",
            "嗯嗯", "哈哈", "哈哈哈", "拜拜", "再见", "hello", "thanks", "thankyou",
        )

        fun factory(repository: MindNookRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(ChatViewModel::class.java)) {
                        return ChatViewModel(repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }

        private fun restoreMessagesFromHandle(handle: SavedStateHandle?): Map<String, List<ChatMessage>> {
            val raw = handle?.get<String>(KEY_MESSAGES_JSON) ?: return emptyMap()
            return runCatching {
                JsonConfig.instance.decodeFromString<Map<String, List<ChatMessage>>>(raw)
            }.getOrDefault(emptyMap())
        }

        private fun restoreActiveSkillFromHandle(handle: SavedStateHandle?): ChatSkill? {
            val raw = handle?.get<String>(KEY_ACTIVE_SKILL) ?: return null
            return runCatching { ChatSkill.valueOf(raw) }.getOrNull()
        }

        private fun restoreHelpLevelFromHandle(handle: SavedStateHandle?): HelpLevel {
            val raw = handle?.get<String>(KEY_HELP_LEVEL) ?: return HelpLevel.STEP_BY_STEP
            return runCatching { HelpLevel.valueOf(raw) }.getOrDefault(HelpLevel.STEP_BY_STEP)
        }
    }
}
