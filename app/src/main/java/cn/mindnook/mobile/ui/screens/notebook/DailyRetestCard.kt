package cn.mindnook.mobile.ui.screens.notebook

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.isReducedMotionEnabled
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private enum class RetestItemStatus {
    FAILED_RETEST,
    HINT_DEPENDENT,
    PASSED,
}

private data class DailyRetestItem(
    val id: String,
    val title: String,
    val status: RetestItemStatus,
    val statusLabel: String,
    val reverseTopicId: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val wrongHint: String,
    val passNote: String,
)

/**
 * 内存级今日复测会话存储（不修改 `data/` 与 `model/`，跨页面往返保留完成进度）。
 */
private object DailyRetestMemoryStore {
    private val _items = MutableStateFlow(
        listOf(
            DailyRetestItem(
                id = "retest_integration_parts",
                title = "分部积分法",
                status = RetestItemStatus.FAILED_RETEST,
                statusLabel = "复测未通过",
                reverseTopicId = "limit_vs_value",
                question = "计算 ∫ x·e^x dx 时，按 ∫ u dv = uv − ∫ v du 应优先选哪项作 u？",
                options = listOf(
                    "u = x，dv = e^x dx（求导后降次）",
                    "u = e^x，dv = x dx（多项式先积分）",
                    "两者计算量相同，任选均可",
                ),
                correctIndex = 0,
                wrongHint = "口诀「反对幂指三」：多项式 x 排在指数函数 e^x 前，设 u = x 求导一次即可消去 x。",
                passNote = "已无提示独立通过 · 下次延迟复测安排在 4 天后",
            ),
            DailyRetestItem(
                id = "retest_lhopital",
                title = "洛必达法则",
                status = RetestItemStatus.HINT_DEPENDENT,
                statusLabel = "依赖提示待独立验证",
                reverseTopicId = "lhopital_conditions",
                question = "求 lim(x→∞) (x + sin x)/x 时，求导后出现 1 + cos x 震荡，说明什么？",
                options = listOf(
                    "原极限一定不存在",
                    "仅说明洛必达失效，应拆项 1 + (sin x)/x 得 1",
                    "需要继续求二阶导再判断",
                ),
                correctIndex = 1,
                wrongHint = "洛必达是充分非必要条件：导数比震荡只说明该法失效，退回拆项即可直接得 1。",
                passNote = "已独立辨析失效陷阱 · 移出遗忘预警队列",
            ),
            DailyRetestItem(
                id = "retest_continuity",
                title = "函数连续性",
                status = RetestItemStatus.PASSED,
                statusLabel = "已通过复测",
                reverseTopicId = "limit_vs_value",
                question = "函数 f(x) 在 x₀ 处连续的充要条件是什么？",
                options = listOf(
                    "只需在 x₀ 处有定义",
                    "左右极限均存在即可",
                    "极限存在且等于该点函数值 f(x₀)",
                ),
                correctIndex = 2,
                wrongHint = "连续需要同时满足：有定义、极限存在、且极限值恰好等于 f(x₀)。",
                passNote = "已无提示独立通过 · 下次复测安排在 6 天后",
            ),
        ),
    )
    val items: StateFlow<List<DailyRetestItem>> = _items.asStateFlow()

    fun markPassedIndependent(itemId: String) {
        _items.value = _items.value.map { item ->
            if (item.id == itemId) {
                item.copy(
                    status = RetestItemStatus.PASSED,
                    statusLabel = "已通过复测",
                )
            } else {
                item
            }
        }
    }

    fun markHintDependent(itemId: String) {
        _items.value = _items.value.map { item ->
            if (item.id == itemId) {
                item.copy(
                    status = RetestItemStatus.HINT_DEPENDENT,
                    statusLabel = "依赖提示待独立验证",
                )
            } else {
                item
            }
        }
    }
}

