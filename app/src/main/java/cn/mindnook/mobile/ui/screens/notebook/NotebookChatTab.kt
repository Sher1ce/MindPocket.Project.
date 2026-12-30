package cn.mindnook.mobile.ui.screens.notebook

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.network.JsonConfig
import cn.mindnook.mobile.model.ChatMessage
import cn.mindnook.mobile.model.CitationRef
import cn.mindnook.mobile.model.DrillGrade
import cn.mindnook.mobile.model.EnglishStage
import cn.mindnook.mobile.ui.components.ChapterPickerBottomSheet
import cn.mindnook.mobile.ui.components.CitationQuoteSheet
import cn.mindnook.mobile.ui.components.DrillCardView
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.HardwareActionBridge
import cn.mindnook.mobile.ui.components.LocalMindNookToast
import cn.mindnook.mobile.ui.components.RichLearningText
import cn.mindnook.mobile.ui.components.ToastTone
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.screens.chat.ChatViewModel
import cn.mindnook.mobile.ui.screens.chat.SlashSkillMenu
import cn.mindnook.mobile.ui.screens.lesson.LessonCatalogData
import cn.mindnook.mobile.ui.screens.qa.HelpLevelSelectorBar
import cn.mindnook.mobile.ui.screens.qa.QaInputCapsuleBar
import cn.mindnook.mobile.ui.screens.qa.QaUserBubble
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.state.NotebookSourceItem
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme
import kotlinx.serialization.encodeToString

private const val BOTTOM_ANCHOR_KEY = "notebook_chat_bottom_anchor"

/**
 * 笔记本工作台 · 页签 2「对话（Chat）」：
 * - 严格按 `notebook.id` 物理隔离每本笔记本的对话历史，彻底杜绝跨学科串台；
 * - 用户消息纯净发送，不再往 `user.content` 硬拼画像或上下文前缀（统一由 ViewModel 注入 system message）；
 * - 流式输出仅在底部时自动吸附，用户上滑立即停止强制拉底，支持生成中一键停止；
 * - 顶部保留来源范围与当前章节切换胶囊，底部留足防裁切内边距。
 */
