package cn.mindnook.mobile.ui.screens.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.RuntimeConfigSnapshot
import cn.mindnook.mobile.data.mock.MockStudentFixtures
import cn.mindnook.mobile.data.network.ApiErrorParser
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.network.DirectLlmClient
import cn.mindnook.mobile.data.network.DirectLlmEvent
import cn.mindnook.mobile.data.network.DirectLlmMessage
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.ChatMessage
import cn.mindnook.mobile.model.ChatSession
import cn.mindnook.mobile.model.ChatSkill
import cn.mindnook.mobile.model.ChatStreamEvent
import cn.mindnook.mobile.model.CitationRef
import cn.mindnook.mobile.model.DocumentContextOut
import cn.mindnook.mobile.model.DrillCard
import cn.mindnook.mobile.model.DrillGrade
import cn.mindnook.mobile.model.DrillSubmitRequest
import cn.mindnook.mobile.model.RetrievalSnapshot
import cn.mindnook.mobile.model.SendMessageInput
import cn.mindnook.mobile.ui.state.SubjectSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * 按 `notebookId` 彻底物理隔离每本笔记本对话历史的 ViewModel：
 * - 内部维护 `Map<String, List<ChatMessage>>`，不同笔记本绝不串台；
 * - 本地演示模式默认每本笔记本以干净空对话起步；
 * - `useRealBackend = true` 时自动关联真实后端会话并通过 `repository.streamChatMessage` 走真实流式问答。
 */
