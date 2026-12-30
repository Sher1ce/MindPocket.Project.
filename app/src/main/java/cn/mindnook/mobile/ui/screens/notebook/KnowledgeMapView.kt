package cn.mindnook.mobile.ui.screens.notebook

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.MasteryStatus
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MasteryStatusPill
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.screens.lesson.LessonCatalogData
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 知识探索地图中的单个学习节点数据。 */
private data class KnowledgeMapNode(
    val id: String,
    val title: String,
    val chapterLabel: String,
    val lectureKey: String,
    val baseStatus: MasteryStatus,
    val evidenceSummary: String,
    val reverseTopicId: String,
    /** 横向 S 型蜿蜒偏移系数（-1f ~ 1f，0f 为居中）。 */
    val laneOffset: Float,
)

/** 节点五阶视觉样式（严格遵循书院纸墨 × 矿物四色，零荧光霓虹）。 */
private data class NodeVisualSpec(
    val fillColor: Color,
    val ringColor: Color,
    val outerHaloColor: Color,
    val iconColor: Color,
    val borderWidthDp: Float,
    val levelLabel: String,
    val statusHint: String,
)

/**
 * 「知识探索地图」S 型蜿蜒节点路径视图（书院纸墨 × 矿物四色）：
 * - 借鉴多邻国路径探索体验，以克制的纸墨与矿物色阶呈现 5 阶掌握度：
 *   - Lv.0 未学习：浅纸灰边框圆
 *   - Lv.1–2 跟做/见过：暖琥珀环
 *   - Lv.3 能独立做：竹石青实圆
 *   - Lv.4 熟练稳定：松烟黛青实圆
 *   - Lv.5 能讲明白：暖金徽章圆
 * - 实时联动已学完章节、上次学到标记与反向教学评估证据；
 * - 点击任意节点弹出轻量详情卡，支持打开讲义或直接发起「反向教学」。
 */
@Composable
fun KnowledgeMapView(
    notebook: SubjectSpace,
    chapters: List<Triple<String, String, String>>,
    lastStudiedChapterKey: String?,
    completedLectureKeys: Set<String>,
    onOpenLecture: (String) -> Unit,
    onJumpToSources: () -> Unit,
    onShowToast: (String) -> Unit,
    repository: MindNookRepository? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val context = LocalContext.current
    val runtimeConfig by AppConfig.configFlow.collectAsState()
    val memoryEngine = remember(repository, context) {
        FallbackLocalMemoryEngineHolder.resolve(repository, context)
    }
    val memoryVersion by memoryEngine.version.collectAsState()
    val reverseRecords by ReverseTeachingSessionStore.records.collectAsState()

    LaunchedEffect(memoryEngine, runtimeConfig.connectionMode, memoryVersion) {
        val persisted = withContext(Dispatchers.IO) {
            runCatching { memoryEngine.list(profileMode = runtimeConfig.connectionMode) }.getOrDefault(emptyList())
        }
        ReverseTeachingSessionStore.syncFromLocalMemory(runtimeConfig.connectionMode, persisted)
    }

    val nodes = remember(notebook.id, chapters, completedLectureKeys, reverseRecords) {
        buildKnowledgeNodes(
            notebook = notebook,
            chapters = chapters,
            completedLectureKeys = completedLectureKeys,
            reverseRecords = reverseRecords,
        )
    }

    var selectedNode by remember(notebook.id) { mutableStateOf<KnowledgeMapNode?>(null) }
    var reverseTeachingTopicId by remember(notebook.id) { mutableStateOf<String?>(null) }

    val masteredCount = nodes.count { it.baseStatus.tierIndex >= MasteryStatus.INDEPENDENT.tierIndex }
    val teachableCount = nodes.count { it.baseStatus == MasteryStatus.CAN_TEACH }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 6.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. 顶部路径概览与五阶色阶图例卡
        Surface(
            color = colors.card,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${notebook.subjectType} · 探索路径",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "点击任意节点查看掌握证据、精读讲义或讲给我听",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    Surface(
                        color = colors.primarySoft,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = "$masteredCount/${nodes.size} 独立",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                // 克制的五阶矿物色阶图例
                KnowledgeMapLegendRow(teachableCount = teachableCount)
            }
        }

        // 2. S 型蜿蜒学习节点路径主画布
        if (nodes.isEmpty()) {
            Surface(
                color = colors.card,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("暂未生成知识路径", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Text(
                        text = "先到「来源」页上传教材或课堂笔记，系统会自动拆解为可探索的学习节点。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onJumpToSources,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primarySoft,
                            contentColor = colors.primary,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("去上传资料", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        } else {
            Surface(
                color = colors.card,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                WindingNodePathCanvas(
                    nodes = nodes,
                    lastStudiedChapterKey = lastStudiedChapterKey,
                    onNodeClick = { node -> selectedNode = node },
                )
            }
        }
    }

    // 3. 点击节点弹出的轻量详情卡
    selectedNode?.let { node ->
        val latestNode = nodes.firstOrNull { it.id == node.id } ?: node
        NodeDetailBottomSheet(
            node = latestNode,
            isCurrentFocus = latestNode.lectureKey == lastStudiedChapterKey,
            onOpenLecture = {
                selectedNode = null
                onOpenLecture(latestNode.lectureKey)
            },
            onStartReverseTeaching = {
                selectedNode = null
                reverseTeachingTopicId = latestNode.reverseTopicId
            },
            onDismiss = { selectedNode = null },
        )
    }

    // 4. 节点触发的「讲给我听」弹窗
    reverseTeachingTopicId?.let { topicId ->
        ReverseTeachingSheet(
            initialTopicId = topicId,
            repository = repository,
            onDismiss = { reverseTeachingTopicId = null },
            onCompleted = { eval ->
                onShowToast("「讲给我听」已记录：${eval.topicTitle} → ${eval.verdict.label}")
            },
        )
    }
}

@Composable
private fun KnowledgeMapLegendRow(teachableCount: Int) {
    val colors = MindNookTheme.colors
    val warmGold = if (colors.isNight) Color(0xFFE0B46B) else Color(0xFFC68B2C)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.subtle)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendDotItem(label = "Lv.0 未学", fill = colors.card, border = colors.border)
        LegendDotItem(label = "Lv.1-2 跟做", fill = colors.amberSoft, border = colors.amber)
        LegendDotItem(label = "Lv.3 独立", fill = colors.growth, border = colors.growth)
        LegendDotItem(label = "Lv.4 熟练", fill = colors.primary, border = colors.primary)
        LegendDotItem(
            label = if (teachableCount > 0) "Lv.5×$teachableCount" else "Lv.5 讲明",
            fill = warmGold,
            border = warmGold,
        )
    }
}

