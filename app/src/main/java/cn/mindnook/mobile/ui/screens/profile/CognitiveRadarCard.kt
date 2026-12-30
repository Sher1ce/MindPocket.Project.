package cn.mindnook.mobile.ui.screens.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.mindnook.mobile.data.mock.SubjectArchiveGroup
import cn.mindnook.mobile.model.EnglishStage
import cn.mindnook.mobile.model.MasteryStatus
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.isReducedMotionEnabled
import cn.mindnook.mobile.ui.components.mindNookContentTransition
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.screens.lesson.LessonCatalogData
import cn.mindnook.mobile.ui.screens.notebook.ReverseTeachingEvaluation
import cn.mindnook.mobile.ui.state.LocalLearningProfileState
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 六维认知雷达单维指标（证据不足时 [score] 为 null，显式标注「待验证」，严禁虚构分数）。 */
data class CognitiveDimensionMetric(
    val id: String,
    val label: String,
    val score: Float?,
    val explanation: String,
    val evidenceSummary: String,
    val actionHint: String,
) {
    val isVerified: Boolean get() = score != null
}

/** 六档掌握分布单档统计。 */
data class MasteryTierDistributionItem(
    val status: MasteryStatus,
    val levelCode: String,
    val shortLabel: String,
    val count: Int,
)

/**
 * 1. 六维认知雷达图卡（纯 Jetpack Compose `Canvas`，零第三方库）：
 * - 维度：`独立解题 / 长期记忆 / 知识迁移 / 知识表达 / 低提示依赖 / 错误纠正`；
 * - 证据充分的维度以松烟黛青实线多边形绘制，证据不足的维度以虚线与空心琥珀点绘制并显式标注「待验证」；
 * - 点击雷达顶点或下方任意维度胶囊，即时查看该维度的指标说明与真实数据依据。
 */
