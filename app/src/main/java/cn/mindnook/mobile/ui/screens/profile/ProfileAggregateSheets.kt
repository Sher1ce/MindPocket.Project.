package cn.mindnook.mobile.ui.screens.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.BuildConfig
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.state.NotebookNoteItem
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme

/** 汇总跨笔记本的错题与考前提醒条目。 */
data class AggregatedMistakeItem(
    val id: String,
    val notebookId: String,
    val notebookName: String,
    val title: String,
    val summary: String,
    val tagLabel: String,
    val isCareless: Boolean,
    val relearnPrompt: String,
)

/** 全部错题汇总底栏：点击任意一项直达对应笔记本对话重学。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllMistakesAggregateSheet(
    items: List<AggregatedMistakeItem>,
    onRelearnItem: (AggregatedMistakeItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.canvas,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("全部错题与考前提醒", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Text(
                    text = "共 ${items.size} 条待复盘记录，点击任意一项直接带上下文重学",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            Spacer(Modifier.height(12.dp))
            if (items.isEmpty()) {
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = "目前没有待复盘错题，继续保持！",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items, key = { it.id }) { item ->
                        val (accent, accentSoft) = colors.subjectAccent(item.notebookId)
                        Surface(
                            color = colors.card,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .mnPressScale {
                                    onDismiss()
                                    onRelearnItem(item)
                                },
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MineralPill(text = item.notebookName, foreground = accent, background = accentSoft)
                                    MineralPill(
                                        text = item.tagLabel,
                                        foreground = if (item.isCareless) colors.amber else colors.alert,
                                        background = if (item.isCareless) colors.amberSoft else colors.alertSoft,
                                    )
                                }
                                Text(item.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Text(
                                    text = item.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "去对话重学",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.primary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 我的笔记汇总底栏：展示所有笔记本沉淀的干货笔记，点击直达对应笔记本学习页。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllNotesAggregateSheet(
    notes: List<NotebookNoteItem>,
    notebookNames: Map<String, String>,
    onOpenNotebookNotes: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.canvas,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("我的笔记", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Text(
                    text = "共沉淀 ${notes.size} 条干货笔记，点击进入对应笔记本精读",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            Spacer(Modifier.height(12.dp))
            if (notes.isEmpty()) {
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = "还没有保存笔记，在对话中点「存入笔记」即可沉淀到这里。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(notes, key = { it.id }) { note ->
                        val (accent, accentSoft) = colors.subjectAccent(note.notebookId)
                        Surface(
                            color = colors.card,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .mnPressScale {
                                    onDismiss()
                                    onOpenNotebookNotes(note.notebookId)
                                },
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MineralPill(
                                        text = notebookNames[note.notebookId] ?: "笔记本",
                                        foreground = accent,
                                        background = accentSoft,
                                    )
                                    Text(note.createdAtLabel, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                }
                                Text(note.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Text(
                                    text = note.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textBody,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 导入资料前选择目标笔记本底栏。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportNotebookPickerSheet(
    notebooks: List<SubjectSpace>,
    onSelectNotebook: (SubjectSpace) -> Unit,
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
            Text("导入资料到哪本笔记本？", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
            Text(
                text = "选择目标笔记本后，将立即打开系统文件选择器导入 PDF",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(4.dp))
            notebooks.forEach { notebook ->
                Surface(
                    color = colors.subtle,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .mnPressScale {
                            onDismiss()
                            onSelectNotebook(notebook)
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(notebook.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 轻量意见反馈底栏。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackBottomSheet(
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    var text by remember { mutableStateOf("") }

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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("意见反馈", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
            Text(
                text = "遇到体验卡顿或想要的新功能，直接写在这里告诉我们。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("比如：希望增加某科讲义或快捷导出笔记…") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val trimmed = text.trim()
                    if (trimmed.isNotEmpty()) {
                        onSubmit(trimmed)
                        onDismiss()
                    }
                },
                enabled = text.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text("提交反馈", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** 设置与关于底栏：集中管理「连接与模型」、账号、清理缓存与关于 MindNook（同时保留连点版本号 5 次调试入口）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsSheet(
    isAuthenticated: Boolean,
    accountLabel: String,
    connectionModeBadge: String,
    connectionModeSummary: String,
    focusAboutSection: Boolean,
    onOpenConnectionSettings: () -> Unit,
    onLoginOrSwitch: () -> Unit,
    onLogout: () -> Unit,
    onClearCache: () -> Unit,
    onUnlockDevSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapAt by remember { mutableLongStateOf(0L) }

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
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (focusAboutSection) "关于 MindNook" else "设置与关于",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
            )

            Surface(
                color = colors.subtle,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    // 一级可见入口：连接与模型
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onOpenConnectionSettings()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "连接与模型",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                )
                                MineralPill(
                                    text = connectionModeBadge,
                                    foreground = colors.primary,
                                    background = colors.primarySoft,
                                )
                            }
                            Text(
                                text = connectionModeSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textSecondary)
                    }
                    HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onLoginOrSwitch()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAuthenticated) "切换账号" else "登录账号",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                            )
                            Text(accountLabel, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textSecondary)
                    }
                    if (isAuthenticated) {
                        HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onLogout()
                                    onDismiss()
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("退出当前账号", style = MaterialTheme.typography.titleSmall, color = colors.alert)
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.alert)
                        }
                    }
                    HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onClearCache()
                                onDismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("清理本地缓存", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text("清理临时压缩图片与缓存文件，不影响笔记本数据", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textSecondary)
                    }
                }
            }

            // 关于与版本号（连点 5 次触发隐藏的开发者与联调设置）
            Surface(
                color = colors.subtle,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            val now = System.currentTimeMillis()
                            tapCount = if (now - lastTapAt > 1800L) 1 else tapCount + 1
                            lastTapAt = now
                            if (tapCount >= 5) {
                                tapCount = 0
                                onDismiss()
                                onUnlockDevSettings()
                            }
                        }
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("MindNook 原生安卓端", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                        )
                    }
                    Text(
                        text = "基于多维学习证据与认知追踪的个性化 AI 学习智能体 · 让每一次学会，都有证据。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    if (focusAboutSection) {
                        Text(
                            text = "提示：连续点击版本号 5 次可打开开发者与联调设置",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary.copy(alpha = 0.8f),
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("关闭", color = colors.primary)
                }
            }
        }
    }
}
