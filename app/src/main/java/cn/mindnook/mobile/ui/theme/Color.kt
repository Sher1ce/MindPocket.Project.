package cn.mindnook.mobile.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import cn.mindnook.mobile.model.MineralTone

/**
 * MindNook「书院纸墨 × 矿物四色」双主题色板（与桌面端设计系统完全对齐）：
 * - 亮色（Paper 书院纸墨）：温润宣纸 `#FAF9F6` + 纯白卡片 `#FFFFFF` + 暖灰细边 `#E5E1D8`；
 *   松烟黛青 `#1E4E68`、竹石青 `#2F6B57`、琥珀 `#A67228`、朱砂 `#B84A39`、绛紫 `#6F5D82`；
 * - 暗色（Night 沉墨）：严格纯色 `#141413` 无渐变 + 沉墨卡片 `#1C1B19` + 暖炭细边 `#2A2926`，
 *   矿物四色提亮至低眩光高可读色阶。
 */
object MindNookPalette {
    // Day（Paper 书院纸墨）
    val PaperCanvas = Color(0xFFFAF9F6)
    val PaperRail = Color(0xFFF1EFE9)
    val PaperSubtle = Color(0xFFF3F1EB)
    val PaperCard = Color(0xFFFFFFFF)
    val PaperActive = Color(0xFFE8E5DC)
    val PaperBorder = Color(0xFFE5E1D8)
    val PaperRule = Color(0xFFECE9E0)
    val PaperControlBorder = Color(0xFFD5CFC3)
    val PaperTextPrimary = Color(0xFF1A1A18)
    val PaperTextBody = Color(0xFF2C2B27)
    val PaperTextSecondary = Color(0xFF66635B)
    val PaperNavUnselected = Color(0xFF74706A)

    val PaperPrimary = Color(0xFF1E4E68)
    val PaperPrimarySoft = Color(0xFFE5E9EC)
    val PaperHeroTintStart = Color(0xFFEEF2F3)
    val PaperAlert = Color(0xFFB84A39)
    val PaperAlertInk = Color(0xFFA13F30)
    val PaperAlertSoft = Color(0xFFF9EAE7)
    val PaperGrowth = Color(0xFF2F6B57)
    val PaperGrowthInk = Color(0xFF265B49)
    val PaperGrowthSoft = Color(0xFFEAF2EE)
    val PaperAmber = Color(0xFFA67228)
    val PaperAmberInk = Color(0xFF8A5D1E)
    val PaperAmberSoft = Color(0xFFF7F0E2)
    val PaperMastery1 = Color(0xFF356782)
    val PaperIndigo = Color(0xFF6F5D82)
    val PaperIndigoSoft = Color(0xFFEFEBF3)
    val PaperReportStart = Color(0xFF1B3B4B)
    val PaperReportEnd = Color(0xFF265368)
    val PaperReportTitle = Color(0xFFFAF9F6)
    val PaperReportSubtitle = Color(0xFFC7D8E0)
    val PaperReportCtaBg = Color(0xFFE8F0F2)
    val PaperReportCtaText = Color(0xFF1E4E68)

    // Night（沉墨，严格纯色无渐变）
    val NightCanvas = Color(0xFF141413)
    val NightRail = Color(0xFF10100F)
    val NightSubtle = Color(0xFF232220)
    val NightCard = Color(0xFF1C1B19)
    val NightActive = Color(0xFF2A2926)
    val NightBorder = Color(0xFF2A2926)
    val NightRule = Color(0xFF22211E)
    val NightControlBorder = Color(0xFF3B3934)
    val NightTextPrimary = Color(0xFFF2F0EA)
    val NightTextBody = Color(0xFFDDD9CE)
    val NightTextSecondary = Color(0xFFA4A096)
    val NightNavUnselected = Color(0xFF8C887E)

