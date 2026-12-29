package cn.mindnook.mobile

import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.media.ImageCompressionOptions
import cn.mindnook.mobile.data.media.ImageCompressor
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.network.InMemoryCookieStorage
import cn.mindnook.mobile.data.network.MindNookNetworkClient
import cn.mindnook.mobile.data.network.MultipartUploadHelper
import cn.mindnook.mobile.data.network.PersistentCookieJar
import cn.mindnook.mobile.data.repository.MindNookRepositoryImpl
import cn.mindnook.mobile.model.OcrMode
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile

class UploadAndCompressorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        AppConfig.resetForTests()
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        AppConfig.resetForTests()
    }

    @Test
    fun `image compressor computes sample size, target dimensions, and quality ladder accurately`() {
        assertEquals(2, ImageCompressor.calculateInSampleSize(4000, 3000, 1920))
        assertEquals(1, ImageCompressor.calculateInSampleSize(1280, 720, 1920))

        val (w, h) = ImageCompressor.calculateTargetDimensions(4000, 3000, 1920)
        assertEquals(1920, w)
        assertEquals(1440, h)

        val ladder = ImageCompressor.buildQualityLadder(
            ImageCompressionOptions(initialQuality = 88, minQuality = 45, qualityStep = 10),
        )
        assertEquals(listOf(88, 78, 68, 58, 48, 45), ladder)
    }

    @Test
    fun `image compressor bypasses already-small jpeg under 1MB`() = runTest {
        val src = tempFolder.newFile("question.jpg")
        src.writeBytes(ByteArray(256 * 1024) { 1 })

        val result = ImageCompressor.compressToJpegUnderLimit(
            sourceFile = src,
            outputDir = tempFolder.root,
        )
        assertTrue(result.bypassed)
        assertTrue(result.sizeBytes <= ImageCompressionOptions.DEFAULT_MAX_BYTES)
        assertTrue(result.file.exists())
    }

    @Test
    fun `uploadDocument rejects files larger than 10MB with clear Chinese error`() = runTest {
        val oversized = tempFolder.newFile("huge.pdf")
        RandomAccessFile(oversized, "rw").use { raf ->
            raf.setLength(MultipartUploadHelper.MAX_UPLOAD_BYTES + 1024L)
        }

        val repo = MindNookRepositoryImpl()
        val result = repo.uploadDocument(oversized)
        assertTrue(result is DataResult.Error)
        val error = (result as DataResult.Error).error
        assertEquals(413, error.statusCode)
        assertEquals("FILE_TOO_LARGE", error.code)
        assertTrue(error.detail.contains("10MB"))
    }

    @Test
    fun `uploadDocument and previewOcr hit real multipart endpoints when useRealBackend is true`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("""{"id":"doc-99","title":"高数讲义","filename":"notes.pdf","source_type":"pdf","status":"ready","summary_status":"none","chunk_count":5,"char_count":1200,"created_at":"2026-12-19T10:00:00Z"}"""),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("""{"text":"lim(x->0) sin x / x = 1","line_count":1,"elapsed_ms":180,"width":800,"height":600,"mode_used":"fast"}"""),
        )

        val client = MindNookNetworkClient(
            initialBaseUrl = server.url("/api/").toString(),
            cookieJar = PersistentCookieJar(InMemoryCookieStorage()),
            autoObserveConfig = false,
        )
        val repo = MindNookRepositoryImpl(networkClient = client, useMockDataOverride = false)

        val pdfFile = tempFolder.newFile("notes.pdf").apply { writeText("pdf content") }
        val uploadRes = repo.uploadDocument(pdfFile, subjectId = "subj-1", autoClassify = true)
        assertTrue(uploadRes is DataResult.Success)
        assertEquals("doc-99", (uploadRes as DataResult.Success).data.id)
        val req1 = server.takeRequest()
        assertEquals("/api/documents/upload", req1.path)
        assertTrue(req1.getHeader("Content-Type").orEmpty().startsWith("multipart/form-data"))

        val imgFile = File(tempFolder.root, "photo.jpg").apply { writeBytes(ByteArray(1024) { 2 }) }
        val ocrRes = repo.previewOcr(imgFile, mode = OcrMode.FAST)
        assertTrue(ocrRes is DataResult.Success)
        assertEquals("lim(x->0) sin x / x = 1", (ocrRes as DataResult.Success).data.text)
        val req2 = server.takeRequest()
        assertEquals("/api/ocr/preview?mode=fast", req2.path)
        assertTrue(req2.getHeader("Content-Type").orEmpty().startsWith("multipart/form-data"))
    }
}
