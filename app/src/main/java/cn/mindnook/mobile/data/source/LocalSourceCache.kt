package cn.mindnook.mobile.data.source

import android.content.Context
import cn.mindnook.mobile.data.network.JsonConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * 本地资料缓存索引条目（按内容 SHA-256 去重索引）。
 */
@Serializable
data class LocalSourceEntry(
    val sha256: String,
    val originalName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val savedPath: String,
    val cachedTextPath: String? = null,
    val pageCount: Int? = null,
    val createdAt: Long,
    val subjectId: String? = null,
    val profileMode: String? = null,
)

data class LocalSourceSaveResult(val entry: LocalSourceEntry, val isReused: Boolean)

data class LocalSourceSnippet(
    val fileName: String,
    val snippet: String,
    val score: Int,
    val sha256: String,
)

@Serializable
private data class LocalSourceIndex(
    val version: Int = INDEX_VERSION,
    val entries: List<LocalSourceEntry> = emptyList(),
) {
    companion object {
        const val INDEX_VERSION = 1
    }
}

/**
 * 本地 SHA-256 资料缓存仓：
 * - 将上传或导入的本地资料按内容哈希存入 `context.filesDir/sources/`；
 * - 维护轻量 JSON 索引 `index.json`，同哈希资料秒级复用不重复落盘；
 * - 支持缓存并快速读取已解析正文，减少重复 OCR / PDF 解析耗时。
 */