    val NightPrimary = Color(0xFF68A8C8)
    val NightPrimarySoft = Color(0xFF1E2C34)
    val NightHeroTintStart = Color(0xFF1C1B19)
    val NightAlert = Color(0xFFE07A68)
    val NightAlertInk = Color(0xFFEE8D7B)
    val NightAlertSoft = Color(0xFF2F1D1A)
    val NightGrowth = Color(0xFF64B596)
    val NightGrowthInk = Color(0xFF74C4A5)
    val NightGrowthSoft = Color(0xFF1B2B25)
    val NightAmber = Color(0xFFD9A654)
    val NightAmberInk = Color(0xFFE0B46B)
    val NightAmberSoft = Color(0xFF2E261A)
    val NightMastery1 = Color(0xFF8ED3ED)
    val NightIndigo = Color(0xFFA994BF)
    val NightIndigoSoft = Color(0xFF25202D)
    val NightReportStart = Color(0xFF18242B)
    val NightReportEnd = Color(0xFF1F303A)
    val NightReportTitle = Color(0xFFF2F0EA)
    val NightReportSubtitle = Color(0xFFA9B9C2)
    val NightReportCtaBg = Color(0xFF68A8C8)
    val NightReportCtaText = Color(0xFF141413)
}

@Immutable
data class MindNookColors(
    val isNight: Boolean,
    val canvas: Color,
    val rail: Color,
    val subtle: Color,
    val card: Color,
    val border: Color,
    val textPrimary: Color,
    val textBody: Color,
    val textSecondary: Color,
    val navUnselected: Color,
    val primary: Color,
    val primarySoft: Color,
    val heroTintStart: Color,
    val onPrimary: Color,
    val alert: Color,
    val alertSoft: Color,
    val growth: Color,
    val growthSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val indigo: Color,
    val indigoSoft: Color,
    val reportBannerStart: Color,
    val reportBannerEnd: Color,
    val reportBannerTitle: Color,
    val reportBannerSubtitle: Color,
    val reportBannerCtaBg: Color,
    val reportBannerCtaText: Color,
    val amberInk: Color = amber,
    val alertInk: Color = alert,
    val mastery1: Color = primary,
    val growthInk: Color = growth,
    val active: Color = subtle,
    val rule: Color = border,
    val controlBorder: Color = border,
) {
    /** 按学科赋予克制的矿物主题色（前景色, 柔和浅底色）。 */
    fun subjectAccent(subjectId: String): Pair<Color, Color> = when (subjectId) {
        "math" -> primary to primarySoft
        "english" -> growth to growthSoft
        "cpp" -> indigo to indigoSoft
        else -> when ((subjectId.hashCode() and 0x7fffffff) % 4) {
            0 -> primary to primarySoft
            1 -> growth to growthSoft
            2 -> amber to amberSoft
            else -> indigo to indigoSoft
        }
    }

    fun mineralForeground(tone: MineralTone): Color = when (tone) {
        MineralTone.ACCENT -> primary
        MineralTone.JADE -> growthInk
        MineralTone.AMBER -> amberInk
        MineralTone.CINNABAR -> alertInk
    }

    fun mineralBackground(tone: MineralTone): Color = when (tone) {
        MineralTone.ACCENT -> primarySoft
        MineralTone.JADE -> growthSoft
        MineralTone.AMBER -> amberSoft
        MineralTone.CINNABAR -> alertSoft
    }

    fun mineralForegroundByName(name: String): Color = when (name.lowercase()) {
        "jade", "growth" -> growthInk
        "amber", "in_progress" -> amberInk
        "cinnabar", "alert" -> alertInk
        "indigo", "purple" -> indigo
        else -> primary
    }

    fun mineralBackgroundByName(name: String): Color = when (name.lowercase()) {
        "jade", "growth" -> growthSoft
        "amber", "in_progress" -> amberSoft
        "cinnabar", "alert" -> alertSoft
        "indigo", "purple" -> indigoSoft
        else -> primarySoft
    }
}

