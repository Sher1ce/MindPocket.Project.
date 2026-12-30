package cn.mindnook.mobile.data.memory

import cn.mindnook.mobile.data.ConnectionMode
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * 记忆作用域：严格对齐后端 `global / subject / course / knowledge_point`。
 */
@Serializable
enum class MemoryScope(val wireValue: String) {
    @SerialName("global") GLOBAL("global"),
    @SerialName("subject") SUBJECT("subject"),
    @SerialName("course") COURSE("course"),
    @SerialName("knowledge_point") KNOWLEDGE_POINT("knowledge_point");

    companion object {
        fun fromWire(raw: String?): MemoryScope = when (raw?.trim()?.lowercase()) {
            "global" -> GLOBAL
            "subject" -> SUBJECT
            "course" -> COURSE
            "knowledge_point", "knowledgepoint", "kp" -> KNOWLEDGE_POINT
            else -> GLOBAL
        }
    }
}

/**
 * 记忆层级：与后端智慧记忆四层模型对齐。
 */
@Serializable
enum class MemoryTier(val wireValue: String) {
    @SerialName("core") CORE("core"),
    @SerialName("subject") SUBJECT("subject"),
    @SerialName("chapter") CHAPTER("chapter"),
    @SerialName("event") EVENT("event");

    companion object {
        fun fromWire(raw: String?): MemoryTier = when (raw?.trim()?.lowercase()) {
            "core" -> CORE
            "subject" -> SUBJECT
            "chapter" -> CHAPTER
            "event" -> EVENT
            else -> EVENT
        }
    }
}

/**
 * 结构化记忆类型。
 */
@Serializable
enum class MemoryKind(val wireValue: String, val label: String) {
    @SerialName("preference") PREFERENCE("preference", "偏好"),
    @SerialName("misconception") MISCONCEPTION("misconception", "误区"),
    @SerialName("weak_point") WEAK_POINT("weak_point", "薄弱点"),
    @SerialName("mastered_fact") MASTERED_FACT("mastered_fact", "已掌握"),
    @SerialName("goal") GOAL("goal", "目标");

    companion object {
        fun fromWire(raw: String?): MemoryKind? = when (raw?.trim()?.lowercase()) {
            "preference", "pref" -> PREFERENCE
            "misconception", "mistake" -> MISCONCEPTION
            "weak_point", "weakpoint" -> WEAK_POINT
            "mastered_fact", "mastered" -> MASTERED_FACT
            "goal" -> GOAL
            else -> null
        }
    }
}

/**
 * 记忆写入来源。
 *
 * 软硬边界铁律：
 * - 只有 [REVERSE_TEACHING]、[DAILY_RETEST]、[SELF_QUIZ] 属于正式评测证据（[isFormalEvidence] == true）；
 * - 普通聊天 [CHAT] 与异步提炼 [LLM_EXTRACTED] 严禁自动消除 [MemoryKind.WEAK_POINT] 或伪造 [MemoryKind.MASTERED_FACT]。
 */
@Serializable
enum class MemorySource(val wireValue: String, val isFormalEvidence: Boolean) {
    @SerialName("chat") CHAT("chat", false),
    @SerialName("reverse_teaching") REVERSE_TEACHING("reverse_teaching", true),
    @SerialName("daily_retest") DAILY_RETEST("daily_retest", true),
    @SerialName("self_quiz") SELF_QUIZ("self_quiz", true),
    @SerialName("user_manual") USER_MANUAL("user_manual", false),
    @SerialName("llm_extracted") LLM_EXTRACTED("llm_extracted", false);

    companion object {
        fun fromWire(raw: String?): MemorySource = when (raw?.trim()?.lowercase()) {
            "chat" -> CHAT
            "reverse_teaching" -> REVERSE_TEACHING
            "daily_retest" -> DAILY_RETEST
            "self_quiz" -> SELF_QUIZ
            "user_manual" -> USER_MANUAL
            "llm_extracted" -> LLM_EXTRACTED
            else -> CHAT
        }
    }
}

