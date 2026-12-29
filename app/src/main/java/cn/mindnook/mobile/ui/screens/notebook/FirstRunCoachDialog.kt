package cn.mindnook.mobile.ui.screens.notebook

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.isReducedMotionEnabled
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.mnStaggerEnter
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS

/**
 * 首次新人 3 步轻引导持久化标记（独立 SharedPreferences，零侵入其他存储）。
 */
object FirstRunCoachPrefs {
    private const val PREFS_NAME = "mindnook_first_run_coach_prefs"
    private const val KEY_HAS_SEEN_COACH_V1 = "has_seen_coach_v1"

    fun hasSeen(context: Context): Boolean = runCatching {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_HAS_SEEN_COACH_V1, false)
    }.getOrDefault(false)

    fun markSeen(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_HAS_SEEN_COACH_V1, true)
                .apply()
        }
    }
}

private data class CoachStepSpec(
    val stepIndexLabel: String,
    val badgeText: String,
    val title: String,
    val body: String,
    val icon: ImageVector,
)

private val COACH_STEPS = listOf(
    CoachStepSpec(
        stepIndexLabel = "01 / 03",
        badgeText = "防假性掌握",
        title = "不哄你开心，只认真实证据",
        body = "区分「独立做对」「看提示做对」与「蒙对」，拒绝用虚假进度条自我安慰；只有无提示独立通过并经住延迟复测，才算真正学会。",
        icon = Icons.Rounded.Verified,
    ),
    CoachStepSpec(
        stepIndexLabel = "02 / 03",
        badgeText = "AI 反向教学",
        title = "今天你当老师",
        body = "能听懂不等于讲明白。给「疑惑的 AI 学生」讲 30 秒核心原理，AI 会用边界反例当场追问，立刻揪出似懂非懂的知识盲区。",
        icon = Icons.Rounded.RecordVoiceOver,
    ),
    CoachStepSpec(
        stepIndexLabel = "03 / 03",
        badgeText = "持续驱动成长",
        title = "看见每一次成长",
        body = "六维认知雷达持续追踪独立度、反例辨析与留存率；书架顶部每天只需 10 分钟轻量复测，在遗忘临界点前把薄弱点钉牢。",
        icon = Icons.Rounded.AutoGraph,
    ),
)

/**
 * 3 步首次新人轻引导弹窗（书院纸墨 × 矿物四色）：
 * - `AnimatedContent` 方向感平滑切换 3 张纸墨卡片 + 底部呼吸进度点；
 * - 底部支持「跳过 / 下一步 / 开始体验反向教学」，末步按钮直达 `ReverseTeachingSheet`。
 */
