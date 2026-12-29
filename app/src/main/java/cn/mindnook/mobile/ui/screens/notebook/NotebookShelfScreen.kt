package cn.mindnook.mobile.ui.screens.notebook

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Translate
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.RuntimeConfigSnapshot
import cn.mindnook.mobile.model.EnglishStage
import cn.mindnook.mobile.ui.components.MindNookBrandMark
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.mnStaggerEnter
import cn.mindnook.mobile.ui.screens.lesson.LessonCatalogData
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS

/**
 * 极简高级版 Tab 1「笔记本」书架首页：
 * - 去掉顶部笨重横条，右下角悬浮一枚清透蓝圆形相机 FAB，直达独立纯净「AI 拍题答疑」页；
 * - 每张笔记本卡片严格精简为 3 层：学科图标 + 17sp 标题（最近打开那本旁带极淡「最近」小字）+ 一行副标题 + 4dp 极细进度条。
 */
@Composable
fun NotebookShelfScreen(
    onOpenNotebook: (notebookId: String) -> Unit,
    onOpenPhotoQa: () -> Unit,
    onOpenConnectionSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val context = LocalContext.current
    val profile by LocalLearningPrefs.state.collectAsState()
    val runtimeConfig by AppConfig.configFlow.collectAsState()
    val reverseRecords by ReverseTeachingSessionStore.records.collectAsState()
    var showCreateSheet by remember { mutableStateOf(false) }
    var showConnectionSheet by remember { mutableStateOf(false) }
    var showReverseTeachingSheet by remember { mutableStateOf(false) }
    var reverseTeachingInitialTopicId by remember { mutableStateOf<String?>(null) }
    var showCoachDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!FirstRunCoachPrefs.hasSeen(context)) {
            showCoachDialog = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // MindNook 品牌头 + 克制连接态轻胶囊 + 右上角新建胶囊
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        MindNookBrandMark(size = 28.dp)
                        Text(
                            text = "MindNook",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "让每一次学会，都有证据",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        ConnectionModePill(
                            config = runtimeConfig,
                            onClick = {
                                if (onOpenConnectionSettings != null) {
                                    onOpenConnectionSettings()
                                } else {
                                    showConnectionSheet = true
                                }
                            },
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = colors.card,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .mnPressScale(pressedScale = 0.96f) { showCoachDialog = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lightbulb,
                                contentDescription = "新手引导",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "引导",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    Surface(
                        color = colors.primary,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .mnPressScale { showCreateSheet = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = colors.onPrimary,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = "新建",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onPrimary,
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item(key = "daily_retest_card") {
                    DailyRetestCard(
                        onOpenReverseTeaching = { topicId ->
                            reverseTeachingInitialTopicId = topicId
                            showReverseTeachingSheet = true
                        },
                        modifier = Modifier.mnStaggerEnter(index = 0),
                    )
                }

                item(key = "reverse_teaching_quick_entry") {
                    ReverseTeachingShelfCard(
                        completedCount = reverseRecords.size,
                        onClick = {
                            reverseTeachingInitialTopicId = null
                            showReverseTeachingSheet = true
                        },
                        modifier = Modifier.mnStaggerEnter(index = 1),
                    )
                }

                itemsIndexed(profile.subjectSpaces, key = { _, it -> it.id }) { index, notebook ->
                    val sourcesCount = profile.sourcesForNotebook(notebook.id).size
                    val chapters = LessonCatalogData.chaptersForSubject(notebook.id, EnglishStage.CET6)
                    val completedCount = chapters.count { it.first in profile.completedLectureKeys }
                    val lastChapterKey = profile.lastChapterIdForNotebook(notebook.id)
                    val lastChapterShort = chapters.firstOrNull { it.first == lastChapterKey }
                        ?.second
                        ?.substringAfter("：", "")
                        ?.ifBlank { null }
                        ?: chapters.firstOrNull { it.first == lastChapterKey }?.second

                    val subtitle = if (lastChapterShort != null) {
                        "上次学到：$lastChapterShort · $sourcesCount 份来源"
                    } else {
                        "${notebook.goal.ifBlank { "新建笔记本" }} · $sourcesCount 份来源"
                    }

                    val progressFraction = if (chapters.isEmpty()) {
                        0f
                    } else {
                        val lastReadFrac = lastChapterKey?.let { profile.progressForChapter(it).progressFraction } ?: 0f
                        ((completedCount.toFloat() + lastReadFrac * 0.45f) / chapters.size.toFloat()).coerceIn(0.08f, 1f)
                    }
                    val (accentFg, accentBg) = colors.subjectAccent(notebook.id)

                    NotebookShelfCard(
                        notebook = notebook,
                        isRecent = notebook.id == profile.activeSpace.id,
                        icon = subjectIconFor(notebook.id),
                        accentFg = accentFg,
                        accentBg = accentBg,
                        subtitle = subtitle,
                        progressFraction = progressFraction,
                        modifier = Modifier.mnStaggerEnter(index = index + 2),
                        onClick = {
                            LocalLearningPrefs.selectSubjectSpace(notebook.id)
                            onOpenNotebook(notebook.id)
                        },
                    )
                }
            }
        }

        // 右下角松烟黛青悬浮圆形相机按钮（直达独立 AI 拍题答疑页）
        Surface(
            color = colors.primary,
            shape = CircleShape,
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = 22.dp)
                .size(56.dp)
                .clip(CircleShape)
                .mnPressScale(onClick = onOpenPhotoQa),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "AI 拍题答疑",
                    tint = colors.onPrimary,
                    modifier = Modifier.size(25.dp),
                )
            }
        }
    }

    if (showCreateSheet) {
        CreateNotebookBottomSheet(
            onCreate = { name, subjectType, goal ->
                val created = LocalLearningPrefs.createSubjectSpace(
                    name = name,
                    goal = goal,
                    subjectType = subjectType,
                )
                showCreateSheet = false
                onOpenNotebook(created.id)
            },
            onDismiss = { showCreateSheet = false },
        )
    }

    if (showConnectionSheet) {
        ConnectionStatusSummarySheet(
            config = runtimeConfig,
            onDismiss = { showConnectionSheet = false },
        )
    }

    if (showReverseTeachingSheet) {
        ReverseTeachingSheet(
            initialTopicId = reverseTeachingInitialTopicId,
            onDismiss = {
                showReverseTeachingSheet = false
                reverseTeachingInitialTopicId = null
            },
        )
    }

    if (showCoachDialog) {
        FirstRunCoachDialog(
            onDismiss = {
                FirstRunCoachPrefs.markSeen(context)
                showCoachDialog = false
            },
            onStartReverseTeaching = {
                FirstRunCoachPrefs.markSeen(context)
                showCoachDialog = false
                reverseTeachingInitialTopicId = null
                showReverseTeachingSheet = true
            },
        )
    }
}

