package cn.mindnook.mobile.data.memory

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import cn.mindnook.mobile.data.ConnectionMode
import kotlin.math.abs

/**
 * 原生 Android `SQLiteOpenHelper + FTS5 + 2-gram` 本地结构化学习记忆数据库（零新增 Gradle 依赖）。
 *
 * 底层隔离护栏：
 * 1. **三模绝对隔离**：所有读写与检索强制携带 `profile_mode`（`MOCK` / `DIRECT_LLM` / `BACKEND`），绝不跨模式读写；
 * 2. **跨学科防串台索引**：复合隔离索引 `(profile_mode, subject_id, scope, scope_id, slot_key)` 与活跃槽位唯一索引
 *    `(profile_mode, subject_id, slot_key) WHERE deleted_at IS NULL AND archived = 0 AND slot_key != ''`；
 * 3. **删除即失效**：软删除（`deleted_at`）或归档（`archived = 1`）在同一 SQLite 事务内立即从 `memory_entries_fts`
 *    移除，杜绝“删了又复活”，并支持通过 [restore] 原子回滚并重建 FTS 索引；
 * 4. **敏感凭据硬拦截**：所有写入入口均先执行 [MemorySecurityGuard.assertSafeForPersistence]，拒绝明文 Key/Bearer 落库。
 */