@Composable
fun NotebookChatTab(
    notebook: SubjectSpace,
    checkedSources: List<NotebookSourceItem>,
    viewModel: ChatViewModel,
    hardware: HardwareActionBridge,
    initialPrompt: String?,
    autoSendInitialPrompt: Boolean,
    promptTriggerId: Int = 0,
    onJumpToSources: () -> Unit,
    onOpenLecture: (String) -> Unit,
    onNoteSavedToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val toast = LocalMindNookToast.current
    val listState = rememberLazyListState()

    val messagesMap by viewModel.messagesByNotebook.collectAsState()
    val stageMap by viewModel.streamingStageByNotebook.collectAsState()
    val streamingNotebooks by viewModel.streamingNotebooks.collectAsState()
    val activeSkill by viewModel.activeSkill.collectAsState()
    val selectedHelpLevel by viewModel.selectedHelpLevel.collectAsState()
    val drillGrades by viewModel.drillGrades.collectAsState()
    val submittingDrills by viewModel.submittingDrillIds.collectAsState()
    val viewModelToast by viewModel.toastMessage.collectAsState()
    val memoryToastEvent by viewModel.memoryToastEvent.collectAsState()
    val profile by LocalLearningPrefs.state.collectAsState()

    val messages = messagesMap[notebook.id].orEmpty()
    val streamingStage = stageMap[notebook.id]
    val isStreaming = notebook.id in streamingNotebooks

    val chapters = remember(notebook.id) {
        LessonCatalogData.chaptersForSubject(notebook.id, EnglishStage.CET6)
    }
    val lastChapterKey = profile.lastChapterIdForNotebook(notebook.id)
    var currentChapterKey by remember(notebook.id, lastChapterKey) {
        mutableStateOf(lastChapterKey ?: chapters.firstOrNull()?.first)
    }
    val currentChapterTitle = chapters.firstOrNull { it.first == currentChapterKey }?.second

    var inputText by rememberSaveable(notebook.id, initialPrompt) {
        mutableStateOf(if (autoSendInitialPrompt) "" else initialPrompt.orEmpty())
    }
    var savedMessagesBackupJson by rememberSaveable(notebook.id) { mutableStateOf("") }
    var lastHandledAutoPromptKey by rememberSaveable(notebook.id) { mutableStateOf<String?>(null) }
    var showSlashMenu by remember { mutableStateOf(false) }
    var showChapterPicker by remember { mutableStateOf(false) }
    var activeCitation by remember { mutableStateOf<CitationRef?>(null) }
    val savedNoteMessageIds = remember(notebook.id) { mutableStateListOf<String>() }

    // 智能吸底控制：已在底部才吸附，用户手指上滑立即停止强制拉底
    var shouldStickToBottom by remember(notebook.id) { mutableStateOf(true) }
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    val isAtBottom by remember(listState) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            if (total == 0) {
                true
            } else {
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                lastVisible != null && (lastVisible.key == BOTTOM_ANCHOR_KEY || lastVisible.index >= total - 1)
            }
        }
    }

    LaunchedEffect(isUserDragging, isAtBottom) {
        if (isUserDragging) {
            shouldStickToBottom = isAtBottom
        } else if (isAtBottom) {
            shouldStickToBottom = true
        }
    }

    fun sendNotebookMessage(rawPrompt: String) {
        val clean = rawPrompt.trim()
        if (clean.isEmpty()) return
        shouldStickToBottom = true
        viewModel.sendMessageForNotebook(
            notebook = notebook,
            rawContent = clean,
            checkedDocumentIds = checkedSources.map { it.id },
            checkedSourceTitles = checkedSources.map { it.title },
            currentChapterTitle = currentChapterTitle,
        )
    }

    // 旋转/配置恢复：若 ViewModel 重建为空则从可保存快照中恢复当前本子历史
    LaunchedEffect(notebook.id) {
        if (messagesMap[notebook.id].isNullOrEmpty() && savedMessagesBackupJson.isNotBlank()) {
            val restored = runCatching {
                JsonConfig.instance.decodeFromString<List<ChatMessage>>(savedMessagesBackupJson)
            }.getOrDefault(emptyList())
            if (restored.isNotEmpty()) {
                viewModel.restoreMessagesIfEmpty(notebook.id, restored)
            }
        }
        viewModel.ensureNotebookInitialized(notebook)
    }

    LaunchedEffect(messages, isStreaming) {
        if (!isStreaming && messages.isNotEmpty()) {
            runCatching {
                savedMessagesBackupJson = JsonConfig.instance.encodeToString(messages.takeLast(30))
            }
        }
    }

    LaunchedEffect(viewModelToast) {
        viewModelToast?.let { msg ->
            onNoteSavedToast(msg)
            viewModel.clearToast()
        }
    }

    LaunchedEffect(memoryToastEvent) {
        memoryToastEvent?.let { event ->
            toast.show(
                message = event.message,
                tone = event.tone ?: ToastTone.Memory,
                actionLabel = event.actionLabel,
                onAction = event.onAction,
            )
            viewModel.clearMemoryToastEvent()
        }
    }

    val lastMessageLength = messages.lastOrNull()?.content?.length ?: 0
    LaunchedEffect(messages.size, lastMessageLength, streamingStage) {
        if (messages.isNotEmpty() && shouldStickToBottom && !isUserDragging) {
            val targetIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            if (isStreaming) {
                listState.scrollToItem(targetIndex)
            } else {
                listState.animateScrollToItem(targetIndex)
            }
        }
    }

    LaunchedEffect(notebook.id, initialPrompt, autoSendInitialPrompt, promptTriggerId) {
        if (autoSendInitialPrompt && !initialPrompt.isNullOrBlank()) {
            val triggerKey = "${notebook.id}:$promptTriggerId:$initialPrompt"
            if (lastHandledAutoPromptKey != triggerKey) {
                lastHandledAutoPromptKey = triggerKey
                sendNotebookMessage(initialPrompt)
            }
        }
    }

    LaunchedEffect(hardware.voiceResultText) {
        hardware.voiceResultText?.let { spoken ->
            inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            hardware.onConsumeVoiceResult()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // 顶部极轻状态栏：来源范围 + 当前章节切换胶囊
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = colors.primarySoft,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .mnPressScale(onClick = onJumpToSources),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (checkedSources.isNotEmpty()) "${checkedSources.size} 份来源" else "未选来源",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                    )
                }
            }

            if (currentChapterTitle != null) {
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .mnPressScale { showChapterPicker = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "当前章节：$currentChapterTitle",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "切换章节",
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // 主对话区（空对话展示本学科清爽欢迎态 + 2 个快捷提问胶囊；有消息展示完整流）
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds(),
        ) {
            if (messages.isEmpty()) {
                NotebookEmptyChatWelcome(
                    notebook = notebook,
                    checkedCount = checkedSources.size,
                    onPickQuickPrompt = ::sendNotebookMessage,
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    itemsIndexed(messages, key = { _, msg -> msg.id }) { index, msg ->
                        if (msg.role == "user") {
                            QaUserBubble(content = msg.content)
                        } else if (msg.content.isNotBlank() || msg.drills.isNotEmpty()) {
                            val resolvedCitations = remember(msg.id, msg.citations, checkedSources) {
                                resolveCitationsForMessage(msg, checkedSources)
                            }
                            NotebookAssistantReply(
                                message = msg,
                                citations = resolvedCitations,
                                savedAsNote = msg.id in savedNoteMessageIds,
                                drillGrades = drillGrades,
                                submittingDrills = submittingDrills,
                                onClickCitation = { activeCitation = it },
                                onSaveToNote = {
                                    if (msg.id !in savedNoteMessageIds) {
                                        val firstLine = msg.content
                                            .lineSequence()
                                            .map { it.trim().trimStart('#', '*', '-', ' ') }
                                            .firstOrNull { it.isNotBlank() }
                                            ?.take(22)
                                            ?: "${notebook.subjectType}对话要点"
                                        val srcSummary = if (checkedSources.isNotEmpty()) {
                                            "摘自对话 · 参考 ${checkedSources.first().title}"
                                        } else {
                                            "摘自「${notebook.name}」对话总结"
                                        }
                                        LocalLearningPrefs.saveNoteToNotebook(
                                            notebookId = notebook.id,
                                            title = firstLine,
                                            content = msg.content,
                                            sourceSummary = srcSummary,
                                        )
                                        savedNoteMessageIds.add(msg.id)
                                        onNoteSavedToast("已存入本子笔记")
                                    }
                                },
                                onSubmitDrill = viewModel::submitDrill,
                            )
                            if (index < messages.lastIndex) {
                                Spacer(Modifier.height(10.dp))
                                HairlineDivider()
                            }
                        }
                    }

                    streamingStage?.let { stageText ->
                        item(key = "streaming_stage") {
                            Text(
                                text = stageText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primary,
                            )
                        }
                    }

                    item(key = BOTTOM_ANCHOR_KEY) {
                        Spacer(Modifier.height(1.dp))
                    }
                }
            }
        }

        // 底部胶囊输入栏（完整键盘与导航栏避让）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.canvas.copy(alpha = 0.94f))
                .navigationBarsPadding()
                .imePadding(),
        ) {
            HairlineDivider()
            AnimatedVisibility(visible = showSlashMenu || inputText == "/") {
                SlashSkillMenu(
                    onPickSkill = { skill ->
                        viewModel.setSkill(skill)
                        if (inputText == "/") inputText = ""
                        showSlashMenu = false
                    },
                )
            }
            HelpLevelSelectorBar(
                selected = selectedHelpLevel,
                onSelected = viewModel::setHelpLevel,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
            )
            QaInputCapsuleBar(
                text = inputText,
                placeholder = "在「${notebook.subjectType}」中提问…",
                activeSkill = activeSkill,
                onTextChange = {
                    inputText = it
                    if (it == "/") showSlashMenu = true
                },
                onToggleQuick = { showSlashMenu = !showSlashMenu },
                onClearSkill = { viewModel.setSkill(null) },
                onVoiceClick = hardware.onRequestVoiceInput,
                onCameraClick = hardware.onRequestPhotoSolve,
                onSend = {
                    val pending = inputText
                    inputText = ""
                    showSlashMenu = false
                    sendNotebookMessage(pending)
                },
                isStreaming = isStreaming,
                onStop = { viewModel.cancelStreaming(notebook.id) },
            )
        }
    }

    if (showChapterPicker) {
        ChapterPickerBottomSheet(
            notebookTitle = notebook.name,
            chapters = chapters,
            currentChapterKey = currentChapterKey,
            lastStudiedChapterKey = lastChapterKey,
            completedLectureKeys = profile.completedLectureKeys,
            onSelectChapter = { key ->
                currentChapterKey = key
                LocalLearningPrefs.setNotebookActiveChapter(notebook.id, key)
            },
            onJumpToCurrentLecture = onOpenLecture,
            onDismiss = { showChapterPicker = false },
        )
    }

    activeCitation?.let { citation ->
        CitationQuoteSheet(
            citation = citation,
            contextOut = null,
            onDismiss = { activeCitation = null },
        )
    }
}

