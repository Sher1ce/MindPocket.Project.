package cn.mindnook.mobile.data.memory

import java.util.Locale
import kotlin.math.min

/**
 * 面向中文与中英混排学习记忆的 2-gram 分词与检索打分工具：
 * - 解决 SQLite FTS5 `unicode61` 无法切分连续中文短语的问题；
 * - 对 CJK 连续字符生成 2-gram（单字保留 1-gram），对英文/数字词保留归一化词元；
 * - 对 FTS5 `MATCH` 查询做严格引号转义，杜绝特殊字符导致 SQLite 语法异常。
 */
object MemoryTokenizer {

    private val NON_SLUG_REGEX = Regex("""[^a-z0-9\u4e00-\u9fff]+""")
    private val MULTIPLE_UNDERSCORES = Regex("""_+""")

    /** 将任意文本切分为去重保序的 2-gram 与英文数字词元列表。 */
    fun tokenize(text: String?): List<String> {
        if (text.isNullOrBlank()) return emptyList()
        val normalized = normalizeWidthAndCase(text)
        val tokens = LinkedHashSet<String>()
        val cjkBuffer = StringBuilder()
        val latinBuffer = StringBuilder()

        fun flushCjk() {
            if (cjkBuffer.isEmpty()) return
            val run = cjkBuffer.toString()
            if (run.length == 1) {
                tokens.add(run)
            } else {
                for (i in 0 until run.length - 1) {
                    tokens.add(run.substring(i, i + 2))
                }
            }
            cjkBuffer.setLength(0)
        }

        fun flushLatin() {
            if (latinBuffer.isEmpty()) return
            val word = latinBuffer.toString()
            if (word.isNotEmpty()) {
                tokens.add(word)
            }
            latinBuffer.setLength(0)
        }

        for (ch in normalized) {
            when {
                isCjkChar(ch) -> {
                    flushLatin()
                    cjkBuffer.append(ch)
                }
                ch.isLetterOrDigit() -> {
                    flushCjk()
                    latinBuffer.append(ch)
                }
                else -> {
                    flushCjk()
                    flushLatin()
                }
            }
        }
        flushCjk()
        flushLatin()
        return tokens.toList()
    }

    /** 生成写入 SQLite FTS5 索引列的空格分隔 2-gram 文本。 */
    fun toIndexString(text: String?): String = tokenize(text).joinToString(" ")

    /**
     * 构造安全的 FTS5 `MATCH` 查询表达式：
     * - 每个词元用双引号包裹并转义内部双引号；
     * - 多词元使用 `OR` 联结以适配自然语言提问，后续由 BM25 / 重叠度排序。
     */
    fun buildFts5MatchQuery(query: String?, maxTerms: Int = 24): String? {
        val tokens = tokenize(query).take(maxTerms)
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" OR ") { token ->
            val escaped = token.replace("\"", "\"\"")
            "\"$escaped\""
        }
    }

    /**
     * 计算查询词与候选记忆（正文 + slotKey）的 2-gram 词法匹配分（范围 `[0.0, +inf)`，0 表示不命中）。
     */
    fun scoreQueryMatch(
        query: String,
        candidateContent: String,
        candidateSlotKey: String? = null,
    ): Double {
        val queryTokens = tokenize(query)
        if (queryTokens.isEmpty()) return 0.0

        val contentTokens = tokenize(candidateContent).toSet()
        val slotTokens = tokenize(candidateSlotKey).toSet()
        if (contentTokens.isEmpty() && slotTokens.isEmpty()) return 0.0

        var matchedWeight = 0.0
        var matchedCount = 0
        for (qt in queryTokens) {
            val inContent = qt in contentTokens
            val inSlot = qt in slotTokens
            if (inContent || inSlot) {
                matchedCount++
                matchedWeight += when {
                    inContent && inSlot -> 1.35
                    inContent -> 1.0
                    else -> 0.85
                }
            }
        }

        // 兼容单字查询（例如只搜一个汉字）直接子串命中
        val normQuery = normalizeWidthAndCase(query).trim()
        val normContent = normalizeWidthAndCase(candidateContent)
        if (matchedCount == 0 && normQuery.length == 1 && normContent.contains(normQuery)) {
            return 0.5
        }
        if (matchedCount == 0) return 0.0

        val coverage = matchedWeight / queryTokens.size.toDouble()
        val exactBonus = if (normQuery.length >= 2 && normContent.contains(normQuery)) 0.65 else 0.0
        val densityBonus = min(matchedCount, 6) * 0.12
        return coverage + exactBonus + densityBonus
    }

    /** 将主题键 / slotKey 片段归一化为稳定的小写标识符。 */
    fun normalizeSlug(raw: String, fallback: String = "item"): String {
        val lowered = normalizeWidthAndCase(raw).trim()
        val cleaned = NON_SLUG_REGEX.replace(lowered, "_")
        val collapsed = MULTIPLE_UNDERSCORES.replace(cleaned, "_").trim('_')
        return collapsed.ifBlank { fallback }.take(64)
    }

    private fun isCjkChar(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x4E00..0x9FFF) || (code in 0x3400..0x4DBF)
    }

    private fun normalizeWidthAndCase(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val normalized = when {
                ch.code in 0xFF01..0xFF5E -> (ch.code - 0xFEE0).toChar()
                ch == '\u3000' -> ' '
                else -> ch
            }
            sb.append(normalized)
        }
        return sb.toString().lowercase(Locale.ROOT)
    }
}
