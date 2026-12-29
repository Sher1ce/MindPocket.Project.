package cn.mindnook.mobile.ui.screens.qa

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.model.ChatMessage
import cn.mindnook.mobile.model.ChatSkill
import cn.mindnook.mobile.model.DrillGrade
import cn.mindnook.mobile.ui.components.DrillCardView
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.RichLearningText
import cn.mindnook.mobile.ui.theme.MindNookTheme

/** 问答页用户追问气泡（轻盈靠右浅蓝底）。 */
@Composable
fun QaUserBubble(content: String) {
    val colors = MindNookTheme.colors
    val displayText = content.substringAfter("】", content).trim().ifBlank { content }
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Surface(
            color = colors.primarySoft,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Text(
                text = displayText,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

/** 问答页 AI 电子书式全宽讲解 + 学科动态归因修正条 + 不剧透刷题卡。 */
@Composable
fun QaAssistantEditorialReply(
    message: ChatMessage,
    activeSubjectName: String,
    isConceptGap: Boolean,
    drillGrades: Map<String, DrillGrade>,
    submittingDrills: Set<String>,
    onToggleAttribution: () -> Unit,
    onSubmitDrill: (String, String, Boolean, Boolean) -> Unit,
) {
    val colors = MindNookTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RichLearningText(
            markdown = message.content,
            textColor = colors.textBody,
        )

        Surface(
            color = if (isConceptGap) colors.subtle else colors.amberSoft,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isConceptGap) {
                        "已自动归类：$activeSubjectName · 判定为「概念未掌握」→ 已收录"
                    } else {
                        "已自动归类：$activeSubjectName · 判定为「粗心失误」→ 已加入考前提醒"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isConceptGap) colors.textSecondary else colors.amber,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "修正",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleAttribution)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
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

/** 底部极简单行圆角胶囊输入栏（干净去重，不再堆砌多余状态提示）。 */
@Composable
fun QaInputCapsuleBar(
    text: String,
    placeholder: String = "有什么问题？",
    activeSkill: ChatSkill?,
    onTextChange: (String) -> Unit,
    onToggleQuick: () -> Unit,
    onClearSkill: () -> Unit,
    onVoiceClick: () -> Unit,
    onCameraClick: () -> Unit,
    onSend: () -> Unit,
) {
    val colors = MindNookTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        activeSkill?.let { skill ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MineralPill(
                    text = "${skill.slashCommand} ${skill.label}",
                    foreground = colors.primary,
                    background = colors.primarySoft,
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "取消技能",
                    tint = colors.textSecondary,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onClearSkill),
                )
            }
        }

        Surface(
            color = colors.card,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(
                    onClick = onToggleQuick,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "快捷技能",
                        tint = colors.primary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    if (text.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = onTextChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                IconButton(
                    onClick = onVoiceClick,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "语音提问",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (text.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.primary)
                            .clickable(onClick = onSend),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "发送",
                            tint = colors.onPrimary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                } else {
                    IconButton(
                        onClick = onCameraClick,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "拍照提问",
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
