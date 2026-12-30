package cn.mindnook.mobile.data.memory

import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.network.DirectLlmClient
import cn.mindnook.mobile.data.network.DirectLlmConfig
import cn.mindnook.mobile.data.network.DirectLlmMessage
import cn.mindnook.mobile.data.network.JsonConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 提炼出的候选记忆条目（落库前中间态）。 */
data class ExtractedMemoryCandidate(
    val kind: MemoryKind,
    val scope: MemoryScope,
    val slotKey: String,
    val content: String,
)

/**
 * 异步无感记忆提炼器（不阻塞主对话）：
 * - 门控函数 [shouldExtract] 过滤寒暄、极短句、纯确认词与含敏感凭据消息；
 * - `DIRECT_LLM` 模式下调用 `DirectLlmClient.chatOnce(...)` 请求严格 JSON 数组，仅允许写入
 *   `PREFERENCE / GOAL / MISCONCEPTION` 并按 `slotKey` 自动覆盖去重，任何解析/网络失败均静默返回空列表；
 * - `MOCK` 模式下执行 0-LLM 确定性规则抽取（覆盖讲解顺序偏好、节奏偏好、备考目标与常见混淆误区）；
 * - `BACKEND` 模式下跳过本地抽取（由真实后端管道接管，避免污染 `BACKEND` 本地命名空间）。
 */
