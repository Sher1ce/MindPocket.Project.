package cn.mindnook.mobile.data.memory

import cn.mindnook.mobile.data.ConnectionMode
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * 本地记忆库底层存储抽象接口：
 * - 生产环境（Android）：[LocalMemoryDatabase]（原生 `SQLiteOpenHelper + FTS5 + 2-gram`）；
 * - 纯 JVM 单元测试：[InMemoryMemoryStore]（保持与 SQLite 完全一致的命名空间隔离、索引同步与安全过滤语义）。
 */
interface MemoryBackingStore {
    fun findById(profileMode: ConnectionMode, id: String): MemoryEntry?

    fun findActiveBySlot(
        profileMode: ConnectionMode,
        subjectId: String?,
        slotKey: String,
    ): MemoryEntry?

    fun findByDedupeKey(profileMode: ConnectionMode, dedupeKey: String): MemoryEntry?

    fun recordDedupeKey(
        profileMode: ConnectionMode,
        dedupeKey: String,
        memoryId: String,
        nowMs: Long,
    )

    fun deleteDedupeKeysForMemory(profileMode: ConnectionMode, memoryId: String)

    /**
     * 原子写入/更新条目并同步更新 FTS5 2-gram 索引：
     * - 写入前强制执行 [MemorySecurityGuard.assertSafeForPersistence]；
     * - 若 `deletedAt != null || archived`，立即从 FTS 活跃索引中移除，绝不“删了又复活”。
     */
    fun saveEntry(entry: MemoryEntry)

    fun listEntries(
        profileMode: ConnectionMode,
        subjectId: String? = null,
        includeGlobalWhenSubjectSet: Boolean = false,
        tier: MemoryTier? = null,
        kind: MemoryKind? = null,
        includeArchived: Boolean = false,
        includeDeleted: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): List<MemoryEntry>

    fun searchEntries(
        profileMode: ConnectionMode,
        query: String,
        subjectId: String? = null,
        includeGlobalWhenSubjectSet: Boolean = false,
        includeArchived: Boolean = false,
        limit: Int = 20,
        nowMs: Long = System.currentTimeMillis(),
    ): List<ScoredMemoryHit>

    fun clearProfile(profileMode: ConnectionMode)
}

/**
 * 纯 JVM 可测内存实现（供 `testDebugUnitTest` 及无 Android Context 的轻量模式使用）：
 * 完整镜像 [LocalMemoryDatabase] 的三模隔离、2-gram 倒排索引同步删除与敏感凭据拦截行为。
 */
class InMemoryMemoryStore : MemoryBackingStore {

    private data class EntryKey(val profileMode: ConnectionMode, val id: String)
    private data class DedupeKey(val profileMode: ConnectionMode, val dedupeKey: String)
    private data class FtsIndexDoc(
        val profileMode: ConnectionMode,
        val subjectId: String?,
        val contentTokens: Set<String>,
        val slotTokens: Set<String>,
    )

    private val lock = ReentrantReadWriteLock()
    private val entries = LinkedHashMap<EntryKey, MemoryEntry>()
    private val activeFtsIndex = LinkedHashMap<EntryKey, FtsIndexDoc>()
    private val dedupeKeys = LinkedHashMap<DedupeKey, String>()

    override fun findById(profileMode: ConnectionMode, id: String): MemoryEntry? = lock.read {
        entries[EntryKey(profileMode, id)]
    }

    override fun findActiveBySlot(
        profileMode: ConnectionMode,
        subjectId: String?,
        slotKey: String,
    ): MemoryEntry? = lock.read {
        val normSubject = normalizeOptional(subjectId)
        val normSlot = normalizeOptional(slotKey) ?: return@read null
        entries.values.firstOrNull { entry ->
            entry.profileMode == profileMode &&
                !entry.isDeleted &&
                !entry.archived &&
                normalizeOptional(entry.subjectId) == normSubject &&
                normalizeOptional(entry.slotKey) == normSlot
        }
    }

    override fun findByDedupeKey(profileMode: ConnectionMode, dedupeKey: String): MemoryEntry? = lock.read {
        val memoryId = dedupeKeys[DedupeKey(profileMode, dedupeKey)] ?: return@read null
        entries[EntryKey(profileMode, memoryId)]
    }

    override fun recordDedupeKey(
        profileMode: ConnectionMode,
        dedupeKey: String,
        memoryId: String,
        nowMs: Long,
    ) = lock.write {
        dedupeKeys[DedupeKey(profileMode, dedupeKey)] = memoryId
    }

    override fun deleteDedupeKeysForMemory(profileMode: ConnectionMode, memoryId: String) = lock.write {
        val iterator = dedupeKeys.entries.iterator()
        while (iterator.hasNext()) {
            val (key, value) = iterator.next()
            if (key.profileMode == profileMode && value == memoryId) {
                iterator.remove()
            }
        }
    }