class ChatViewModel(
    private val repository: MindNookRepository,
) : ViewModel() {

    private val _messagesByNotebook = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    val messagesByNotebook: StateFlow<Map<String, List<ChatMessage>>> = _messagesByNotebook.asStateFlow()

    private val _streamingStageByNotebook = MutableStateFlow<Map<String, String?>>(emptyMap())
    val streamingStageByNotebook: StateFlow<Map<String, String?>> = _streamingStageByNotebook.asStateFlow()

    private val _streamingNotebooks = MutableStateFlow<Set<String>>(emptySet())
    val streamingNotebooks: StateFlow<Set<String>> = _streamingNotebooks.asStateFlow()

    private val _activeSkill = MutableStateFlow<ChatSkill?>(null)
    val activeSkill: StateFlow<ChatSkill?> = _activeSkill.asStateFlow()

    private val _drillGrades = MutableStateFlow<Map<String, DrillGrade>>(emptyMap())
    val drillGrades: StateFlow<Map<String, DrillGrade>> = _drillGrades.asStateFlow()

    private val _submittingDrillIds = MutableStateFlow<Set<String>>(emptySet())
    val submittingDrillIds: StateFlow<Set<String>> = _submittingDrillIds.asStateFlow()

    private val _inspectingCitation = MutableStateFlow<Pair<CitationRef, DocumentContextOut?>?>(null)
    val inspectingCitation: StateFlow<Pair<CitationRef, DocumentContextOut?>?> = _inspectingCitation.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val sessionIdByNotebook = mutableMapOf<String, String>()
    private val loadedRemoteNotebooks = mutableSetOf<String>()
    private val streamingJobs = mutableMapOf<String, Job>()

    fun refresh() {
        cancelStreaming()
        loadedRemoteNotebooks.clear()
        sessionIdByNotebook.clear()
        if (!repository.currentRuntimeConfig().useRealBackend) {
            // 切回演示/直连模式时保持已有各本子独立消息，不串台
            return
        }
    }

    /** 取消指定笔记本（或全部笔记本）正在进行的流式回复任务，防止切页或切模式后泄漏。 */
    fun cancelStreaming(notebookId: String? = null) {
        if (notebookId != null) {
            streamingJobs.remove(notebookId)?.cancel()
            finishStreaming(notebookId)
        } else {
            streamingJobs.values.forEach { it.cancel() }
            streamingJobs.clear()
            _streamingNotebooks.value = emptySet()
            _streamingStageByNotebook.value = emptyMap()
        }
    }

    override fun onCleared() {
        cancelStreaming()
        super.onCleared()
    }

    /** 确保指定笔记本已完成会话初始化（演示模式保持干净空态，真后端模式按学科拉取对应历史）。 */
    fun ensureNotebookInitialized(notebook: SubjectSpace) {
        if (!repository.currentRuntimeConfig().useRealBackend) {
            if (!_messagesByNotebook.value.containsKey(notebook.id)) {
                _messagesByNotebook.value = _messagesByNotebook.value + (notebook.id to emptyList())
            }
            return
        }
        if (notebook.id in loadedRemoteNotebooks) return
        loadedRemoteNotebooks.add(notebook.id)
        viewModelScope.launch {
            val sessionId = resolveSessionIdForNotebook(notebook)
            val msgRes = repository.listChatMessages(sessionId)
            if (msgRes is DataResult.Success) {
                val existing = _messagesByNotebook.value[notebook.id].orEmpty()
                if (existing.isEmpty()) {
                    _messagesByNotebook.value = _messagesByNotebook.value + (notebook.id to msgRes.data)
                }
            }
        }
    }

    fun setSkill(skill: ChatSkill?) {
        _activeSkill.value = skill
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun openCitation(citation: CitationRef) {
        _inspectingCitation.value = citation to null
        viewModelScope.launch {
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
        _inspectingCitation.value = null
    }

    fun sendMessageForNotebook(
        notebook: SubjectSpace,
        rawContent: String,
        checkedDocumentIds: List<String> = emptyList(),
    ) {
        val text = rawContent.trim()
        if (text.isEmpty()) return
        if (notebook.id in _streamingNotebooks.value) return

        val skillToSend = _activeSkill.value
        _activeSkill.value = null

        val userMsgId = "local-u-${notebook.id}-${System.currentTimeMillis()}"
        val assistantPlaceholderId = "local-a-${notebook.id}-${System.currentTimeMillis() + 1}"
        val currentList = _messagesByNotebook.value[notebook.id].orEmpty()

        val userMsg = ChatMessage(
            id = userMsgId,
            sessionId = sessionIdByNotebook[notebook.id] ?: fallbackSessionId(notebook),
            role = "user",
            content = if (skillToSend != null) "${skillToSend.slashCommand} $text" else text,
        )
        val placeholderMsg = ChatMessage(
            id = assistantPlaceholderId,
            sessionId = userMsg.sessionId,
            role = "assistant",
            content = "",
        )

        val config = repository.currentRuntimeConfig()
        val useDirectLlm = config.connectionMode == ConnectionMode.DIRECT_LLM && config.directApiKey.isNotBlank()
        if (config.connectionMode == ConnectionMode.DIRECT_LLM && config.directApiKey.isBlank()) {
            _toastMessage.value = "直连模式未配置 API Key，已自动使用本地演示回复"
        }

        _messagesByNotebook.value = _messagesByNotebook.value + (notebook.id to (currentList + userMsg + placeholderMsg))
        _streamingNotebooks.value = _streamingNotebooks.value + notebook.id
        _streamingStageByNotebook.value = _streamingStageByNotebook.value + (
            notebook.id to if (useDirectLlm) "正在直连 ${config.directModel} 思考…" else "正在结合本笔记本资料思考…"
        )

        streamingJobs.remove(notebook.id)?.cancel()
        val job = viewModelScope.launch {
            val contentBuffer = StringBuilder()
            try {
                if (useDirectLlm) {
                    streamDirectLlmReply(
                        config = config,
                        notebook = notebook,
                        history = currentList,
                        userContent = userMsg.content,
                        assistantPlaceholderId = assistantPlaceholderId,
                        contentBuffer = contentBuffer,
                    )
                } else {
                    val resolvedSessionId = resolveSessionIdForNotebook(notebook)
                    val input = SendMessageInput(
                        content = text,
                        documentIds = checkedDocumentIds,
                        skill = skillToSend,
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
                                    _streamingStageByNotebook.value = _streamingStageByNotebook.value +
                                        (notebook.id to (event.stage.detail ?: event.stage.stage))
                                }
                                is ChatStreamEvent.Delta -> {
                                    contentBuffer.append(event.text)
                                    updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                                        msg.copy(content = contentBuffer.toString())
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
                                    finishStreaming(notebook.id)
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
                streamingJobs.remove(notebook.id)
                finishStreaming(notebook.id)
            }
        }
        streamingJobs[notebook.id] = job
    }

    private suspend fun streamDirectLlmReply(
        config: RuntimeConfigSnapshot,
        notebook: SubjectSpace,
        history: List<ChatMessage>,
        userContent: String,
        assistantPlaceholderId: String,
        contentBuffer: StringBuilder,
    ) {
        val directMessages = buildDirectLlmMessages(
            notebook = notebook,
            history = history,
            userContent = userContent,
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
                            _streamingStageByNotebook.value = _streamingStageByNotebook.value - notebook.id
                            updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                                msg.copy(content = contentBuffer.toString())
                            }
                        }
                    }
                    is DirectLlmEvent.Done -> {
                        if (contentBuffer.isEmpty() && event.fullText.isNotEmpty()) {
                            updateAssistantMessage(notebook.id, assistantPlaceholderId) { msg ->
                                msg.copy(content = event.fullText)
                            }
                        }
                        finishStreaming(notebook.id)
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

    private fun buildDirectLlmMessages(
        notebook: SubjectSpace,
        history: List<ChatMessage>,
        userContent: String,
    ): List<DirectLlmMessage> {
        val result = ArrayList<DirectLlmMessage>(MAX_DIRECT_HISTORY_MESSAGES + 2)
        result.add(
            DirectLlmMessage(
                role = "system",
                content = "$DIRECT_SYSTEM_PROMPT 当前学习笔记本：${notebook.name}（${notebook.subjectType}）。",
            ),
        )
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

    fun submitDrill(drillId: String, answer: String, usedHint: Boolean, usedAnswer: Boolean) {
        viewModelScope.launch {
            _submittingDrillIds.value = _submittingDrillIds.value + drillId
            when (val res = repository.submitDrill(drillId, DrillSubmitRequest(answer, usedHint, usedAnswer))) {
                is DataResult.Success -> _drillGrades.value = _drillGrades.value + (drillId to res.data)
                is DataResult.Error -> _toastMessage.value = res.error.detail
                else -> Unit
            }
            _submittingDrillIds.value = _submittingDrillIds.value - drillId
        }
    }

    private fun updateAssistantMessage(
        notebookId: String,
        messageId: String,
        transform: (ChatMessage) -> ChatMessage,
    ) {
        val list = _messagesByNotebook.value[notebookId].orEmpty()
        val updated = list.map { msg -> if (msg.id == messageId) transform(msg) else msg }
        _messagesByNotebook.value = _messagesByNotebook.value + (notebookId to updated)
    }

    private fun finishStreaming(notebookId: String) {
        _streamingNotebooks.value = _streamingNotebooks.value - notebookId
        _streamingStageByNotebook.value = _streamingStageByNotebook.value - notebookId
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

    private companion object {
        const val DIRECT_SYSTEM_PROMPT = "你是 MindNook 伴学助手，回答清晰、克制、重在启发理解。"
        const val MAX_DIRECT_HISTORY_MESSAGES = 12
    }
}