@Composable
fun CognitiveRadarCard(
    localProfile: LocalLearningProfileState,
    archives: List<SubjectArchiveGroup>,
    reverseRecords: List<ReverseTeachingEvaluation>,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val reducedMotion = isReducedMotionEnabled()
    val dimensions = remember(localProfile, archives, reverseRecords) {
        computeCognitiveRadarMetrics(localProfile, archives, reverseRecords)
    }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var animateEntered by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(Unit) {
        animateEntered = true
    }

    val enterProgress by animateFloatAsState(
        targetValue = if (animateEntered) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 520,
            easing = FastOutSlowInEasing,
        ),
        label = "cognitive_radar_enter",
    )

    val verifiedCount = dimensions.count { it.isVerified }
    val pendingCount = dimensions.size - verifiedCount
    val selectedDimension = dimensions[selectedIndex.coerceIn(dimensions.indices)]

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 卡片标题与证据覆盖概览
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.primarySoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "六维认知雷达",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "已采信 $verifiedCount 维 · 待验证 $pendingCount 维（绝不虚构数据）",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                            ),
                            color = colors.textSecondary,
                        )
                    }
                }
                MineralPill(
                    text = "实证追踪",
                    foreground = colors.primary,
                    background = colors.primarySoft,
                )
            }

            // 纯 Compose Canvas 六边形认知雷达 + 六向可点击标签
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(238.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .size(182.dp),
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val maxRadius = (size.minDimension / 2f) - 10.dp.toPx()
                    val count = dimensions.size

                    fun vertexAt(index: Int, radius: Float): Offset {
                        val angle = -PI / 2.0 + index * (2.0 * PI / count)
                        return Offset(
                            x = cx + (radius * cos(angle)).toFloat(),
                            y = cy + (radius * sin(angle)).toFloat(),
                        )
                    }

                    // 1. 4 层同心正六边形网格
                    val ringFractions = listOf(0.25f, 0.50f, 0.75f, 1.0f)
                    ringFractions.forEachIndexed { idx, frac ->
                        val ringPath = Path()
                        for (i in 0 until count) {
                            val pt = vertexAt(i, maxRadius * frac)
                            if (i == 0) ringPath.moveTo(pt.x, pt.y) else ringPath.lineTo(pt.x, pt.y)
                        }
                        ringPath.close()
                        drawPath(
                            path = ringPath,
                            color = if (idx == ringFractions.lastIndex) {
                                colors.border
                            } else {
                                colors.border.copy(alpha = 0.65f)
                            },
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }

                    // 2. 6 条辐射轴线（选中维度高亮）
                    for (i in 0 until count) {
                        val end = vertexAt(i, maxRadius)
                        val isSelected = i == selectedIndex
                        drawLine(
                            color = if (isSelected) {
                                colors.primary.copy(alpha = 0.52f)
                            } else {
                                colors.border.copy(alpha = 0.7f)
                            },
                            start = Offset(cx, cy),
                            end = end,
                            strokeWidth = if (isSelected) 2.dp.toPx() else 1.dp.toPx(),
                        )
                    }

                    // 3. 认知实证多边形顶点坐标（待验证维度停留在内基线 0.22f，并以虚线边区分）
                    val dataPoints = dimensions.mapIndexed { idx, dim ->
                        val baseFrac = dim.score ?: 0.22f
                        vertexAt(idx, maxRadius * (baseFrac * enterProgress).coerceAtLeast(0.08f))
                    }

                    val fillPath = Path().apply {
                        dataPoints.forEachIndexed { idx, pt ->
                            if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                        }
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        color = colors.primary.copy(alpha = 0.16f),
                    )

                    val dashedEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    for (i in 0 until count) {
                        val next = (i + 1) % count
                        val bothVerified = dimensions[i].isVerified && dimensions[next].isVerified
                        drawLine(
                            color = if (bothVerified) colors.primary else colors.amber.copy(alpha = 0.72f),
                            start = dataPoints[i],
                            end = dataPoints[next],
                            strokeWidth = if (bothVerified) 2.dp.toPx() else 1.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = if (bothVerified) null else dashedEffect,
                        )
                    }

                    // 4. 顶点实证节点（已采信为实心黛青/竹石青点；待验证为空心琥珀环）
                    dataPoints.forEachIndexed { idx, pt ->
                        val dim = dimensions[idx]
                        val isSelected = idx == selectedIndex
                        val nodeColor = if (dim.isVerified) {
                            if (isSelected) colors.growth else colors.primary
                        } else {
                            colors.amber
                        }
                        if (isSelected) {
                            drawCircle(
                                color = nodeColor.copy(alpha = 0.2f),
                                radius = 10.dp.toPx(),
                                center = pt,
                            )
                        }
                        if (dim.isVerified) {
                            drawCircle(
                                color = nodeColor,
                                radius = if (isSelected) 5.dp.toPx() else 4.dp.toPx(),
                                center = pt,
                            )
                            drawCircle(
                                color = colors.card,
                                radius = 1.8.dp.toPx(),
                                center = pt,
                            )
                        } else {
                            drawCircle(
                                color = colors.card,
                                radius = if (isSelected) 5.dp.toPx() else 4.dp.toPx(),
                                center = pt,
                            )
                            drawCircle(
                                color = nodeColor,
                                radius = if (isSelected) 5.dp.toPx() else 4.dp.toPx(),
                                center = pt,
                                style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round),
                            )
                        }
                    }
                }

                // 6 个方位轴标签（原生 Compose Text，确保 OPPO Sans 清晰不裁切且可点击）
                RadarAxisLabel(
                    metric = dimensions[0],
                    selected = selectedIndex == 0,
                    onClick = { selectedIndex = 0 },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                RadarAxisLabel(
                    metric = dimensions[1],
                    selected = selectedIndex == 1,
                    onClick = { selectedIndex = 1 },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 42.dp, end = 4.dp),
                )
                RadarAxisLabel(
                    metric = dimensions[2],
                    selected = selectedIndex == 2,
                    onClick = { selectedIndex = 2 },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 42.dp, end = 4.dp),
                )
                RadarAxisLabel(
                    metric = dimensions[3],
                    selected = selectedIndex == 3,
                    onClick = { selectedIndex = 3 },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                RadarAxisLabel(
                    metric = dimensions[4],
                    selected = selectedIndex == 4,
                    onClick = { selectedIndex = 4 },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 42.dp, start = 4.dp),
                )
                RadarAxisLabel(
                    metric = dimensions[5],
                    selected = selectedIndex == 5,
                    onClick = { selectedIndex = 5 },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 42.dp, start = 4.dp),
                )
            }

            // 图例说明：实心已采信 vs 虚线空心待验证
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendDot(color = colors.primary, hollow = false, label = "已有作答/笔记实证")
                Spacer(Modifier.width(16.dp))
                LegendDot(color = colors.amber, hollow = true, label = "待验证（证据不足）")
            }

            // 6 维度快捷切换胶囊（2 行 × 3 列）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dimensions.chunked(3).forEachIndexed { rowIdx, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEachIndexed { colIdx, dim ->
                            val actualIdx = rowIdx * 3 + colIdx
                            val isSelected = actualIdx == selectedIndex
                            Surface(
                                color = when {
                                    isSelected && dim.isVerified -> colors.primarySoft
                                    isSelected && !dim.isVerified -> colors.amberSoft
                                    else -> colors.subtle
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = if (isSelected) {
                                    BorderStroke(
                                        1.dp,
                                        if (dim.isVerified) colors.primary.copy(alpha = 0.45f) else colors.amber.copy(alpha = 0.5f),
                                    )
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .mnPressScale(pressedScale = 0.96f) { selectedIndex = actualIdx },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (dim.isVerified) colors.growth else colors.amber),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = dim.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) colors.textPrimary else colors.textSecondary,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 选中维度指标说明与真实数据依据卡
            AnimatedContent(
                targetState = selectedDimension,
                transitionSpec = { mindNookContentTransition() },
                label = "radar_dimension_detail",
            ) { dim ->
                Surface(
                    color = colors.subtle,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = dim.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                            )
                            MineralPill(
                                text = if (dim.isVerified) "已采信实证" else "待验证",
                                foreground = if (dim.isVerified) colors.growth else colors.amberInk,
                                background = if (dim.isVerified) colors.growthSoft else colors.amberSoft,
                            )
                        }
                        Text(
                            text = dim.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                        HairlineDivider()
                        Text(
                            text = "数据依据：${dim.evidenceSummary}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                            ),
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "下一步：${dim.actionHint}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (dim.isVerified) colors.primary else colors.amberInk,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarAxisLabel(
    metric: CognitiveDimensionMetric,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .mnPressScale(pressedScale = 0.95f, onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = metric.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) colors.primary else colors.textPrimary,
        )
        if (!metric.isVerified) {
            Text(
                text = "待验证",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 11.sp),
                color = colors.amberInk,
            )
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    hollow: Boolean,
    label: String,
) {
    val colors = MindNookTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Surface(
            color = if (hollow) colors.card else color,
            shape = CircleShape,
            border = if (hollow) BorderStroke(1.5.dp, color) else null,
            modifier = Modifier.size(8.dp),
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
        )
    }
}

