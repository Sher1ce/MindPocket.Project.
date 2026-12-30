package cn.mindnook.mobile.ui.screens.qa

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.model.ChatMessage
import cn.mindnook.mobile.model.ChatSkill
import cn.mindnook.mobile.model.DrillGrade
import cn.mindnook.mobile.ui.components.DrillCardView
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.RichLearningText
import cn.mindnook.mobile.ui.components.rememberMindNookHaptics
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 拍题页与笔记本对话页共用的 3 档「帮助程度」枚举：
 * - [HINT_ONLY]：只给思路与第一步线索，保留最大独立思考空间；
 * - [STEP_BY_STEP]：每次引导一步并留出确认小问题（推荐默认档位）；
 * - [FULL_SOLUTION]：完整清晰推导与结论，不算独立掌握并提醒过两天无提示独立重做。
 */
enum class HelpLevel(
    val label: String,
    val promptDirective: String,
) {
    HINT_ONLY(
        label = "只给思路",
        promptDirective = "只给关键方向与第一步线索，绝不直接给出最终答案或完整步骤",
    ),
    STEP_BY_STEP(
        label = "分步提示",
        promptDirective = "每次只引导一步，并留出一个小问题确认学生是否跟上",
    ),
    FULL_SOLUTION(
        label = "完整解答",
        promptDirective = "给出完整清晰的推导与结论，并在结尾提醒学生过两天无提示独立重做",
    ),
}

/**
 * 紧凑纸墨风 3 档帮助程度分段胶囊条（供拍题页与对话页复用）：
 * - 3 颗柔和胶囊，选中态采用 `colors.primarySoft` + `colors.primary`；
 * - 每颗提供 ≥ 44.dp 舒适热区，切换时接入 `rememberMindNookHaptics().selection()` 轻刻度触感反馈。
 */
@Composable
fun HelpLevelSelectorBar(
    selected: HelpLevel,
    onSelected: (HelpLevel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val haptics = rememberMindNookHaptics()

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HelpLevel.entries.forEach { level ->
            val isSelected = level == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .semantics { this.selected = isSelected }
                    .clickable(
                        role = Role.RadioButton,
                        onClick = {
                            if (!isSelected) {
                                haptics.selection()
                                onSelected(level)
                            }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = if (isSelected) colors.primarySoft else colors.card,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) colors.primary.copy(alpha = 0.28f) else colors.border,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = level.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) colors.primary else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** 问答页用户追问气泡（轻盈靠右浅蓝底，支持长按选字复制）。 */
@Composable
fun QaUserBubble(content: String) {
    val colors = MindNookTheme.colors
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Surface(
            color = colors.primarySoft,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            SelectionContainer {
                Text(
                    text = content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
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
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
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
                    color = if (isConceptGap) colors.textSecondary else colors.amberInk,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 7.dp),
                )
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onToggleAttribution),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "修正",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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

/**
 * 底部旗舰多行自适应胶囊输入栏：
 * - 支持最多 5 行自适应增高；
 * - 1.dp `colors.border` 纸墨细描边；
 * - 发送 / 停止按钮点击热区 ≥ 44.dp，流式生成中一键停止；
 * - 支持按页面按需隐藏快捷技能按钮（避免与拍照按钮重复）。
 */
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
    isStreaming: Boolean = false,
    onStop: (() -> Unit)? = null,
    showQuickAction: Boolean = true,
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
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (showQuickAction) {
                    IconButton(
                        onClick = onToggleQuick,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "快捷技能",
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .padding(
                            start = if (showQuickAction) 2.dp else 12.dp,
                            end = 4.dp,
                            top = 10.dp,
                            bottom = 10.dp,
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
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
                        singleLine = false,
                        maxLines = 5,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                IconButton(
                    onClick = onVoiceClick,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "语音提问",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                when {
                    isStreaming && onStop != null -> {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onStop),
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
                    }

                    text.isNotBlank() -> {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onSend),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "发送",
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    else -> {
                        IconButton(
                            onClick = onCameraClick,
                            modifier = Modifier.size(44.dp),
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
}