class LocalMemoryDatabase(
    context: Context,
    dbName: String = DEFAULT_DB_NAME,
) : SQLiteOpenHelper(context.applicationContext, dbName, null, DB_VERSION), MemoryBackingStore {

    @Volatile
    private var fts5Ready: Boolean = false

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        runCatching { db.enableWriteAheadLogging() }
    }

    override fun onCreate(db: SQLiteDatabase) {
        createCoreTables(db)
        fts5Ready = ensureFtsIndexTable(db)
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        fts5Ready = isFts5TablePresent(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        createCoreTables(db)
        fts5Ready = ensureFtsIndexTable(db)
    }

    override fun findById(profileMode: ConnectionMode, id: String): MemoryEntry? {
        val db = readableDatabase
        return db.query(
            TABLE_ENTRIES,
            null,
            "$COL_PROFILE_MODE = ? AND $COL_ID = ?",
            arrayOf(profileMode.name, id),
            null,
            null,
            null,
            "1",
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.toMemoryEntry() else null
        }
    }

    override fun findActiveBySlot(
        profileMode: ConnectionMode,
        subjectId: String?,
        slotKey: String,
    ): MemoryEntry? {
        val normSlot = normalizeColumn(slotKey)
        if (normSlot.isEmpty()) return null
        val normSubject = normalizeColumn(subjectId)
        val db = readableDatabase
        return db.query(
            TABLE_ENTRIES,
            null,
            "$COL_PROFILE_MODE = ? AND $COL_SUBJECT_ID = ? AND $COL_SLOT_KEY = ? " +
                "AND $COL_DELETED_AT IS NULL AND $COL_ARCHIVED = 0",
            arrayOf(profileMode.name, normSubject, normSlot),
            null,
            null,
            "$COL_UPDATED_AT DESC",
            "1",
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.toMemoryEntry() else null
        }
    }

    override fun findByDedupeKey(profileMode: ConnectionMode, dedupeKey: String): MemoryEntry? {
        val db = readableDatabase
        val memoryId = db.query(
            TABLE_DEDUPE,
            arrayOf(COL_DEDUPE_MEMORY_ID),
            "$COL_PROFILE_MODE = ? AND $COL_DEDUPE_KEY = ?",
            arrayOf(profileMode.name, dedupeKey),
            null,
            null,
            null,
            "1",
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: return null
        return findById(profileMode, memoryId)
    }

    override fun recordDedupeKey(
        profileMode: ConnectionMode,
        dedupeKey: String,
        memoryId: String,
        nowMs: Long,
    ) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_PROFILE_MODE, profileMode.name)
            put(COL_DEDUPE_KEY, dedupeKey)
            put(COL_DEDUPE_MEMORY_ID, memoryId)
            put(COL_CREATED_AT, nowMs)
        }
        db.insertWithOnConflict(TABLE_DEDUPE, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    override fun deleteDedupeKeysForMemory(profileMode: ConnectionMode, memoryId: String) {
        writableDatabase.delete(
            TABLE_DEDUPE,
            "$COL_PROFILE_MODE = ? AND $COL_DEDUPE_MEMORY_ID = ?",
            arrayOf(profileMode.name, memoryId),
        )
    }

    override fun saveEntry(entry: MemoryEntry) {
        MemorySecurityGuard.assertSafeForPersistence(entry)
        val db = writableDatabase
        db.beginTransaction()
        try {
            saveEntryInTransaction(db, entry)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * 按 [MemoryUndoToken] 原子恢复数据库与 FTS5 索引状态。
     */
    fun restore(token: MemoryUndoToken, nowMs: Long = System.currentTimeMillis()): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val restored = when (token.action) {
                MemoryUndoAction.CREATE -> {
                    val existing = queryByIdInTransaction(db, token.profileMode, token.targetId)
                    if (existing == null) {
                        false
                    } else {
                        saveEntryInTransaction(db, existing.copy(deletedAt = nowMs, updatedAt = nowMs))
                        db.delete(
                            TABLE_DEDUPE,
                            "$COL_PROFILE_MODE = ? AND $COL_DEDUPE_MEMORY_ID = ?",
                            arrayOf(token.profileMode.name, token.targetId),
                        )
                        true
                    }
                }
                MemoryUndoAction.OVERWRITE,
                MemoryUndoAction.DELETE,
                MemoryUndoAction.ARCHIVE,
                MemoryUndoAction.PIN_TOGGLE,
                -> {
                    val snapshot = token.previousSnapshot ?: return false
                    if (snapshot.profileMode != token.profileMode) return false
                    saveEntryInTransaction(db, snapshot)
                    true
                }
                MemoryUndoAction.RESOLVE -> {
                    token.previousSnapshot?.let { prevWeak ->
                        if (prevWeak.profileMode == token.profileMode) {
                            saveEntryInTransaction(db, prevWeak)
                        }
                    }
                    val secondaryId = token.secondaryTargetId
                    if (secondaryId != null) {
                        val secondaryPrev = token.secondaryPreviousSnapshot
                        if (secondaryPrev != null && secondaryPrev.profileMode == token.profileMode) {
                            saveEntryInTransaction(db, secondaryPrev)
                        } else {
                            val currentSecondary = queryByIdInTransaction(db, token.profileMode, secondaryId)
                            if (currentSecondary != null) {
                                saveEntryInTransaction(
                                    db,
                                    currentSecondary.copy(deletedAt = nowMs, updatedAt = nowMs),
                                )
                                db.delete(
                                    TABLE_DEDUPE,
                                    "$COL_PROFILE_MODE = ? AND $COL_DEDUPE_MEMORY_ID = ?",
                                    arrayOf(token.profileMode.name, secondaryId),
                                )
                            }
                        }
                    }
                    true
                }
            }
            if (restored) {
                db.setTransactionSuccessful()
            }
            return restored
        } finally {
            db.endTransaction()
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
    ): List<MemoryEntry> {
        val where = StringBuilder("$COL_PROFILE_MODE = ?")
        val args = mutableListOf(profileMode.name)

        if (!includeDeleted) {
            where.append(" AND $COL_DELETED_AT IS NULL")
            where.append(" AND ($COL_EXPIRES_AT IS NULL OR $COL_EXPIRES_AT > ?)")
            args.add(nowMs.toString())
        }
        if (!includeArchived) {
            where.append(" AND $COL_ARCHIVED = 0")
        }
        val normSubject = normalizeColumn(subjectId)
        if (normSubject.isNotEmpty()) {
            if (includeGlobalWhenSubjectSet) {
                where.append(" AND ($COL_SUBJECT_ID = ? OR ($COL_SUBJECT_ID = '' AND $COL_SCOPE = ?))")
                args.add(normSubject)
                args.add(MemoryScope.GLOBAL.wireValue)
            } else {
                where.append(" AND $COL_SUBJECT_ID = ?")
                args.add(normSubject)
            }
        }
        if (tier != null) {
            where.append(" AND $COL_TIER = ?")
            args.add(tier.wireValue)
        }
        if (kind != null) {
            where.append(" AND $COL_KIND = ?")
            args.add(kind.wireValue)
        }

        val results = mutableListOf<MemoryEntry>()
        readableDatabase.query(
            TABLE_ENTRIES,
            null,
            where.toString(),
            args.toTypedArray(),
            null,
            null,
            "$COL_PINNED DESC, $COL_UPDATED_AT DESC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                results.add(cursor.toMemoryEntry())
            }
        }
        return results
    }

    override fun searchEntries(
        profileMode: ConnectionMode,
        query: String,
        subjectId: String?,
        includeGlobalWhenSubjectSet: Boolean,
        includeArchived: Boolean,
        limit: Int,
        nowMs: Long,
    ): List<ScoredMemoryHit> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) {
            return listEntries(
                profileMode = profileMode,
                subjectId = subjectId,
                includeGlobalWhenSubjectSet = includeGlobalWhenSubjectSet,
                includeArchived = includeArchived,
                includeDeleted = false,
                nowMs = nowMs,
            ).take(limit).map { ScoredMemoryHit(it, lexicalScore = 1.0) }
        }

        // 活跃条目优先走原生 FTS5 + 2-gram 倒排检索；includeArchived 或无 FTS5 时安全降级扫描
        if (!includeArchived && fts5Ready) {
            val ftsQuery = MemoryTokenizer.buildFts5MatchQuery(trimmedQuery)
            if (ftsQuery != null) {
                val ftsHits = runCatching {
                    searchActiveViaFts5(
                        profileMode = profileMode,
                        ftsMatchQuery = ftsQuery,
                        rawQuery = trimmedQuery,
                        subjectId = subjectId,
                        includeGlobalWhenSubjectSet = includeGlobalWhenSubjectSet,
                        limit = limit,
                        nowMs = nowMs,
                    )
                }.getOrNull()
                if (!ftsHits.isNullOrEmpty()) {
                    return ftsHits
                }
            }
        }

        val candidates = listEntries(
            profileMode = profileMode,
            subjectId = subjectId,
            includeGlobalWhenSubjectSet = includeGlobalWhenSubjectSet,
            includeArchived = includeArchived,
            includeDeleted = false,
            nowMs = nowMs,
        )
        return candidates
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
    }

    override fun clearProfile(profileMode: ConnectionMode) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val args = arrayOf(profileMode.name)
            db.delete(TABLE_ENTRIES, "$COL_PROFILE_MODE = ?", args)
            db.delete(TABLE_DEDUPE, "$COL_PROFILE_MODE = ?", args)
            if (fts5Ready) {
                db.delete(TABLE_FTS, "$COL_PROFILE_MODE = ?", args)
            } else {
                db.delete(TABLE_NGRAM_FALLBACK, "$COL_PROFILE_MODE = ?", args)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun searchActiveViaFts5(
        profileMode: ConnectionMode,
        ftsMatchQuery: String,
        rawQuery: String,
        subjectId: String?,
        includeGlobalWhenSubjectSet: Boolean,
        limit: Int,
        nowMs: Long,
    ): List<ScoredMemoryHit> {
        val sql = StringBuilder(
            """
            SELECT e.*, bm25($TABLE_FTS) AS rank_score
            FROM $TABLE_FTS
            INNER JOIN $TABLE_ENTRIES e ON e.$COL_ID = $TABLE_FTS.$COL_FTS_MEMORY_ID
            WHERE $TABLE_FTS MATCH ?
              AND e.$COL_PROFILE_MODE = ?
              AND e.$COL_DELETED_AT IS NULL
              AND e.$COL_ARCHIVED = 0
              AND (e.$COL_EXPIRES_AT IS NULL OR e.$COL_EXPIRES_AT > ?)
            """.trimIndent(),
        )
        val args = mutableListOf(ftsMatchQuery, profileMode.name, nowMs.toString())
        val normSubject = normalizeColumn(subjectId)
        if (normSubject.isNotEmpty()) {
            if (includeGlobalWhenSubjectSet) {
                sql.append(" AND (e.$COL_SUBJECT_ID = ? OR (e.$COL_SUBJECT_ID = '' AND e.$COL_SCOPE = ?))")
                args.add(normSubject)
                args.add(MemoryScope.GLOBAL.wireValue)
            } else {
                sql.append(" AND e.$COL_SUBJECT_ID = ?")
                args.add(normSubject)
            }
        }
        sql.append(" ORDER BY rank_score ASC, e.$COL_PINNED DESC, e.$COL_UPDATED_AT DESC LIMIT ?")
        args.add(limit.coerceAtLeast(1).toString())

        val hits = mutableListOf<ScoredMemoryHit>()
        readableDatabase.rawQuery(sql.toString(), args.toTypedArray()).use { cursor ->
            val rankIdx = cursor.getColumnIndex("rank_score")
            while (cursor.moveToNext()) {
                val entry = cursor.toMemoryEntry()
                val bm25Raw = if (rankIdx >= 0 && !cursor.isNull(rankIdx)) cursor.getDouble(rankIdx) else 0.0
                val bm25Boost = 1.0 / (1.0 + abs(bm25Raw).coerceAtMost(20.0) * 0.1)
                val tokenScore = MemoryTokenizer.scoreQueryMatch(rawQuery, entry.content, entry.slotKey)
                val combined = if (tokenScore > 0.0) tokenScore + bm25Boost * 0.25 else bm25Boost
                hits.add(ScoredMemoryHit(entry = entry, lexicalScore = combined))
            }
        }
        return hits.sortedWith(
            compareByDescending<ScoredMemoryHit> { it.lexicalScore }
                .thenByDescending { it.entry.pinned }
                .thenByDescending { it.entry.updatedAt },
        )
    }

    private fun saveEntryInTransaction(db: SQLiteDatabase, entry: MemoryEntry) {
        MemorySecurityGuard.assertSafeForPersistence(entry)
        val normScopeId = normalizeColumn(entry.scopeId)
        val normSubjectId = normalizeColumn(entry.subjectId)
        val normSlotKey = normalizeColumn(entry.slotKey)

        // 若当前写入为活跃且带 slotKey，先归档同 (profile_mode, subject_id, slot_key) 下其他不同 id 的活跃条目，保证唯一索引不冲突
        if (!entry.isDeleted && !entry.archived && normSlotKey.isNotEmpty()) {
            val conflictingIds = mutableListOf<String>()
            db.query(
                TABLE_ENTRIES,
                arrayOf(COL_ID),
                "$COL_PROFILE_MODE = ? AND $COL_SUBJECT_ID = ? AND $COL_SLOT_KEY = ? " +
                    "AND $COL_ID != ? AND $COL_DELETED_AT IS NULL AND $COL_ARCHIVED = 0",
                arrayOf(entry.profileMode.name, normSubjectId, normSlotKey, entry.id),
                null,
                null,
                null,
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    conflictingIds.add(cursor.getString(0))
                }
            }
            for (conflictId in conflictingIds) {
                val archiveCv = ContentValues().apply {
                    put(COL_ARCHIVED, 1)
                    put(COL_UPDATED_AT, entry.updatedAt)
                }
                db.update(
                    TABLE_ENTRIES,
                    archiveCv,
                    "$COL_PROFILE_MODE = ? AND $COL_ID = ?",
                    arrayOf(entry.profileMode.name, conflictId),
                )
                deleteFromSearchIndex(db, conflictId)
            }
        }

        val values = ContentValues().apply {
            put(COL_ID, entry.id)
            put(COL_PROFILE_MODE, entry.profileMode.name)
            put(COL_SCOPE, entry.scope.wireValue)
            put(COL_SCOPE_ID, normScopeId)
            put(COL_SUBJECT_ID, normSubjectId)
            put(COL_SLOT_KEY, normSlotKey)
            put(COL_TIER, entry.tier.wireValue)
            put(COL_KIND, entry.kind.wireValue)
            put(COL_CONTENT, entry.content)
            put(COL_SOURCE, entry.source.wireValue)
            put(COL_PINNED, if (entry.pinned) 1 else 0)
            put(COL_ARCHIVED, if (entry.archived) 1 else 0)
            put(COL_CREATED_AT, entry.createdAt)
            put(COL_UPDATED_AT, entry.updatedAt)
            if (entry.expiresAt != null) put(COL_EXPIRES_AT, entry.expiresAt) else putNull(COL_EXPIRES_AT)
            if (entry.deletedAt != null) put(COL_DELETED_AT, entry.deletedAt) else putNull(COL_DELETED_AT)
            put(COL_EVIDENCE_COUNT, entry.evidenceCount.coerceAtLeast(1))
        }
        db.insertWithOnConflict(TABLE_ENTRIES, null, values, SQLiteDatabase.CONFLICT_REPLACE)

        // 同步 FTS5 / 2-gram 活跃索引：删除或归档立即移出，活跃则原子重建 2-gram 索引
        deleteFromSearchIndex(db, entry.id)
        if (!entry.isDeleted && !entry.archived) {
            insertIntoSearchIndex(db, entry, normSubjectId, normSlotKey)
        }
    }

    private fun deleteFromSearchIndex(db: SQLiteDatabase, memoryId: String) {
        if (fts5Ready) {
            db.delete(TABLE_FTS, "$COL_FTS_MEMORY_ID = ?", arrayOf(memoryId))
        } else {
            db.delete(TABLE_NGRAM_FALLBACK, "$COL_FTS_MEMORY_ID = ?", arrayOf(memoryId))
        }
    }

    private fun insertIntoSearchIndex(
        db: SQLiteDatabase,
        entry: MemoryEntry,
        normSubjectId: String,
        normSlotKey: String,
    ) {
        val values = ContentValues().apply {
            put(COL_FTS_MEMORY_ID, entry.id)
            put(COL_PROFILE_MODE, entry.profileMode.name)
            put(COL_SUBJECT_ID, normSubjectId)
            put(COL_CONTENT_NGRAMS, MemoryTokenizer.toIndexString(entry.content))
            put(COL_SLOT_NGRAMS, MemoryTokenizer.toIndexString(normSlotKey))
        }
        if (fts5Ready) {
            db.insert(TABLE_FTS, null, values)
        } else {
            db.insertWithOnConflict(TABLE_NGRAM_FALLBACK, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    private fun queryByIdInTransaction(
        db: SQLiteDatabase,
        profileMode: ConnectionMode,
        id: String,
    ): MemoryEntry? = db.query(
        TABLE_ENTRIES,
        null,
        "$COL_PROFILE_MODE = ? AND $COL_ID = ?",
        arrayOf(profileMode.name, id),
        null,
        null,
        null,
        "1",
    ).use { cursor ->
        if (cursor.moveToFirst()) cursor.toMemoryEntry() else null
    }

    private fun createCoreTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ENTRIES (
                $COL_ID TEXT PRIMARY KEY NOT NULL,
                $COL_PROFILE_MODE TEXT NOT NULL,
                $COL_SCOPE TEXT NOT NULL,
                $COL_SCOPE_ID TEXT NOT NULL DEFAULT '',
                $COL_SUBJECT_ID TEXT NOT NULL DEFAULT '',
                $COL_SLOT_KEY TEXT NOT NULL DEFAULT '',
                $COL_TIER TEXT NOT NULL,
                $COL_KIND TEXT NOT NULL,
                $COL_CONTENT TEXT NOT NULL,
                $COL_SOURCE TEXT NOT NULL,
                $COL_PINNED INTEGER NOT NULL DEFAULT 0,
                $COL_ARCHIVED INTEGER NOT NULL DEFAULT 0,
                $COL_CREATED_AT INTEGER NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL,
                $COL_EXPIRES_AT INTEGER,
                $COL_DELETED_AT INTEGER,
                $COL_EVIDENCE_COUNT INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent(),
        )
        // 强隔离复合索引：(profile_mode, subject_id, scope, scope_id, slot_key)
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_memory_scope_isolation
            ON $TABLE_ENTRIES ($COL_PROFILE_MODE, $COL_SUBJECT_ID, $COL_SCOPE, $COL_SCOPE_ID, $COL_SLOT_KEY)
            """.trimIndent(),
        )
        // 活跃槽位唯一索引：同 profile_mode + subject_id + slot_key 唯一，不同 subject_id 同名 slot_key 互不冲突
        db.execSQL(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS idx_memory_active_slot_unique
            ON $TABLE_ENTRIES ($COL_PROFILE_MODE, $COL_SUBJECT_ID, $COL_SLOT_KEY)
            WHERE $COL_DELETED_AT IS NULL AND $COL_ARCHIVED = 0 AND $COL_SLOT_KEY != ''
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_memory_mode_tier_updated
            ON $TABLE_ENTRIES ($COL_PROFILE_MODE, $COL_TIER, $COL_DELETED_AT, $COL_ARCHIVED, $COL_PINNED DESC, $COL_UPDATED_AT DESC)
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_DEDUPE (
                $COL_PROFILE_MODE TEXT NOT NULL,
                $COL_DEDUPE_KEY TEXT NOT NULL,
                $COL_DEDUPE_MEMORY_ID TEXT NOT NULL,
                $COL_CREATED_AT INTEGER NOT NULL,
                PRIMARY KEY ($COL_PROFILE_MODE, $COL_DEDUPE_KEY)
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_NGRAM_FALLBACK (
                $COL_FTS_MEMORY_ID TEXT PRIMARY KEY NOT NULL,
                $COL_PROFILE_MODE TEXT NOT NULL,
                $COL_SUBJECT_ID TEXT NOT NULL DEFAULT '',
                $COL_CONTENT_NGRAMS TEXT NOT NULL,
                $COL_SLOT_NGRAMS TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent(),
        )
    }

    private fun ensureFtsIndexTable(db: SQLiteDatabase): Boolean = try {
        db.execSQL(
            """
            CREATE VIRTUAL TABLE IF NOT EXISTS $TABLE_FTS USING fts5(
                $COL_FTS_MEMORY_ID UNINDEXED,
                $COL_PROFILE_MODE UNINDEXED,
                $COL_SUBJECT_ID UNINDEXED,
                $COL_CONTENT_NGRAMS,
                $COL_SLOT_NGRAMS,
                tokenize='unicode61 remove_diacritics 0'
            )
            """.trimIndent(),
        )
        true
    } catch (_: SQLiteException) {
        false
    }

    private fun isFts5TablePresent(db: SQLiteDatabase): Boolean = try {
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf(TABLE_FTS),
        ).use { cursor ->
            cursor.moveToFirst()
        }
    } catch (_: SQLiteException) {
        false
    }

    private fun Cursor.toMemoryEntry(): MemoryEntry {
        val modeRaw = getString(getColumnIndexOrThrow(COL_PROFILE_MODE))
        val mode = runCatching { ConnectionMode.valueOf(modeRaw) }.getOrDefault(ConnectionMode.MOCK)
        val expiresIdx = getColumnIndexOrThrow(COL_EXPIRES_AT)
        val deletedIdx = getColumnIndexOrThrow(COL_DELETED_AT)
        return MemoryEntry(
            id = getString(getColumnIndexOrThrow(COL_ID)),
            profileMode = mode,
            scope = MemoryScope.fromWire(getString(getColumnIndexOrThrow(COL_SCOPE))),
            scopeId = getString(getColumnIndexOrThrow(COL_SCOPE_ID)).takeIf { it.isNotEmpty() },
            subjectId = getString(getColumnIndexOrThrow(COL_SUBJECT_ID)).takeIf { it.isNotEmpty() },
            slotKey = getString(getColumnIndexOrThrow(COL_SLOT_KEY)).takeIf { it.isNotEmpty() },
            tier = MemoryTier.fromWire(getString(getColumnIndexOrThrow(COL_TIER))),
            kind = MemoryKind.fromWire(getString(getColumnIndexOrThrow(COL_KIND))) ?: MemoryKind.MISCONCEPTION,
            content = getString(getColumnIndexOrThrow(COL_CONTENT)),
            source = MemorySource.fromWire(getString(getColumnIndexOrThrow(COL_SOURCE))),
            pinned = getInt(getColumnIndexOrThrow(COL_PINNED)) != 0,
            archived = getInt(getColumnIndexOrThrow(COL_ARCHIVED)) != 0,
            createdAt = getLong(getColumnIndexOrThrow(COL_CREATED_AT)),
            updatedAt = getLong(getColumnIndexOrThrow(COL_UPDATED_AT)),
            expiresAt = if (isNull(expiresIdx)) null else getLong(expiresIdx),
            deletedAt = if (isNull(deletedIdx)) null else getLong(deletedIdx),
            evidenceCount = getInt(getColumnIndexOrThrow(COL_EVIDENCE_COUNT)).coerceAtLeast(1),
        )
    }

    private fun normalizeColumn(raw: String?): String = raw?.trim().orEmpty()

    companion object {
        const val DEFAULT_DB_NAME: String = "mindnook_local_memory.db"
        const val DB_VERSION: Int = 1

        private const val TABLE_ENTRIES = "memory_entries"
        private const val TABLE_FTS = "memory_entries_fts"
        private const val TABLE_NGRAM_FALLBACK = "memory_entries_ngrams"
        private const val TABLE_DEDUPE = "memory_dedupe_keys"

        private const val COL_ID = "id"
        private const val COL_PROFILE_MODE = "profile_mode"
        private const val COL_SCOPE = "scope"
        private const val COL_SCOPE_ID = "scope_id"
        private const val COL_SUBJECT_ID = "subject_id"
        private const val COL_SLOT_KEY = "slot_key"
        private const val COL_TIER = "tier"
        private const val COL_KIND = "kind"
        private const val COL_CONTENT = "content"
        private const val COL_SOURCE = "source"
        private const val COL_PINNED = "pinned"
        private const val COL_ARCHIVED = "archived"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_UPDATED_AT = "updated_at"
        private const val COL_EXPIRES_AT = "expires_at"
        private const val COL_DELETED_AT = "deleted_at"
        private const val COL_EVIDENCE_COUNT = "evidence_count"

        private const val COL_FTS_MEMORY_ID = "memory_id"
        private const val COL_CONTENT_NGRAMS = "content_ngrams"
        private const val COL_SLOT_NGRAMS = "slot_ngrams"

        private const val COL_DEDUPE_KEY = "dedupe_key"
        private const val COL_DEDUPE_MEMORY_ID = "memory_id"
    }
}