/**
 * 单条本地结构化学习记忆条目。
 *
 * 隔离护栏：
 * - [profileMode] 决定绝对物理命名空间（`MOCK` / `DIRECT_LLM` / `BACKEND` 永不互通）；
 * - `(profileMode, subjectId, slotKey)` 决定冲突覆盖边界（跨学科同名 `slotKey` 绝不互相覆盖）。
 */
@Serializable
data class MemoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val profileMode: ConnectionMode,
    val scope: MemoryScope,
    val scopeId: String? = null,
    val subjectId: String? = null,
    val slotKey: String? = null,
    val tier: MemoryTier,
    val kind: MemoryKind,
    val content: String,
    val source: MemorySource,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
    val expiresAt: Long? = null,
    val deletedAt: Long? = null,
    val evidenceCount: Int = 1,
) {
    val isDeleted: Boolean
        get() = deletedAt != null

    fun isExpired(nowMs: Long): Boolean = expiresAt != null && expiresAt <= nowMs

    fun isActive(nowMs: Long = System.currentTimeMillis()): Boolean =
        !isDeleted && !archived && !isExpired(nowMs)
}

/**
 * 组装后的对话系统提示词记忆上下文包（只注入 system prompt，绝不污染 user.content）。
 */
@Serializable
data class MemoryContextBundle(
    val coreItems: List<MemoryEntry>,
    val recalledItems: List<MemoryEntry>,
    val promptBlock: String,
    val usedMemoryIds: List<String>,
) {
    val isEmpty: Boolean
        get() = promptBlock.isBlank() && usedMemoryIds.isEmpty()

    companion object {
        val EMPTY: MemoryContextBundle = MemoryContextBundle(
            coreItems = emptyList(),
            recalledItems = emptyList(),
            promptBlock = "",
            usedMemoryIds = emptyList(),
        )
    }
}

@Serializable
enum class MemoryUndoAction {
    CREATE,
    OVERWRITE,
    DELETE,
    ARCHIVE,
    PIN_TOGGLE,
    RESOLVE,
}

/**
 * 记忆变更撤销令牌（供 UI 一键撤销新增、冲突覆盖、软删除、归档与薄弱点消除）。
 */
@Serializable
data class MemoryUndoToken(
    val tokenId: String = UUID.randomUUID().toString(),
    val action: MemoryUndoAction,
    val profileMode: ConnectionMode,
    val targetId: String,
    val previousSnapshot: MemoryEntry? = null,
    val secondaryTargetId: String? = null,
    val secondaryPreviousSnapshot: MemoryEntry? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/** 记忆写入结果（含落库条目、撤销令牌以及是否命中幂等去重）。 */
data class MemoryUpsertResult(
    val entry: MemoryEntry,
    val undoToken: MemoryUndoToken?,
    val deduplicated: Boolean = false,
)

/** 薄弱点消除结果（强制受软硬边界约束）。 */
sealed interface ResolveWeakPointResult {
    data class Resolved(
        val archivedWeakPoint: MemoryEntry?,
        val masteredFact: MemoryEntry,
        val undoToken: MemoryUndoToken?,
        val deduplicated: Boolean = false,
    ) : ResolveWeakPointResult

    data class Rejected(val reason: String) : ResolveWeakPointResult
}

/** 存储层词法检索命中条目。 */
data class ScoredMemoryHit(
    val entry: MemoryEntry,
    val lexicalScore: Double,
)

/** 触发底层学习记忆护栏（例如非正式来源试图伪造 MASTERED_FACT）时抛出。 */
open class MemoryGuardrailException(message: String) : IllegalArgumentException(message)

/** 检测到敏感凭据（API Key / Bearer Token 等）试图写入本地记忆库时抛出。 */
class SensitiveMemoryException(message: String) : MemoryGuardrailException(message)