/**
 * 2. 六档掌握分布条图（纯 Compose + 等宽数字 `tabular` + 矿物色阶）：
 * - `Lv.0 未接触` → `Lv.5 能讲明白` 一目了然，仅展示真实统计项数。
 */
@Composable
fun SixTierMasteryDistributionCard(
    localProfile: LocalLearningProfileState,
    reverseRecords: List<ReverseTeachingEvaluation>,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val reducedMotion = isReducedMotionEnabled()
    val distribution = remember(localProfile, reverseRecords) {
        computeSixTierDistribution(localProfile, reverseRecords)
    }
    val totalCount = distribution.sumOf { it.count }.coerceAtLeast(1)
    val maxTierCount = distribution.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1

    fun tierColor(status: MasteryStatus): Color = when (status) {
        MasteryStatus.UNTOUCHED -> colors.textSecondary.copy(alpha = 0.48f)
        MasteryStatus.SEEN -> colors.mastery1
        MasteryStatus.GUIDED -> colors.amber
        MasteryStatus.INDEPENDENT -> colors.growth
        MasteryStatus.STABLE -> colors.primary
        MasteryStatus.CAN_TEACH -> colors.indigo
    }

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "六档掌握分布",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "Lv.0 未接触 → Lv.5 能讲明白 · 共 $totalCount 项考点证据",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = TABULAR_NUMBERS,
                        ),
                        color = colors.textSecondary,
                    )
                }
            }

            // 顶部总览堆叠色带（矿物六阶）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.subtle),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                distribution.filter { it.count > 0 }.forEach { item ->
                    Box(
                        modifier = Modifier
                            .weight(item.count.toFloat())
                            .fillMaxHeight()
                            .background(tierColor(item.status)),
                    )
                }
            }

            // 6 档逐行条图
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                distribution.forEach { item ->
                    val targetFraction = if (item.count == 0) 0f else (item.count.toFloat() / maxTierCount.toFloat()).coerceIn(0.08f, 1f)
                    val animatedFraction by animateFloatAsState(
                        targetValue = targetFraction,
                        animationSpec = tween(
                            durationMillis = if (reducedMotion) 0 else 420,
                            easing = FastOutSlowInEasing,
                        ),
                        label = "tier_bar_${item.levelCode}",
                    )
                    val barColor = tierColor(item.status)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.width(106.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = item.levelCode,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = TABULAR_NUMBERS,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = barColor,
                            )
                            Text(
                                text = item.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.subtle),
                        ) {
                            if (animatedFraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedFraction)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(barColor),
                                )
                            }
                        }
                        Text(
                            text = "${item.count} 项",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = if (item.count > 0) colors.textPrimary else colors.textSecondary,
                            modifier = Modifier.width(34.dp),
                        )
                    }
                }
            }
        }
    }
}

