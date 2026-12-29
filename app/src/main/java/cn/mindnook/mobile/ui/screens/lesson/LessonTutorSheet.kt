package cn.mindnook.mobile.ui.screens.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.mock.DetailedLectureData
import cn.mindnook.mobile.data.network.ApiErrorParser
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.ChatStreamEvent
import cn.mindnook.mobile.model.SendMessageInput
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.RichLearningText
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.theme.MindNookTheme
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** 授课页底部「有疑问？随时问老师」半屏答疑抽屉（28.dp 顶部大圆角，自动携带章节上下文）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskTeacherHalfSheet(
    lecture: DetailedLectureData,
    activeRequirement: String = "",
    repository: MindNookRepository,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val scope = rememberCoroutineScope()
    var questionText by remember { mutableStateOf("") }
    var isStreaming by remember { mutableStateOf(false) }
    val history = remember { mutableStateListOf<Pair<String, String>>() }

    fun submitQuestion(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty() || isStreaming) return
        questionText = ""
        isStreaming = true
        val idx = history.size
        history.add(clean to "老师正在结合《${lecture.chapterTitle}》为你解答…")

        scope.launch {
            val buf = StringBuilder()
            val profilePrefix = LocalLearningPrefs.state.value.buildContextPrefix(activeRequirement)
            repository.streamChatMessage(
                sessionId = lecture.sessionId,
                input = SendMessageInput(content = "$profilePrefix【课堂提问：${lecture.subjectName} - ${lecture.chapterTitle}】$clean"),
            )
                .catch { t ->
                    history[idx] = clean to ApiErrorParser.fromThrowable(t).detail
                    isStreaming = false
                }
                .collect { ev ->
                    when (ev) {
                        is ChatStreamEvent.Delta -> {
                            buf.append(ev.text)
                            history[idx] = clean to buf.toString()
                        }
                        is ChatStreamEvent.Done -> isStreaming = false
                        is ChatStreamEvent.Error -> {
                            history[idx] = clean to ev.detail
                            isStreaming = false
                        }
                        else -> Unit
                    }
                }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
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
                TextButton(onClick = onDismiss) {
                    Text("继续听课", color = colors.primary)
                }
            }

            if (history.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .verticalScroll(rememberScrollState()),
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
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (questionText.isEmpty()) {
                            Text(
                                text = "例如：例题一我没看懂，为什么选 B？",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                        BasicTextField(
                            value = questionText,
                            onValueChange = { questionText = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    IconButton(
                        onClick = { submitQuestion(questionText) },
                        enabled = questionText.isNotBlank() && !isStreaming,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "发送",
                            tint = if (questionText.isNotBlank()) colors.primary else colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
