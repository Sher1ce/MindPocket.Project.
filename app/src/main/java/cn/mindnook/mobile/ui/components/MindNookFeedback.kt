package cn.mindnook.mobile.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.ui.theme.MindNookRadius
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.mindNookCanvasBackground
import kotlinx.coroutines.delay

/**
 * 底部弹窗（ModalBottomSheet）统一安全区内边距，防止系统手势条或三键导航栏遮挡底部操作按钮。
 */
fun Modifier.mindNookSheetInsets(): Modifier = navigationBarsPadding()

/**
 * MindNook 双端同款「04 · 双弧幽隅」纯 Compose 矢量品牌徽记：
 * - 亮色竹石青 `#2F6B57` 底面 / 暗色沉墨 `#141413` 底面，配宣纸白 `#FAF9F6` 外圆弧与暖琥珀 `#D9A654` 内圆弧；
 * - 无额外位图或外部依赖，适用于启动页、登录页、顶栏与设置页任意尺寸复用。
 */
@Composable
fun MindNookBrandMark(
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val isNight = MindNookTheme.colors.isNight
    val backgroundColor = if (isNight) Color(0xFF141413) else Color(0xFF2F6B57)
    val outerArcColor = Color(0xFFFAF9F6)
    val innerArcColor = Color(0xFFD9A654)

    Canvas(modifier = modifier.size(size)) {
        if (this.size.width <= 0f || this.size.height <= 0f) return@Canvas
        val s = minOf(this.size.width, this.size.height) / 1024f

        scale(scaleX = s, scaleY = s, pivot = Offset.Zero) {
            drawRoundRect(
                color = backgroundColor,
                topLeft = Offset.Zero,
                size = Size(1024f, 1024f),
                cornerRadius = CornerRadius(230f, 230f),
            )

            // 宣纸白外圆弧（圆心 543.36, 543.36；半径 296；起始角 128°；扫过 194°）
            drawArc(
                color = outerArcColor,
                startAngle = 128f,
                sweepAngle = 194f,
                useCenter = false,
                topLeft = Offset(247.36f, 247.36f),
                size = Size(592f, 592f),
                style = Stroke(width = 100f, cap = StrokeCap.Round),
            )

            // 暖琥珀内圆弧（圆心 565.35, 565.35；半径 160；起始角 -18°；扫过 126°）
            drawArc(
                color = innerArcColor,
                startAngle = -18f,
                sweepAngle = 126f,
                useCenter = false,
                topLeft = Offset(405.35f, 405.35f),
                size = Size(320f, 320f),
                style = Stroke(width = 100f, cap = StrokeCap.Round),
            )

            if (isNight) {
                drawRoundRect(
                    color = Color(0xFFFAF9F6).copy(alpha = 0.12f),
                    topLeft = Offset(4f, 4f),
                    size = Size(1016f, 1016f),
                    cornerRadius = CornerRadius(226f, 226f),
                    style = Stroke(width = 8f),
                )
            }
        }
    }
}

/**
 * 顶部悬浮胶囊轻提示语义色调：
 * - [Success]：竹石青完成态；
 * - [Error]：朱砂错误/告警态；
 * - [Memory]：绛紫记忆写入/更新态（常配合「撤销」操作按钮使用）；
 * - [Info]：松烟黛青中性提示态。
 */
enum class ToastTone {
    Success,
    Error,
    Memory,
    Info,
}