val PaperMindNookColors = MindNookColors(
    isNight = false,
    canvas = MindNookPalette.PaperCanvas,
    rail = MindNookPalette.PaperRail,
    subtle = MindNookPalette.PaperSubtle,
    card = MindNookPalette.PaperCard,
    border = MindNookPalette.PaperBorder,
    textPrimary = MindNookPalette.PaperTextPrimary,
    textBody = MindNookPalette.PaperTextBody,
    textSecondary = MindNookPalette.PaperTextSecondary,
    navUnselected = MindNookPalette.PaperNavUnselected,
    primary = MindNookPalette.PaperPrimary,
    primarySoft = MindNookPalette.PaperPrimarySoft,
    heroTintStart = MindNookPalette.PaperHeroTintStart,
    onPrimary = MindNookPalette.PaperCard,
    alert = MindNookPalette.PaperAlert,
    alertSoft = MindNookPalette.PaperAlertSoft,
    growth = MindNookPalette.PaperGrowth,
    growthSoft = MindNookPalette.PaperGrowthSoft,
    amber = MindNookPalette.PaperAmber,
    amberSoft = MindNookPalette.PaperAmberSoft,
    indigo = MindNookPalette.PaperIndigo,
    indigoSoft = MindNookPalette.PaperIndigoSoft,
    reportBannerStart = MindNookPalette.PaperReportStart,
    reportBannerEnd = MindNookPalette.PaperReportEnd,
    reportBannerTitle = MindNookPalette.PaperReportTitle,
    reportBannerSubtitle = MindNookPalette.PaperReportSubtitle,
    reportBannerCtaBg = MindNookPalette.PaperReportCtaBg,
    reportBannerCtaText = MindNookPalette.PaperReportCtaText,
    amberInk = MindNookPalette.PaperAmberInk,
    alertInk = MindNookPalette.PaperAlertInk,
    mastery1 = MindNookPalette.PaperMastery1,
    growthInk = MindNookPalette.PaperGrowthInk,
    active = MindNookPalette.PaperActive,
    rule = MindNookPalette.PaperRule,
    controlBorder = MindNookPalette.PaperControlBorder,
)

val NightMindNookColors = MindNookColors(
    isNight = true,
    canvas = MindNookPalette.NightCanvas,
    rail = MindNookPalette.NightRail,
    subtle = MindNookPalette.NightSubtle,
    card = MindNookPalette.NightCard,
    border = MindNookPalette.NightBorder,
    textPrimary = MindNookPalette.NightTextPrimary,
    textBody = MindNookPalette.NightTextBody,
    textSecondary = MindNookPalette.NightTextSecondary,
    navUnselected = MindNookPalette.NightNavUnselected,
    primary = MindNookPalette.NightPrimary,
    primarySoft = MindNookPalette.NightPrimarySoft,
    heroTintStart = MindNookPalette.NightHeroTintStart,
    onPrimary = MindNookPalette.NightCanvas,
    alert = MindNookPalette.NightAlert,
    alertSoft = MindNookPalette.NightAlertSoft,
    growth = MindNookPalette.NightGrowth,
    growthSoft = MindNookPalette.NightGrowthSoft,
    amber = MindNookPalette.NightAmber,
    amberSoft = MindNookPalette.NightAmberSoft,
    indigo = MindNookPalette.NightIndigo,
    indigoSoft = MindNookPalette.NightIndigoSoft,
    reportBannerStart = MindNookPalette.NightReportStart,
    reportBannerEnd = MindNookPalette.NightReportEnd,
    reportBannerTitle = MindNookPalette.NightReportTitle,
    reportBannerSubtitle = MindNookPalette.NightReportSubtitle,
    reportBannerCtaBg = MindNookPalette.NightReportCtaBg,
    reportBannerCtaText = MindNookPalette.NightReportCtaText,
    amberInk = MindNookPalette.NightAmberInk,
    alertInk = MindNookPalette.NightAlertInk,
    mastery1 = MindNookPalette.NightMastery1,
    growthInk = MindNookPalette.NightGrowthInk,
    active = MindNookPalette.NightActive,
    rule = MindNookPalette.NightRule,
    controlBorder = MindNookPalette.NightControlBorder,
)