@Composable
private fun ReverseTeachingShelfCard(
    completedCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val innerBg = if (colors.isNight) {
        Modifier.background(colors.card)
    } else {
        Modifier.background(
            Brush.horizontalGradient(
                colors = listOf(colors.amberSoft.copy(alpha = 0.55f), colors.card),
            ),
        )
    }
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .mnPressScale(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(innerBg)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.amberSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    tint = colors.amberInk,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "AI 反向教学 · 今天你当老师",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (completedCount > 0) {
                        "已完成 $completedCount 场 · 讲透反例边界，直冲 Lv.5 能讲明白"
                    } else {
                        "讲给 AI 学生听，经住反例追问才算真学会"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = TABULAR_NUMBERS,
                    ),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                color = colors.primarySoft,
                shape = RoundedCornerShape(999.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "去开讲",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primary,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionModePill(
    config: RuntimeConfigSnapshot,
    onClick: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val (label, fgColor, bgColor, borderColor) = when (config.connectionMode) {
        ConnectionMode.MOCK -> Quadruple(
            "演示",
            colors.textSecondary,
            colors.subtle,
            colors.border,
        )
        ConnectionMode.DIRECT_LLM -> if (config.directApiKey.isNotBlank()) {
            Quadruple(
                "直连 · ${config.directModel}",
                colors.growth,
                colors.growthSoft,
                colors.growth.copy(alpha = 0.22f),
            )
        } else {
            Quadruple(
                "直连 · 待配置",
                colors.amber,
                colors.amberSoft,
                colors.amber.copy(alpha = 0.24f),
            )
        }
        ConnectionMode.BACKEND -> Quadruple(
            "后端",
            colors.primary,
            colors.primarySoft,
            colors.primary.copy(alpha = 0.22f),
        )
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.75.dp, borderColor),
        modifier = Modifier
            .widthIn(max = 176.dp)
            .clip(RoundedCornerShape(999.dp))
            .mnPressScale(pressedScale = 0.96f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(5.5.dp)
                    .clip(CircleShape)
                    .background(fgColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = TABULAR_NUMBERS,
                ),
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConnectionStatusSummarySheet(
    config: RuntimeConfigSnapshot,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val modeTitle = when (config.connectionMode) {
        ConnectionMode.MOCK -> "本地演示模式"
        ConnectionMode.DIRECT_LLM -> "直连大模型模式"
        ConnectionMode.BACKEND -> "MindNook 真实后端"
    }
    val modeDesc = when (config.connectionMode) {
        ConnectionMode.MOCK -> "离线开箱可用，所有对话与示例数据均在本地运行。"
        ConnectionMode.DIRECT_LLM -> if (config.directApiKey.isNotBlank()) {
            "已配置直连模型 ${config.directModel}（Key：${config.maskedApiKey}），对话将实时流式输出。"
        } else {
            "尚未填写 API Key，当前对话将自动回退到本地演示模式。"
        }
        ConnectionMode.BACKEND -> "当前指向后端服务：${config.baseUrl}"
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
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("当前连接状态", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
            Surface(
                color = colors.subtle,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = modeTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = modeDesc,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = TABULAR_NUMBERS,
                        ),
                        color = colors.textSecondary,
                    )
                }
            }
            Text(
                text = "可在底部「我的」页随时切换连接模式、配置直连 API Key 或修改后端地址。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("知道了", color = colors.primary)
                }
            }
        }
    }
}

private fun subjectIconFor(notebookId: String): ImageVector = when (notebookId) {
    SubjectSpace.ID_MATH -> Icons.Rounded.Functions
    SubjectSpace.ID_ENGLISH -> Icons.Rounded.Translate
    SubjectSpace.ID_CPP -> Icons.Rounded.Code
    else -> Icons.Rounded.AutoStories
}

@Composable
private fun NotebookShelfCard(
    notebook: SubjectSpace,
    isRecent: Boolean,
    icon: ImageVector,
    accentFg: Color,
    accentBg: Color,
    subtitle: String,
    progressFraction: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val innerModifier = if (isRecent) {
        Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.heroTintStart, colors.card),
                ),
            )
    } else {
        Modifier.fillMaxWidth()
    }

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, if (isRecent) colors.primary.copy(alpha = 0.16f) else colors.border),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .mnPressScale(onClick = onClick),
    ) {
        Column(
            modifier = innerModifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 第 1 & 2 层：左侧柔和学科图标 + 17sp 标题（最近打开带极淡「最近」小字）+ 一行干净副标题
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentFg,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = notebook.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isRecent) {
                            Text(
                                text = "最近",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.primary.copy(alpha = 0.72f),
                            )
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 第 3 层：极细 4dp 圆角进度条
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.subtle),
            ) {
                if (progressFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(accentFg),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateNotebookBottomSheet(
    onCreate: (name: String, subjectType: String, goal: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    var name by remember { mutableStateOf("") }
    var subjectType by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("") }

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
            Text("新建学习笔记本", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("笔记本名称（必填）") },
                placeholder = { Text("例如：线性代数 · 期末冲刺") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = subjectType,
                onValueChange = { subjectType = it },
                label = { Text("学科类型（选填）") },
                placeholder = { Text("例如：线性代数、大学物理、数据结构") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = goal,
                onValueChange = { goal = it },
                label = { Text("备考目标（选填）") },
                placeholder = { Text("例如：期末稳拿 90+、两周吃透核心题型") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("取消", color = colors.textSecondary)
                }
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreate(name, subjectType.ifBlank { name }, goal)
                        }
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("创建并进入")
                }
            }
        }
    }
}
