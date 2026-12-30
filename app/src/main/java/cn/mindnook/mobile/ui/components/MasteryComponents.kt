package cn.mindnook.mobile.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.model.MasteryStatus
import cn.mindnook.mobile.model.MasteryTransition
import cn.mindnook.mobile.ui.theme.MindNookRadius
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 轻盈按压缩放微动效：按下轻缩至 [pressedScale]，松手弹簧阻尼回弹（与 [mnPressScale] 统一底座）。
 */
fun Modifier.pressScaleClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    onClick: () -> Unit,
): Modifier = mnPressScale(
    enabled = enabled,
    pressedScale = pressedScale,
    onClick = onClick,
)

/** 0.5dp 极淡细分割线：去框套框，营造书院纸墨的轻盈留白感。 */
@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.5.dp,
        color = MindNookTheme.colors.rule,
    )
}

/** 唯一主建议焦点卡：纯纸白/沉墨抬升表面 + 1.5dp 松烟黛青主题描边。 */
@Composable
fun FocusSuggestionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MindNookTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MindNookRadius.Card),
        color = colors.card,
        border = BorderStroke(1.5.dp, colors.primary),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            content = content,
        )
    }
}

/** 待审批焦点卡：左侧 3dp 朱砂竖条 + 1dp 书院暖灰细边。 */
@Composable
fun ApprovalFocusCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MindNookTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MindNookRadius.Card),
        color = colors.card,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(colors.alert),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                content = content,
            )
        }
    }
}

/** 矿物色胶囊标签：支持平滑色阶过渡、WCAG 4.5:1 文本色校正、≥48dp 点击热区与克制按压回弹。 */
@Composable
fun MineralPill(
    text: String,
    foreground: Color,
    background: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = MindNookTheme.colors
    val resolvedForeground = when (foreground) {
        colors.amber -> colors.amberInk
        colors.alert -> colors.alertInk
        colors.growth -> colors.growthInk
        else -> foreground
    }

    val animatedBg by animateColorAsState(
        targetValue = background,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "mineral_pill_bg",
    )
    val animatedFg by animateColorAsState(
        targetValue = resolvedForeground,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "mineral_pill_fg",
    )

    if (onClick != null) {
        Box(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .mnPressScale(pressedScale = 0.96f, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(MindNookRadius.Chip))
                    .background(animatedBg)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    color = animatedFg,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(MindNookRadius.Chip))
                .background(animatedBg)
                .padding(horizontal = 9.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = animatedFg,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** 六档掌握度胶囊（严禁虚构百分比，仅展示真实六档矿物色阶）。 */
@Composable
fun MasteryStatusPill(
    status: MasteryStatus,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val (fg, bg) = when (status) {
        MasteryStatus.UNTOUCHED -> colors.textSecondary to colors.subtle
        MasteryStatus.SEEN -> colors.mastery1 to colors.primarySoft
        MasteryStatus.GUIDED -> colors.amberInk to colors.amberSoft
        MasteryStatus.INDEPENDENT -> colors.growthInk to colors.growthSoft
        MasteryStatus.STABLE -> colors.growthInk to colors.growthSoft
        MasteryStatus.CAN_TEACH -> colors.primary to colors.primarySoft
    }
    MineralPill(
        text = status.label,
        foreground = fg,
        background = bg,
        modifier = modifier,
    )
}

/**
 * 掌握度跃迁胶囊：例如 `能跟做 [琥珀] → 能独立做 [竹石青]`，
 * 带 220ms 平滑矿物色过渡，聚焦真实跃迁进展。
 */
@Composable
fun MasteryTransitionCapsule(
    transition: MasteryTransition,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    var highlighted by remember(transition) { mutableStateOf(false) }
    LaunchedEffect(transition) {
        highlighted = true
    }

    val targetToBg = colors.mineralBackgroundByName(transition.toTone)
    val targetToFg = colors.mineralForegroundByName(transition.toTone)
    val animatedToBg by animateColorAsState(
        targetValue = if (highlighted) targetToBg else colors.mineralBackgroundByName(transition.fromTone),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "mastery_transition_bg",
    )
    val animatedToFg by animateColorAsState(
        targetValue = if (highlighted) targetToFg else colors.mineralForegroundByName(transition.fromTone),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "mastery_transition_fg",
    )

    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MineralPill(
                text = transition.fromLabel,
                foreground = colors.mineralForegroundByName(transition.fromTone),
                background = colors.mineralBackgroundByName(transition.fromTone),
            )
            Text(
                text = "→",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
            )
            MineralPill(
                text = transition.toLabel,
                foreground = animatedToFg,
                background = animatedToBg,
            )
        }
        if (!transition.sourceNote.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = transition.sourceNote,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
    }
}