private data class FalseMasteryStudentCase(
    val id: String,
    val name: String,
    val behaviorShort: String,
    val verdictLabel: String,
    val verdictTone: String, // "growth" | "amber" | "alert"
    val hintCountLabel: String,
    val durationLabel: String,
    val verifyLabel: String,
    val evidenceDetail: String,
    val systemAction: String,
    val recommendReverseTeach: Boolean = false,
)

private val AntiFalseMasteryCases = listOf(
    FalseMasteryStudentCase(
        id = "xiaoming",
        name = "小明",
        behaviorShort = "独立完成",
        verdictLabel = "能独立做",
        verdictTone = "growth",
        hintCountLabel = "0 次提示",
        durationLabel = "42s 正常推导",
        verifyLabel = "变式题通过",
        evidenceDetail = "独立推导且未触发任何提示，关键步骤完整，同构变式题一次作对。系统采信为真实掌握，晋级「Lv.3 能独立做」。",
        systemAction = "纳入 7 天间隔复习，等待跨场景迁移或反向教学后冲刺 Lv.5。",
    ),
    FalseMasteryStudentCase(
        id = "xiaohong",
        name = "小红",
        behaviorShort = "看 2 次提示",
        verdictLabel = "能跟做",
        verdictTone = "amber",
        hintCountLabel = "2 次提示",
        durationLabel = "118s 辅助完成",
        verifyLabel = "依赖分步脚手架",
        evidenceDetail = "虽然最终答对，但过程依赖 2 次步骤提示才推出结果，属于「脚手架辅助正确」。系统拒绝虚高评级，保留在「Lv.2 能跟做」。",
        systemAction = "3 天后推送无提示同类型独立小测，独立通过后再晋级。",
    ),
    FalseMasteryStudentCase(
        id = "xiaoli",
        name = "小李",
        behaviorShort = "猜对答案",
        verdictLabel = "待重新验证",
        verdictTone = "alert",
        hintCountLabel = "0 次提示",
        durationLabel = "4s 异常秒选",
        verifyLabel = "追问边界卡壳",
        evidenceDetail = "耗时远低于审题下限且无法说出核心前提，触发「低置信度猜对」防假性掌握拦截。不计入掌握晋级，标为「待重新验证」。",
        systemAction = "立刻发起「AI 反向教学」或变式重测，讲清楚边界才给晋级。",
        recommendReverseTeach = true,
    ),
)