/** 顶层悬浮胶囊提示负载，支持语义色调与可撤销操作。 */
@Immutable
data class FloatingToastData(
    val message: String,
    val tone: ToastTone? = null,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

/** 顶层 Toast 控制器，供任意子页面派发统一悬浮胶囊提示。 */
fun interface MindNookToastController {
    fun show(data: FloatingToastData)

    fun show(
        message: String,
        tone: ToastTone? = null,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) = show(
        FloatingToastData(
            message = message,
            tone = tone,
            actionLabel = actionLabel,
            onAction = onAction,
        ),
    )
}

/** 由顶层 [cn.mindnook.mobile.ui.navigation.MindNookApp] 提供的全局胶囊轻提示通道。 */
val LocalMindNookToast = staticCompositionLocalOf {
    MindNookToastController { _ -> }
}

private val ERROR_TOAST_KEYWORDS = listOf(
    "失败",
    "错误",
    "异常",
    "超时",
    "无法",
    "出错",
    "不能为空",
    "未找到",
    "不可用",
    "无权限",
    "权限被拒",
    "拒绝",
    "网络",
    "error",
    "failed",
)

private val MEMORY_TOAST_KEYWORDS = listOf(
    "已记住",
    "记忆",
    "画像已更新",
    "已忘却",
)

private val INFO_TOAST_KEYWORDS = listOf(
    "正在",
    "请先",
    "提示",
    "暂无",
    "稍候",
    "加载中",
    "已取消",
)

/** 当调用方未显式传入 [ToastTone] 时，按文案语义自动推断，杜绝报错提示误显示绿色勾图标。 */
fun inferToastTone(message: String): ToastTone {
    val lowered = message.lowercase()
    return when {
        ERROR_TOAST_KEYWORDS.any { lowered.contains(it) } -> ToastTone.Error
        MEMORY_TOAST_KEYWORDS.any { lowered.contains(it) } -> ToastTone.Memory
        INFO_TOAST_KEYWORDS.any { lowered.contains(it) } -> ToastTone.Info
        else -> ToastTone.Success
    }
}

/**
 * 顶部悬浮胶囊轻提示（支持 [ToastTone] 语义图标色阶与可选 [actionLabel]/[onAction] 可撤销操作）：
 * - 100% 向后兼容旧 1–2 参数调用；未传 [tone] 时按文案语义自动区分错误/记忆/提示/成功；
 * - 通过 `remember` 缓存最近一条非空负载，确保退出动画期间文字与按钮不坍缩；
 * - 错误态使用 `LiveRegionMode.Assertive`，其余态使用 `LiveRegionMode.Polite` 支持 TalkBack 播报。
 */
@Composable
fun FloatingCapsuleToast(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ToastTone? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = MindNookTheme.colors
    val reducedMotion = isReducedMotionEnabled()
    var cachedMessage by remember { mutableStateOf("") }
    var cachedTone by remember { mutableStateOf(ToastTone.Success) }
    var cachedActionLabel by remember { mutableStateOf<String?>(null) }
    var cachedOnAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val resolvedTone = if (!message.isNullOrBlank()) {
        tone ?: inferToastTone(message)
    } else {
        cachedTone
    }

    if (!message.isNullOrBlank()) {
        cachedMessage = message
        cachedTone = resolvedTone
        cachedActionLabel = actionLabel
        cachedOnAction = onAction
    }

    val hasAction = !cachedActionLabel.isNullOrBlank() && cachedOnAction != null

    LaunchedEffect(message, tone, actionLabel) {
        if (!message.isNullOrBlank()) {
            val durationMs = when {
                !actionLabel.isNullOrBlank() && onAction != null -> 4200L
                resolvedTone == ToastTone.Error -> 3200L
                resolvedTone == ToastTone.Memory -> 2800L
                else -> 2200L
            }
            delay(durationMs)
            onDismiss()
        }
    }

    val iconVector = when (cachedTone) {
        ToastTone.Success -> Icons.Rounded.CheckCircle
        ToastTone.Error -> Icons.Rounded.ErrorOutline
        ToastTone.Memory -> Icons.Rounded.AutoAwesome
        ToastTone.Info -> Icons.Rounded.Info
    }
    val iconTint = when (cachedTone) {
        ToastTone.Success -> colors.growth
        ToastTone.Error -> colors.alert
        ToastTone.Memory -> colors.indigo
        ToastTone.Info -> colors.primary
    }
    val borderColor = when (cachedTone) {
        ToastTone.Error -> colors.alert.copy(alpha = 0.42f)
        ToastTone.Memory -> colors.indigo.copy(alpha = 0.36f)
        ToastTone.Success, ToastTone.Info -> colors.border
    }
    val textColor = when (cachedTone) {
        ToastTone.Error -> colors.alertInk
        else -> colors.textPrimary
    }
    val actionBg = when (cachedTone) {
        ToastTone.Error -> colors.alertSoft
        ToastTone.Memory -> colors.indigoSoft
        ToastTone.Success -> colors.growthSoft
        ToastTone.Info -> colors.primarySoft
    }
    val actionFg = when (cachedTone) {
        ToastTone.Error -> colors.alertInk
        ToastTone.Memory -> colors.indigo
        ToastTone.Success -> colors.growthInk
        ToastTone.Info -> colors.primary
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 12.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = !message.isNullOrBlank(),
            enter = if (reducedMotion) {
                fadeIn(tween(120))
            } else {
                fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 2 }
            },
            exit = if (reducedMotion) {
                fadeOut(tween(120))
            } else {
                fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 }
            },
        ) {
            Surface(
                color = colors.card,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, borderColor),
                shadowElevation = 4.dp,
                modifier = Modifier.semantics(mergeDescendants = !hasAction) {
                    liveRegion = if (cachedTone == ToastTone.Error) {
                        LiveRegionMode.Assertive
                    } else {
                        LiveRegionMode.Polite
                    }
                },
            ) {
                Row(
                    modifier = Modifier.padding(
                        start = 14.dp,
                        end = if (hasAction) 10.dp else 16.dp,
                        top = 9.dp,
                        bottom = 9.dp,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = cachedMessage,
                        style = MaterialTheme.typography.labelLarge,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (hasAction) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(14.dp)
                                .background(colors.rule),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(MindNookRadius.Chip))
                                .background(actionBg)
                                .mnPressScale(pressedScale = 0.94f) {
                                    cachedOnAction?.invoke()
                                    onDismiss()
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cachedActionLabel.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = actionFg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 纸墨呼吸微光骨架卡片（Shimmer）：
 * 复用统一 [mnShimmer] 原语，亮色暖纸微光、暗色低对比沉墨微光。
 */
@Composable
fun MindNookShimmerCard(
    label: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!label.isNullOrBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .mnShimmer(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .mnShimmer(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.78f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .mnShimmer(),
            )
        }
    }
}

/**
 * 完成态轻仪式：克制的弹性缩放对勾徽章 + 简短鼓励语（闪卡刷完 / 自测完成复用）。
 */
@Composable
fun CompletionCheckBadge(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val scale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.55f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 460f,
        ),
        label = "completion_check_scale",
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(colors.growthSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = colors.growth,
                modifier = Modifier.size(32.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}

/**
 * 0.7 秒极简品牌启动过渡（Splash）：
 * 书院纸墨底面（暗色自动沉墨纯色）+ 居中「折页光隅」矢量徽记 + `MindNook` 品牌字标，轻柔淡出进入首页书架；
 * 通过 `rememberSaveable` 记录已结束状态，旋转/切主题重建后不再重复闪现或干扰后续重绘。
 */
@Composable
fun MindNookBrandSplashOverlay(
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val reducedMotion = isReducedMotionEnabled()
    var dismissed by rememberSaveable { mutableStateOf(false) }
    if (dismissed) return

    var visible by remember { mutableStateOf(true) }
    var entered by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(Unit) {
        entered = true
        delay(if (reducedMotion) 280L else 700L)
        visible = false
        delay(if (reducedMotion) 140L else 260L)
        dismissed = true
    }

    val markScale by animateFloatAsState(
        targetValue = if (entered || reducedMotion) 1f else 0.92f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 420f,
        ),
        label = "splash_mark_scale",
    )

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(
            animationSpec = tween(
                durationMillis = if (reducedMotion) 120 else 240,
                easing = FastOutSlowInEasing,
            ),
        ),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .mindNookCanvasBackground(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MindNookBrandMark(
                    size = 76.dp,
                    modifier = Modifier.graphicsLayer {
                        scaleX = markScale
                        scaleY = markScale
                    },
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "MindPocket",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "AI 个人学习笔记本",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}
