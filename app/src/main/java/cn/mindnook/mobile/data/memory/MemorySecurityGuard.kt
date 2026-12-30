package cn.mindnook.mobile.data.memory

import cn.mindnook.mobile.data.AppConfig

/**
 * 本地记忆安全过滤器：
 * - 在写入 SQLite / 内存存储之前检测并拦截 `sk-...`、`Bearer ...`、`api_key` 等敏感凭据；
 * - 拒绝将任何明文密钥或认证令牌落库，且所有异常/日志输出均保持脱敏。
 */
object MemorySecurityGuard {

    private val SECRET_PATTERNS: List<Regex> = listOf(
        // OpenAI / DeepSeek / Anthropic / Moonshot / Stripe 等常见 sk-/rk-/pk_live_ 前缀密钥
        Regex("""(?i)\b(?:sk|rk)-(?:proj-|ant-|live-|test-)?[a-z0-9_-]{8,}\b"""),
        Regex("""(?i)\bpk_(?:live|test)_[a-z0-9_-]{8,}\b"""),
        // Google API Key / GitHub PAT / Slack Token / AWS Access Key
        Regex("""\bAIza[0-9A-Za-z_-]{16,}\b"""),
        Regex("""\bgh[pousr]_[A-Za-z0-9]{16,}\b"""),
        Regex("""\bxox[baprs]-[A-Za-z0-9-]{10,}\b"""),
        Regex("""\bAKIA[0-9A-Z]{16}\b"""),
        // HTTP Bearer 令牌
        Regex("""(?i)\bBearer\s+[A-Za-z0-9._~+/=-]{6,}"""),
        // 显式键值对凭据（api_key=... / api_key: ... / "api_key": "..." / access_token=... / secret_key=...）
        Regex("""(?i)(?:["']?(?:api[_-]?key|access[_-]?token|secret[_-]?key|auth[_-]?token|private[_-]?key)["']?\s*[:=]\s*["']?[A-Za-z0-9._~+/=-]{4,}["']?)"""),
        // 中文或英文语句中直接暴露的 api_key 标记加凭据值
        Regex("""(?i)\bapi[_-]?key\b\s*(?:is|为|是)?\s*[A-Za-z0-9._~+/=-]{8,}"""),
    )

    /** 检测文本中是否包含敏感凭据或当前运行时配置的直连 API Key。 */
    fun containsSecret(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val runtimeKey = runCatching { AppConfig.directApiKey.trim() }.getOrDefault("")
        if (runtimeKey.length >= 6 && text.contains(runtimeKey)) {
            return true
        }
        return SECRET_PATTERNS.any { it.containsMatchIn(text) }
    }

    /** 将文本中匹配到的敏感凭据统一脱敏为 `[REDACTED]`。 */
    fun redact(text: String): String {
        if (text.isBlank()) return text
        var sanitized = runCatching { AppConfig.redactApiKey(text) }.getOrDefault(text)
        for (pattern in SECRET_PATTERNS) {
            sanitized = pattern.replace(sanitized) { match ->
                if (match.value.startsWith("Bearer", ignoreCase = true)) {
                    "Bearer [REDACTED]"
                } else {
                    "[REDACTED]"
                }
            }
        }
        return sanitized
    }

    /**
     * 落库前强校验：检查 `content`、`slotKey`、`scopeId`、`subjectId`。
     * 一旦命中敏感凭据立即拒绝写入并抛出 [SensitiveMemoryException]。
     */
    fun assertSafeForPersistence(entry: MemoryEntry) {
        if (containsSecret(entry.content) ||
            containsSecret(entry.slotKey) ||
            containsSecret(entry.scopeId) ||
            containsSecret(entry.subjectId)
        ) {
            throw SensitiveMemoryException("检测到疑似 API Key / Bearer 令牌等敏感凭据，已拒绝写入本地记忆库。")
        }
    }
}