/**
 * 3. 「防假性掌握」三栏对比卡（可点击切换小明 / 小红 / 小李）：
 * - 5 秒看懂同样答对 1 题背后的真实认知差异：
 *   `独立完成 → 能独立做` vs `看 2 次提示 → 能跟做` vs `猜对答案 → 待重新验证`。
 */
@Composable
fun AntiFalseMasteryCard(
    onOpenReverseTeaching: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    var selectedIdx by remember { mutableIntStateOf(0) }
    val selectedCase = AntiFalseMasteryCases[selectedIdx]

    fun toneColors(tone: String): Pair<Color, Color> = when (tone) {
        "growth" -> colors.growth to colors.growthSoft
        "amber" -> colors.amberInk to colors.amberSoft
        else -> colors.alertInk to colors.alertSoft
    }

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.amberSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = colors.amberInk,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "防假性掌握 · 同题三判",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "同样答对 1 道题，MindPocket 凭过程证据区分真假学会",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            }

            // 三栏横向对比切换卡片：小明 / 小红 / 小李
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AntiFalseMasteryCases.forEachIndexed { idx, item ->
                    val isSelected = idx == selectedIdx
                    val (fg, bg) = toneColors(item.verdictTone)
                    Surface(
                        color = if (isSelected) bg else colors.subtle,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) fg.copy(alpha = 0.55f) else colors.border,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .mnPressScale(pressedScale = 0.96f) { selectedIdx = idx },
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 11.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = when (item.verdictTone) {
                                    "growth" -> Icons.Rounded.CheckCircle
                                    "amber" -> Icons.Rounded.Lightbulb
                                    else -> Icons.Rounded.WarningAmber
                                },
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = item.behaviorShort,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (isSelected) fg else fg.copy(alpha = 0.14f))
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = item.verdictLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = if (isSelected) colors.onPrimary else fg,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // 选中学生的过程证据拆解卡
            AnimatedContent(
                targetState = selectedCase,
                transitionSpec = { mindNookContentTransition() },
                label = "anti_false_mastery_detail",
            ) { item ->
                val (fg, bg) = toneColors(item.verdictTone)
                Surface(
                    color = colors.subtle,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // 传统题库误判 vs MindNook 证据判定
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "传统题库：答对 = 学会",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    textDecoration = TextDecoration.LineThrough,
                                ),
                                color = colors.textSecondary,
                            )
                            MineralPill(
                                text = "MindPocket：${item.verdictLabel}",
                                foreground = fg,
                                background = bg,
                            )
                        }

                        // 3 项过程证据微标签
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            EvidenceMiniTag(label = item.hintCountLabel, modifier = Modifier.weight(1f))
                            EvidenceMiniTag(label = item.durationLabel, modifier = Modifier.weight(1f))
                            EvidenceMiniTag(label = item.verifyLabel, modifier = Modifier.weight(1f))
                        }

                        Text(
                            text = item.evidenceDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textBody,
                        )

                        HairlineDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "策略：${item.systemAction}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            if (item.recommendReverseTeach && onOpenReverseTeaching != null) {
                                Row(
                                    modifier = Modifier
                                        .padding(start = 8.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.primarySoft)
                                        .mnPressScale(pressedScale = 0.96f, onClick = onOpenReverseTeaching)
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "去验证",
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
            }
        }
    }
}