    override fun saveEntry(entry: MemoryEntry) {
        MemorySecurityGuard.assertSafeForPersistence(entry)
        val normalized = entry.copy(
            scopeId = normalizeOptional(entry.scopeId),
            subjectId = normalizeOptional(entry.subjectId),
            slotKey = normalizeOptional(entry.slotKey),
        )
        lock.write {
            val key = EntryKey(normalized.profileMode, normalized.id)
            entries[key] = normalized
            if (normalized.isDeleted || normalized.archived) {
                // 软删除或归档立即从活跃 FTS 索引中移除
                activeFtsIndex.remove(key)
            } else {
                activeFtsIndex[key] = FtsIndexDoc(
                    profileMode = normalized.profileMode,
                    subjectId = normalized.subjectId,
                    contentTokens = MemoryTokenizer.tokenize(normalized.content).toSet(),
                    slotTokens = MemoryTokenizer.tokenize(normalized.slotKey).toSet(),
                )
            }
        }
    }

    override fun listEntries(
        profileMode: ConnectionMode,
        subjectId: String?,
        includeGlobalWhenSubjectSet: Boolean,
        tier: MemoryTier?,
        kind: MemoryKind?,
        includeArchived: Boolean,
        includeDeleted: Boolean,
        nowMs: Long,
    ): List<MemoryEntry> = lock.read {
        val normSubject = normalizeOptional(subjectId)
        entries.values
            .asSequence()
            .filter { it.profileMode == profileMode }
            .filter { includeDeleted || !it.isDeleted }
            .filter { includeArchived || !it.archived }
            .filter { includeDeleted || !it.isExpired(nowMs) }
            .filter { matchesSubjectFilter(it, normSubject, includeGlobalWhenSubjectSet) }
            .filter { tier == null || it.tier == tier }
            .filter { kind == null || it.kind == kind }
            .sortedWith(compareByDescending<MemoryEntry> { it.pinned }.thenByDescending { it.updatedAt })
            .toList()
    }

    override fun searchEntries(
        profileMode: ConnectionMode,
        query: String,
        subjectId: String?,
        includeGlobalWhenSubjectSet: Boolean,
        includeArchived: Boolean,
        limit: Int,
        nowMs: Long,
    ): List<ScoredMemoryHit> = lock.read {
        val normSubject = normalizeOptional(subjectId)
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) {
            return@read listEntries(
                profileMode = profileMode,
                subjectId = normSubject,
                includeGlobalWhenSubjectSet = includeGlobalWhenSubjectSet,
                includeArchived = includeArchived,
                includeDeleted = false,
                nowMs = nowMs,
            ).take(limit).map { ScoredMemoryHit(it, lexicalScore = 1.0) }
        }

        val candidates: Sequence<MemoryEntry> = if (includeArchived) {
            entries.values.asSequence().filter {
                it.profileMode == profileMode && !it.isDeleted && !it.isExpired(nowMs)
            }
        } else {
            // 活跃检索只扫描 activeFtsIndex，确保已删除/已归档条目物理不可见
            activeFtsIndex.keys.asSequence()
                .filter { it.profileMode == profileMode }
                .mapNotNull { entries[it] }
                .filter { !it.isDeleted && !it.archived && !it.isExpired(nowMs) }
        }

        candidates
            .filter { matchesSubjectFilter(it, normSubject, includeGlobalWhenSubjectSet) }
            .mapNotNull { entry ->
                val score = MemoryTokenizer.scoreQueryMatch(trimmedQuery, entry.content, entry.slotKey)
                if (score > 0.0) ScoredMemoryHit(entry, score) else null
            }
            .sortedWith(
                compareByDescending<ScoredMemoryHit> { it.lexicalScore }
                    .thenByDescending { it.entry.pinned }
                    .thenByDescending { it.entry.updatedAt },
            )
            .take(limit)
            .toList()
    }

    override fun clearProfile(profileMode: ConnectionMode) {
        lock.write {
            entries.keys.removeAll { it.profileMode == profileMode }
            activeFtsIndex.keys.removeAll { it.profileMode == profileMode }
            dedupeKeys.keys.removeAll { it.profileMode == profileMode }
        }
    }

    /** 仅供单测断言活跃 FTS 索引中确实已移除指定条目。 */
    internal fun isIndexedInActiveFts(profileMode: ConnectionMode, id: String): Boolean = lock.read {
        activeFtsIndex.containsKey(EntryKey(profileMode, id))
    }

    private fun matchesSubjectFilter(
        entry: MemoryEntry,
        normSubject: String?,
        includeGlobalWhenSubjectSet: Boolean,
    ): Boolean {
        if (normSubject == null) return true
        val entrySubject = normalizeOptional(entry.subjectId)
        if (entrySubject == normSubject) return true
        return includeGlobalWhenSubjectSet && entrySubject == null && entry.scope == MemoryScope.GLOBAL
    }

    private fun normalizeOptional(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }
}
