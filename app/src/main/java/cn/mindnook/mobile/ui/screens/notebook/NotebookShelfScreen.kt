package cn.mindnook.mobile.ui.screens.notebook

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Functions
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.RuntimeConfigSnapshot
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.EnglishStage
import cn.mindnook.mobile.ui.components.MindNookBrandMark
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.screens.lesson.LessonCatalogData
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookRadius
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import java.util.Calendar

/**
 * 「灯下的书桌」极简书架首页（Tab 1「笔记本」）：
 * - 一屏一个主焦点：安静问候头 + 今日复测轻卡 + 笔记本列表，去掉重复堆砌的入口与路演按钮；
 * - 连接态收敛至极克制的小圆点/单字提示，仅在非演示模式或待配置异常时显眼；
 * - 列表取消 `mnStaggerEnter`，避免滑动回收重排闪烁。
 */
@Composable
fun NotebookShelfScreen(
    onOpenNotebook: (notebookId: String) -> Unit,
    onOpenPhotoQa: () -> Unit,
    onOpenConnectionSettings: (() -> Unit)? = null,
    repository: MindNookRepository? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val context = LocalContext.current
    val profile by LocalLearningPrefs.state.collectAsState()
    val runtimeConfig by AppConfig.configFlow.collectAsState()
    val greetingText = remember { quietDeskGreeting() }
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
            // 安静克制的书架顶栏：品牌字标 + 极轻连接小圆点/单字 + 问候语 + 新建胶囊
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MindNookBrandMark(size = 26.dp)
                        Text(
                            text = "MindPocket",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary,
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
                    Text(
                        text = greetingText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    color = colors.primary,
                    shape = RoundedCornerShape(MindNookRadius.Control),
                    modifier = Modifier
                        .clip(RoundedCornerShape(MindNookRadius.Control))
                        .mnPressScale { showCreateSheet = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "daily_retest_card") {
                    DailyRetestCard(
                        onOpenReverseTeaching = { topicId ->
                            reverseTeachingInitialTopicId = topicId
                            showReverseTeachingSheet = true
                        },
                        repository = repository,
                    )
                }

                items(profile.subjectSpaces, key = { it.id }) { notebook ->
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
                        onClick = {
                            LocalLearningPrefs.selectSubjectSpace(notebook.id)
                            onOpenNotebook(notebook.id)
                        },
                    )
                }
            }
        }

        // 右下角松烟黛青悬浮圆形相机按钮（直达独立拍题答疑页）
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
                    contentDescription = "拍题答疑",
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
            repository = repository,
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

private fun quietDeskGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "早安，翻开今天这一页"
        in 12..13 -> "午安，歇一会再继续"
        in 14..18 -> "下午好，桌前安静正好"
        in 19..22 -> "晚上好，灯下慢慢学"
        else -> "夜深了，收个尾早点休息"
    }
}

@Composable
private fun ConnectionModePill(
    config: RuntimeConfigSnapshot,
    onClick: () -> Unit,
) {
    val colors = MindNookTheme.colors

    // 演示模式下收敛为极克制的小圆点（带 44dp 点击热区）；仅非 MOCK 或待配置异常时显眼呈现单字徽标
    if (config.connectionMode == ConnectionMode.MOCK) {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                .clip(CircleShape)
                .semantics { contentDescription = "当前为本地演示模式，点击查看连接状态" }
                .mnPressScale(pressedScale = 0.92f, onClick = onClick),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .padding(start = 2.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.textSecondary.copy(alpha = 0.42f)),
            )
        }
        return
    }

    val (label, fgColor, bgColor, borderColor) = when (config.connectionMode) {
        ConnectionMode.DIRECT_LLM -> if (config.directApiKey.isNotBlank()) {
            Quadruple(
                "直连",
                colors.growth,
                colors.growthSoft,
                colors.growth.copy(alpha = 0.24f),
            )
        } else {
            Quadruple(
                "待配",
                colors.amberInk,
                colors.amberSoft,
                colors.amber.copy(alpha = 0.32f),
            )
        }
        ConnectionMode.BACKEND -> Quadruple(
            "后端",
            colors.primary,
            colors.primarySoft,
            colors.primary.copy(alpha = 0.24f),
        )
        ConnectionMode.MOCK -> Quadruple(
            "演示",
            colors.textSecondary,
            colors.subtle,
            colors.border,
        )
    }

    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .clip(RoundedCornerShape(999.dp))
            .mnPressScale(pressedScale = 0.96f, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(
            color = bgColor,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(0.75.dp, borderColor),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                        fontWeight = FontWeight.Medium,
                    ),
                    color = fgColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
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
        ConnectionMode.BACKEND -> "MindPocket 配套后端"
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
        shape = RoundedCornerShape(topStart = MindNookRadius.Sheet, topEnd = MindNookRadius.Sheet),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("当前连接状态", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
            Surface(
                color = colors.subtle,
                shape = RoundedCornerShape(MindNookRadius.Card),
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
        shape = RoundedCornerShape(MindNookRadius.Card),
        border = BorderStroke(1.dp, if (isRecent) colors.primary.copy(alpha = 0.16f) else colors.border),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MindNookRadius.Card))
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
                        .clip(RoundedCornerShape(MindNookRadius.Control))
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
        shape = RoundedCornerShape(topStart = MindNookRadius.Sheet, topEnd = MindNookRadius.Sheet),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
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
                    shape = RoundedCornerShape(MindNookRadius.Control),
                ) {
                    Text("创建并进入")
                }
            }
        }
    }
}
