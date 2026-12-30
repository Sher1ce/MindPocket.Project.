package cn.mindnook.mobile.data.memory

import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * MindNook 安卓端本地结构化学习记忆引擎。
 *
 * 核心护栏：
 * 1. **三模绝对隔离**：所有读写必须绑定 `profileMode`（`MOCK` / `DIRECT_LLM` / `BACKEND`）；
 * 2. **跨学科防串台**：按 `(profileMode, subjectId, slotKey)` 判定冲突覆盖，不同学科同名 `slotKey` 绝不互覆；
 * 3. **可撤销事务**：新增、冲突覆盖、软删除、归档与薄弱点消除均返回 [MemoryUndoToken]，调用 [restore] 一键回滚；
 * 4. **软硬边界**：仅正式评测来源（[MemorySource.isFormalEvidence]）且独立通过（`independent == true`）才允许
 *    调用 [resolveWeakPoint] 消除 `WEAK_POINT` 或写入 `MASTERED_FACT`；普通聊天/AI 抽取严禁伪造掌握；
 * 5. **0-LLM 确定性记录与幂等去重**：提供反向教学、每日复测、随堂自测直写 API，支持 `dedupeKey` 防止重复叠加计数；
 * 6. **安全过滤**：拒绝任何包含 `sk-...`、`Bearer ...`、`api_key` 的敏感凭据落库。
 */