@Composable
private fun LegendDotItem(
    label: String,
    fill: Color,
    border: Color,
) {
    val colors = MindNookTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            color = fill,
            shape = CircleShape,
            border = BorderStroke(1.5.dp, border),
            modifier = Modifier.size(9.dp),
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFeatureSettings = TABULAR_NUMBERS,
            ),
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun WindingNodePathCanvas(
    nodes: List<KnowledgeMapNode>,
    lastStudiedChapterKey: String?,
    onNodeClick: (KnowledgeMapNode) -> Unit,
) {
    val colors = MindNookTheme.colors
    val stepHeightDp = 114.dp
    val topPaddingDp = 28.dp
    val bottomPaddingDp = 28.dp
    val nodeDiameterDp = 64.dp
    val totalHeightDp = topPaddingDp + bottomPaddingDp + stepHeightDp * (nodes.size - 1).coerceAtLeast(0) + nodeDiameterDp + 34.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeightDp),
    ) {
        val containerWidthDp = maxWidth
        val maxAmplitudeDp = (containerWidthDp * 0.24f).coerceAtMost(84.dp)

        val activePathColor = colors.primary.copy(alpha = 0.36f)
        val idlePathColor = colors.border

        // 1. 底层 S 型贝塞尔连线
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2f
            val amplitudePx = maxAmplitudeDp.toPx()
            val topPx = topPaddingDp.toPx() + nodeDiameterDp.toPx() / 2f
            val stepPx = stepHeightDp.toPx()

            val centers = nodes.mapIndexed { idx, node ->
                Offset(
                    x = centerX + node.laneOffset * amplitudePx,
                    y = topPx + idx * stepPx,
                )
            }

            for (i in 0 until centers.lastIndex) {
                val start = centers[i]
                val end = centers[i + 1]
                val midY = (start.y + end.y) / 2f
                val segmentUnlocked = nodes[i].baseStatus.tierIndex >= MasteryStatus.GUIDED.tierIndex
                val path = Path().apply {
                    moveTo(start.x, start.y)
                    cubicTo(
                        start.x,
                        midY,
                        end.x,
                        midY,
                        end.x,
                        end.y,
                    )
                }
                drawPath(
                    path = path,
                    color = if (segmentUnlocked) activePathColor else idlePathColor,
                    style = Stroke(
                        width = if (segmentUnlocked) 3.dp.toPx() else 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = if (segmentUnlocked) {
                            null
                        } else {
                            PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                        },
                    ),
                )
            }
        }

        // 2. 节点徽章 + 标签（按 S 型蜿蜒排布，支持弹性按压）
        nodes.forEachIndexed { index, node ->
            val spec = resolveNodeVisualSpec(node.baseStatus)
            val isCurrent = node.lectureKey == lastStudiedChapterKey &&
                (index == nodes.indexOfFirst { it.lectureKey == lastStudiedChapterKey })
            val yOffset = topPaddingDp + stepHeightDp * index
            val xShift = maxAmplitudeDp * node.laneOffset

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = xShift, y = yOffset)
                    .width(156.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(nodeDiameterDp + 12.dp)
                        .mnPressScale(pressedScale = 0.93f) { onNodeClick(node) },
                ) {
                    // 外层克制呼吸环（当前节点或 Lv.3+ 展示）
                    if (isCurrent || node.baseStatus.tierIndex >= MasteryStatus.INDEPENDENT.tierIndex) {
                        Box(
                            modifier = Modifier
                                .size(nodeDiameterDp + 10.dp)
                                .clip(CircleShape)
                                .background(spec.outerHaloColor),
                        )
                    }

                    // 主节点圆
                    Surface(
                        color = spec.fillColor,
                        shape = CircleShape,
                        border = BorderStroke(spec.borderWidthDp.dp, spec.ringColor),
                        shadowElevation = if (node.baseStatus.tierIndex >= MasteryStatus.INDEPENDENT.tierIndex) 2.dp else 0.dp,
                        modifier = Modifier.size(nodeDiameterDp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            NodeCenterIcon(
                                status = node.baseStatus,
                                tint = spec.iconColor,
                            )
                        }
                    }

                    // 右下角 Lv.X 迷你等宽徽章
                    Surface(
                        color = colors.card,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, spec.ringColor.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-2).dp, y = (-2).dp),
                    ) {
                        Text(
                            text = spec.levelLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (node.baseStatus == MasteryStatus.UNTOUCHED) colors.textSecondary else spec.ringColor,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }

                    // 「当前」聚焦角标
                    if (isCurrent) {
                        Surface(
                            color = colors.amber,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = (-6).dp),
                        ) {
                            Text(
                                text = "当前",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onPrimary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = node.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (node.baseStatus == MasteryStatus.UNTOUCHED) colors.textSecondary else colors.textPrimary,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NodeCenterIcon(
    status: MasteryStatus,
    tint: Color,
) {
    val icon = when (status) {
        MasteryStatus.UNTOUCHED -> Icons.Rounded.Lock
        MasteryStatus.SEEN, MasteryStatus.GUIDED -> Icons.Rounded.PlayArrow
        MasteryStatus.INDEPENDENT -> Icons.Rounded.Check
        MasteryStatus.STABLE -> Icons.Rounded.Star
        MasteryStatus.CAN_TEACH -> Icons.Rounded.Verified
    }
    Icon(
        imageVector = icon,
        contentDescription = status.label,
        tint = tint,
        modifier = Modifier.size(26.dp),
    )
}

@Composable
private fun resolveNodeVisualSpec(status: MasteryStatus): NodeVisualSpec {
    val colors = MindNookTheme.colors
    val warmGold = if (colors.isNight) Color(0xFFE0B46B) else Color(0xFFC68B2C)
    val warmGoldHalo = warmGold.copy(alpha = if (colors.isNight) 0.22f else 0.16f)

    return when (status) {
        MasteryStatus.UNTOUCHED -> NodeVisualSpec(
            fillColor = colors.card,
            ringColor = colors.border,
            outerHaloColor = Color.Transparent,
            iconColor = colors.textSecondary.copy(alpha = 0.72f),
            borderWidthDp = 2f,
            levelLabel = "Lv.0",
            statusHint = "未学习",
        )

        MasteryStatus.SEEN -> NodeVisualSpec(
            fillColor = colors.amberSoft,
            ringColor = colors.amber,
            outerHaloColor = colors.amber.copy(alpha = 0.10f),
            iconColor = colors.amberInk,
            borderWidthDp = 2.6f,
            levelLabel = "Lv.1",
            statusHint = "见过",
        )

        MasteryStatus.GUIDED -> NodeVisualSpec(
            fillColor = colors.amberSoft,
            ringColor = colors.amber,
            outerHaloColor = colors.amber.copy(alpha = 0.14f),
            iconColor = colors.amberInk,
            borderWidthDp = 3f,
            levelLabel = "Lv.2",
            statusHint = "跟做中",
        )

        MasteryStatus.INDEPENDENT -> NodeVisualSpec(
            fillColor = colors.growth,
            ringColor = colors.growth,
            outerHaloColor = colors.growth.copy(alpha = 0.16f),
            iconColor = colors.onPrimary,
            borderWidthDp = 2f,
            levelLabel = "Lv.3",
            statusHint = "能独立做",
        )

        MasteryStatus.STABLE -> NodeVisualSpec(
            fillColor = colors.primary,
            ringColor = colors.primary,
            outerHaloColor = colors.primary.copy(alpha = 0.16f),
            iconColor = colors.onPrimary,
            borderWidthDp = 2f,
            levelLabel = "Lv.4",
            statusHint = "熟练稳定",
        )

        MasteryStatus.CAN_TEACH -> NodeVisualSpec(
            fillColor = warmGold,
            ringColor = warmGold,
            outerHaloColor = warmGoldHalo,
            iconColor = colors.onPrimary,
            borderWidthDp = 2.2f,
            levelLabel = "Lv.5",
            statusHint = "能讲明白",
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NodeDetailBottomSheet(
    node: KnowledgeMapNode,
    isCurrentFocus: Boolean,
    onOpenLecture: () -> Unit,
    onStartReverseTeaching: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val spec = resolveNodeVisualSpec(node.baseStatus)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        color = spec.fillColor,
                        shape = CircleShape,
                        border = BorderStroke(spec.borderWidthDp.dp, spec.ringColor),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            NodeCenterIcon(status = node.baseStatus, tint = spec.iconColor)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = node.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "${node.chapterLabel} · ${spec.levelLabel} ${spec.statusHint}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                            ),
                            color = colors.textSecondary,
                        )
                    }
                }
                MasteryStatusPill(status = node.baseStatus)
            }

            if (isCurrentFocus) {
                MineralPill(
                    text = "当前主攻节点",
                    foreground = colors.amberInk,
                    background = colors.amberSoft,
                )
            }

            HairlineDivider()

            Surface(
                color = colors.canvas,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "掌握证据摘要",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                        )
                    }
                    Text(
                        text = node.evidenceSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textBody,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onOpenLecture,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("打开讲义", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onStartReverseTeaching,
                    border = BorderStroke(1.dp, colors.amber),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        tint = colors.amberInk,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("讲给我听", style = MaterialTheme.typography.labelLarge, color = colors.amberInk)
                }
            }
        }
    }
}

