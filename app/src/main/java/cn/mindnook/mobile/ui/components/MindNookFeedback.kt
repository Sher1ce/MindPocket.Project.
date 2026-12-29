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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.mindNookCanvasBackground
import kotlinx.coroutines.delay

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
 * 顶部悬浮胶囊轻提示（自动淡入淡出，书院纸墨卡片 + 竹石青完成徽记）：
 * - 通过 `remember` 缓存最近一条非空文本，确保退出动画期间文字不坍缩；
 * - 挂载 `LiveRegionMode.Polite` 语义，支持 TalkBack 温和播报。
 */
@Composable
fun FloatingCapsuleToast(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val reducedMotion = isReducedMotionEnabled()
    var cachedMessage by remember { mutableStateOf("") }
    if (!message.isNullOrBlank()) {
        cachedMessage = message
    }

    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            delay(2200L)
            onDismiss()
        }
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
                border = BorderStroke(1.dp, colors.border),
                shadowElevation = 4.dp,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    liveRegion = LiveRegionMode.Polite
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = colors.growth,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = cachedMessage,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                        text = "MindNook",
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
