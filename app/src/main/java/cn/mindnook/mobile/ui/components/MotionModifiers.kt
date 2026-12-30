package cn.mindnook.mobile.ui.components

import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.ui.theme.MindNookTheme

/** 是否开启系统“减弱动效 / 关闭动画”（由 [MindNookTheme] 注入，也可在测试或局部子树覆盖）。 */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** 安全读取系统 `ANIMATOR_DURATION_SCALE`，为 `0f` 时视为开启减弱动效。 */
@Composable
fun rememberSystemReducedMotion(): Boolean {
    val view = LocalView.current
    if (view.isInEditMode) return false
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            scale == 0f
        }.getOrDefault(false)
    }
}

/** 结合 [LocalReducedMotion] 与系统动画缩放判断是否应减弱动效。 */
@Composable
fun isReducedMotionEnabled(): Boolean = LocalReducedMotion.current || rememberSystemReducedMotion()

/**
 * MindNook 统一克制触感反馈封装（基于 `LocalHapticFeedback.current` 与 `HapticFeedbackType`）：
 * - [tap]：轻盈点击确认（按钮、卡片、胶囊按压）；
 * - [selection]：导航 Tab / 选项切换的细微刻度感；
 * - [confirm]：保存、记忆写入、任务完成等正向确认；
 * - [warning]：报错、拦截、危险操作前的克制警示。
 */
class MindNookHaptics(
    private val hapticFeedback: HapticFeedback,
    private val view: View? = null,
) {
    /** 轻盈点击触感。 */
    fun tap() {
        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    /** 导航 Tab / 分段控件切换的细微刻度触感。 */
    fun selection() {
        val host = view
        if (host != null && !host.isInEditMode) {
            host.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } else {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    /** 保存、完成、记入记忆等正向确认触感。 */
    fun confirm() {
        val host = view
        if (host != null && !host.isInEditMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            host.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } else {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    /** 错误、拦截、破坏性操作前的克制警示触感。 */
    fun warning() {
        val host = view
        if (host != null && !host.isInEditMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            host.performHapticFeedback(HapticFeedbackConstants.REJECT)
        } else {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
}

/** 获取当前组合树绑定好的 [MindNookHaptics] 实例。 */
@Composable
fun rememberMindNookHaptics(): MindNookHaptics {
    val hapticFeedback = LocalHapticFeedback.current
    val view = LocalView.current
    return remember(hapticFeedback, view) {
        MindNookHaptics(hapticFeedback = hapticFeedback, view = view)
    }
}

/**
 * 书院纸墨弹性按压回弹修饰符（复合层 60fps）：
 * - 按下时平滑缩放到 [pressedScale]（默认 0.97f）；
 * - 松手使用克制的弹簧回弹 `spring(dampingRatio = 0.72f, stiffness = 500f)`，跟手不夸张；
 * - 默认触发极克制的 [MindNookHaptics.tap] 触感反馈，可通过 [hapticEnabled] 按需关闭；
 * - 显式声明 `role = Role.Button` 提升无障碍朗读语义。
 */
fun Modifier.mnPressScale(
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    hapticEnabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = rememberMindNookHaptics()
    this
        .mnPressScale(
            interactionSource = interactionSource,
            pressedScale = pressedScale,
        )
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = {
                if (hapticEnabled) haptics.tap()
                onClick()
            },
        )
}

/**
 * 复用外部 [InteractionSource] 的按压缩放修饰符（适合配合 Material3 Surface / Button 使用）。
 */
fun Modifier.mnPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
): Modifier = composed {
    if (isReducedMotionEnabled()) return@composed this
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 500f,
        ),
        label = "mn_press_scale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * 兼容旧调用方的按压回弹修饰符，内部统一委托至 [mnPressScale]。
 */
fun Modifier.bounceClick(
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    onClick: () -> Unit,
): Modifier = mnPressScale(
    enabled = enabled,
    pressedScale = pressedScale,
    onClick = onClick,
)

/**
 * 列表与卡片的错落淡入上移修饰符（纯 graphicsLayer 合成层动画，零重排）：
 * - 按 [index] 递增延迟（默认每项 32ms，封顶 220ms），避免长列表尾项久等；
 * - 柔和淡入并上移 [offsetYDp]（默认 14.dp），贴合书院纸墨的安静呼吸感。
 */
fun Modifier.mnStaggerEnter(
    index: Int,
    stepDelayMillis: Int = 32,
    maxDelayMillis: Int = 220,
    durationMillis: Int = 260,
    offsetYDp: Dp = 14.dp,
): Modifier = composed {
    if (isReducedMotionEnabled()) return@composed this

    val progress = remember(index) { Animatable(0f) }
    val offsetYPx = with(LocalDensity.current) { offsetYDp.toPx() }
    val delayMillis = (index.coerceAtLeast(0) * stepDelayMillis).coerceAtMost(maxDelayMillis)

    LaunchedEffect(index) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMillis,
                delayMillis = delayMillis,
                easing = FastOutSlowInEasing,
            ),
        )
    }

    this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * offsetYPx
    }
}

/**
 * 纸墨呼吸骨架微光修饰符：
 * - 通过 `drawWithCache` 缓存渐变 Brush + `translate` 位移，零每帧对象分配；
 * - 亮色（Paper）：暖宣纸底色 `#EAE6DC` 与柔光纸白 `#FDFBF7` 轻缓流转，手机屏清晰克制；
 * - 暗色（Night）：低对比沉墨微光 `#232220` → `#363430` → `#232220`，夜间护眼清晰；
 * - 系统开启减弱动效时自动退化为静态暖纸/沉墨底色。
 */
fun Modifier.mnShimmer(
    enabled: Boolean = true,
    durationMillis: Int = 1350,
): Modifier = composed {
    val colors = MindNookTheme.colors
    if (!enabled) return@composed this

    val baseColor = if (colors.isNight) Color(0xFF232220) else Color(0xFFEAE6DC)
    val highlightColor = if (colors.isNight) Color(0xFF363430) else Color(0xFFFDFBF7)

    if (isReducedMotionEnabled()) {
        return@composed this.drawWithCache {
            onDrawBehind {
                drawRect(color = baseColor)
            }
        }
    }

    val transition = rememberInfiniteTransition(label = "mn_shimmer")
    val phaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = durationMillis,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "mn_shimmer_phase",
    )

    this.drawWithCache {
        if (size.width <= 0f || size.height <= 0f) {
            return@drawWithCache onDrawBehind {}
        }
        val bandWidth = (size.width * 0.68f).coerceAtLeast(1f)
        val shimmerBrush = Brush.linearGradient(
            colors = listOf(baseColor, highlightColor, baseColor),
            start = Offset.Zero,
            end = Offset(bandWidth, size.height * 0.45f),
        )
        onDrawBehind {
            drawRect(color = baseColor)
            val travel = size.width + bandWidth
            val startX = -bandWidth + phaseState.value * travel
            clipRect {
                translate(left = startX) {
                    drawRect(
                        brush = shimmerBrush,
                        topLeft = Offset.Zero,
                        size = Size(bandWidth, size.height),
                    )
                }
            }
        }
    }
}