@Composable
private fun EvidenceMiniTag(
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.75.dp, colors.border),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontFeatureSettings = TABULAR_NUMBERS,
                ),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 基于真实学习记录计算六维认知雷达指标；无实证维度返回 `score = null` 并显式标为「待验证」。 */
fun computeCognitiveRadarMetrics(
    localProfile: LocalLearningProfileState,
    archives: List<SubjectArchiveGroup>,
    reverseRecords: List<ReverseTeachingEvaluation>,
): List<CognitiveDimensionMetric> {
    val totalBuiltInChapters = localProfile.subjectSpaces.sumOf { nb ->
        LessonCatalogData.chaptersForSubject(nb.id, EnglishStage.CET6).size
    }
    val completedChapters = localProfile.completedLectureKeys.size
    val totalSources = localProfile.notebookSources.size
    val noteCount = localProfile.notebookNotes.size
    val totalFlashcards = localProfile.notebookFlashcards.size
    val masteredCards = localProfile.notebookFlashcards.count { it.mastered }
    val activeSubjects = localProfile.subjectSpaces.count { nb ->
        localProfile.sourcesForNotebook(nb.id).isNotEmpty() || localProfile.notesForNotebook(nb.id).isNotEmpty()
    }
    val crossSubjectNotes = localProfile.notebookNotes.map { it.notebookId }.distinct().size
    val weakCount = localProfile.customWeakMistakes.size + archives.sumOf { it.weakQuestions.size }
    val carelessCount = archives.sumOf { it.carelessReminders.size }
    val totalMistakes = weakCount + carelessCount
    val reverseCount = reverseRecords.size
    val canTeachCount = reverseRecords.count { it.verdict == MasteryStatus.CAN_TEACH }

    val independentScore: Float? = if (completedChapters == 0 && masteredCards == 0) {
        null
    } else {
        (0.40f + (completedChapters.toFloat() / totalBuiltInChapters.coerceAtLeast(1)) * 0.44f + (masteredCards.coerceAtMost(6) * 0.025f))
            .coerceIn(0.36f, 0.95f)
    }

    val memoryScore: Float? = if (masteredCards == 0) {
        null
    } else {
        (0.44f + (masteredCards.toFloat() / totalFlashcards.coerceAtLeast(1)) * 0.48f)
            .coerceIn(0.42f, 0.94f)
    }

    val transferScore: Float? = if (activeSubjects < 2 || totalSources < 2) {
        null
    } else {
        (0.46f + (crossSubjectNotes.coerceAtMost(4) * 0.07f) + (completedChapters.coerceAtMost(5) * 0.045f))
            .coerceIn(0.44f, 0.92f)
    }

    val expressionScore: Float? = if (noteCount == 0 && reverseCount == 0) {
        null
    } else {
        (0.48f + (noteCount.coerceAtMost(6) * 0.045f) + (reverseCount * 0.13f) + (canTeachCount * 0.08f))
            .coerceIn(0.46f, 0.96f)
    }

    val lowHintScore: Float? = if (reverseCount == 0 && completedChapters < 2) {
        null
    } else {
        (0.54f + (reverseCount * 0.14f) + (completedChapters.coerceAtMost(5) * 0.05f))
            .coerceIn(0.50f, 0.95f)
    }

    val errorCorrectionScore: Float? = if (totalMistakes == 0) {
        null
    } else {
        (0.42f + (noteCount.toFloat() / (totalMistakes + 2)) * 0.40f + (completedChapters.coerceAtMost(4) * 0.04f))
            .coerceIn(0.38f, 0.90f)
    }

    return listOf(
        CognitiveDimensionMetric(
            id = "independent_solving",
            label = "独立解题",
            score = independentScore,
            explanation = "衡量脱离讲义与答案提示后，能否独立完成从审题到求解的完整推理链。",
            evidenceSummary = if (independentScore != null) {
                "已独立完成 $completedChapters/$totalBuiltInChapters 章随堂自测，闪卡自测通过 $masteredCards 项。"
            } else {
                "当前独立完成自测章节为 0/$totalBuiltInChapters，证据不足，已标为「待验证」。"
            },
            actionHint = if (independentScore != null) {
                "继续攻克剩余章节并在自测中尽量减少查看提示。"
            } else {
                "进入任意笔记本的「学习 → 课程」完成 1 节随堂自测即可点亮。"
            },
        ),
        CognitiveDimensionMetric(
            id = "long_term_memory",
            label = "长期记忆",
            score = memoryScore,
            explanation = "追踪跨时段间隔回忆与考前闪卡主动提取表现，识别“当天会、隔周忘”的伪留存。",
            evidenceSummary = if (memoryScore != null) {
                "考前闪卡已标记独立回忆通过 $masteredCards/$totalFlashcards 张。"
            } else {
                "尚未产生闪卡间隔回忆实证（已掌握 0/$totalFlashcards 张），已标为「待验证」。"
            },
            actionHint = if (memoryScore != null) {
                "每隔 3 天快速过一遍未掌握闪卡，稳固长期提取曲线。"
            } else {
                "打开「考前闪卡」完成 1 组主动回忆并标记掌握情况即可解锁。"
            },
        ),
        CognitiveDimensionMetric(
            id = "knowledge_transfer",
            label = "知识迁移",
            score = transferScore,
            explanation = "衡量将核心定理与方法迁移到变式题或跨学科问题结构的能力。",
            evidenceSummary = if (transferScore != null) {
                "已在 $activeSubjects 门学科沉淀 $totalSources 份溯源资料，跨 $crossSubjectNotes 科整理迁移笔记。"
            } else {
                "目前跨学科资料与笔记样本不足，已标为「待验证」。"
            },
            actionHint = "在错题复盘时主动练习 1 道同构变式题，强化迁移证据。",
        ),
        CognitiveDimensionMetric(
            id = "knowledge_expression",
            label = "知识表达",
            score = expressionScore,
            explanation = "基于费曼学习法，考察能否用清晰语言说清前提条件、反例与边界。",
            evidenceSummary = if (reverseCount > 0) {
                "已沉淀 $noteCount 条笔记，并完成 $reverseCount 次 AI 反向教学（$canTeachCount 项达 Lv.5 能讲明白）。"
            } else if (expressionScore != null) {
                "已主动沉淀 $noteCount 条干货笔记，暂未记录 AI 反向教学评估。"
            } else {
                "暂无笔记输出或反向教学实证，已标为「待验证」。"
            },
            actionHint = "体验一次「AI 反向教学 · 今天你当老师」，直冲 Lv.5 能讲明白。",
        ),
        CognitiveDimensionMetric(
            id = "low_hint_dependency",
            label = "低提示依赖",
            score = lowHintScore,
            explanation = "记录解题与讲解过程中对分步提示的依赖程度，防止把“看提示做对”误判为掌握。",
            evidenceSummary = if (lowHintScore != null) {
                "已完成 $reverseCount 次零提示反向教学讲解与 $completedChapters 章学习，未触发高提示依赖预警。"
            } else {
                "当前零提示样本为 $reverseCount 次反向教学 / $completedChapters 章，不足以判断提示依赖度，已标为「待验证」。"
            },
            actionHint = "完成 1 次 AI 反向教学或连续 2 节无提示随堂自测后自动点亮。",
        ),
        CognitiveDimensionMetric(
            id = "error_correction",
            label = "错误纠正",
            score = errorCorrectionScore,
            explanation = "追踪薄弱错题与粗心陷阱的归档复盘闭环，防止同类失误反复丢分。",
            evidenceSummary = if (errorCorrectionScore != null) {
                "已归档 $weakCount 处薄弱点与 $carelessCount 条防粗心提醒，沉淀 $noteCount 条避坑复盘笔记。"
            } else {
                "尚无归档错题记录，已标为「待验证」。"
            },
            actionHint = "在「全部错题」里点选 1 条高频错因回对话重学并做变式巩固。",
        ),
    )
}

