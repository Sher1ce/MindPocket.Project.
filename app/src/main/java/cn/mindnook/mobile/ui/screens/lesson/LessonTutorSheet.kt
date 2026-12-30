package cn.mindnook.mobile.ui.screens.lesson

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.RuntimeConfigSnapshot
import cn.mindnook.mobile.data.mock.DetailedLectureData
import cn.mindnook.mobile.data.network.ApiErrorParser
import cn.mindnook.mobile.data.network.DirectLlmClient
import cn.mindnook.mobile.data.network.DirectLlmConfig
import cn.mindnook.mobile.data.network.DirectLlmEvent
import cn.mindnook.mobile.data.network.DirectLlmMessage
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.ChatContext
import cn.mindnook.mobile.model.ChatStreamEvent
import cn.mindnook.mobile.model.SendMessageInput
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.RichLearningText
import cn.mindnook.mobile.ui.theme.MindNookTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

private const val LESSON_TUTOR_SYSTEM_PROMPT =
    "你是 MindPocket 课堂伴学老师，回答清晰、克制、紧扣当前讲义内容，重在启发理解。"

/**
 * 授课页底部「有疑问？随时问老师」半屏答疑抽屉（28.dp 顶部大圆角）：
 * - 接入 `DIRECT_LLM` 真流式输出，并将讲义上下文与 `repository.buildLocalMemoryContext` 统一注入 system message；
 * - 绝不把画像或上下文前缀硬拼进 `user.content`；
 * - 回复 `Done` 后异步无感调用 `repository.memoryExtractor.launchExtractAsync(...)` 沉淀记忆并轻提示；
 * - 支持多行自适应输入、流式一键停止与吸底防强拉滚动。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskTeacherHalfSheet(
    lecture: DetailedLectureData,
    activeRequirement: String = "",
    repository: MindNookRepository,
    subjectId: String? = null,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val resolvedSubjectId = remember(subjectId, lecture.lectureKey) {
        subjectId?.trim()?.takeIf { it.isNotEmpty() } ?: inferSubjectIdFromLectureKey(lecture.lectureKey)
    }

    var questionText by remember { mutableStateOf("") }
    var isStreaming by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var memoryToast by remember { mutableStateOf<String?>(null) }
    val history = remember { mutableStateListOf<Pair<String, String>>() }

    var shouldStickToBottom by remember { mutableStateOf(true) }
    val isUserDragging by scrollState.interactionSource.collectIsDraggedAsState()
    val isAtBottom by remember(scrollState) {
        derivedStateOf {
            scrollState.maxValue == 0 || (scrollState.maxValue - scrollState.value) <= 48
        }
    }

    LaunchedEffect(isUserDragging, isAtBottom) {
        if (isUserDragging) {
            shouldStickToBottom = isAtBottom
        } else if (isAtBottom) {
            shouldStickToBottom = true
        }
    }

    LaunchedEffect(memoryToast) {
        if (memoryToast != null) {
            delay(2500L)
            memoryToast = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
            activeJob = null
        }
    }

    fun stopStreaming() {
        activeJob?.cancel()
        activeJob = null
        isStreaming = false
    }

    fun triggerAsyncMemoryExtract(
        config: RuntimeConfigSnapshot,
        userMessage: String,
        assistantReply: String,
    ) {
        if (userMessage.isBlank() || assistantReply.isBlank()) return
        repository.memoryExtractor.launchExtractAsync(
            scope = scope,
            profileMode = config.connectionMode,
            subjectId = resolvedSubjectId,
            userMessage = userMessage,
            assistantReply = assistantReply,
            directConfig = DirectLlmConfig.fromSnapshot(config),
        ) { saved ->
            val fresh = saved.firstOrNull { !it.deduplicated } ?: return@launchExtractAsync
            val clean = fresh.entry.content.trim()
            if (clean.isNotEmpty()) {
                val snippet = if (clean.length > 22) "${clean.take(22)}…" else clean
                memoryToast = "已记住：$snippet"
            }
        }
    }

    fun submitQuestion(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty() || isStreaming) return
        questionText = ""
        isStreaming = true
        shouldStickToBottom = true

        val priorTurns = history.toList()
        val idx = history.size
        val config = repository.currentRuntimeConfig()
        val useDirectLlm = config.connectionMode == ConnectionMode.DIRECT_LLM && config.directApiKey.isNotBlank()
        if (config.connectionMode == ConnectionMode.DIRECT_LLM && config.directApiKey.isBlank()) {
            memoryToast = "直连模式未配置 API Key，已自动使用本地演示回复"
        }

        history.add(
            clean to if (useDirectLlm) {
                "正在直连 ${config.directModel} 结合《${lecture.chapterTitle}》为你解答…"
            } else {
                "老师正在结合《${lecture.chapterTitle}》为你解答…"
            },
        )

        activeJob = scope.launch {
            val buf = StringBuilder()
            try {
                if (useDirectLlm) {
                    val memoryBundle = repository.buildLocalMemoryContext(
                        subjectId = resolvedSubjectId,
                        userQuery = clean,
                        profileMode = config.connectionMode,
                    )
                    val systemPrompt = buildString {
                        append(LESSON_TUTOR_SYSTEM_PROMPT)
                        append("\n当前课程：${lecture.subjectName} — ${lecture.chapterTitle}。")
                        if (lecture.formulaExpression.isNotBlank()) {
                            append("\n本节核心公式/要点（${lecture.formulaTitle}）：${lecture.formulaExpression}")
                        }
                        if (activeRequirement.isNotBlank()) {
                            append("\n学生本节课讲解要求：${activeRequirement.trim()}。")
                        }
                        if (memoryBundle.promptBlock.isNotBlank()) {
                            append("\n\n")
                            append(memoryBundle.promptBlock)
                        }
                    }

                    val directMessages = buildList {
                        add(DirectLlmMessage(role = "system", content = systemPrompt))
                        priorTurns.takeLast(8).forEach { (prevQ, prevA) ->
                            if (prevQ.isNotBlank()) add(DirectLlmMessage(role = "user", content = prevQ))
                            if (prevA.isNotBlank()) add(DirectLlmMessage(role = "assistant", content = prevA))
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
                            history[idx] = clean to if (buf.isEmpty()) {
                                "直连模型暂未返回回复：$safeMsg"
                            } else {
                                "$buf\n\n（回复中断：$safeMsg）"
                            }
                        }
                        .collect { ev ->
                            when (ev) {
                                is DirectLlmEvent.Delta -> {
                                    if (ev.text.isNotEmpty()) {
                                        buf.append(ev.text)
                                        history[idx] = clean to buf.toString()
                                    }
                                }
                                is DirectLlmEvent.Done -> {
                                    val finalReply = if (buf.isEmpty() && ev.fullText.isNotEmpty()) {
                                        history[idx] = clean to ev.fullText
                                        ev.fullText
                                    } else {
                                        buf.toString()
                                    }
                                    isStreaming = false
                                    triggerAsyncMemoryExtract(
                                        config = config,
                                        userMessage = clean,
                                        assistantReply = finalReply,
                                    )
                                }
                                is DirectLlmEvent.Error -> {
                                    val safeMsg = AppConfig.redactApiKey(ev.message, config.directApiKey)
                                    history[idx] = clean to if (buf.isEmpty()) {
                                        "直连模型暂未返回回复：$safeMsg"
                                    } else {
                                        "$buf\n\n（回复中断：$safeMsg）"
                                    }
                                    isStreaming = false
                                }
                            }
                        }
                } else {
                    repository.streamChatMessage(
                        sessionId = lecture.sessionId,
                        input = SendMessageInput(
                            content = clean,
                            context = ChatContext(
                                page = "lesson_tutor",
                                subjectId = resolvedSubjectId,
                                lessonId = lecture.lectureKey,
                            ),
                        ),
                    )
                        .catch { t ->
                            if (t is CancellationException) throw t
                            history[idx] = clean to ApiErrorParser.fromThrowable(t).detail
                            isStreaming = false
                        }
                        .collect { ev ->
                            when (ev) {
                                is ChatStreamEvent.Delta -> {
                                    buf.append(ev.text)
                                    history[idx] = clean to buf.toString()
                                }
                                is ChatStreamEvent.Done -> {
                                    isStreaming = false
                                    triggerAsyncMemoryExtract(
                                        config = config,
                                        userMessage = clean,
                                        assistantReply = buf.toString(),
                                    )
                                }
                                is ChatStreamEvent.Error -> {
                                    history[idx] = clean to ev.detail
                                    isStreaming = false
                                }
                                else -> Unit
                            }
                        }
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                isStreaming = false
                activeJob = null
            }
        }
    }

    val lastAnswerLength = history.lastOrNull()?.second?.length ?: 0
    LaunchedEffect(history.size, lastAnswerLength) {
        if (history.isNotEmpty() && shouldStickToBottom && !isUserDragging) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            stopStreaming()
            onDismiss()
        },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("随时问老师", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                    Text(
                        text = lecture.chapterTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = {
                        stopStreaming()
                        onDismiss()
                    },
                ) {
                    Text("继续听课", color = colors.primary)
                }
            }

            AnimatedVisibility(
                visible = memoryToast != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                memoryToast?.let { tip ->
                    Surface(
                        color = colors.primarySoft,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            if (history.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    history.forEach { (q, a) ->
                        Text("我：$q", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                        RichLearningText(markdown = a, textColor = colors.textBody)
                        HairlineDivider()
                    }
                }
            }

            Surface(
                color = colors.canvas,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (questionText.isEmpty()) {
                            Text(
                                text = "例如：例题一我没看懂，为什么选 B？",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = questionText,
                            onValueChange = { questionText = it },
                            singleLine = false,
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (isStreaming) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = ::stopStreaming),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colors.alertSoft)
                                    .border(1.dp, colors.alert.copy(alpha = 0.35f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "停止生成",
                                    tint = colors.alert,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else {
                        val canSend = questionText.isNotBlank()
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(
                                    enabled = canSend,
                                    role = Role.Button,
                                    onClick = { submitQuestion(questionText) },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (canSend) colors.primary else colors.subtle),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "发送",
                                    tint = if (canSend) colors.onPrimary else colors.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun inferSubjectIdFromLectureKey(lectureKey: String): String? = when {
    lectureKey.contains("math", ignoreCase = true) -> "math"
    lectureKey.contains("eng", ignoreCase = true) -> "english"
    lectureKey.contains("cpp", ignoreCase = true) -> "cpp"
    else -> null
}