class LocalSourceCache(
    baseDir: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    constructor(
        context: Context,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(
        baseDir = File(context.applicationContext.filesDir, DEFAULT_DIR_NAME),
        ioDispatcher = ioDispatcher,
    )

    private val sourcesDir = baseDir.canonicalFile
    private val mutex = Mutex()
    private val indexFile: File
        get() = child(INDEX_FILE_NAME)

    /**
     * 按内容 SHA-256 保存资料；若同哈希资料已存在且落盘文件完好则直接秒级复用。
     */
    suspend fun saveOrReuse(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        pageCount: Int? = null,
        subjectId: String? = null,
        profileMode: String? = null,
    ): LocalSourceSaveResult = withContext(ioDispatcher) {
        require(fileName !in listOf(".", "..") && fileName.none { it in "/\\:" || it.isISOControl() })
        val hash = computeSha256(bytes)
        mutex.withLock {
            ensureRootDir()
            val index = readIndexLocked()
            val shared = index.entries.firstOrNull { it.sha256 == hash }
            val current = index.entries.firstOrNull { it.sha256 == hash && it.subjectId == subjectId }
            val blob = shared?.let { child(File(it.savedPath).name) }
                ?: child(hash + resolveSafeExtension(fileName, mimeType))
            val reused = shared != null && blob.isFile && blob.length() == bytes.size.toLong()
            if (!reused) writeBytesAtomically(blob, bytes)

            val parsed = parsedTextFile(hash)
            if (shared?.cachedTextPath == null || !parsed.isFile) {
                extractReadableText(bytes, fileName, mimeType)?.let { writeTextAtomically(parsed, it) }
            }
            val entry = LocalSourceEntry(
                sha256 = hash,
                originalName = current?.originalName ?: fileName.trim().ifBlank { blob.name },
                mimeType = current?.mimeType ?: mimeType.trim().ifBlank { DEFAULT_MIME_TYPE },
                sizeBytes = bytes.size.toLong(),
                savedPath = blob.absolutePath,
                cachedTextPath = parsed.takeIf { it.isFile }?.absolutePath,
                pageCount = pageCount ?: current?.pageCount ?: shared?.pageCount,
                createdAt = current?.createdAt ?: clock(),
                subjectId = subjectId,
                profileMode = profileMode ?: current?.profileMode,
            )
            if (entry != current) {
                val others = index.entries.filterNot { it == current }.map {
                    if (it.sha256 == hash) it.copy(cachedTextPath = entry.cachedTextPath) else it
                }
                writeIndexLocked(index.copy(entries = listOf(entry) + others))
            }
            LocalSourceSaveResult(entry, reused)
        }
    }

    // 保留旧版显式传入页数的调用方式。
    suspend fun saveOrReuse(
        bytes: ByteArray, fileName: String, mimeType: String, pageCount: Int?,
    ): LocalSourceEntry = saveOrReuse(bytes, fileName, mimeType, pageCount, subjectId = null).entry

    /**
     * 为指定 SHA-256 资料写入已解析的纯文本缓存并更新索引。
     * 若索引中不存在该哈希条目，返回 `null` 以避免产生孤立缓存文件。
     */
    suspend fun cacheParsedText(
        sha256: String,
        text: String,
        pageCount: Int? = null,
    ): LocalSourceEntry? = withContext(ioDispatcher) {
        val normalized = normalizeSha256(sha256) ?: return@withContext null
        mutex.withLock {
            ensureRootDir()
            val index = readIndexLocked()
            val existing = index.entries.firstOrNull { it.sha256 == normalized } ?: return@withLock null
            val textFile = parsedTextFile(normalized)
            writeTextAtomically(textFile, text)

            val updated = existing.copy(
                cachedTextPath = textFile.absolutePath,
                pageCount = pageCount ?: existing.pageCount,
            )
            val nextEntries = index.entries.map { if (it.sha256 == normalized) it.copy(
                cachedTextPath = updated.cachedTextPath, pageCount = updated.pageCount,
            ) else it }
            writeIndexLocked(index.copy(entries = nextEntries))
            updated
        }
    }

    /**
     * 读取指定 SHA-256 资料的已解析正文缓存；不存在时返回 `null`。
     */
    suspend fun readCachedText(sha256: String): String? = withContext(ioDispatcher) {
        val normalized = normalizeSha256(sha256) ?: return@withContext null
        mutex.withLock {
            val index = readIndexLocked()
            val entry = index.entries.firstOrNull { it.sha256 == normalized }
            if (entry?.cachedTextPath == null) return@withLock null
            parsedTextFile(normalized).takeIf { it.isFile }?.readText()
        }
    }

    suspend fun searchCachedSnippets(
        query: String,
        subjectId: String? = null,
        maxSnippets: Int = 3,
        maxChars: Int = 900,
    ): List<LocalSourceSnippet> = withContext(ioDispatcher) {
        if (maxSnippets <= 0 || maxChars <= 0) return@withContext emptyList()
        val words = WORD.findAll(query.take(256)).map { it.value.lowercase() }.distinct().toList()
        if (words.isEmpty()) return@withContext emptyList()
        val grams = words.flatMap { it.windowed(2) }.distinct().take(64)
        val hits = mutableListOf<LocalSourceSnippet>()
        for (entry in listSources(subjectId).distinctBy { it.sha256 }) {
            if (entry.cachedTextPath == null) continue
            val body = mutex.withLock {
                val file = parsedTextFile(entry.sha256)
                if (!file.isFile) null else file.bufferedReader().use { reader ->
                    val buffer = CharArray(MAX_TEXT_CHARS)
                    var offset = 0
                    while (offset < buffer.size) {
                        val count = reader.read(buffer, offset, buffer.size - offset)
                        if (count < 0) break
                        offset += count
                    }
                    String(buffer, 0, offset)
                }
            } ?: continue
            var anchor = -1
            var score = 0
            for (term in words + grams) {
                val pos = body.indexOf(term, ignoreCase = true)
                if (pos < 0) continue
                if (anchor < 0) anchor = pos
                score += if (term in words) 5 else 1
            }
            if (anchor < 0) continue
            val start = (anchor - maxChars / 3).coerceIn(0, (body.length - maxChars).coerceAtLeast(0))
            val snippet = body.substring(start, start + minOf(body.length - start, maxChars)).trim()
            hits += LocalSourceSnippet(entry.originalName, snippet, score, entry.sha256)
        }
        hits.sortedByDescending { it.score }.take(maxSnippets)
    }

    /**
     * 按创建时间倒序列出全部已缓存的本地资料条目。
     */
    suspend fun listSources(subjectId: String? = null): List<LocalSourceEntry> = withContext(ioDispatcher) {
        mutex.withLock {
            readIndexLocked().entries.filter { subjectId == null || it.subjectId == subjectId }.sortedByDescending { it.createdAt }
        }
    }

    /**
     * 按 SHA-256 查询单条资料索引。
     */
    suspend fun getSource(sha256: String): LocalSourceEntry? = withContext(ioDispatcher) {
        val normalized = normalizeSha256(sha256) ?: return@withContext null
        mutex.withLock {
            readIndexLocked().entries.firstOrNull { it.sha256 == normalized }
        }
    }

    /**
     * 删除指定 SHA-256 资料对应的原文件、解析文本缓存与索引记录。
     */
    suspend fun deleteSource(sha256: String, subjectId: String? = null): Boolean = withContext(ioDispatcher) {
        val normalized = normalizeSha256(sha256) ?: return@withContext false
        mutex.withLock {
            val index = readIndexLocked()
            val remaining = index.entries.filterNot {
                it.sha256 == normalized && (subjectId == null || it.subjectId == subjectId)
            }
            if (remaining.size == index.entries.size) return@withLock false
            if (remaining.none { it.sha256 == normalized }) {
                val target = index.entries.first { it.sha256 == normalized }
                Files.deleteIfExists(child(File(target.savedPath).name).toPath())
                Files.deleteIfExists(parsedTextFile(normalized).toPath())
            }
            writeIndexLocked(index.copy(entries = remaining))
            true
        }
    }

    private fun ensureRootDir() {
        check(sourcesDir.isDirectory || sourcesDir.mkdirs())
    }

    private fun child(name: String): File {
        val file = File(sourcesDir, name)
        require(file.parentFile == sourcesDir && file.canonicalFile == file && !Files.isSymbolicLink(file.toPath()))
        return file
    }

    private fun parsedTextFile(hash: String) = child("$hash$PARSED_TEXT_SUFFIX")

    private fun readIndexLocked(): LocalSourceIndex {
        val file = indexFile
        if (!file.isFile) return LocalSourceIndex()
        val index = JsonConfig.instance.decodeFromString<LocalSourceIndex>(file.readText())
        // 旧版索引保存绝对路径。只接受当前目录、当前哈希对应的普通文件。
        for (entry in index.entries) {
            require(SHA256_REGEX.matches(entry.sha256))
            val name = File(entry.savedPath).name
            require(name.substringBefore('.') == entry.sha256 && SAFE_EXT_REGEX.matches(name.substringAfter('.', "")))
            require(child(name).absolutePath == entry.savedPath)
            require(entry.cachedTextPath == null || entry.cachedTextPath == parsedTextFile(entry.sha256).absolutePath)
        }
        return index
    }

    private fun writeIndexLocked(index: LocalSourceIndex) {
        writeTextAtomically(indexFile, JsonConfig.instance.encodeToString(index))
    }

    private fun writeBytesAtomically(target: File, bytes: ByteArray) {
        val temp = File.createTempFile("source-", ".tmp", sourcesDir)
        try {
            temp.writeBytes(bytes)
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            temp.delete()
        }
    }

    private fun writeTextAtomically(target: File, text: String) = writeBytesAtomically(target, text.toByteArray())

    companion object {
        private const val MAX_TEXT_CHARS = 256 * 1024
        private val WORD = Regex("""[\p{L}\p{N}]+""")

        fun extractReadableText(bytes: ByteArray, fileName: String, mimeType: String): String? {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            val mime = mimeType.substringBefore(';').trim().lowercase()
            if (ext == "pdf" || mime == "application/pdf" || bytes.take(5) == "%PDF-".toByteArray().toList()) return null
            if (ext !in setOf("txt", "md", "csv", "json") &&
                mime !in setOf("text/plain", "text/markdown", "text/csv", "application/json")
            ) return null
            return String(bytes, 0, minOf(bytes.size, MAX_TEXT_CHARS * 3), Charsets.UTF_8)
                .removePrefix("\uFEFF").take(MAX_TEXT_CHARS).takeIf { it.isNotBlank() && '\u0000' !in it }
        }

        const val DEFAULT_DIR_NAME = "sources"
        private const val INDEX_FILE_NAME = "index.json"
        private const val PARSED_TEXT_SUFFIX = ".parsed.txt"
        private const val DEFAULT_MIME_TYPE = "application/octet-stream"
        private val SHA256_REGEX = Regex("^[0-9a-f]{64}$")
        private val SAFE_EXT_REGEX = Regex("^[a-z0-9]{1,10}$")

        @Volatile
        private var sharedInstance: LocalSourceCache? = null

        fun create(context: Context): LocalSourceCache {
            return sharedInstance ?: synchronized(this) {
                sharedInstance ?: LocalSourceCache(context.applicationContext).also {
                    sharedInstance = it
                }
            }
        }

        /**
         * 计算字节数组的 64 位小写十六进制 SHA-256 摘要。
         */
        fun computeSha256(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) {
                val v = b.toInt() and 0xFF
                sb.append(HEX_CHARS[v ushr 4])
                sb.append(HEX_CHARS[v and 0x0F])
            }
            return sb.toString()
        }

        private val HEX_CHARS = charArrayOf(
            '0', '1', '2', '3', '4', '5', '6', '7',
            '8', '9', 'a', 'b', 'c', 'd', 'e', 'f',
        )

        private fun normalizeSha256(raw: String): String? {
            val normalized = raw.trim().lowercase()
            return normalized.takeIf { SHA256_REGEX.matches(it) }
        }

        private fun resolveSafeExtension(fileName: String, mimeType: String): String {
            val fromName = fileName.substringAfterLast('.', missingDelimiterValue = "")
                .trim()
                .lowercase()
                .takeIf { SAFE_EXT_REGEX.matches(it) }
            if (fromName != null) return ".$fromName"

            val fromMime = when (mimeType.trim().lowercase().substringBefore(';')) {
                "application/pdf" -> "pdf"
                "text/plain" -> "txt"
                "text/markdown" -> "md"
                "image/jpeg" -> "jpg"
                "image/png" -> "png"
                "image/webp" -> "webp"
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
                "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
                "application/json" -> "json"
                else -> "bin"
            }
            return ".$fromMime"
        }
    }
}