class LocalMemoryEngine(
    private val store: MemoryBackingStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val _version = MutableStateFlow(0L)
    /** 每次写入/删除/恢复/置顶递增，便于第 3 阶段 Compose UI 轻量响应刷新。 */
    val version: StateFlow<Long> = _version.asStateFlow()

    /**
     * 写入或冲突覆盖一条记忆：
     * - 同 `profileMode + subjectId + slotKey` 自动冲突覆盖并在 [MemoryUndoToken] 中保存旧快照；
     * - 不同 `subjectId` 同名 `slotKey` 互不覆盖；
     * - 若提供 `dedupeKey` 且已存在，则幂等返回原条目而不叠加 `evidenceCount`。
     */
    fun upsert(
        entry: MemoryEntry,
        dedupeKey: String? = null,
    ): MemoryUpsertResult {
        val cleanContent = entry.content.trim()
        require(cleanContent.isNotEmpty()) { "记忆内容不能为空。" }

        val normalized = entry.copy(
            content = cleanContent,
            scopeId = normalizeOptional(entry.scopeId),
            subjectId = normalizeOptional(entry.subjectId),
            slotKey = normalizeOptional(entry.slotKey),
            evidenceCount = entry.evidenceCount.coerceAtLeast(1),
        )

        // 护栏 1：敏感凭据硬拦截
        MemorySecurityGuard.assertSafeForPersistence(normalized)

        // 护栏 2：软硬边界 — 非正式评测来源严禁伪造 MASTERED_FACT
        if (normalized.kind == MemoryKind.MASTERED_FACT && !normalized.source.isFormalEvidence) {
            throw MemoryGuardrailException(
                "仅正式评测来源（反向教学/每日复测/随堂自测）允许写入 MASTERED_FACT，禁止普通聊天或异步抽取伪造掌握结论。",
            )
        }

        val cleanDedupe = normalizeOptional(dedupeKey)
        if (cleanDedupe != null) {
            val deduplicatedEntry = store.findByDedupeKey(normalized.profileMode, cleanDedupe)
            if (deduplicatedEntry != null && !deduplicatedEntry.isDeleted) {
                return MemoryUpsertResult(
                    entry = deduplicatedEntry,
                    undoToken = null,
                    deduplicated = true,
                )
            }
        }

        val now = clock()
        val existingBySlot = normalized.slotKey?.let { slot ->
            store.findActiveBySlot(normalized.profileMode, normalized.subjectId, slot)
        }
        val existingById = if (existingBySlot == null && normalized.id.isNotBlank()) {
            store.findById(normalized.profileMode, normalized.id)?.takeIf { !it.isDeleted }
        } else {
            null
        }
        val existing = existingBySlot ?: existingById

        val result = if (existing != null) {
            val merged = existing.copy(
                scope = normalized.scope,
                scopeId = normalized.scopeId ?: existing.scopeId,
                subjectId = normalized.subjectId,
                slotKey = normalized.slotKey ?: existing.slotKey,
                tier = normalized.tier,
                kind = normalized.kind,
                content = normalized.content,
                source = normalized.source,
                pinned = existing.pinned || normalized.pinned,
                archived = normalized.archived,
                updatedAt = now,
                expiresAt = normalized.expiresAt,
                deletedAt = null,
                evidenceCount = existing.evidenceCount + normalized.evidenceCount,
            )
            store.saveEntry(merged)
            if (cleanDedupe != null) {
                store.recordDedupeKey(merged.profileMode, cleanDedupe, merged.id, now)
            }
            MemoryUpsertResult(
                entry = merged,
                undoToken = MemoryUndoToken(
                    action = MemoryUndoAction.OVERWRITE,
                    profileMode = merged.profileMode,
                    targetId = merged.id,
                    previousSnapshot = existing,
                    createdAt = now,
                ),
                deduplicated = false,
            )
        } else {
            val created = normalized.copy(
                id = normalized.id.ifBlank { UUID.randomUUID().toString() },
                createdAt = if (normalized.createdAt > 0L) normalized.createdAt else now,
                updatedAt = now,
                deletedAt = null,
            )
            store.saveEntry(created)
            if (cleanDedupe != null) {
                store.recordDedupeKey(created.profileMode, cleanDedupe, created.id, now)
            }
            MemoryUpsertResult(
                entry = created,
                undoToken = MemoryUndoToken(
                    action = MemoryUndoAction.CREATE,
                    profileMode = created.profileMode,
                    targetId = created.id,
                    previousSnapshot = null,
                    createdAt = now,
                ),
                deduplicated = false,
            )
        }

        bumpVersion()
        return result
    }

    /** 软删除指定记忆并立即从 FTS5 索引移除，返回可用于 [restore] 的撤销令牌。 */
    fun delete(
        id: String,
        profileMode: ConnectionMode = AppConfig.connectionMode,
    ): MemoryUndoToken? {
        val existing = store.findById(profileMode, id) ?: return null
        if (existing.isDeleted) return null
        val now = clock()
        store.saveEntry(existing.copy(deletedAt = now, updatedAt = now))
        bumpVersion()
        return MemoryUndoToken(
            action = MemoryUndoAction.DELETE,
            profileMode = profileMode,
            targetId = id,
            previousSnapshot = existing,
            createdAt = now,
        )
    }

    /** 归档或取消归档指定记忆；归档时立即从 FTS5 活跃索引移除。 */
    fun archive(
        id: String,
        archived: Boolean = true,
        profileMode: ConnectionMode = AppConfig.connectionMode,
    ): MemoryUndoToken? {
        val existing = store.findById(profileMode, id) ?: return null
        if (existing.isDeleted || existing.archived == archived) return null
        val now = clock()
        store.saveEntry(existing.copy(archived = archived, updatedAt = now))
        bumpVersion()
        return MemoryUndoToken(
            action = MemoryUndoAction.ARCHIVE,
            profileMode = profileMode,
            targetId = id,
            previousSnapshot = existing,
            createdAt = now,
        )
    }

    /** 切换置顶状态（置顶记忆将常驻系统提示词 CORE 区域）。 */
    fun togglePin(
        id: String,
        profileMode: ConnectionMode = AppConfig.connectionMode,
    ): MemoryEntry? {
        val existing = store.findById(profileMode, id) ?: return null
        if (existing.isDeleted) return null
        val updated = existing.copy(pinned = !existing.pinned, updatedAt = clock())
        store.saveEntry(updated)
        bumpVersion()
        return updated
    }

    /** 根据 [MemoryUndoToken] 一键撤销新增、覆盖、删除、归档或薄弱点消除，并同步 FTS5 索引。 */
    fun restore(token: MemoryUndoToken): Boolean {
        val now = clock()
        val restored = when (token.action) {
            MemoryUndoAction.CREATE -> {
                val current = store.findById(token.profileMode, token.targetId) ?: return false
                store.saveEntry(current.copy(deletedAt = now, updatedAt = now))
                store.deleteDedupeKeysForMemory(token.profileMode, token.targetId)
                true
            }
            MemoryUndoAction.OVERWRITE,
            MemoryUndoAction.DELETE,
            MemoryUndoAction.ARCHIVE,
            MemoryUndoAction.PIN_TOGGLE,
            -> {
                val snapshot = token.previousSnapshot ?: return false
                if (snapshot.profileMode != token.profileMode) return false
                store.saveEntry(snapshot)
                true
            }
            MemoryUndoAction.RESOLVE -> {
                token.previousSnapshot?.let { prevWeak ->
                    if (prevWeak.profileMode == token.profileMode) {
                        store.saveEntry(prevWeak)
                    }
                }
                val secondaryId = token.secondaryTargetId
                if (secondaryId != null) {
                    val secondaryPrev = token.secondaryPreviousSnapshot
                    if (secondaryPrev != null && secondaryPrev.profileMode == token.profileMode) {
                        store.saveEntry(secondaryPrev)
                    } else {
                        val currentMastered = store.findById(token.profileMode, secondaryId)
                        if (currentMastered != null) {
                            store.saveEntry(currentMastered.copy(deletedAt = now, updatedAt = now))
                            store.deleteDedupeKeysForMemory(token.profileMode, secondaryId)
                        }
                    }
                }
                true
            }
        }
        if (restored) {
            bumpVersion()
        }
        return restored
    }

    /** 按隔离命名空间与可选学科执行 2-gram / FTS5 检索。 */
    fun search(
        profileMode: ConnectionMode,
        query: String,
        subjectId: String? = null,
        includeArchived: Boolean = false,
        includeGlobalWhenSubjectSet: Boolean = false,
        limit: Int = 20,
    ): List<MemoryEntry> = store.searchEntries(
        profileMode = profileMode,
        query = query,
        subjectId = subjectId,
        includeGlobalWhenSubjectSet = includeGlobalWhenSubjectSet,
        includeArchived = includeArchived,
        limit = limit,
        nowMs = clock(),
    ).map { it.entry }

    /** 列出当前隔离模式下的记忆条目。 */
    fun list(
        profileMode: ConnectionMode,
        subjectId: String? = null,
        includeGlobalWhenSubjectSet: Boolean = false,
        tier: MemoryTier? = null,
        kind: MemoryKind? = null,
        includeArchived: Boolean = false,
    ): List<MemoryEntry> = store.listEntries(
        profileMode = profileMode,
        subjectId = subjectId,
        includeGlobalWhenSubjectSet = includeGlobalWhenSubjectSet,
        tier = tier,
        kind = kind,
        includeArchived = includeArchived,
        includeDeleted = false,
        nowMs = clock(),
    )

    /**
     * 软硬边界核心方法：消除薄弱点并写入已掌握事实。
     *
     * 强制约束：
     * - [source] 必须满足 `source.isFormalEvidence == true`（仅限 `REVERSE_TEACHING`、`DAILY_RETEST`、`SELF_QUIZ`）；
     * - [independent] 必须为 `true`（依赖提示或看答案不得消除薄弱点）；
     * - 任何普通聊天（`CHAT` / `LLM_EXTRACTED`）或用户口头自述都会被直接拒绝，绝不消除 `WEAK_POINT` 或伪造 `MASTERED_FACT`。
     */
    fun resolveWeakPoint(
        profileMode: ConnectionMode,
        subjectId: String,
        topicKey: String,
        source: MemorySource,
        independent: Boolean,
        masteredSummary: String? = null,
        dedupeKey: String? = null,
    ): ResolveWeakPointResult {
        if (!source.isFormalEvidence) {
            return ResolveWeakPointResult.Rejected(
                "仅正式评测来源（反向教学/每日复测/随堂自测）允许消除薄弱点，普通聊天或自述严禁自动消除。",
            )
        }
        if (!independent) {
            return ResolveWeakPointResult.Rejected(
                "依赖提示或非独立完成不能消除薄弱点，需无提示独立验证通过。",
            )
        }

        val cleanSubject = normalizeOptional(subjectId)
            ?: return ResolveWeakPointResult.Rejected("缺少学科标识 subjectId，无法定位薄弱点。")
        val topicSlug = MemoryTokenizer.normalizeSlug(topicKey, fallback = "topic")
        val cleanDedupe = normalizeOptional(dedupeKey)
        if (cleanDedupe != null) {
            val existingByDedupe = store.findByDedupeKey(profileMode, cleanDedupe)
            if (existingByDedupe != null && !existingByDedupe.isDeleted) {
                return ResolveWeakPointResult.Resolved(
                    archivedWeakPoint = null,
                    masteredFact = existingByDedupe,
                    undoToken = null,
                    deduplicated = true,
                )
            }
        }

        val now = clock()
        val weakSlot = weakPointSlotKey(topicSlug)
        val existingWeak = store.findActiveBySlot(profileMode, cleanSubject, weakSlot)
            ?: store.findActiveBySlot(profileMode, cleanSubject, topicKey.trim())

        val archivedWeak = existingWeak?.let { weak ->
            val archived = weak.copy(archived = true, updatedAt = now)
            store.saveEntry(archived)
            archived
        }

        val masteredSlot = masteredSlotKey(topicSlug)
        val prevMastered = store.findActiveBySlot(profileMode, cleanSubject, masteredSlot)
        val summaryText = masteredSummary?.trim()?.takeIf { it.isNotEmpty() }
            ?: "已通过${sourceLabel(source)}无提示独立验证掌握：$topicKey"

        val masteredEntry = if (prevMastered != null) {
            prevMastered.copy(
                content = summaryText,
                source = source,
                updatedAt = now,
                archived = false,
                deletedAt = null,
                evidenceCount = prevMastered.evidenceCount + 1,
            )
        } else {
            MemoryEntry(
                id = UUID.randomUUID().toString(),
                profileMode = profileMode,
                scope = MemoryScope.KNOWLEDGE_POINT,
                scopeId = topicKey.trim(),
                subjectId = cleanSubject,
                slotKey = masteredSlot,
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.MASTERED_FACT,
                content = summaryText,
                source = source,
                createdAt = now,
                updatedAt = now,
                evidenceCount = 1,
            )
        }

        store.saveEntry(masteredEntry)
        if (cleanDedupe != null) {
            store.recordDedupeKey(profileMode, cleanDedupe, masteredEntry.id, now)
        }
        bumpVersion()

        val undoToken = MemoryUndoToken(
            action = MemoryUndoAction.RESOLVE,
            profileMode = profileMode,
            targetId = existingWeak?.id ?: masteredEntry.id,
            previousSnapshot = existingWeak,
            secondaryTargetId = masteredEntry.id,
            secondaryPreviousSnapshot = prevMastered,
            createdAt = now,
        )
        return ResolveWeakPointResult.Resolved(
            archivedWeakPoint = archivedWeak,
            masteredFact = masteredEntry,
            undoToken = undoToken,
            deduplicated = false,
        )
    }

    /**
     * 0-LLM 确定性记录：反向教学评测结果（供第 3 阶段直接替换纯内存 `ReverseTeachingSessionStore`）。
     */
    fun recordReverseTeachingOutcome(
        profileMode: ConnectionMode,
        subjectId: String,
        topicKey: String,
        topicTitle: String,
        passedIndependently: Boolean,
        missingConcepts: List<String> = emptyList(),
        detectedMisconceptions: List<String> = emptyList(),
        summary: String = "",
        dedupeKey: String? = null,
    ): List<MemoryUpsertResult> {
        val cleanTitle = topicTitle.trim().ifEmpty { topicKey.trim() }
        val topicSlug = MemoryTokenizer.normalizeSlug(topicKey, fallback = "topic")

        if (passedIndependently && missingConcepts.isEmpty() && detectedMisconceptions.isEmpty()) {
            val masteredText = summary.trim().ifEmpty {
                "反向教学独立讲透「$cleanTitle」，核心概念与边界均已覆盖。"
            }
            return when (
                val resolved = resolveWeakPoint(
                    profileMode = profileMode,
                    subjectId = subjectId,
                    topicKey = topicKey,
                    source = MemorySource.REVERSE_TEACHING,
                    independent = true,
                    masteredSummary = masteredText,
                    dedupeKey = dedupeKey,
                )
            ) {
                is ResolveWeakPointResult.Resolved -> listOf(
                    MemoryUpsertResult(
                        entry = resolved.masteredFact,
                        undoToken = resolved.undoToken,
                        deduplicated = resolved.deduplicated,
                    ),
                )
                is ResolveWeakPointResult.Rejected -> emptyList()
            }
        }

        val results = mutableListOf<MemoryUpsertResult>()
        val weakContent = buildString {
            append("反向教学未独立讲透「$cleanTitle」")
            if (missingConcepts.isNotEmpty()) {
                append("，遗漏要点：${missingConcepts.joinToString("、")}")
            }
            if (summary.isNotBlank()) {
                append("（${summary.trim()}）")
            }
        }
        results += upsert(
            entry = MemoryEntry(
                profileMode = profileMode,
                scope = MemoryScope.KNOWLEDGE_POINT,
                scopeId = topicKey.trim(),
                subjectId = subjectId,
                slotKey = weakPointSlotKey(topicSlug),
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.WEAK_POINT,
                content = weakContent,
                source = MemorySource.REVERSE_TEACHING,
            ),
            dedupeKey = dedupeKey,
        )

        detectedMisconceptions
            .map { it.trim() }
            .filter { it.isNotEmpty() && !MemorySecurityGuard.containsSecret(it) }
            .forEachIndexed { idx, misconception ->
                val misSlug = MemoryTokenizer.normalizeSlug(misconception, fallback = "m$idx")
                results += upsert(
                    entry = MemoryEntry(
                        profileMode = profileMode,
                        scope = MemoryScope.KNOWLEDGE_POINT,
                        scopeId = topicKey.trim(),
                        subjectId = subjectId,
                        slotKey = "misconception:${topicSlug}_$misSlug",
                        tier = MemoryTier.SUBJECT,
                        kind = MemoryKind.MISCONCEPTION,
                        content = "「$cleanTitle」易错误区：$misconception",
                        source = MemorySource.REVERSE_TEACHING,
                    ),
                    dedupeKey = dedupeKey?.let { "$it:mis:$idx" },
                )
            }

        return results
    }

    /**
     * 0-LLM 确定性记录：每日延迟复测结果（供第 3 阶段直接替换纯内存 `DailyRetestMemoryStore`）。
     * - 仅当 `passed && !usedHint` 时消除对应薄弱点并记为已掌握；
     * - 依赖提示通过或未通过均保留/强化薄弱点，绝不误判为掌握。
     */
    fun recordDailyRetestOutcome(
        profileMode: ConnectionMode,
        subjectId: String,
        topicKey: String,
        topicTitle: String,
        passed: Boolean,
        usedHint: Boolean = false,
        errorNote: String? = null,
        dedupeKey: String? = null,
    ): List<MemoryUpsertResult> {
        val cleanTitle = topicTitle.trim().ifEmpty { topicKey.trim() }
        val topicSlug = MemoryTokenizer.normalizeSlug(topicKey, fallback = "topic")

        if (passed && !usedHint) {
            return when (
                val resolved = resolveWeakPoint(
                    profileMode = profileMode,
                    subjectId = subjectId,
                    topicKey = topicKey,
                    source = MemorySource.DAILY_RETEST,
                    independent = true,
                    masteredSummary = "每日复测无提示独立通过「$cleanTitle」。",
                    dedupeKey = dedupeKey,
                )
            ) {
                is ResolveWeakPointResult.Resolved -> listOf(
                    MemoryUpsertResult(
                        entry = resolved.masteredFact,
                        undoToken = resolved.undoToken,
                        deduplicated = resolved.deduplicated,
                    ),
                )
                is ResolveWeakPointResult.Rejected -> emptyList()
            }
        }

        val note = errorNote?.trim()?.takeIf { it.isNotEmpty() }
        val content = if (passed && usedHint) {
            buildString {
                append("每日复测依赖提示通过「$cleanTitle」，仍需无提示独立复测验证")
                if (note != null) append("（$note）")
            }
        } else {
            buildString {
                append("每日复测未通过「$cleanTitle」")
                if (note != null) append("：$note")
            }
        }

        return listOf(
            upsert(
                entry = MemoryEntry(
                    profileMode = profileMode,
                    scope = MemoryScope.KNOWLEDGE_POINT,
                    scopeId = topicKey.trim(),
                    subjectId = subjectId,
                    slotKey = weakPointSlotKey(topicSlug),
                    tier = MemoryTier.SUBJECT,
                    kind = MemoryKind.WEAK_POINT,
                    content = content,
                    source = MemorySource.DAILY_RETEST,
                ),
                dedupeKey = dedupeKey,
            ),
        )
    }

    /**
     * 0-LLM 确定性记录：随堂自测作答结果。
     * - 仅当 `correct && !usedHint && !usedAnswer` 时独立消除薄弱点并写入已掌握；
     * - 答错、看提示或看答案均写入/强化薄弱点。
     */
    fun recordQuizOutcome(
        profileMode: ConnectionMode,
        subjectId: String,
        topicKey: String,
        topicTitle: String,
        correct: Boolean,
        usedHint: Boolean = false,
        usedAnswer: Boolean = false,
        errorNote: String? = null,
        dedupeKey: String? = null,
    ): List<MemoryUpsertResult> {
        val cleanTitle = topicTitle.trim().ifEmpty { topicKey.trim() }
        val topicSlug = MemoryTokenizer.normalizeSlug(topicKey, fallback = "topic")

        if (correct && !usedHint && !usedAnswer) {
            return when (
                val resolved = resolveWeakPoint(
                    profileMode = profileMode,
                    subjectId = subjectId,
                    topicKey = topicKey,
                    source = MemorySource.SELF_QUIZ,
                    independent = true,
                    masteredSummary = "随堂自测无提示独立答对「$cleanTitle」。",
                    dedupeKey = dedupeKey,
                )
            ) {
                is ResolveWeakPointResult.Resolved -> listOf(
                    MemoryUpsertResult(
                        entry = resolved.masteredFact,
                        undoToken = resolved.undoToken,
                        deduplicated = resolved.deduplicated,
                    ),
                )
                is ResolveWeakPointResult.Rejected -> emptyList()
            }
        }

        val note = errorNote?.trim()?.takeIf { it.isNotEmpty() }
        val reason = when {
            !correct -> "随堂自测答错「$cleanTitle」"
            usedAnswer -> "随堂自测查看答案后完成「$cleanTitle」，尚未独立掌握"
            else -> "随堂自测借助提示答对「$cleanTitle」，需独立巩固"
        }
        val content = if (note != null) "$reason：$note" else reason

        return listOf(
            upsert(
                entry = MemoryEntry(
                    profileMode = profileMode,
                    scope = MemoryScope.KNOWLEDGE_POINT,
                    scopeId = topicKey.trim(),
                    subjectId = subjectId,
                    slotKey = weakPointSlotKey(topicSlug),
                    tier = MemoryTier.SUBJECT,
                    kind = MemoryKind.WEAK_POINT,
                    content = content,
                    source = MemorySource.SELF_QUIZ,
                ),
                dedupeKey = dedupeKey,
            ),
        )
    }

    /** 仅清空指定模式命名空间下的全部本地记忆，不影响其他模式。 */
    fun clearProfile(profileMode: ConnectionMode) {
        store.clearProfile(profileMode)
        bumpVersion()
    }

    private fun bumpVersion() {
        _version.update { it + 1L }
    }

    private fun normalizeOptional(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

    private fun sourceLabel(source: MemorySource): String = when (source) {
        MemorySource.REVERSE_TEACHING -> "反向教学"
        MemorySource.DAILY_RETEST -> "每日复测"
        MemorySource.SELF_QUIZ -> "随堂自测"
        MemorySource.CHAT -> "对话"
        MemorySource.USER_MANUAL -> "手动记录"
        MemorySource.LLM_EXTRACTED -> "异步提炼"
    }

    companion object {
        fun weakPointSlotKey(topicSlug: String): String =
            "weak_point:${MemoryTokenizer.normalizeSlug(topicSlug, fallback = "topic")}"

        fun masteredSlotKey(topicSlug: String): String =
            "mastered:${MemoryTokenizer.normalizeSlug(topicSlug, fallback = "topic")}"
    }
}