class MemoryExtractor(
    private val engine: LocalMemoryEngine,
    private val directLlmClient: DirectLlmClient = DirectLlmClient.default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /**
     * 提炼门控：跳过寒暄、极短句、纯确认词及包含敏感凭据的输入。
     */
    fun shouldExtract(userMessage: String, assistantReply: String = ""): Boolean {
        val raw = userMessage.trim()
        if (raw.isEmpty()) return false
        if (MemorySecurityGuard.containsSecret(raw) || MemorySecurityGuard.containsSecret(assistantReply)) {
            return false
        }

        val normalized = stripPunctuationAndSpaces(raw).lowercase()
        if (normalized.isEmpty()) return false
        if (normalized in SKIP_EXACT_PHRASES) return false

        // 明确触发词（如“先给定义”“先举例”“总搞混”）即使 4-5 字也放行
        val hasExplicitCue = EXPLICIT_CUES.any { raw.contains(it, ignoreCase = true) }
        if (normalized.length < MIN_MESSAGE_LEN && !hasExplicitCue) {
            return false
        }
        return true
    }

    /**
     * 异步无感触发提炼（fire-and-forget，不阻塞主对话流，异常完全吞吐保底）。
     */
    fun launchExtractAsync(
        scope: CoroutineScope,
        profileMode: ConnectionMode,
        subjectId: String?,
        userMessage: String,
        assistantReply: String,
        directConfig: DirectLlmConfig? = null,
        onExtracted: ((List<MemoryUpsertResult>) -> Unit)? = null,
    ): Job = scope.launch(ioDispatcher) {
        val saved = runCatching {
            extractAndSave(
                profileMode = profileMode,
                subjectId = subjectId,
                userMessage = userMessage,
                assistantReply = assistantReply,
                directConfig = directConfig,
            )
        }.getOrDefault(emptyList())
        if (saved.isNotEmpty()) {
            onExtracted?.invoke(saved)
        }
    }

    /**
     * 执行单轮对话记忆提炼并落库；任何异常均静默降级返回空列表。
     */
    suspend fun extractAndSave(
        profileMode: ConnectionMode,
        subjectId: String?,
        userMessage: String,
        assistantReply: String,
        directConfig: DirectLlmConfig? = null,
    ): List<MemoryUpsertResult> {
        if (!shouldExtract(userMessage, assistantReply)) return emptyList()

        val normSubject = subjectId?.trim()?.takeIf { it.isNotEmpty() }
        return when (profileMode) {
            ConnectionMode.BACKEND -> emptyList()
            ConnectionMode.MOCK -> {
                val candidates = extractDeterministic(userMessage, normSubject)
                persistCandidates(
                    profileMode = profileMode,
                    subjectId = normSubject,
                    source = MemorySource.CHAT,
                    candidates = candidates,
                )
            }
            ConnectionMode.DIRECT_LLM -> {
                val resolvedConfig = directConfig ?: DirectLlmConfig.fromSnapshot(AppConfig.configFlow.value)
                if (resolvedConfig.apiKey.isBlank() || resolvedConfig.model.isBlank()) {
                    return emptyList()
                }
                val messages = buildExtractionPrompt(userMessage, assistantReply, normSubject)
                val llmResult = runCatching {
                    directLlmClient.chatOnce(
                        config = resolvedConfig.copy(temperature = 0.1),
                        messages = messages,
                        maxTokens = 400,
                    )
                }.getOrNull() ?: return emptyList()

                val rawText = llmResult.getOrNull() ?: return emptyList()
                val candidates = parseExtractedCandidates(rawText, normSubject)
                persistCandidates(
                    profileMode = profileMode,
                    subjectId = normSubject,
                    source = MemorySource.LLM_EXTRACTED,
                    candidates = candidates,
                )
            }
        }
    }

    /**
     * `MOCK` 模式确定性 0-LLM 规则抽取。
     */
    fun extractDeterministic(
        userMessage: String,
        subjectId: String? = null,
    ): List<ExtractedMemoryCandidate> {
        val text = userMessage.trim()
        if (text.isEmpty() || MemorySecurityGuard.containsSecret(text)) return emptyList()

        val out = mutableListOf<ExtractedMemoryCandidate>()
        val normSubject = subjectId?.trim()?.takeIf { it.isNotEmpty() }

        // 1. 讲解顺序偏好（同 slotKey 自动冲突覆盖）
        when {
            EXAMPLE_FIRST_PATTERNS.any { text.contains(it) } -> {
                out += ExtractedMemoryCandidate(
                    kind = MemoryKind.PREFERENCE,
                    scope = MemoryScope.GLOBAL,
                    slotKey = SLOT_TEACHING_ORDER,
                    content = "讲解顺序偏好：先举具体例子/例题，再推导总结规律",
                )
            }
            DEFINITION_FIRST_PATTERNS.any { text.contains(it) } -> {
                out += ExtractedMemoryCandidate(
                    kind = MemoryKind.PREFERENCE,
                    scope = MemoryScope.GLOBAL,
                    slotKey = SLOT_TEACHING_ORDER,
                    content = "讲解顺序偏好：先给严格定义/公式，再配合例题说明",
                )
            }
        }

        // 2. 讲解节奏/详略偏好
        when {
            STEP_BY_STEP_PATTERNS.any { text.contains(it) } -> {
                out += ExtractedMemoryCandidate(
                    kind = MemoryKind.PREFERENCE,
                    scope = MemoryScope.GLOBAL,
                    slotKey = SLOT_TEACHING_PACING,
                    content = "讲解节奏偏好：分步骤详细推导，不要跳步",
                )
            }
            CONCISE_PATTERNS.any { text.contains(it) } -> {
                out += ExtractedMemoryCandidate(
                    kind = MemoryKind.PREFERENCE,
                    scope = MemoryScope.GLOBAL,
                    slotKey = SLOT_TEACHING_PACING,
                    content = "讲解节奏偏好：先直给核心结论，再精简展开",
                )
            }
        }

        // 3. 表达风格偏好
        if (ANALOGY_PATTERNS.any { text.contains(it) }) {
            out += ExtractedMemoryCandidate(
                kind = MemoryKind.PREFERENCE,
                scope = MemoryScope.GLOBAL,
                slotKey = SLOT_TEACHING_TONE,
                content = "表达风格偏好：多结合直观类比和通俗解释",
            )
        }

        // 4. 通用显式偏好句式（未命中上述具体规则时兜底）
        if (out.none { it.kind == MemoryKind.PREFERENCE } && GENERIC_PREF_PATTERNS.any { text.contains(it) }) {
            out += ExtractedMemoryCandidate(
                kind = MemoryKind.PREFERENCE,
                scope = MemoryScope.GLOBAL,
                slotKey = SLOT_TEACHING_CUSTOM,
                content = "学习偏好：${text.take(120)}",
            )
        }

        // 5. 学习目标
        if (GOAL_PATTERNS.any { text.contains(it) }) {
            val goalScope = if (normSubject != null) MemoryScope.SUBJECT else MemoryScope.GLOBAL
            out += ExtractedMemoryCandidate(
                kind = MemoryKind.GOAL,
                scope = goalScope,
                slotKey = SLOT_LEARNING_GOAL,
                content = "学习目标：${text.take(120)}",
            )
        }

        // 6. 易混误区（仅记录 MISCONCEPTION，绝不生成 MASTERED_FACT 或消除 WEAK_POINT）
        val misconceptionCue = MISCONCEPTION_PATTERNS.firstOrNull { text.contains(it) }
        if (misconceptionCue != null) {
            val idx = text.indexOf(misconceptionCue)
            val tail = text.substring(idx).trim().take(140)
            val slug = MemoryTokenizer.normalizeSlug(tail, fallback = "confusion")
            out += ExtractedMemoryCandidate(
                kind = MemoryKind.MISCONCEPTION,
                scope = if (normSubject != null) MemoryScope.SUBJECT else MemoryScope.GLOBAL,
                slotKey = "misconception:$slug",
                content = tail,
            )
        }

        return out
    }

    /**
     * 容错解析 LLM 返回的严格 JSON 数组：
     * - 自动剥离 Markdown 代码围栏与前后闲聊文本；
     * - 仅放行 `PREFERENCE / GOAL / MISCONCEPTION`；
     * - 自动丢弃含敏感凭据或空内容项；
     * - 任意语法损坏静默返回空列表。
     */
    fun parseExtractedCandidates(
        rawText: String,
        defaultSubjectId: String? = null,
    ): List<ExtractedMemoryCandidate> {
        val jsonArrayText = extractJsonArraySlice(rawText) ?: return emptyList()
        val parsed = runCatching { JsonConfig.instance.parseToJsonElement(jsonArrayText) }.getOrNull()
            as? JsonArray ?: return emptyList()

        val dedupedBySlot = LinkedHashMap<String, ExtractedMemoryCandidate>()
        for (element in parsed) {
            val obj = element as? JsonObject ?: continue
            val kindRaw = (obj["kind"] as? JsonPrimitive)?.contentOrNull
            val kind = MemoryKind.fromWire(kindRaw) ?: continue
            // 严禁异步提炼写入 WEAK_POINT 或伪造 MASTERED_FACT
            if (kind !in ALLOWED_EXTRACTION_KINDS) continue

            val content = (obj["content"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (content.length < 3 || MemorySecurityGuard.containsSecret(content)) continue

            val rawSlot = (obj["slot_key"] as? JsonPrimitive)?.contentOrNull
                ?: (obj["slotKey"] as? JsonPrimitive)?.contentOrNull
            val slotKey = rawSlot?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { MemoryTokenizer.normalizeSlug(it, fallback = kind.wireValue) }
                ?: "${kind.wireValue}:${MemoryTokenizer.normalizeSlug(content, fallback = "item")}"

            val scopeRaw = (obj["scope"] as? JsonPrimitive)?.contentOrNull
            val scope = if (!scopeRaw.isNullOrBlank()) {
                MemoryScope.fromWire(scopeRaw)
            } else {
                when (kind) {
                    MemoryKind.PREFERENCE -> MemoryScope.GLOBAL
                    MemoryKind.GOAL -> if (defaultSubjectId != null) MemoryScope.SUBJECT else MemoryScope.GLOBAL
                    MemoryKind.MISCONCEPTION -> if (defaultSubjectId != null) MemoryScope.SUBJECT else MemoryScope.GLOBAL
                    else -> MemoryScope.GLOBAL
                }
            }

            dedupedBySlot[slotKey] = ExtractedMemoryCandidate(
                kind = kind,
                scope = scope,
                slotKey = slotKey,
                content = content.take(MAX_CONTENT_CHARS),
            )
        }
        return dedupedBySlot.values.toList()
    }

    private fun persistCandidates(
        profileMode: ConnectionMode,
        subjectId: String?,
        source: MemorySource,
        candidates: List<ExtractedMemoryCandidate>,
    ): List<MemoryUpsertResult> {
        if (candidates.isEmpty()) return emptyList()
        val saved = mutableListOf<MemoryUpsertResult>()
        for (candidate in candidates) {
            if (candidate.kind !in ALLOWED_EXTRACTION_KINDS) continue
            if (MemorySecurityGuard.containsSecret(candidate.content)) continue

            val effectiveSubject = if (candidate.scope == MemoryScope.GLOBAL) null else subjectId
            val tier = when (candidate.kind) {
                MemoryKind.PREFERENCE, MemoryKind.GOAL -> {
                    if (effectiveSubject == null) MemoryTier.CORE else MemoryTier.SUBJECT
                }
                MemoryKind.MISCONCEPTION -> MemoryTier.SUBJECT
                else -> MemoryTier.EVENT
            }

            runCatching {
                engine.upsert(
                    MemoryEntry(
                        profileMode = profileMode,
                        scope = if (effectiveSubject == null) MemoryScope.GLOBAL else candidate.scope,
                        scopeId = effectiveSubject,
                        subjectId = effectiveSubject,
                        slotKey = candidate.slotKey,
                        tier = tier,
                        kind = candidate.kind,
                        content = candidate.content,
                        source = source,
                    ),
                )
            }.onSuccess { saved += it }
        }
        return saved
    }

    private fun buildExtractionPrompt(
        userMessage: String,
        assistantReply: String,
        subjectId: String?,
    ): List<DirectLlmMessage> {
        val systemPrompt = """
            你是学习记忆结构化提炼器。仅从学生发言中提炼长期稳定的学习偏好、备考目标或明确暴露的概念误区。
            严格遵守以下规则：
            1. 只能输出纯 JSON 数组，不要输出任何额外解释或 Markdown。若无可提炼内容，输出 []。
            2. 每项格式：{"kind":"preference|goal|misconception","scope":"global|subject","slot_key":"简短英文或下划线键","content":"简明中文描述"}。
            3. 严禁输出 mastered_fact 或 weak_point；严禁输出任何密钥、Token 或隐私信息。
            4. 讲解风格/顺序偏好请统一使用 slot_key: "teaching_style_order"（如先举例再推导 / 先给定义再举例）以便冲突覆盖。
        """.trimIndent()
        val userPrompt = buildString {
            if (subjectId != null) append("当前学科ID：$subjectId\n")
            append("学生消息：${userMessage.take(600)}\n")
            if (assistantReply.isNotBlank()) {
                append("助手回复摘要：${assistantReply.take(400)}\n")
            }
            append("请输出 JSON 数组：")
        }
        return listOf(
            DirectLlmMessage(role = "system", content = systemPrompt),
            DirectLlmMessage(role = "user", content = userPrompt),
        )
    }

    private fun extractJsonArraySlice(raw: String): String? {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('[')
        val end = cleaned.lastIndexOf(']')
        if (start < 0 || end <= start) return null
        return cleaned.substring(start, end + 1)
    }

    private fun stripPunctuationAndSpaces(raw: String): String =
        raw.filter { it.isLetterOrDigit() || it.code in 0x4E00..0x9FFF }

    companion object {
        private const val MIN_MESSAGE_LEN = 6
        private const val MAX_CONTENT_CHARS = 200

        const val SLOT_TEACHING_ORDER = "teaching_style_order"
        const val SLOT_TEACHING_PACING = "teaching_pacing"
        const val SLOT_TEACHING_TONE = "teaching_tone"
        const val SLOT_TEACHING_CUSTOM = "teaching_custom_pref"
        const val SLOT_LEARNING_GOAL = "learning_goal"

        private val ALLOWED_EXTRACTION_KINDS = setOf(
            MemoryKind.PREFERENCE,
            MemoryKind.GOAL,
            MemoryKind.MISCONCEPTION,
        )

        private val SKIP_EXACT_PHRASES = setOf(
            "你好", "您好", "嗨", "哈喽", "在吗", "谢谢", "感谢", "多谢",
            "好的", "好", "好哒", "好呀", "行", "行吧", "明白", "明白了",
            "懂了", "我懂了", "了解", "了解了", "收到", "嗯", "嗯嗯",
            "哦", "哦哦", "哈哈", "哈哈哈", "可以", "没问题", "继续",
            "下一题", "再来一题", "再讲一遍", "加油", "拜拜", "再见",
            "hi", "hello", "hey", "thanks", "thankyou", "ok", "okay",
            "gotit", "sure", "yes", "no", "yep", "nope", "cool", "nice", "bye", "next", "continue",
        )

        private val EXPLICIT_CUES = listOf(
            "先举例", "先看例", "先给例", "先给定义", "先讲定义", "先给公式",
            "总是搞混", "总搞混", "老是搞混", "总是混淆", "分不清", "总是忘", "老是忘",
            "目标", "备考", "考研", "期末", "以后请", "以后都", "不要跳步", "一步一步",
        )

        private val EXAMPLE_FIRST_PATTERNS = listOf("先举例", "先看例题", "先给例子", "先举个例", "先讲例题")
        private val DEFINITION_FIRST_PATTERNS = listOf("先给定义", "先讲定义", "先给公式", "先讲概念", "先讲原理")
        private val STEP_BY_STEP_PATTERNS = listOf("一步一步", "不要跳步", "别跳步", "慢一点", "详细一点")
        private val CONCISE_PATTERNS = listOf("直接给结论", "简洁一点", "精简一点", "言简意赅")
        private val ANALOGY_PATTERNS = listOf("用类比", "多举类比", "大白话", "通俗一点")
        private val GENERIC_PREF_PATTERNS = listOf("以后请", "以后都", "我希望你", "请用", "我喜欢")
        private val GOAL_PATTERNS = listOf("我的目标", "目标", "备考", "考研", "期末冲刺", "冲刺", "考前")
        private val MISCONCEPTION_PATTERNS = listOf(
            "我总是搞混", "总是搞混", "总搞混", "老是搞混", "经常搞混",
            "总是混淆", "经常混淆", "分不清", "总是忘记", "老是忘", "总是错",
        )
    }
}
