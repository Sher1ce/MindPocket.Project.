package cn.mindnook.mobile.ui.screens.qa

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.mock.MockStudentFixtures
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.network.DirectLlmClient
import cn.mindnook.mobile.data.network.DirectLlmEvent
import cn.mindnook.mobile.data.network.DirectLlmMessage
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.ChatStreamEvent
import cn.mindnook.mobile.model.SendMessageInput
import cn.mindnook.mobile.ui.components.FloatingCapsuleToast
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.HardwareActionBridge
import cn.mindnook.mobile.ui.components.RichLearningText
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.mindNookCanvasBackground
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

private data class StandaloneQaTurn(
    val id: String,
    val isUser: Boolean,
    val content: String,
)

/**
 * 独立纯净全屏「AI 拍题答疑」页面（类似主流 AI 对话 App）：
 * - 顶栏极简：`← 返回` + `AI 拍题答疑` + 右侧 `新对话`，不含任何笔记本「来源 / 章节」元素；
 * - 不强制归类进任何笔记本；每条 AI 解答下方仅提供可选轻量按钮 `收入笔记本 ▾`，由用户主动决定是否收入。
 */
@Composable
fun StandalonePhotoQaScreen(
    repository: MindNookRepository,
    hardware: HardwareActionBridge,
    initialPrompt: String? = null,
    autoSendInitialPrompt: Boolean = false,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val profile by LocalLearningPrefs.state.collectAsState()

    val turns = remember { mutableStateListOf<StandaloneQaTurn>() }
    var inputText by remember(initialPrompt) {
        mutableStateOf(if (autoSendInitialPrompt) "" else initialPrompt.orEmpty())
    }
    var streamingStage by remember { mutableStateOf<String?>(null) }
    var activeStreamJob by remember { mutableStateOf<Job?>(null) }
    var pendingSaveTurn by remember { mutableStateOf<StandaloneQaTurn?>(null) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeStreamJob?.cancel()
            activeStreamJob = null
        }
    }

    fun sendQuestion(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty()) return
        if (activeStreamJob?.isActive == true) return

        val priorTurns = turns.toList()
        turns.add(StandaloneQaTurn(id = "u_${System.currentTimeMillis()}", isUser = true, content = clean))
        val aiId = "a_${System.currentTimeMillis() + 1}"
        turns.add(StandaloneQaTurn(id = aiId, isUser = false, content = ""))

        val config = repository.currentRuntimeConfig()
        val useDirectLlm = config.connectionMode == ConnectionMode.DIRECT_LLM && config.directApiKey.isNotBlank()
        if (config.connectionMode == ConnectionMode.DIRECT_LLM && config.directApiKey.isBlank()) {
            toastMessage = "直连模式未配置 API Key，已自动使用本地演示回复"
        }

        activeStreamJob = scope.launch {
            streamingStage = if (useDirectLlm) "正在直连 ${config.directModel} 拆解思路…" else "正在拆解思路…"
            val sb = StringBuilder()
            try {
                if (useDirectLlm) {
                    val directMessages = buildList {
                        add(
                            DirectLlmMessage(
                                role = "system",
                                content = "你是 MindNook 伴学助手，回答清晰、克制、重在启发理解。",
                            ),
                        )
                        priorTurns
                            .filter { it.content.isNotBlank() }
                            .takeLast(12)
                            .forEach { t ->
                                add(
                                    DirectLlmMessage(
                                        role = if (t.isUser) "user" else "assistant",
                                        content = t.content,
                                    ),
                                )
                            }
                        add(DirectLlmMessage(role = "user", content = clean))
                    }
                    DirectLlmClient.default.streamChat(config, directMessages)
                        .catch { t ->
                            if (t is CancellationException) throw t
                            val safeMsg = AppConfig.redactApiKey(
                                t.message?.takeIf { it.isNotBlank() } ?: "直连模型请求失败，请检查网络或配置后重试。",
                                config.directApiKey,
                            )
                            toastMessage = safeMsg
                            val idx = turns.indexOfFirst { it.id == aiId }
                            if (idx >= 0) {
                                turns[idx] = if (turns[idx].content.isBlank()) {
                                    turns[idx].copy(content = "直连模型暂未返回回复：$safeMsg\n\n你可以稍后重试，或在「我的」检查直连配置。")
                                } else {
                                    turns[idx].copy(content = "${turns[idx].content}\n\n（回复中断：$safeMsg）")
                                }
                            }
                        }
                        .collect { ev ->
                            when (ev) {
                                is DirectLlmEvent.Delta -> {
                                    if (ev.text.isNotEmpty()) {
                                        sb.append(ev.text)
                                        streamingStage = null
                                        val idx = turns.indexOfFirst { it.id == aiId }
                                        if (idx >= 0) turns[idx] = turns[idx].copy(content = sb.toString())
                                    }
                                }
                                is DirectLlmEvent.Done -> {
                                    if (sb.isEmpty() && ev.fullText.isNotEmpty()) {
                                        val idx = turns.indexOfFirst { it.id == aiId }
                                        if (idx >= 0) turns[idx] = turns[idx].copy(content = ev.fullText)
                                    }
                                    streamingStage = null
                                }
                                is DirectLlmEvent.Error -> {
                                    val safeMsg = AppConfig.redactApiKey(ev.message, config.directApiKey)
                                    toastMessage = safeMsg
                                    val idx = turns.indexOfFirst { it.id == aiId }
                                    if (idx >= 0) {
                                        turns[idx] = if (turns[idx].content.isBlank()) {
                                            turns[idx].copy(content = "直连模型暂未返回回复：$safeMsg\n\n你可以稍后重试，或在「我的」检查直连配置。")
                                        } else {
                                            turns[idx].copy(content = "${turns[idx].content}\n\n（回复中断：$safeMsg）")
                                        }
                                    }
                                    streamingStage = null
                                }
                            }
                        }
                } else {
                    val resolvedSessionId = if (config.useRealBackend) {
                        val sessionsRes = repository.listChatSessions()
                        (sessionsRes as? DataResult.Success)?.data?.firstOrNull()?.id
                            ?: MockStudentFixtures.SESSION_MATH_ID
                    } else {
                        "sess-standalone-qa"
                    }
                    repository.streamChatMessage(
                        sessionId = resolvedSessionId,
                        input = SendMessageInput(content = clean),
                    ).collect { ev ->
                        when (ev) {
                            is ChatStreamEvent.Stage -> streamingStage = ev.stage.detail
                            is ChatStreamEvent.Delta -> {
                                sb.append(ev.text)
                                val idx = turns.indexOfFirst { it.id == aiId }
                                if (idx >= 0) turns[idx] = turns[idx].copy(content = sb.toString())
                            }
                            is ChatStreamEvent.Done -> streamingStage = null
                            is ChatStreamEvent.Error -> {
                                toastMessage = ev.detail
                                val idx = turns.indexOfFirst { it.id == aiId }
                                if (idx >= 0 && turns[idx].content.isBlank()) {
                                    turns[idx] = turns[idx].copy(content = "回复中断：${ev.detail}")
                                }
                                streamingStage = null
                            }
                            else -> Unit
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                val idx = turns.indexOfFirst { it.id == aiId }
                if (idx >= 0 && turns[idx].content.isBlank()) {
                    turns[idx] = turns[idx].copy(content = "暂时无法连接解答服务，请检查网络或稍后重试。")
                }
            } finally {
                streamingStage = null
                activeStreamJob = null
            }
        }
    }

    val lastTurnLength = turns.lastOrNull()?.content?.length ?: 0
    LaunchedEffect(turns.size, lastTurnLength) {
        if (turns.isNotEmpty()) {
            listState.animateScrollToItem(turns.lastIndex)
        }
    }

    LaunchedEffect(initialPrompt, autoSendInitialPrompt) {
        if (autoSendInitialPrompt && !initialPrompt.isNullOrBlank()) {
            sendQuestion(initialPrompt)
        }
    }

    LaunchedEffect(hardware.voiceResultText) {
        hardware.voiceResultText?.let { spoken ->
            inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            hardware.onConsumeVoiceResult()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .mindNookCanvasBackground(),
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
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                tint = colors.textPrimary,
                            )
                        }
                        Text(
                            text = "AI 拍题答疑",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                activeStreamJob?.cancel()
                                activeStreamJob = null
                                turns.clear()
                                streamingStage = null
                                toastMessage = "已开启新对话"
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddComment,
                                contentDescription = "新对话",
                                tint = colors.primary,
                            )
                        }
                    }
                    HairlineDivider()
                }
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.canvas.copy(alpha = 0.94f))
                        .navigationBarsPadding()
                        .imePadding(),
                ) {
                    HairlineDivider()
                    QaInputCapsuleBar(
                        text = inputText,
                        placeholder = "拍道题，或直接输入你的问题…",
                        activeSkill = null,
                        onTextChange = { inputText = it },
                        onToggleQuick = hardware.onRequestPhotoSolve,
                        onClearSkill = {},
                        onVoiceClick = hardware.onRequestVoiceInput,
                        onCameraClick = hardware.onRequestPhotoSolve,
                        onSend = {
                            val pending = inputText
                            inputText = ""
                            sendQuestion(pending)
                        },
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .clipToBounds(),
            ) {
                if (turns.isEmpty()) {
                    StandalonePhotoQaEmptyGuide(
                        onTakePhoto = hardware.onRequestPhotoSolve,
                        onQuickAsk = ::sendQuestion,
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        itemsIndexed(turns, key = { _, item -> item.id }) { index, turn ->
                            if (turn.isUser) {
                                QaUserBubble(content = turn.content)
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (turn.content.isNotBlank()) {
                                        RichLearningText(markdown = turn.content, textColor = colors.textBody)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                        ) {
                                            Surface(
                                                color = colors.card,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, colors.border),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .mnPressScale { pendingSaveTurn = turn },
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.BookmarkAdd,
                                                        contentDescription = null,
                                                        tint = colors.primary,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Text(
                                                        text = "收入笔记本",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.primary,
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                                        contentDescription = null,
                                                        tint = colors.primary,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (index < turns.lastIndex) {
                                        Spacer(Modifier.height(6.dp))
                                        HairlineDivider()
                                    }
                                }
                            }
                        }

                        streamingStage?.let { stage ->
                            item {
                                Text(text = stage, style = MaterialTheme.typography.bodySmall, color = colors.primary)
                            }
                        }
                    }
                }
            }
        }

        FloatingCapsuleToast(
            message = toastMessage,
            onDismiss = { toastMessage = null },
        )
    }

    pendingSaveTurn?.let { turn ->
        PickNotebookForReplySheet(
            notebooks = profile.subjectSpaces,
            onPick = { nb ->
                val title = turn.content
                    .lineSequence()
                    .map { it.trim().trimStart('#', '*', '-', ' ') }
                    .firstOrNull { it.isNotBlank() }
                    ?.take(22)
                    ?: "拍题答疑总结"
                LocalLearningPrefs.saveNoteToNotebook(
                    notebookId = nb.id,
                    title = title,
                    content = turn.content,
                    sourceSummary = "来自 AI 拍题答疑",
                )
                pendingSaveTurn = null
                toastMessage = "已收入「${nb.name}」笔记"
            },
            onDismiss = { pendingSaveTurn = null },
        )
    }
}

@Composable
private fun StandalonePhotoQaEmptyGuide(
    onTakePhoto: () -> Unit,
    onQuickAsk: (String) -> Unit,
) {
    val colors = MindNookTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.primarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "遇到不会的题？拍下来问我",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "纯净自由答疑，解答完成后可按需选择收入哪本笔记本",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onTakePhoto,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("拍照 / 相册选图答疑", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("洛必达何时失效？", "const 指针怎么分？").forEach { sample ->
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .mnPressScale { onQuickAsk(sample) },
                ) {
                    Text(
                        text = sample,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickNotebookForReplySheet(
    notebooks: List<SubjectSpace>,
    onPick: (SubjectSpace) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("收入哪本笔记本？", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
            Text("将作为一条笔记沉淀到所选笔记本的「学习 → 笔记」中", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            Spacer(Modifier.height(2.dp))
            notebooks.forEach { nb ->
                Surface(
                    color = colors.canvas,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onPick(nb) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(nb.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, modifier = Modifier.weight(1f))
                        Text("收入", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    }
                }
            }
        }
    }
}
