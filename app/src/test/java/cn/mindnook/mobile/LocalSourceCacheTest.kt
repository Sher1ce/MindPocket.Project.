package cn.mindnook.mobile

import cn.mindnook.mobile.data.source.LocalSourceCache
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LocalSourceCacheTest {
    @get:Rule val temp = TemporaryFolder()
    private val cache by lazy { LocalSourceCache(baseDir = temp.root) }

    @Test fun duplicateUsesOneBlob() = runBlocking {
        val bytes = "abc".toByteArray()
        val first = cache.saveOrReuse(bytes, "one.txt", "text/plain")
        assertFalse(first.isReused)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", first.entry.sha256)
        val second = cache.saveOrReuse(bytes, "two.md", "text/markdown")
        assertTrue(second.isReused)
        assertEquals(first.entry, second.entry)
        assertEquals(1, cache.listSources().size)
        assertEquals("abc", cache.readCachedText(first.entry.sha256))
        assertEquals(1, temp.root.listFiles()!!.count { it.name != "index.json" && !it.name.endsWith(".parsed.txt") })
    }

    @Test fun searchFiltersSubjectsAndBoundsResults() = runBlocking {
        val text = "背景".repeat(500) + "线性代数：矩阵乘法"
        val note = "# 矩阵变换"
        val a = cache.saveOrReuse(text.toByteArray(), "代数.txt", "text/plain", subjectId = "a")
        val b = cache.saveOrReuse(note.toByteArray(), "图形.md", "text/markdown", subjectId = "b")
        assertEquals(text, cache.readCachedText(a.entry.sha256))
        assertEquals(note, cache.readCachedText(b.entry.sha256))
        val hit = cache.searchCachedSnippets("怎么做矩阵乘法", "a", maxChars = 30).single()
        assertEquals("代数.txt", hit.fileName)
        assertTrue(hit.score > 0 && hit.snippet.contains("矩阵乘法") && hit.snippet.length <= 30)
        assertEquals("图形.md", cache.searchCachedSnippets("矩阵", "b").single().fileName)
        assertEquals(1, cache.searchCachedSnippets("矩阵", maxSnippets = 1).size)
        assertTrue(cache.searchCachedSnippets("矩阵", "c").isEmpty())
        assertTrue(cache.searchCachedSnippets(" ").isEmpty())
    }

    @Test fun lastReferenceDeletesBothFiles() = runBlocking {
        val bytes = "study".toByteArray()
        val entry = cache.saveOrReuse(bytes, "a.txt", "text/plain", subjectId = "a").entry
        assertTrue(cache.saveOrReuse(bytes, "b.txt", "text/plain", subjectId = "b").isReused)
        assertTrue(cache.deleteSource(entry.sha256, "a"))
        assertTrue(cache.listSources("a").isEmpty())
        assertEquals("study", cache.readCachedText(entry.sha256))
        assertTrue(cache.deleteSource(entry.sha256))
        assertFalse(File(entry.savedPath).exists())
        assertFalse(File(entry.cachedTextPath!!).exists())
        assertTrue(cache.listSources().isEmpty())
        assertNull(cache.readCachedText(entry.sha256))
    }

    @Test fun unsafeNamesRejectedBeforeWriting() = runBlocking {
        for (name in listOf("../a.txt", "..\\a.txt", "/tmp/a", "C:\\a.txt", "..", "a\u0000.txt")) {
            val failure = runCatching { cache.saveOrReuse(byteArrayOf(1), name, "text/plain") }.exceptionOrNull()
            assertTrue(name, failure is IllegalArgumentException)
        }
        assertTrue(temp.root.listFiles()!!.isEmpty())
    }

    @Test fun oldIndexWithoutSubjectAndForgedPath() = runBlocking {
        val hash = LocalSourceCache.computeSha256("abc".toByteArray())
        val blob = File(temp.root.canonicalFile, "$hash.txt").apply { writeText("abc") }
        val index = File(temp.root, "index.json")
        fun writeIndex(file: File) {
            val path = JsonPrimitive(file.absolutePath)
            index.writeText(
                """{"version":1,"entries":[{"sha256":"$hash","originalName":"old.txt","mimeType":"text/plain",
                    "sizeBytes":3,"savedPath":$path,"createdAt":123}]}""",
            )
        }
        writeIndex(blob)
        val entry = cache.listSources().single()
        assertNull(entry.subjectId)
        assertNull(entry.profileMode)
        assertTrue(cache.saveOrReuse("abc".toByteArray(), "old.txt", "text/plain").isReused)
        writeIndex(File(temp.root, "../$hash.txt"))
        assertTrue(runCatching { cache.deleteSource(hash) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(blob.exists())
    }

    @Test fun pdfRemainsOpaqueAndTextIsBounded() {
        assertNull(LocalSourceCache.extractReadableText("%PDF-1.7".toByteArray(), "a.pdf", "application/pdf"))
        for (ext in listOf("txt", "md", "csv", "json")) {
            val body = "文".repeat(300_000)
            val result = LocalSourceCache.extractReadableText(body.toByteArray(), "a.$ext", "application/octet-stream")
            assertEquals(body.take(256 * 1024), result)
        }
    }
}
