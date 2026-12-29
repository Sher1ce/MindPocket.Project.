package cn.mindnook.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.mindnook.mobile.ui.theme.EditorialBodyStyle
import cn.mindnook.mobile.ui.theme.FormulaBlockStyle
import cn.mindnook.mobile.ui.theme.MindNookTheme

private sealed interface RichBlock {
    data class Heading(val level: Int, val text: String) : RichBlock
    data class Paragraph(val text: String) : RichBlock
    data class BulletItem(val marker: String, val text: String) : RichBlock
    data class Quote(val text: String) : RichBlock
    data class CodeBlock(val language: String, val code: String) : RichBlock
    data class MathBlock(val formula: String) : RichBlock
}

/**
 * 轻量原生 Compose Markdown + LaTeX 数学公式富文本渲染器：
 * - 支持 `**加粗**`、标题、有序/无序列表、引用块、等宽代码块（适配 C++/Python）；
 * - 内置常见 LaTeX 表达式美化与独立公式卡片，避免真实大模型回复出现满屏 `**` 和反斜杠乱码。
 */
@Composable
fun RichLearningText(
    markdown: String,
    modifier: Modifier = Modifier,
    bodyStyle: TextStyle = EditorialBodyStyle,
    textColor: Color = MindNookTheme.colors.textBody,
) {
    val colors = MindNookTheme.colors
    val blocks = remember(markdown) { parseRichBlocks(markdown) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is RichBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.headlineSmall
                        2 -> MaterialTheme.typography.titleLarge
                        else -> MaterialTheme.typography.titleMedium
                    }
                    Text(
                        text = buildInlineRichText(block.text, colors.primary, colors.subtle),
                        style = style,
                        color = textColor,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                is RichBlock.Paragraph -> {
                    Text(
                        text = buildInlineRichText(block.text, colors.primary, colors.subtle),
                        style = bodyStyle,
                        color = textColor,
                    )
                }

                is RichBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = block.marker,
                            style = bodyStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primary,
                        )
                        Text(
                            text = buildInlineRichText(block.text, colors.primary, colors.subtle),
                            style = bodyStyle,
                            color = textColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is RichBlock.Quote -> {
                    Surface(
                        color = colors.canvas,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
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
                                    .background(colors.primary),
                            )
                            Text(
                                text = buildInlineRichText(block.text, colors.primary, colors.subtle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }

                is RichBlock.CodeBlock -> {
                    Surface(
                        color = colors.subtle,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            if (block.language.isNotBlank()) {
                                Text(
                                    text = block.language.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(bottom = 6.dp),
                                )
                            }
                            Text(
                                text = block.code,
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.5.sp,
                                    lineHeight = 21.sp,
                                ),
                                color = colors.textPrimary,
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            )
                        }
                    }
                }

                is RichBlock.MathBlock -> {
                    Surface(
                        color = colors.primarySoft,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = beautifyLatex(block.formula),
                            style = FormulaBlockStyle,
                            color = colors.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun parseRichBlocks(source: String): List<RichBlock> {
    val lines = source.replace("\r\n", "\n").split("\n")
    val result = mutableListOf<RichBlock>()
    var i = 0
    while (i < lines.size) {
        val rawLine = lines[i]
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) {
            i++
            continue
        }
        // 代码块 ```lang ... ```
        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            if (i < lines.size) i++
            result.add(RichBlock.CodeBlock(lang, codeLines.joinToString("\n")))
            continue
        }
        // 独立数学公式块 $$ ... $$ 或 \[ ... \]
        if (trimmed.startsWith("$$") || trimmed.startsWith("\\[")) {
            val isDollar = trimmed.startsWith("$$")
            val endToken = if (isDollar) "$$" else "\\]"
            val firstInner = trimmed.removePrefix(if (isDollar) "$$" else "\\[")
            if (firstInner.endsWith(endToken) && firstInner.length >= endToken.length) {
                result.add(RichBlock.MathBlock(firstInner.removeSuffix(endToken).trim()))
                i++
            } else {
                val mathLines = mutableListOf<String>()
                if (firstInner.isNotBlank()) mathLines.add(firstInner)
                i++
                while (i < lines.size && !lines[i].trim().endsWith(endToken)) {
                    mathLines.add(lines[i].trim())
                    i++
                }
                if (i < lines.size) {
                    val lastInner = lines[i].trim().removeSuffix(endToken).trim()
                    if (lastInner.isNotBlank()) mathLines.add(lastInner)
                    i++
                }
                result.add(RichBlock.MathBlock(mathLines.joinToString(" ")))
            }
            continue
        }
        // 标题 # / ## / ###
        val headingMatch = Regex("^(#{1,3})\\s+(.*)$").find(trimmed)
        if (headingMatch != null) {
            result.add(RichBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2]))
            i++
            continue
        }
        // 引用块 >
        if (trimmed.startsWith(">")) {
            result.add(RichBlock.Quote(trimmed.removePrefix(">").trim()))
            i++
            continue
        }
        // 无序列表 - / * / •
        val bulletMatch = Regex("^[-*•]\\s+(.*)$").find(trimmed)
        if (bulletMatch != null) {
            result.add(RichBlock.BulletItem("•", bulletMatch.groupValues[1]))
            i++
            continue
        }
        // 有序列表 1. / 2.
        val numMatch = Regex("^(\\d+\\.)\\s+(.*)$").find(trimmed)
        if (numMatch != null) {
            result.add(RichBlock.BulletItem(numMatch.groupValues[1], numMatch.groupValues[2]))
            i++
            continue
        }
        result.add(RichBlock.Paragraph(trimmed))
        i++
    }
    return result
}