/**
 * 书架顶部「今日 10 分钟复测 · 遗忘预警」轻卡片（书院纸墨 × 矿物四色）：
 * - 极简紧凑、不吵闹：纯 Compose `Canvas` 微型进度环 + 动态标题 + 3 条精炼状态行；
 * - 点击任意待复测项展开轻量「无提示快检」，确认独立完成即刻点亮竹石青并推进进度环，或一键跳转反向教学。
 */
@Composable
fun DailyRetestCard(
    onOpenReverseTeaching: (topicId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val reducedMotion = isReducedMotionEnabled()
    val items by DailyRetestMemoryStore.items.collectAsState()
    var expandedItemId by remember { mutableStateOf<String?>(null) }

    val totalCount = items.size
    val passedCount = items.count { it.status == RetestItemStatus.PASSED }
    val pendingCount = (totalCount - passedCount).coerceAtLeast(0)
    val progressFraction = if (totalCount == 0) 0f else passedCount.toFloat() / totalCount.toFloat()
    val allPassed = pendingCount == 0

    val ringColor by animateColorAsState(
        targetValue = if (allPassed) colors.growth else colors.primary,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "retest_ring_color",
    )

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (allPassed) colors.growth.copy(alpha = 0.28f) else colors.border,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部摘要栏：微型 Canvas 进度环 + 标题 + 遗忘预警/已巩固徽章
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MiniRetestProgressRing(
                    progress = progressFraction,
                    passedCount = passedCount,
                    totalCount = totalCount,
                    ringColor = ringColor,
                    trackColor = colors.subtle,
                    textColor = colors.textPrimary,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = if (allPassed) {
                            "今日 10 分钟复测已全部巩固"
                        } else {
                            "今日只需 10 分钟 · $pendingCount 项待巩固"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = TABULAR_NUMBERS,
                        ),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (allPassed) {
                            "全部 3 项已无提示独立验证 · 遗忘曲线已稳固"
                        } else {
                            "遗忘临界预警 · 点任一项做无提示快检或反向教学"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = TABULAR_NUMBERS,
                        ),
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MineralPill(
                    text = if (allPassed) "已巩固" else "遗忘预警",
                    foreground = if (allPassed) colors.growth else colors.alertInk,
                    background = if (allPassed) colors.growthSoft else colors.alertSoft,
                )
            }

            HairlineDivider()

            // 3 条精炼状态行（支持行内轻量展开无提示快检）
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items.forEachIndexed { idx, item ->
                    val expanded = expandedItemId == item.id
                    RetestStatusRow(
                        item = item,
                        expanded = expanded,
                        reducedMotion = reducedMotion,
                        onToggleExpand = {
                            expandedItemId = if (expanded) null else item.id
                        },
                        onConfirmIndependentPass = {
                            DailyRetestMemoryStore.markPassedIndependent(item.id)
                            expandedItemId = null
                        },
                        onMarkUsedHint = {
                            DailyRetestMemoryStore.markHintDependent(item.id)
                        },
                        onOpenReverseTeaching = {
                            onOpenReverseTeaching(item.reverseTopicId)
                        },
                    )
                    if (idx < items.lastIndex) {
                        HairlineDivider(modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniRetestProgressRing(
    progress: Float,
    passedCount: Int,
    totalCount: Int,
    ringColor: Color,
    trackColor: Color,
    textColor: Color,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "retest_ring_sweep",
    )

    Box(
        modifier = Modifier.size(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(40.dp)) {
            val strokeWidth = 4.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = "$passedCount/$totalCount",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = TABULAR_NUMBERS,
            ),
            color = textColor,
        )
    }
}

@Composable
private fun RetestStatusRow(
    item: DailyRetestItem,
    expanded: Boolean,
    reducedMotion: Boolean,
    onToggleExpand: () -> Unit,
    onConfirmIndependentPass: () -> Unit,
    onMarkUsedHint: () -> Unit,
    onOpenReverseTeaching: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val isPassed = item.status == RetestItemStatus.PASSED
    val statusFg by animateColorAsState(
        targetValue = when (item.status) {
            RetestItemStatus.FAILED_RETEST -> colors.alertInk
            RetestItemStatus.HINT_DEPENDENT -> colors.amberInk
            RetestItemStatus.PASSED -> colors.growth
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "retest_row_fg",
    )
    val dotColor by animateColorAsState(
        targetValue = when (item.status) {
            RetestItemStatus.FAILED_RETEST -> colors.alert
            RetestItemStatus.HINT_DEPENDENT -> colors.amber
            RetestItemStatus.PASSED -> colors.growth
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "retest_row_dot",
    )

    var selectedOption by remember(item.id, item.status) { mutableIntStateOf(-1) }
    var markedHintNotice by remember(item.id, item.status) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .mnPressScale(pressedScale = 0.985f, onClick = onToggleExpand)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isPassed) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.growth,
                    modifier = Modifier.size(15.dp),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                ),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "· ${item.statusLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = statusFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(17.dp),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = if (reducedMotion) {
                fadeIn(tween(100))
            } else {
                fadeIn(tween(180)) + expandVertically(tween(220, easing = FastOutSlowInEasing))
            },
            exit = if (reducedMotion) {
                fadeOut(tween(100))
            } else {
                fadeOut(tween(150)) + shrinkVertically(tween(180, easing = FastOutSlowInEasing))
            },
        ) {
            Surface(
                color = colors.subtle,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 6.dp),
            ) {
                if (isPassed) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.passNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.growth,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        )
                        Text(
                            text = "去反向教学",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .mnPressScale(pressedScale = 0.95f, onClick = onOpenReverseTeaching)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        // 顶部标头：无提示快检 + 一键反向教学
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "无提示快检 · 独立答对才点亮巩固",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textSecondary,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .mnPressScale(pressedScale = 0.95f, onClick = onOpenReverseTeaching)
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = colors.amberInk,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "反向教学",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.amberInk,
                                )
                            }
                        }

                        Text(
                            text = item.question,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = colors.textPrimary,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            item.options.forEachIndexed { optIdx, optionText ->
                                val isSelected = selectedOption == optIdx
                                val isCorrectPick = isSelected && optIdx == item.correctIndex
                                val isWrongPick = isSelected && optIdx != item.correctIndex
                                val optionBorder = when {
                                    isCorrectPick -> colors.growth.copy(alpha = 0.65f)
                                    isWrongPick -> colors.alert.copy(alpha = 0.65f)
                                    else -> colors.border
                                }
                                val optionBg = when {
                                    isCorrectPick -> colors.growthSoft
                                    isWrongPick -> colors.alertSoft
                                    else -> colors.card
                                }
                                Surface(
                                    color = optionBg,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, optionBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .mnPressScale(pressedScale = 0.985f) {
                                            selectedOption = optIdx
                                            markedHintNotice = false
                                        },
                                ) {
                                    Text(
                                        text = "${('A' + optIdx)}. $optionText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = when {
                                            isCorrectPick -> colors.growth
                                            isWrongPick -> colors.alertInk
                                            else -> colors.textBody
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }

                        // 选错提示 / 选对后的「是否独立」诚实确认条
                        if (selectedOption != -1 && selectedOption != item.correctIndex) {
                            Text(
                                text = item.wrongHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.alertInk,
                            )
                        } else if (selectedOption == item.correctIndex) {
                            if (markedHintNotice) {
                                Text(
                                    text = "已诚实记录为「依赖提示」，不虚标已掌握；下次无提示答对即可点亮竹石青。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.amberInk,
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Button(
                                        onClick = onConfirmIndependentPass,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.growth,
                                            contentColor = colors.onPrimary,
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.size(5.dp))
                                        Text(
                                            text = "独立答对 · 确认巩固",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    Surface(
                                        color = colors.amberSoft,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.3f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .mnPressScale(pressedScale = 0.96f) {
                                                markedHintNotice = true
                                                onMarkUsedHint()
                                            },
                                    ) {
                                        Text(
                                            text = "参考了提示",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Medium,
                                            ),
                                            color = colors.amberInk,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
}
