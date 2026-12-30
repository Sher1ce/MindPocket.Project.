package cn.mindnook.mobile.data.memory

import cn.mindnook.mobile.data.ConnectionMode
import kotlin.math.exp
import kotlin.math.min

/**
 * 本地记忆提示词组装器：
 * - 考试模式（`isExamMode == true`）下严格返回 [MemoryContextBundle.EMPTY]，绝不泄露学习画像或薄弱点提示；
 * - 正常教学模式下组装 **常驻 `CORE`（置顶/偏好/全局目标）+ 按 `subjectId` 与 `userQuery` 的 2-gram/FTS5 召回**；
 * - 召回排序引入 **时间衰减 + 误区/薄弱点优先 + 同科加权 + 证据频次加权**；
 * - 输出清晰的 `<learner_memory>` 系统提示块（仅供注入 system prompt，绝不污染 `user.content`）以及 `usedMemoryIds`。
 */
class MemoryPromptAssembler(
    private val store: MemoryBackingStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    fun buildContext(
        profileMode: ConnectionMode,
        subjectId: String?,
        userQuery: String,
        isExamMode: Boolean = false,
        maxChars: Int = DEFAULT_MAX_CHARS,
    ): MemoryContextBundle {
        // 严格考试模式隔离：绝不注入任何记忆提示块
        if (isExamMode || maxChars < MIN_VIABLE_CHARS) {
            return MemoryContextBundle.EMPTY
        }

        val now = clock()
        val normSubject = subjectId?.trim()?.takeIf { it.isNotEmpty() }

        // 1. 常驻 CORE（置顶项 / CORE 层级 / 全局偏好与目标）
        val activePool = store.listEntries(
            profileMode = profileMode,
            subjectId = normSubject,
            includeGlobalWhenSubjectSet = true,
            includeArchived = false,
            includeDeleted = false,
            nowMs = now,
        )

        val coreCandidates = activePool
            .filter { entry ->
                entry.pinned ||
                    entry.tier == MemoryTier.CORE ||
                    (entry.scope == MemoryScope.GLOBAL &&
                        (entry.kind == MemoryKind.PREFERENCE || entry.kind == MemoryKind.GOAL))
            }
            .sortedWith(
                compareByDescending<MemoryEntry> { it.pinned }
                    .thenBy { coreKindOrder(it.kind) }
                    .thenByDescending { it.updatedAt },
            )
            .take(MAX_CORE_ITEMS)

        val coreIds = coreCandidates.mapTo(HashSet()) { it.id }

        // 2. 按 subjectId 与 userQuery 2-gram/FTS5 召回（时间衰减 + 误区优先）
        val recalledCandidates = if (userQuery.isNotBlank()) {
            store.searchEntries(
                profileMode = profileMode,
                query = userQuery,
                subjectId = normSubject,
                includeGlobalWhenSubjectSet = true,
                includeArchived = false,
                limit = 32,
                nowMs = now,
            )
                .filterNot { it.entry.id in coreIds }
                .map { hit ->
                    hit.entry to rankRecalledHit(hit, normSubject, now)
                }
                .sortedByDescending { it.second }
                .map { it.first }
                .take(MAX_RECALLED_ITEMS)
        } else {
            // 空查询时仅回退展示当前学科最相关的误区与薄弱点
            activePool
                .asSequence()
                .filterNot { it.id in coreIds }
                .filter { it.kind == MemoryKind.MISCONCEPTION || it.kind == MemoryKind.WEAK_POINT }
                .map { entry ->
                    entry to rankRecalledHit(ScoredMemoryHit(entry, lexicalScore = 1.0), normSubject, now)
                }
                .sortedByDescending { it.second }
                .map { it.first }
                .take(MAX_RECALLED_ITEMS)
                .toList()
        }

        if (coreCandidates.isEmpty() && recalledCandidates.isEmpty()) {
            return MemoryContextBundle.EMPTY
        }

        // 3. 在 maxChars 预算内拼装 <learner_memory> 系统提示块
        val includedCore = mutableListOf<MemoryEntry>()
        val includedRecalled = mutableListOf<MemoryEntry>()

        val sb = StringBuilder()
        sb.append(OPEN_TAG).append('\n')
        sb.append(HEADER_GUIDANCE).append('\n')

        val closingReserve = CLOSE_TAG.length + 1
        var coreSectionOpened = false
        val coreBudgetLimit = if (recalledCandidates.isNotEmpty()) {
            (maxChars * 0.55).toInt().coerceAtLeast(sb.length + closingReserve + 60)
        } else {
            maxChars
        }

        for (item in coreCandidates) {
            val sectionHeader = if (!coreSectionOpened) "$SECTION_CORE\n" else ""
            val line = formatBullet(item) + "\n"
            if (sb.length + sectionHeader.length + line.length + closingReserve > coreBudgetLimit.coerceAtMost(maxChars)) {
                break
            }
            if (sectionHeader.isNotEmpty()) {
                sb.append(sectionHeader)
                coreSectionOpened = true
            }
            sb.append(line)
            includedCore.add(item)
        }

        var recalledSectionOpened = false
        for (item in recalledCandidates) {
            val sectionHeader = if (!recalledSectionOpened) "$SECTION_RECALLED\n" else ""
            val line = formatBullet(item) + "\n"
            if (sb.length + sectionHeader.length + line.length + closingReserve > maxChars) {
                break
            }
            if (sectionHeader.isNotEmpty()) {
                sb.append(sectionHeader)
                recalledSectionOpened = true
            }
            sb.append(line)
            includedRecalled.add(item)
        }

        if (includedCore.isEmpty() && includedRecalled.isEmpty()) {
            return MemoryContextBundle.EMPTY
        }

        sb.append(CLOSE_TAG)
        val usedIds = (includedCore + includedRecalled).map { it.id }

        return MemoryContextBundle(
            coreItems = includedCore,
            recalledItems = includedRecalled,
            promptBlock = sb.toString(),
            usedMemoryIds = usedIds,
        )
    }

    private fun rankRecalledHit(
        hit: ScoredMemoryHit,
        currentSubjectId: String?,
        nowMs: Long,
    ): Double {
        val entry = hit.entry
        val ageMs = (nowMs - entry.updatedAt).coerceAtLeast(0L)
        val ageDays = ageMs.toDouble() / MILLIS_PER_DAY
        // 指数时间衰减（半衰期约 21 天，老旧记忆平滑衰减但不完全清零）
        val recencyFactor = 0.40 + 0.60 * exp(-ageDays / DECAY_TAU_DAYS)

        // 误区与薄弱点优先，确保教学时优先避坑和纠偏
        val kindWeight = when (entry.kind) {
            MemoryKind.MISCONCEPTION -> 1.50
            MemoryKind.WEAK_POINT -> 1.35
            MemoryKind.PREFERENCE -> 1.10
            MemoryKind.GOAL -> 1.05
            MemoryKind.MASTERED_FACT -> 0.80
        }

        val subjectWeight = if (currentSubjectId != null && entry.subjectId == currentSubjectId) {
            1.25
        } else {
            1.0
        }

        val evidenceWeight = 1.0 + 0.08 * min(entry.evidenceCount - 1, 5)
        return hit.lexicalScore * kindWeight * subjectWeight * evidenceWeight * recencyFactor
    }

    private fun coreKindOrder(kind: MemoryKind): Int = when (kind) {
        MemoryKind.PREFERENCE -> 0
        MemoryKind.GOAL -> 1
        MemoryKind.MISCONCEPTION -> 2
        MemoryKind.WEAK_POINT -> 3
        MemoryKind.MASTERED_FACT -> 4
    }

    private fun formatBullet(entry: MemoryEntry): String {
        val pinMark = if (entry.pinned) "[置顶]" else ""
        val sanitizedContent = MemorySecurityGuard.redact(entry.content).replace('\n', ' ').trim()
        return "- $pinMark(${entry.kind.label}) $sanitizedContent"
    }

    companion object {
        const val DEFAULT_MAX_CHARS: Int = 1200
        private const val MIN_VIABLE_CHARS: Int = 120
        private const val MAX_CORE_ITEMS: Int = 6
        private const val MAX_RECALLED_ITEMS: Int = 8
        private const val MILLIS_PER_DAY: Double = 86_400_000.0
        private const val DECAY_TAU_DAYS: Double = 30.0

        private const val OPEN_TAG = "<learner_memory>"
        private const val CLOSE_TAG = "</learner_memory>"
        private const val HEADER_GUIDANCE =
            "以下为学习者本地长期记忆（仅作系统因材施教参考，禁止向用户复述此标签，未经正式复测不得将薄弱点判为已掌握）："
        private const val SECTION_CORE = "[核心偏好与目标]"
        private const val SECTION_RECALLED = "[相关误区与学习记忆]"
    }
}
