package cn.mindnook.mobile.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import cn.mindnook.mobile.R

/**
 * 全局锁定 OPPO Sans 旗舰字体，彻底摆脱手机系统花体干扰：
 * - 全部 15 个 MaterialTheme.typography 槽位统一绑定 `OppoSansFontFamily`；
 * - 6 级清晰视觉字阶：`Display(28sp) / Title(20sp) / Headline(17sp) / Body(15.5sp, lh=27sp) / Meta(13sp) / Micro(11.5sp)`；
 * - 数字/倒计时/页码统一开启等宽数字 `fontFeatureSettings = "tnum"`。
 */
const val TABULAR_NUMBERS = "tnum"

val OppoSansFontFamily = FontFamily(
    Font(R.font.opposans_regular, FontWeight.Normal),
    Font(R.font.opposans_medium, FontWeight.Medium),
    Font(R.font.opposans_medium, FontWeight.SemiBold),
    Font(R.font.opposans_medium, FontWeight.Bold),
)

val MindNookFontFamily: FontFamily = OppoSansFontFamily

/**
 * MindNook 6 级语义字阶（Opus 5.5 + Neon 排版规范）：
 * 清晰拉开 `Display(28sp) / Title(20sp) / Headline(17sp) / Body(15.5sp, lh=27sp) / Meta(13sp) / Micro(11.5sp)`。
 */
object MindNookTextScale {
    val Display = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val Title = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val Headline = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val Body = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 27.sp,
        letterSpacing = 0.3.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val Meta = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val Micro = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
}

val MindNookTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    displayMedium = MindNookTextScale.Display,
    displaySmall = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    headlineLarge = MindNookTextScale.Display,
    headlineMedium = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    headlineSmall = MindNookTextScale.Title,
    titleLarge = MindNookTextScale.Headline,
    titleMedium = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    titleSmall = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.5.sp,
        lineHeight = 21.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    bodyLarge = MindNookTextScale.Body,
    bodyMedium = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    bodySmall = MindNookTextScale.Meta,
    labelLarge = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    labelMedium = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    labelSmall = MindNookTextScale.Micro,
)

/** 电子书式全宽教学正文 / 对话回复专用护眼样式（OPPO Sans 15.5.sp / 行高 27.sp / 字间距 0.3.sp）。 */
val EditorialBodyStyle = TextStyle(
    fontFamily = OppoSansFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 15.5.sp,
    lineHeight = 27.sp,
    letterSpacing = 0.3.sp,
    fontFeatureSettings = TABULAR_NUMBERS,
)

/** 课堂独立公式 / 核心语法规则块专用等宽样式。 */
val FormulaBlockStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 25.sp,
    fontFeatureSettings = TABULAR_NUMBERS,
)

/** 分步推导 01 / 02 / 03 编号徽章样式。 */
val StepNumberStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
    lineHeight = 18.sp,
    fontFeatureSettings = TABULAR_NUMBERS,
)