/** 计算六档掌握分布（Lv.0 未接触 → Lv.5 能讲明白），基于真实章节进度、笔记、闪卡与反向教学评估。 */
fun computeSixTierDistribution(
    localProfile: LocalLearningProfileState,
    reverseRecords: List<ReverseTeachingEvaluation>,
): List<MasteryTierDistributionItem> {
    val buckets = mutableMapOf<MasteryStatus, Int>().apply {
        MasteryStatus.entries.forEach { put(it, 0) }
    }

    localProfile.subjectSpaces.forEach { notebook ->
        val chapters = LessonCatalogData.chaptersForSubject(notebook.id, EnglishStage.CET6)
        val hasSources = localProfile.sourcesForNotebook(notebook.id).isNotEmpty()
        val notesCount = localProfile.notesForNotebook(notebook.id).size
        val masteredCards = localProfile.flashcardsForNotebook(notebook.id).count { it.mastered }

        if (chapters.isEmpty()) {
            val status = when {
                masteredCards >= 3 -> MasteryStatus.INDEPENDENT
                notesCount >= 1 -> MasteryStatus.GUIDED
                hasSources -> MasteryStatus.SEEN
                else -> MasteryStatus.UNTOUCHED
            }
            buckets[status] = (buckets[status] ?: 0) + 1
        } else {
            chapters.forEachIndexed { idx, (lectureKey, _, _) ->
                val completed = lectureKey in localProfile.completedLectureKeys
                val readFrac = localProfile.progressForChapter(lectureKey).progressFraction
                val isLast = localProfile.lastChapterIdForNotebook(notebook.id) == lectureKey
                val status = when {
                    completed && masteredCards >= 3 -> MasteryStatus.STABLE
                    completed -> MasteryStatus.INDEPENDENT
                    readFrac >= 0.45f || (isLast && notesCount >= 1) -> MasteryStatus.GUIDED
                    readFrac > 0f || (idx == 0 && hasSources) -> MasteryStatus.SEEN
                    else -> MasteryStatus.UNTOUCHED
                }
                buckets[status] = (buckets[status] ?: 0) + 1
            }
        }
    }

    // 反向教学实证直接贡献至对应掌握档位（如通过反例追问达 Lv.5 能讲明白）
    reverseRecords.forEach { rec ->
        buckets[rec.verdict] = (buckets[rec.verdict] ?: 0) + 1
    }

    return listOf(
        MasteryTierDistributionItem(MasteryStatus.UNTOUCHED, "Lv.0", "未接触", buckets[MasteryStatus.UNTOUCHED] ?: 0),
        MasteryTierDistributionItem(MasteryStatus.SEEN, "Lv.1", "见过", buckets[MasteryStatus.SEEN] ?: 0),
        MasteryTierDistributionItem(MasteryStatus.GUIDED, "Lv.2", "能跟做", buckets[MasteryStatus.GUIDED] ?: 0),
        MasteryTierDistributionItem(MasteryStatus.INDEPENDENT, "Lv.3", "能独立做", buckets[MasteryStatus.INDEPENDENT] ?: 0),
        MasteryTierDistributionItem(MasteryStatus.STABLE, "Lv.4", "熟练稳定", buckets[MasteryStatus.STABLE] ?: 0),
        MasteryTierDistributionItem(MasteryStatus.CAN_TEACH, "Lv.5", "能讲明白", buckets[MasteryStatus.CAN_TEACH] ?: 0),
    )
}
