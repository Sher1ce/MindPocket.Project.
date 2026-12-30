package cn.mindnook.mobile.ui.theme

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import cn.mindnook.mobile.ui.components.LocalReducedMotion
import cn.mindnook.mobile.ui.components.rememberSystemReducedMotion

val LocalMindNookColors = staticCompositionLocalOf { PaperMindNookColors }

private val PaperMaterialScheme = lightColorScheme(
    primary = MindNookPalette.PaperPrimary,
    onPrimary = MindNookPalette.PaperCard,
    primaryContainer = MindNookPalette.PaperPrimarySoft,
    onPrimaryContainer = MindNookPalette.PaperPrimary,
    secondary = MindNookPalette.PaperGrowth,
    onSecondary = MindNookPalette.PaperCard,
    secondaryContainer = MindNookPalette.PaperGrowthSoft,
    onSecondaryContainer = MindNookPalette.PaperGrowth,
    tertiary = MindNookPalette.PaperAmber,
    onTertiary = MindNookPalette.PaperCard,
    tertiaryContainer = MindNookPalette.PaperAmberSoft,
    onTertiaryContainer = MindNookPalette.PaperAmberInk,
    error = MindNookPalette.PaperAlert,
    onError = MindNookPalette.PaperCard,
    errorContainer = MindNookPalette.PaperAlertSoft,
    onErrorContainer = MindNookPalette.PaperAlertInk,
    background = MindNookPalette.PaperCanvas,
    onBackground = MindNookPalette.PaperTextPrimary,
    surface = MindNookPalette.PaperCard,
    onSurface = MindNookPalette.PaperTextPrimary,
    surfaceVariant = MindNookPalette.PaperSubtle,
    onSurfaceVariant = MindNookPalette.PaperTextSecondary,
    surfaceContainerLowest = MindNookPalette.PaperCard,
    surfaceContainerLow = MindNookPalette.PaperCanvas,
    surfaceContainer = MindNookPalette.PaperSubtle,
    surfaceContainerHigh = MindNookPalette.PaperRail,
    surfaceContainerHighest = MindNookPalette.PaperRail,
    outline = MindNookPalette.PaperBorder,
    outlineVariant = MindNookPalette.PaperBorder,
)

private val NightMaterialScheme = darkColorScheme(
    primary = MindNookPalette.NightPrimary,
    onPrimary = MindNookPalette.NightCanvas,
    primaryContainer = MindNookPalette.NightPrimarySoft,
    onPrimaryContainer = MindNookPalette.NightPrimary,
    secondary = MindNookPalette.NightGrowth,
    onSecondary = MindNookPalette.NightCanvas,
    secondaryContainer = MindNookPalette.NightGrowthSoft,
    onSecondaryContainer = MindNookPalette.NightGrowth,
    tertiary = MindNookPalette.NightAmber,
    onTertiary = MindNookPalette.NightCanvas,
    tertiaryContainer = MindNookPalette.NightAmberSoft,
    onTertiaryContainer = MindNookPalette.NightAmberInk,
    error = MindNookPalette.NightAlert,
    onError = MindNookPalette.NightCanvas,
    errorContainer = MindNookPalette.NightAlertSoft,
    onErrorContainer = MindNookPalette.NightAlertInk,
    background = MindNookPalette.NightCanvas,
    onBackground = MindNookPalette.NightTextPrimary,
    surface = MindNookPalette.NightCard,
    onSurface = MindNookPalette.NightTextPrimary,
    surfaceVariant = MindNookPalette.NightSubtle,
    onSurfaceVariant = MindNookPalette.NightTextSecondary,
    surfaceContainerLowest = MindNookPalette.NightCard,
    surfaceContainerLow = MindNookPalette.NightCanvas,
    surfaceContainer = MindNookPalette.NightSubtle,
    surfaceContainerHigh = MindNookPalette.NightRail,
    surfaceContainerHighest = MindNookPalette.NightRail,
    outline = MindNookPalette.NightBorder,
    outlineVariant = MindNookPalette.NightBorder,
)

