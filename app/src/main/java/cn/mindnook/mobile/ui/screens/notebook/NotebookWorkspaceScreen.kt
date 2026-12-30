package cn.mindnook.mobile.ui.screens.notebook

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.ui.components.LocalMindNookToast
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.HardwareActionBridge
import cn.mindnook.mobile.ui.components.MindNookShimmerCard
import cn.mindnook.mobile.ui.components.mindNookContentTransition
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.screens.chat.ChatViewModel
import cn.mindnook.mobile.ui.screens.qa.LearnerPortraitSheet
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 全屏「单本笔记本工作台」（隐藏底部 3 Tab）：
 * - 顶栏：`← 返回` + 当前笔记本名称 + 右上角 `👤 画像`；
 * - 3 段式切换栏：`来源` ｜ `对话` ｜ `学习`；
 * - 真后端模式（`useRealBackend = true`）自动拉取真实文档/课程/画像，失败时展示带「重试」与「临时切回本地演示」的友好降级卡片。
 */
@Composable
fun NotebookWorkspaceScreen(
    notebookId: String,
    initialTab: Int,
    initialPrompt: String?,
    autoSendInitialPrompt: Boolean,
    repository: MindNookRepository,
    chatViewModel: ChatViewModel,
    hardware: HardwareActionBridge,
    onOpenLecture: (lectureKey: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val toast = LocalMindNookToast.current
    val profile by LocalLearningPrefs.state.collectAsState()
    val notebook = profile.notebookById(notebookId)
    val sources = profile.sourcesForNotebook(notebook.id)
    val checkedSources = sources.filter { it.checked }
    val notes = profile.notesForNotebook(notebook.id)
    val flashcards = profile.flashcardsForNotebook(notebook.id)
    val customMistakes = profile.customMistakesForNotebook(notebook.id)

    var activeTab by remember(notebookId, initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var pendingChatPrompt by remember(notebookId, initialPrompt) { mutableStateOf(initialPrompt) }
    var pendingAutoSend by remember(notebookId, autoSendInitialPrompt) { mutableStateOf(autoSendInitialPrompt) }
    var promptTriggerId by remember(notebookId) { mutableIntStateOf(0) }
    var showPortraitSheet by remember { mutableStateOf(false) }
    var showReverseTeachingSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    var backendSyncTrigger by remember(notebookId) { mutableIntStateOf(0) }
    var isSyncingBackend by remember(notebookId) { mutableStateOf(false) }
    var backendErrorMessage by remember(notebookId) { mutableStateOf<String?>(null) }

    LaunchedEffect(notebook.id) {
        LocalLearningPrefs.selectSubjectSpace(notebook.id)
    }

    DisposableEffect(notebook.id) {
        onDispose {
            chatViewModel.cancelStreaming(notebook.id)
        }
    }

    // 真后端模式下自动同步当前笔记本的真实资料与课程状态；失败时友好降级
    LaunchedEffect(notebook.id, backendSyncTrigger, hardware.uploadCompletedVersion) {
        val cfg = repository.currentRuntimeConfig()
        if (!cfg.useRealBackend) {
            backendErrorMessage = null
            isSyncingBackend = false
            return@LaunchedEffect
        }
        isSyncingBackend = true
        backendErrorMessage = null
        val docsRes = repository.listDocuments(subjectId = notebook.backendSubjectId)
        val coursesRes = repository.listCourses()
        when (docsRes) {
            is DataResult.Success -> {
                docsRes.data.forEach { doc ->
                    LocalLearningPrefs.addSourceToNotebook(
                        notebookId = notebook.id,
                        title = doc.title,
                        typeLabel = "云端资料",
                        pagesLabel = "${doc.totalPages ?: 1} 页",
                        excerpt = "来自服务器文档（状态：${doc.status}），勾选后参与 AI 溯源回答。",
                    )
                }
            }
            is DataResult.Error -> {
                backendErrorMessage = docsRes.error.detail
            }
            else -> Unit
        }
        if (backendErrorMessage == null && coursesRes is DataResult.Error) {
            backendErrorMessage = coursesRes.error.detail
        }
        isSyncingBackend = false
    }

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回笔记本列表",
                            tint = colors.textPrimary,
                        )
                    }
                    Text(
                        text = notebook.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { showPortraitSheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "本笔记本学习画像",
                            tint = colors.primary,
                        )
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "更多操作",
                                tint = colors.textSecondary,
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            containerColor = colors.card,
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "讲给我听",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.RecordVoiceOver,
                                        contentDescription = null,
                                        tint = colors.amberInk,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showReverseTeachingSheet = true
                                },
                            )
                        }
                    }
                }

                // 3 段式极简切换栏：来源 ｜ 对话 ｜ 学习
                Surface(
                    color = colors.subtle,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        val tabs = listOf(
                            "来源 (${checkedSources.size})",
                            "对话",
                            "学习",
                        )
                        tabs.forEachIndexed { idx, label ->
                            val selected = activeTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.card else colors.subtle)
                                    .mnPressScale(pressedScale = 0.98f) { activeTab = idx }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.textPrimary else colors.textSecondary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                HairlineDivider()
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .clipToBounds(),
        ) {
            if (isSyncingBackend) {
                MindNookShimmerCard(
                    label = "正在同步云端资料与学习进度…",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }

            // 真后端连接异常时的友好降级卡片（重试 + 一键临时切回本地演示）
            backendErrorMessage?.let { err ->
                BackendFallbackCard(
                    errorDetail = err,
                    onRetry = {
                        backendSyncTrigger += 1
                        chatViewModel.refresh()
                    },
                    onSwitchToMock = {
                        repository.updateRuntimeConfig(useRealBackend = false)
                        backendErrorMessage = null
                        chatViewModel.refresh()
                        toast.show("已临时切回本地演示模式")
                    },
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = { mindNookContentTransition() },
                    label = "workspace_main_tabs",
                ) { tabIdx ->
                    when (tabIdx) {
                        0 -> NotebookSourcesTab(
                            notebook = notebook,
                            sources = sources,
                            isUploading = hardware.isHardwareBusy,
                            onUploadPdf = hardware.onRequestFileUpload,
                            onCameraUpload = hardware.onRequestPhotoSolve,
                        )

                        1 -> NotebookChatTab(
                            notebook = notebook,
                            checkedSources = checkedSources,
                            viewModel = chatViewModel,
                            hardware = hardware,
                            initialPrompt = pendingChatPrompt,
                            autoSendInitialPrompt = pendingAutoSend,
                            promptTriggerId = promptTriggerId,
                            onJumpToSources = { activeTab = 0 },
                            onOpenLecture = onOpenLecture,
                            onNoteSavedToast = { msg -> toast.show(msg) },
                        )

                        else -> NotebookNotesCoursesTab(
                            notebook = notebook,
                            checkedSources = checkedSources,
                            flashcards = flashcards,
                            customMistakes = customMistakes,
                            notes = notes,
                            lastStudiedChapterKey = profile.lastChapterIdForNotebook(notebook.id),
                            completedLectureKeys = profile.completedLectureKeys,
                            onOpenLecture = onOpenLecture,
                            onJumpToSources = { activeTab = 0 },
                            onRelearnInChat = { prompt ->
                                pendingChatPrompt = prompt
                                pendingAutoSend = true
                                promptTriggerId += 1
                                activeTab = 1
                            },
                            onShowToast = { msg -> toast.show(msg) },
                            repository = repository,
                        )
                    }
                }
            }
        }
    }

    }

    if (showPortraitSheet) {
        LearnerPortraitSheet(
            repository = repository,
            onDismiss = { showPortraitSheet = false },
        )
    }

    if (showReverseTeachingSheet) {
        ReverseTeachingSheet(
            initialTopicId = defaultReverseTeachingTopicForNotebook(notebook.id),
            repository = repository,
            onDismiss = { showReverseTeachingSheet = false },
            onCompleted = { eval ->
                toast.show("「讲给我听」已记录：${eval.topicTitle}（${eval.verdict.label}）")
            },
        )
    }
}

@Composable
private fun BackendFallbackCard(
    errorDetail: String,
    onRetry: () -> Unit,
    onSwitchToMock: () -> Unit,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.alertSoft,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.alert.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = colors.alert, modifier = Modifier.size(16.dp))
                Text(
                    text = "真实后端暂时不可用：$errorDetail",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.alert,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text("重试连接", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onSwitchToMock,
                    border = BorderStroke(1.dp, colors.border),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text("临时切回本地演示", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                }
            }
        }
    }
}