private fun buildKnowledgeNodes(
    notebook: SubjectSpace,
    chapters: List<Triple<String, String, String>>,
    completedLectureKeys: Set<String>,
    reverseRecords: List<ReverseTeachingEvaluation>,
): List<KnowledgeMapNode> {
    val lanePattern = listOf(0f, -0.78f, -0.42f, 0.65f, 0.82f, 0f)
    val recordByTopic = reverseRecords.associateBy { it.topicId }

    fun upgradeStatus(
        base: MasteryStatus,
        lectureKey: String,
        topicId: String,
    ): Pair<MasteryStatus, String?> {
        var effective = base
        var extraEvidence: String? = null
        if (lectureKey in completedLectureKeys && effective.tierIndex < MasteryStatus.INDEPENDENT.tierIndex) {
            effective = MasteryStatus.INDEPENDENT
            extraEvidence = "已完成该章节讲义精读与随堂检验，达到独立完成门槛。"
        }
        val eval = recordByTopic[topicId]
        if (eval != null && eval.verdict.tierIndex >= effective.tierIndex) {
            effective = eval.verdict
            extraEvidence = "反向教学（${eval.roundsCompleted} 轮）已验证：${eval.summary}"
        }
        return effective to extraEvidence
    }

    val rawNodes = when (notebook.id) {
        SubjectSpace.ID_MATH -> listOf(
            KnowledgeMapNode(
                id = "math-limit-def",
                title = "函数极限与连续性",
                chapterLabel = "第一章",
                lectureKey = LessonCatalogData.MATH_LIMIT,
                baseStatus = MasteryStatus.CAN_TEACH,
                evidenceSummary = "已能用去心邻域清晰区分「极限存在」与「该点有定义」，并经受住反例追问。",
                reverseTopicId = "limit_vs_value",
                laneOffset = lanePattern[0],
            ),
            KnowledgeMapNode(
                id = "math-infinitesimal",
                title = "等价无穷小替换边界",
                chapterLabel = "第一章",
                lectureKey = LessonCatalogData.MATH_LIMIT,
                baseStatus = MasteryStatus.STABLE,
                evidenceSummary = "乘除因子替换连续 3 题零失误，遇到加减项已能主动切换泰勒展开。",
                reverseTopicId = "limit_vs_value",
                laneOffset = lanePattern[1],
            ),
            KnowledgeMapNode(
                id = "math-lhopital-cond",
                title = "洛必达法则三前提",
                chapterLabel = "第二章",
                lectureKey = LessonCatalogData.MATH_LHOPITAL,
                baseStatus = MasteryStatus.INDEPENDENT,
                evidenceSummary = "0/0 与 ∞/∞ 型常规题可无提示独立求解，建议进一步检验震荡失效反例。",
                reverseTopicId = "lhopital_conditions",
                laneOffset = lanePattern[2],
            ),
            KnowledgeMapNode(
                id = "math-lhopital-trap",
                title = "洛必达失效与止损",
                chapterLabel = "第二章",
                lectureKey = LessonCatalogData.MATH_LHOPITAL,
                baseStatus = MasteryStatus.GUIDED,
                evidenceSummary = "在 (x+sin x)/x 类变式题中曾依赖 1 次提示才改用拆项法，建议做一轮反向教学巩固。",
                reverseTopicId = "lhopital_conditions",
                laneOffset = lanePattern[3],
            ),
            KnowledgeMapNode(
                id = "math-rolle-aux",
                title = "罗尔定理辅助函数",
                chapterLabel = "第三章",
                lectureKey = LessonCatalogData.MATH_MVT,
                baseStatus = MasteryStatus.SEEN,
                evidenceSummary = "已浏览讲义例题，构造 e^{kx}·f(x) 尚未完成独立变式校验。",
                reverseTopicId = "lhopital_conditions",
                laneOffset = lanePattern[4],
            ),
            KnowledgeMapNode(
                id = "math-lagrange",
                title = "拉格朗日中值综合",
                chapterLabel = "第三章",
                lectureKey = LessonCatalogData.MATH_MVT,
                baseStatus = MasteryStatus.UNTOUCHED,
                evidenceSummary = "尚未进入本节点学习，建议先攻克「罗尔定理辅助函数」后再开启讲义。",
                reverseTopicId = "lhopital_conditions",
                laneOffset = lanePattern[5],
            ),
        )

        SubjectSpace.ID_ENGLISH -> listOf(
            KnowledgeMapNode(
                id = "eng-clause",
                title = "长难句主干拆解",
                chapterLabel = "第一章",
                lectureKey = LessonCatalogData.ENG_GRAMMAR,
                baseStatus = MasteryStatus.STABLE,
                evidenceSummary = "能稳定剥离定语从句与插入语，阅读主干定位准确率高。",
                reverseTopicId = "limit_vs_value",
                laneOffset = lanePattern[0],
            ),
            KnowledgeMapNode(
                id = "eng-inversion",
                title = "否定词前置倒装",
                chapterLabel = "第一章",
                lectureKey = LessonCatalogData.ENG_GRAMMAR,
                baseStatus = MasteryStatus.GUIDED,
                evidenceSummary = "Not only...but also 前倒后不倒在限时变式中仍偶尔需要提示。",
                reverseTopicId = "limit_vs_value",
                laneOffset = lanePattern[1],
            ),
            KnowledgeMapNode(
                id = "eng-roots",
                title = "高频学术词根辨析",
                chapterLabel = "第二章",
                lectureKey = LessonCatalogData.ENG_VOCAB,
                baseStatus = MasteryStatus.INDEPENDENT,
                evidenceSummary = "已完成 12 组同义替换闪卡独立回忆，无提示正确率稳定。",
                reverseTopicId = "limit_vs_value",
                laneOffset = lanePattern[2],
            ),
            KnowledgeMapNode(
                id = "eng-paraphrase",
                title = "阅读同义替换陷阱",
                chapterLabel = "第二章",
                lectureKey = LessonCatalogData.ENG_VOCAB,
                baseStatus = MasteryStatus.SEEN,
                evidenceSummary = "刚完成首轮笔记沉淀，建议结合真题段落再测 2 题。",
                reverseTopicId = "limit_vs_value",
                laneOffset = lanePattern[3],
            ),
            KnowledgeMapNode(
                id = "eng-essay",
                title = "议论文逻辑段落",
                chapterLabel = "第三章",
                lectureKey = LessonCatalogData.ENG_WRITING,
                baseStatus = MasteryStatus.UNTOUCHED,
                evidenceSummary = "尚未开始本节精讲，点击下方「打开讲义」即可进入。",
                reverseTopicId = "limit_vs_value",
                laneOffset = lanePattern[4],
            ),
        )

        SubjectSpace.ID_CPP -> listOf(
            KnowledgeMapNode(
                id = "cpp-const-ptr",
                title = "const 指针左值右向",
                chapterLabel = "第一章",
                lectureKey = LessonCatalogData.CPP_POINTER,
                baseStatus = MasteryStatus.STABLE,
                evidenceSummary = "已熟练区分 const int* 与 int* const，代码改错题连续通过。",
                reverseTopicId = "binary_search_bounds",
                laneOffset = lanePattern[0],
            ),
            KnowledgeMapNode(
                id = "cpp-binary-bound",
                title = "二分查找区间不变量",
                chapterLabel = "第一章",
                lectureKey = LessonCatalogData.CPP_POINTER,
                baseStatus = MasteryStatus.CAN_TEACH,
                evidenceSummary = "能讲清左闭右闭与左闭右开边界配对及防死循环收敛条件。",
                reverseTopicId = "binary_search_bounds",
                laneOffset = lanePattern[1],
            ),
            KnowledgeMapNode(
                id = "cpp-virtual-dtor",
                title = "虚函数与虚析构",
                chapterLabel = "第二章",
                lectureKey = LessonCatalogData.CPP_OOP,
                baseStatus = MasteryStatus.INDEPENDENT,
                evidenceSummary = "能独立解释基类指针释放派生类对象的内存泄漏原因。",
                reverseTopicId = "binary_search_bounds",
                laneOffset = lanePattern[2],
            ),
            KnowledgeMapNode(
                id = "cpp-vec-iter",
                title = "vector 迭代器失效",
                chapterLabel = "第三章",
                lectureKey = LessonCatalogData.CPP_STL,
                baseStatus = MasteryStatus.GUIDED,
                evidenceSummary = "遍历删除元素时易忘接住 erase 返回值，建议复盘变式代码题。",
                reverseTopicId = "binary_search_bounds",
                laneOffset = lanePattern[3],
            ),
            KnowledgeMapNode(
                id = "cpp-move",
                title = "右值引用与移动语义",
                chapterLabel = "第三章",
                lectureKey = LessonCatalogData.CPP_STL,
                baseStatus = MasteryStatus.UNTOUCHED,
                evidenceSummary = "尚未开始本节点学习，完成容器避坑后可进入精讲。",
                reverseTopicId = "binary_search_bounds",
                laneOffset = lanePattern[4],
            ),
        )

        else -> chapters.mapIndexed { idx, (key, title, subtitle) ->
            KnowledgeMapNode(
                id = "custom_${notebook.id}_$idx",
                title = title,
                chapterLabel = "第 ${idx + 1} 节",
                lectureKey = key,
                baseStatus = if (key in completedLectureKeys) MasteryStatus.INDEPENDENT else MasteryStatus.UNTOUCHED,
                evidenceSummary = subtitle,
                reverseTopicId = defaultReverseTeachingTopicForNotebook(notebook.id),
                laneOffset = lanePattern[idx % lanePattern.size],
            )
        }
    }

    return rawNodes.map { node ->
        val (effectiveStatus, extraEvidence) = upgradeStatus(
            base = node.baseStatus,
            lectureKey = node.lectureKey,
            topicId = node.reverseTopicId,
        )
        if (extraEvidence != null) {
            node.copy(baseStatus = effectiveStatus, evidenceSummary = extraEvidence)
        } else {
            node.copy(baseStatus = effectiveStatus)
        }
    }
}