/**
 * MindNook 4 级圆角收敛体系（对齐 Opus 5.5 + Neon 规范）：
 * - [Chip] 6.dp：矿物胶囊、状态标签、微徽章；
 * - [Control] 10.dp：按钮、输入框、分段控件；
 * - [Card] 16.dp：常规内容卡、焦点建议卡；
 * - [Sheet] 28.dp：底部抽屉、对话框与大浮层。
 */
object MindNookRadius {
    val Chip: Dp = 6.dp
    val Control: Dp = 10.dp
    val Card: Dp = 16.dp
    val Sheet: Dp = 28.dp

    val ChipShape: RoundedCornerShape = RoundedCornerShape(Chip)
    val ControlShape: RoundedCornerShape = RoundedCornerShape(Control)
    val CardShape: RoundedCornerShape = RoundedCornerShape(Card)
    val SheetShape: RoundedCornerShape = RoundedCornerShape(Sheet)
}

object MindNookTheme {
    val colors: MindNookColors
        @Composable
        get() = LocalMindNookColors.current

    val radius: MindNookRadius
        get() = MindNookRadius
}

/**
 * 书院纸墨画布背景修饰符：
 * - 亮色（Paper）：在 `#FAF9F6` 纸面上通过 `drawWithCache` 缓存三层极克制矿物微雾渐变
 *   （顶部偏中黛青 `54%, -6%` 0.055、左上竹石青 `4%, 8%` 0.04、右下暖琥珀 `96%, 96%` 0.03），与桌面端完全对齐；
 * - 暗色（Night）：严格纯色 `#141413`，无任何装饰性渐变。
 */
fun Modifier.mindNookCanvasBackground(): Modifier = composed {
    val colors = MindNookTheme.colors
    if (colors.isNight) {
        this.background(colors.canvas)
    } else {
        this
            .background(colors.canvas)
            .drawWithCache {
                if (size.width <= 0f || size.height <= 0f) {
                    return@drawWithCache onDrawBehind {}
                }
                val topPrimaryBrush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to colors.primary.copy(alpha = 0.055f),
                        0.68f to Color.Transparent,
                        1.0f to Color.Transparent,
                    ),
                    center = Offset(size.width * 0.54f, -size.height * 0.06f),
                    radius = maxOf(size.width * 0.75f, size.height * 0.46f).coerceAtLeast(1f),
                )
                val topLeftGrowthBrush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to colors.growth.copy(alpha = 0.04f),
                        0.64f to Color.Transparent,
                        1.0f to Color.Transparent,
                    ),
                    center = Offset(size.width * 0.04f, size.height * 0.08f),
                    radius = maxOf(size.width * 0.46f, size.height * 0.38f).coerceAtLeast(1f),
                )
                val bottomRightAmberBrush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to colors.amber.copy(alpha = 0.03f),
                        0.66f to Color.Transparent,
                        1.0f to Color.Transparent,
                    ),
                    center = Offset(size.width * 0.96f, size.height * 0.96f),
                    radius = maxOf(size.width * 0.48f, size.height * 0.36f).coerceAtLeast(1f),
                )
                onDrawBehind {
                    drawRect(brush = topPrimaryBrush)
                    drawRect(brush = topLeftGrowthBrush)
                    drawRect(brush = bottomRightAmberBrush)
                }
            }
    }
}

/**
 * MindNook 主题入口：
 * - 映射 Paper（书院纸墨）与 Night（沉墨纯色）；
 * - 兼容 `enableEdgeToEdge()`，仅通过 `WindowInsetsControllerCompat` 同步系统状态栏与导航栏图标深浅。
 */
@Composable
fun MindNookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val mindNookColors = if (darkTheme) NightMindNookColors else PaperMindNookColors
    val materialScheme = if (darkTheme) NightMaterialScheme else PaperMaterialScheme
    val reducedMotion = rememberSystemReducedMotion()

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalMindNookColors provides mindNookColors,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = MindNookTypography,
        ) {
            ProvideTextStyle(
                value = MindNookTypography.bodyLarge.copy(color = mindNookColors.textBody),
                content = content,
            )
        }
    }
}