@Composable
fun FirstRunCoachDialog(
    onDismiss: () -> Unit,
    onStartReverseTeaching: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val reducedMotion = isReducedMotionEnabled()
    var stepIndex by remember { mutableIntStateOf(0) }
    val currentStep = COACH_STEPS[stepIndex]

    val (accentFg, accentBg) = when (stepIndex) {
        0 -> colors.primary to colors.primarySoft
        1 -> colors.amberInk to colors.amberSoft
        else -> colors.growth to colors.growthSoft
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Surface(
            color = colors.card,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.dp, colors.border),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .widthIn(max = 420.dp)
                .mnStaggerEnter(index = 0, durationMillis = 240, offsetYDp = 12.dp),
        ) {
            val headerTintModifier = if (colors.isNight) {
                Modifier.background(colors.card)
            } else {
                Modifier.background(
                    Brush.verticalGradient(
                        colors = listOf(accentBg.copy(alpha = 0.42f), colors.card),
                    ),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(headerTintModifier)
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 顶部步数编号 + 跳过轻按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = currentStep.stepIndexLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = TABULAR_NUMBERS,
                            ),
                            color = colors.textSecondary,
                        )
                        MineralPill(
                            text = currentStep.badgeText,
                            foreground = accentFg,
                            background = accentBg,
                        )
                    }
                    Text(
                        text = "跳过",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .mnPressScale(pressedScale = 0.94f, onClick = onDismiss)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                // 3 张纸墨核心卡片平滑切换
                AnimatedContent(
                    targetState = stepIndex,
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            val forward = targetState >= initialState
                            (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) {
                                    if (forward) it / 8 else -it / 8
                                }) togetherWith
                                (fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) {
                                        if (forward) -it / 10 else it / 10
                                    })
                        }
                    },
                    label = "first_run_coach_card",
                ) { page ->
                    val spec = COACH_STEPS[page]
                    val (pageFg, pageBg) = when (page) {
                        0 -> colors.primary to colors.primarySoft
                        1 -> colors.amberInk to colors.amberSoft
                        else -> colors.growth to colors.growthSoft
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(pageBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = spec.icon,
                                    contentDescription = null,
                                    tint = pageFg,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Text(
                                text = spec.title,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Text(
                            text = spec.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textBody,
                        )

                        when (page) {
                            0 -> CoachEvidencePreview()
                            1 -> CoachReverseTeachingPreview()
                            else -> CoachGrowthPreview()
                        }
                    }
                }

                HairlineDivider()

                // 底部进度点 + 操作按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        COACH_STEPS.indices.forEach { idx ->
                            val selected = idx == stepIndex
                            val width by animateDpAsState(
                                targetValue = if (selected) 22.dp else 7.dp,
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                label = "coach_dot_width",
                            )
                            Box(
                                modifier = Modifier
                                    .height(7.dp)
                                    .width(width)
                                    .clip(CircleShape)
                                    .background(if (selected) accentFg else colors.border),
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (stepIndex > 0) {
                            TextButton(
                                onClick = { stepIndex -= 1 },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "上一步",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                        if (stepIndex < COACH_STEPS.lastIndex) {
                            Button(
                                onClick = { stepIndex += 1 },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "下一步",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        } else {
                            Button(
                                onClick = onStartReverseTeaching,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(
                                    text = "开始体验反向教学",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoachEvidencePreview() {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.subtle,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            CoachEvidenceRow(
                dotColor = colors.growth,
                label = "无提示独立做对",
                verdict = "计入真实掌握",
                verdictFg = colors.growth,
                verdictBg = colors.growthSoft,
            )
            CoachEvidenceRow(
                dotColor = colors.amber,
                label = "看了提示才做对",
                verdict = "仅记能跟做",
                verdictFg = colors.amberInk,
                verdictBg = colors.amberSoft,
            )
            CoachEvidenceRow(
                dotColor = colors.alert,
                label = "蒙对或复测退化",
                verdict = "进入遗忘预警",
                verdictFg = colors.alertInk,
                verdictBg = colors.alertSoft,
            )
        }
    }
}

@Composable
private fun CoachEvidenceRow(
    dotColor: Color,
    label: String,
    verdict: String,
    verdictFg: Color,
    verdictBg: Color,
) {
    val colors = MindNookTheme.colors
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
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            color = verdictBg,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = verdict,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = verdictFg,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun CoachReverseTeachingPreview() {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.subtle,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = colors.amberSoft,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = "AI 学生",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.amberInk,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = "极限不就是把 x 代进去算函数值吗？分母为 0 怎么还有极限？",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textBody,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = colors.primarySoft,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = "你来讲",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = "看的是去心邻域内的逼近趋势，与该点有没有定义无关。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.growth,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "讲透反例边界，直接晋升 Lv.5 能讲明白",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = TABULAR_NUMBERS,
                    ),
                    color = colors.growth,
                )
            }
        }
    }
}

@Composable
private fun CoachGrowthPreview() {
    val colors = MindNookTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CoachMetricTile(
            value = "10 分钟",
            label = "今日微复测",
            fg = colors.primary,
            bg = colors.primarySoft,
            modifier = Modifier.weight(1f),
        )
        CoachMetricTile(
            value = "6 维度",
            label = "认知证据雷达",
            fg = colors.growth,
            bg = colors.growthSoft,
            modifier = Modifier.weight(1f),
        )
        CoachMetricTile(
            value = "6 档位",
            label = "真实掌握阶梯",
            fg = colors.amberInk,
            bg = colors.amberSoft,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CoachMetricTile(
    value: String,
    label: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.subtle,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Surface(
                color = bg,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = TABULAR_NUMBERS,
                    ),
                    color = fg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    maxLines = 1,
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
