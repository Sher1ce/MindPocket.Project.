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
 * - 护眼排版精修：教学正文 15.5.sp / 行高 27.sp / 字间距 0.3.sp；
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

val MindNookTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    displayMedium = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    displaySmall = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    headlineLarge = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    headlineMedium = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    headlineSmall = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    titleLarge = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    titleMedium = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.5.sp,
        lineHeight = 24.sp,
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
    bodyLarge = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 27.sp,
        letterSpacing = 0.3.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    bodyMedium = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    bodySmall = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 19.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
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
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
    labelSmall = TextStyle(
        fontFamily = OppoSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    ),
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
