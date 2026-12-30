package cn.mindnook.mobile.ui.screens.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.model.ChatMessage
import cn.mindnook.mobile.model.ChatSession
import cn.mindnook.mobile.model.ChatSkill
import cn.mindnook.mobile.model.RetrievalSnapshot
import cn.mindnook.mobile.model.SessionBatchAction
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.theme.MindNookTheme

/** 本节目录底部抽屉：自动列出本轮讲解节点，点击直接跳回对应消息位置。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonOutlineSheet(
    messages: List<ChatMessage>,
    onJumpToMessageIndex: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val outlineNodes = remember(messages) {
        messages.mapIndexedNotNull { index, msg ->
            if (msg.role == "assistant" && msg.content.isNotBlank()) {
                val firstLine = msg.content.lineSequence().firstOrNull()?.replace("**", "")?.trim().orEmpty()
                index to firstLine.ifBlank { "AI 系统讲解 #${index + 1}" }
            } else {
                null
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("本节讲解目录", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                TextButton(onClick = onDismiss) { Text("关闭", color = colors.textSecondary) }
            }
            if (outlineNodes.isEmpty()) {
                Text(
                    text = "当前还没有生成讲解节点，提问后会自动归档目录。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            } else {
                outlineNodes.forEachIndexed { nodeIdx, (msgIdx, preview) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onJumpToMessageIndex(msgIdx)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MineralPill(
                            text = "0${nodeIdx + 1}",
                            foreground = colors.primary,
                            background = colors.primarySoft,
                        )
                        Text(
                            text = preview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (nodeIdx < outlineNodes.lastIndex) HairlineDivider()
                }
            }
        }
    }
}

/** 会话列表抽屉：支持多选批量删除/归档（配合主页面 5 秒 Snackbar 撤销）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionListSheet(
    sessions: List<ChatSession>,
    activeSessionId: String,
    onSelectSession: (String) -> Unit,
    onBatchAction: (List<String>, SessionBatchAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val selectedIds = remember { mutableStateListOf<String>() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (selectedIds.isEmpty()) "全部对话" else "已选 ${selectedIds.size} 个会话",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                TextButton(onClick = onDismiss) { Text("关闭", color = colors.textSecondary) }
            }

            sessions.forEachIndexed { idx, session ->
                val checked = session.id in selectedIds
                val isCurrent = session.id == activeSessionId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectSession(session.id)
                            onDismiss()
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = {
                            if (checked) selectedIds.remove(session.id) else selectedIds.add(session.id)
                        },
                        colors = CheckboxDefaults.colors(checkedColor = colors.primary),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = session.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isCurrent) colors.primary else colors.textPrimary,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${session.messageCount} 条记录 · ${session.updatedAt.take(10)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
                if (idx < sessions.lastIndex) HairlineDivider()
            }

            if (selectedIds.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onBatchAction(selectedIds.toList(), SessionBatchAction.ARCHIVE)
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("批量归档", color = colors.textPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            onBatchAction(selectedIds.toList(), SessionBatchAction.DELETE)
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, colors.alert),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("批量删除", color = colors.alert)
                    }
                }
            }
        }
    }
}

/** 动态 RAG 来源条：每条 AI 回复下方展示命中资料，支持「本轮剔除并重答」与「本会话排除」。 */
@Composable
fun DynamicRagSourceBar(
    snapshot: RetrievalSnapshot,
    excludedDocIds: List<String>,
    onExcludeThisTurn: (String) -> Unit,
    onExcludeSession: (String) -> Unit,
) {
    val colors = MindNookTheme.colors
    if (snapshot.items.isEmpty()) return

    Surface(
        color = colors.subtle,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "动态资料来源（共命中 ${snapshot.items.size} 份）",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
            snapshot.items.forEach { item ->
                val excluded = item.id in excludedDocIds
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${item.title} ${item.locator ?: ""}".trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (excluded) colors.textSecondary else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "本轮剔除并重答",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.amber,
                            modifier = Modifier.clickable { onExcludeThisTurn(item.id) },
                        )
                        Text(
                            text = if (excluded) "已在本会话排除" else "本会话排除",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (excluded) colors.textSecondary else colors.alert,
                            modifier = Modifier.clickable(enabled = !excluded) {
                                onExcludeSession(item.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

/** `/` 统一技能选择条（激活后挂在输入栏顶部胶囊）。 */
@Composable
fun SlashSkillMenu(
    onPickSkill: (ChatSkill) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        color = colors.card,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            ChatSkill.entries.forEachIndexed { index, skill ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPickSkill(skill) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = skill.slashCommand,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = skill.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                if (index < ChatSkill.entries.lastIndex) HairlineDivider()
            }
        }
    }
}