@Composable
private fun NotebookEmptyChatWelcome(
    notebook: SubjectSpace,
    checkedCount: Int,
    onPickQuickPrompt: (String) -> Unit,
) {
    val colors = MindNookTheme.colors
    val (accentFg, accentBg) = colors.subjectAccent(notebook.id)
    val quickSuggestions = remember(notebook.id, notebook.subjectType) {
        when (notebook.id) {
            SubjectSpace.ID_MATH -> listOf(
                "洛必达法则 3 个失效陷阱" to "帮我用清单方式梳理高等数学洛必达法则的 3 个高频失效陷阱，并各举 1 个反例。",
                "中值定理怎么构造辅助函数" to "讲讲高等数学罗尔定理与拉格朗日中值定理构造辅助函数的常用套路。",
            )
            SubjectSpace.ID_ENGLISH -> listOf(
                "否定词前置倒装怎么判断？" to "请讲透大学英语 CET-6 否定词前置部分倒装的判断口诀，并举 1 个真题例句。",
                "长难句怎么快速抓主干？" to "教我用 2 步法快速拆解大学英语六级阅读里的长难句主干。",
            )
            SubjectSpace.ID_CPP -> listOf(
                "const int* 和 int* const 怎么分？" to "用最通俗的例子帮我彻底分清 C++ 中 const int* 与 int* const 的区别。",
                "vector 遍历删除为什么会崩溃？" to "解释 C++ vector 遍历删除元素的正确写法，以及为什么直接 erase 会导致迭代器失效。",
            )
            else -> listOf(
                "梳理${notebook.subjectType}核心框架" to "请帮我梳理「${notebook.name}」的核心知识框架和备考重点。",
                "出 2 道基础自测题" to "请围绕「${notebook.name}」出 2 道基础概念自测题，先只出题不要提前公布答案。",
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(accentBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = accentFg,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = notebook.name,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (checkedCount > 0) {
                "已关联 $checkedCount 份本笔记本来源，可以直接针对资料提问"
            } else {
                "本笔记本对话相互独立，随时开始你的提问"
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            quickSuggestions.forEach { (label, fullPrompt) ->
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .mnPressScale { onPickQuickPrompt(fullPrompt) },
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textBody,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    )
                }
            }
        }
    }
}

private fun resolveCitationsForMessage(
    message: ChatMessage,
    checkedSources: List<NotebookSourceItem>,
): List<CitationRef> {
    if (message.citations.isNotEmpty()) return message.citations
    return checkedSources.take(2).mapIndexed { idx, src ->
        CitationRef(
            index = idx + 1,
            documentId = src.id,
            documentTitle = src.title,
            page = src.pageNumber,
            locator = "p.${src.pageNumber}",
            chunkId = "chunk-${src.id}",
            quote = src.excerpt,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotebookAssistantReply(
    message: ChatMessage,
    citations: List<CitationRef>,
    savedAsNote: Boolean,
    drillGrades: Map<String, DrillGrade>,
    submittingDrills: Set<String>,
    onClickCitation: (CitationRef) -> Unit,
    onSaveToNote: () -> Unit,
    onSubmitDrill: (String, String, Boolean, Boolean) -> Unit,
) {
    val colors = MindNookTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RichLearningText(
            markdown = message.content,
            textColor = colors.textBody,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                citations.forEach { cit ->
                    Surface(
                        color = colors.primarySoft,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onClickCitation(cit) },
                    ) {
                        Text(
                            text = "[${cit.index}] ${cit.locator ?: "p.${cit.page ?: 1}"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Surface(
                color = if (savedAsNote) colors.growthSoft else colors.card,
                shape = RoundedCornerShape(12.dp),
                border = if (savedAsNote) null else BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .mnPressScale(onClick = onSaveToNote),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (savedAsNote) Icons.Rounded.Check else Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        tint = if (savedAsNote) colors.growth else colors.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (savedAsNote) "已存入笔记" else "存入笔记",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (savedAsNote) colors.growth else colors.primary,
                    )
                }
            }
        }

        message.drills.forEach { drill ->
            DrillCardView(
                drill = drill,
                grade = drillGrades[drill.drillId],
                isSubmitting = drill.drillId in submittingDrills,
                onSubmit = { ans, usedHint, usedAns ->
                    onSubmitDrill(drill.drillId, ans, usedHint, usedAns)
                },
            )
        }
    }
}