/**
 * 二级浮层页面的克制横向滑入/滑出 + 淡入淡出过渡（~260–280ms）。
 */
fun mindNookOverlayTransition(
    forward: Boolean,
    reducedMotion: Boolean = false,
): ContentTransform {
    if (reducedMotion) {
        return EnterTransition.None togetherWith ExitTransition.None
    }
    return if (forward) {
        (fadeIn(animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)) +
            slideInHorizontally(
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                initialOffsetX = { it / 4 },
            )) togetherWith
            (fadeOut(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                    targetOffsetX = { -it / 10 },
                ))
    } else {
        (fadeIn(animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)) +
            slideInHorizontally(
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                initialOffsetX = { -it / 10 },
            )) togetherWith
            (fadeOut(animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                    targetOffsetX = { it / 4 },
                ))
    }
}

/**
 * 工作台页签与子视图切换的统一柔和微移淡入过渡（220ms 进 / 160ms 出）。
 */
fun mindNookContentTransition(): ContentTransform =
    (fadeIn(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
        slideInVertically(
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            initialOffsetY = { it / 28 },
        )) togetherWith
        (fadeOut(animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)) +
            slideOutVertically(
                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                targetOffsetY = { -it / 40 },
            ))

/**
 * 主底栏 Tab 切换的轻盈方向感过渡（220ms 进 / 180ms 出，微幅水平位移 + 柔淡入出）。
 */
fun mindNookTabTransition(forward: Boolean): ContentTransform =
    (fadeIn(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
        slideInHorizontally(
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            initialOffsetX = { if (forward) it / 28 else -it / 28 },
        )) togetherWith
        (fadeOut(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
            slideOutHorizontally(
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                targetOffsetX = { if (forward) -it / 36 else it / 36 },
            ))