private fun buildInlineRichText(
    raw: String,
    accentColor: Color,
    codeBg: Color,
): AnnotatedString {
    val text = beautifyInlineLatexSegments(raw)
    return buildAnnotatedString {
        var idx = 0
        while (idx < text.length) {
            // **加粗**
            if (text.startsWith("**", idx)) {
                val end = text.indexOf("**", idx + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        append(text.substring(idx + 2, end))
                    }
                    idx = end + 2
                    continue
                }
            }
            // `行内代码`
            if (text[idx] == '`') {
                val end = text.indexOf('`', idx + 1)
                if (end != -1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBg,
                            color = accentColor,
                            fontSize = 13.5.sp,
                        ),
                    ) {
                        append(" ${text.substring(idx + 1, end)} ")
                    }
                    idx = end + 1
                    continue
                }
            }
            // *斜体*
            if (text[idx] == '*' && !text.startsWith("**", idx)) {
                val end = text.indexOf('*', idx + 1)
                if (end != -1 && end > idx + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(idx + 1, end))
                    }
                    idx = end + 1
                    continue
                }
            }
            append(text[idx])
            idx++
        }
    }
}

private fun beautifyInlineLatexSegments(input: String): String {
    var out = Regex("""\\\((.+?)\\\)""").replace(input) { m -> beautifyLatex(m.groupValues[1]) }
    out = Regex("""\$([^$\n]+?)\$""").replace(out) { m -> beautifyLatex(m.groupValues[1]) }
    return if ('\\' in out) beautifyLatex(out) else out
}

/** 将常见 LaTeX 数学表达式转为清晰易读的 Unicode 数学排版。 */
fun beautifyLatex(raw: String): String {
    var s = raw.trim()
    // \frac{a}{b} -> (a)/(b) 或 a/b
    val fracRegex = Regex("""\\frac\{([^{}]+)\}\{([^{}]+)\}""")
    repeat(3) {
        s = fracRegex.replace(s) { m ->
            val num = m.groupValues[1].trim()
            val den = m.groupValues[2].trim()
            val nStr = if (num.length <= 2) num else "($num)"
            val dStr = if (den.length <= 2) den else "($den)"
            "$nStr/$dStr"
        }
    }
    s = Regex("""\\sqrt\{([^{}]+)\}""").replace(s) { m -> "√(${m.groupValues[1].trim()})" }
    s = Regex("""\\lim_\{([^{}]+)\}""").replace(s) { m -> "lim(${m.groupValues[1].trim()})" }
    s = Regex("""\\sum_\{([^{}]+)\}\^\{([^{}]+)\}""").replace(s) { m -> "∑(${m.groupValues[1]}→${m.groupValues[2]})" }
    s = Regex("""\\int_\{([^{}]+)\}\^\{([^{}]+)\}""").replace(s) { m -> "∫[${m.groupValues[1]}, ${m.groupValues[2]}]" }

    val replacements = listOf(
        "\\rightarrow" to "→",
        "\\to" to "→",
        "\\infty" to "∞",
        "\\int" to "∫",
        "\\sum" to "∑",
        "\\lim" to "lim",
        "\\leq" to "≤",
        "\\le" to "≤",
        "\\geq" to "≥",
        "\\ge" to "≥",
        "\\neq" to "≠",
        "\\approx" to "≈",
        "\\times" to "×",
        "\\cdot" to "·",
        "\\pm" to "±",
        "\\alpha" to "α",
        "\\beta" to "β",
        "\\gamma" to "γ",
        "\\theta" to "θ",
        "\\lambda" to "λ",
        "\\pi" to "π",
        "\\Delta" to "Δ",
        "\\left" to "",
        "\\right" to "",
        "\\," to " ",
        "\\;" to " ",
    )
    replacements.forEach { (k, v) -> s = s.replace(k, v) }

    // 常见上下标转 Unicode
    s = s.replace("^2", "²").replace("^{2}", "²")
        .replace("^3", "³").replace("^{3}", "³")
        .replace("^n", "ⁿ").replace("^{n}", "ⁿ")
        .replace("_0", "₀").replace("_1", "₁").replace("_2", "₂").replace("_n", "ₙ")
    return s.replace(Regex("\\s{2,}"), " ").trim()
}
