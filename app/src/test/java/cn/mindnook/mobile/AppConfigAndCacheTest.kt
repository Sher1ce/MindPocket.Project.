package cn.mindnook.mobile

import cn.mindnook.mobile.BuildConfig
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.InMemoryConfigStorage
import cn.mindnook.mobile.data.RuntimeConfigSnapshot
import cn.mindnook.mobile.data.cache.InMemoryLocalDataCache
import cn.mindnook.mobile.data.mock.MockDesignFixtures
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.network.InMemoryCookieStorage
import cn.mindnook.mobile.data.network.JsonConfig
import cn.mindnook.mobile.data.network.MindNookNetworkClient
import cn.mindnook.mobile.data.network.PersistentCookieJar
import cn.mindnook.mobile.data.repository.MindNookRepositoryImpl
import cn.mindnook.mobile.model.Course
import cn.mindnook.mobile.model.CreateSessionRequest
import cn.mindnook.mobile.model.SessionScopeMode
import cn.mindnook.mobile.model.SubjectWorkspacePayload
import cn.mindnook.mobile.model.UpdateSubjectModeResponse
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AppConfigAndCacheTest {

    @Before
    fun setUp() {
        AppConfig.resetForTests()
        AppConfig.mockLatencyMs = 0L
    }

    @After
    fun tearDown() {
        AppConfig.resetForTests()
    }

    @Test
    fun `persists baseUrl and split module switches across restart and rebuilds client`() {
        val storage = InMemoryConfigStorage()
        AppConfig.init(storage)

        // 默认开箱可用：默认生产地址、核心走演示态、社区保留高质量本地假数据
        assertEquals("https://mindnook.cn/api/", AppConfig.baseUrl)
        assertFalse(AppConfig.useRealBackend)
        assertTrue(AppConfig.useMockCommunity)
        assertTrue(AppConfig.USE_MOCK_DATA)

        val client = MindNookNetworkClient(
            initialBaseUrl = AppConfig.baseUrl,
            cookieJar = PersistentCookieJar(InMemoryCookieStorage()),
            autoObserveConfig = true,
        )
        val initialService = client.apiService

        // 手机设置页修改局域网地址并切真核心后端，同时保持社区 Mock
        AppConfig.updateConfig(
            baseUrl = "http://192.168.1.88:8000/api",
            useRealBackend = true,
            useMockCommunity = true,
        )
        assertEquals("http://192.168.1.88:8000/api/", client.baseUrl)
        assertNotSame(initialService, client.apiService)

        // 模拟杀进程重开：重新从同一持久化存储加载
        AppConfig.resetForTests()
        AppConfig.init(storage)
        assertEquals("http://192.168.1.88:8000/api/", AppConfig.baseUrl)
        assertTrue(AppConfig.useRealBackend)
        assertTrue(AppConfig.useMockCommunity)
        client.close()
    }

    @Test
    fun `community materials stay mock when useRealBackend is true and useMockCommunity is true`() = runTest {
        AppConfig.updateConfig(useRealBackend = true, useMockCommunity = true)
        val repo = MindNookRepositoryImpl()

        val community = repo.listCommunityMaterials()
        assertTrue(community is DataResult.Success)
        assertTrue((community as DataResult.Success).data.isNotEmpty())
    }

    @Test
    fun `observeCourses and observeMistakeArchives emit cache first then overwrite with fresh data`() = runTest {
        val cache = InMemoryLocalDataCache()
        val staleCourse = Course(id = "cached-course-0", title = "旧缓存课程")
        cache.saveCourses(listOf(staleCourse))

        val repo = MindNookRepositoryImpl(localCache = cache)
        val emissions = repo.observeCourses().toList()

        // 第一次立即吐出缓存实现秒开，第二次吐出后台拉到的新数据并覆盖缓存
        assertEquals(2, emissions.size)
        assertEquals("旧缓存课程", (emissions[0] as DataResult.Success).data.first().title)
        val freshList = (emissions[1] as DataResult.Success).data
        assertNotEquals("旧缓存课程", freshList.first().title)
        assertEquals(freshList.first().id, cache.getCachedCourses()?.first()?.id)

        // 错题归档同样支持先吐缓存再覆盖
        val staleArchives = MockDesignFixtures.subjectArchives().take(1)
        cache.saveMistakeArchives(staleArchives)
        val archiveEmissions = repo.observeMistakeArchives().toList()
        assertEquals(2, archiveEmissions.size)
        assertEquals(1, (archiveEmissions[0] as DataResult.Success).data.size)
        assertEquals(3, archiveEmissions[1].let { (it as DataResult.Success).data.size })
        assertEquals(3, cache.getCachedMistakeArchives()?.size)
    }

    @Test
    fun `defaults to MOCK connectionMode and syncs useRealBackend linkage`() {
        val storage = InMemoryConfigStorage()
        AppConfig.init(storage)

        assertEquals(ConnectionMode.MOCK, AppConfig.connectionMode)
        assertEquals("https://api.openai.com/v1", AppConfig.directBaseUrl)
        assertEquals("", AppConfig.directApiKey)
        assertEquals("gpt-4o-mini", AppConfig.directModel)
        assertFalse(AppConfig.useRealBackend)
        assertTrue(AppConfig.USE_MOCK_DATA)

        // 旧调用方式：updateConfig(useRealBackend = true/false) 自动联动 connectionMode
        AppConfig.updateConfig(useRealBackend = true)
        assertEquals(ConnectionMode.BACKEND, AppConfig.connectionMode)
        assertTrue(AppConfig.useRealBackend)
        assertFalse(AppConfig.USE_MOCK_DATA)

        AppConfig.updateConfig(useRealBackend = false)
        assertEquals(ConnectionMode.MOCK, AppConfig.connectionMode)
        assertFalse(AppConfig.useRealBackend)
        assertTrue(AppConfig.USE_MOCK_DATA)

        // 切至 DIRECT_LLM 时 useRealBackend 为 false，切至 BACKEND 时为 true
        AppConfig.updateConfig(
            connectionMode = ConnectionMode.DIRECT_LLM,
            directBaseUrl = "https://api.deepseek.com/v1",
            directModel = "deepseek-chat",
        )
        assertEquals(ConnectionMode.DIRECT_LLM, AppConfig.connectionMode)
        assertFalse(AppConfig.useRealBackend)
        assertEquals("https://api.deepseek.com/v1", AppConfig.directBaseUrl)
        assertEquals("deepseek-chat", AppConfig.directModel)

        AppConfig.updateConfig(connectionMode = ConnectionMode.BACKEND)
        assertEquals(ConnectionMode.BACKEND, AppConfig.connectionMode)
        assertTrue(AppConfig.useRealBackend)
    }

    @Test
    fun `deserializes legacy RuntimeConfigSnapshot JSON cleanly and reconciles mode`() {
        val legacyMockJson =
            """{"baseUrl":"https://mindnook.cn/api/","useRealBackend":false,"useMockCommunity":true}"""
        val decodedMock = JsonConfig.instance.decodeFromString<RuntimeConfigSnapshot>(legacyMockJson).reconciled()
        assertEquals(ConnectionMode.MOCK, decodedMock.connectionMode)
        assertFalse(decodedMock.useRealBackend)
        assertEquals("https://api.openai.com/v1", decodedMock.directBaseUrl)
        assertEquals("", decodedMock.directApiKey)
        assertEquals("gpt-4o-mini", decodedMock.directModel)

        val legacyBackendJson =
            """{"baseUrl":"http://192.168.1.99:8000/api","useRealBackend":true,"useMockCommunity":false}"""
        val decodedBackend = JsonConfig.instance.decodeFromString<RuntimeConfigSnapshot>(legacyBackendJson).reconciled()
        assertEquals(ConnectionMode.BACKEND, decodedBackend.connectionMode)
        assertTrue(decodedBackend.useRealBackend)
        assertEquals("http://192.168.1.99:8000/api/", decodedBackend.baseUrl)
        assertFalse(decodedBackend.useMockCommunity)
    }

    @Test
    fun `masks redacts and clears directApiKey without leaking plaintext in toString`() {
        val secretKey = "sk-live-secret-9876543210"
        val updated = AppConfig.updateConfig(directApiKey = secretKey)

        assertTrue(AppConfig.hasDirectApiKey)
        assertEquals("sk-l****3210", updated.maskedApiKey)
        assertEquals("sk-l****3210", AppConfig.maskedApiKey)
        assertEquals("****", AppConfig.maskApiKey("short"))
        assertEquals("sk****89", AppConfig.maskApiKey("sk-123489"))
        assertEquals("", AppConfig.maskApiKey("   "))
        assertFalse(updated.toString().contains(secretKey))

        val cleared = AppConfig.clearDirectApiKey()
        assertFalse(AppConfig.hasDirectApiKey)
        assertEquals("", cleared.directApiKey)
        assertEquals("", cleared.maskedApiKey)
    }

    @Test
    fun `resolveBaseUrl reads BuildConfig API_BASE_URL when unoverridden or blank`() {
        // 默认未手动覆写时应优先读取 BuildConfig.API_BASE_URL，而非硬回退 RELEASE_BASE_URL
        assertEquals(AppConfig.normalizeBaseUrl(BuildConfig.API_BASE_URL), AppConfig.resolveBaseUrl())

        // 当快照 baseUrl 为空时同样回退到 BuildConfig.API_BASE_URL
        AppConfig.init(InMemoryConfigStorage(RuntimeConfigSnapshot(baseUrl = "")))
        assertEquals(AppConfig.normalizeBaseUrl(BuildConfig.API_BASE_URL), AppConfig.resolveBaseUrl())

        // 手动覆写后应生效
        AppConfig.updateConfig(baseUrl = "http://10.0.2.2:8000/api")
        assertEquals("http://10.0.2.2:8000/api/", AppConfig.resolveBaseUrl())

        // 清空手动覆写后重新回到 BuildConfig.API_BASE_URL
        AppConfig.updateConfig(baseUrl = "")
        assertEquals(AppConfig.normalizeBaseUrl(BuildConfig.API_BASE_URL), AppConfig.resolveBaseUrl())
    }

    @Test
    fun `subject notebook optional fields and CreateSessionRequest remain backward compatible`() {
        val workspaceJson = """
            {
              "subject_id": "subj-math",
              "name": "高等数学",
              "notebook_mode": "project",
              "sessions": [
                {"id": "sess-1", "title": "微积分讨论", "updated_at": "2026-01-01T10:00:00Z", "scope_mode": "auto", "message_count": 4}
              ],
              "materials": [
                {"id": "doc-1", "title": "讲义.pdf", "status": "ready", "has_pdf": true, "page_count": 12}
              ],
              "notes_count": 7,
              "ai_draft_notes_count": 2
            }
        """.trimIndent()
        val workspace = JsonConfig.instance.decodeFromString<SubjectWorkspacePayload>(workspaceJson)
        assertEquals("project", workspace.notebookMode)
        assertEquals(1, workspace.sessions?.size)
        assertEquals(4, workspace.sessions?.first()?.messageCount)
        assertEquals(1, workspace.materials?.size)
        assertEquals(12, workspace.materials?.first()?.pageCount)
        assertEquals(7, workspace.notesCount)
        assertEquals(2, workspace.aiDraftNotesCount)

        val modeRespJson = """{"ok":true,"notebook_mode":"study","workspace":$workspaceJson}"""
        val modeResp = JsonConfig.instance.decodeFromString<UpdateSubjectModeResponse>(modeRespJson)
        assertTrue(modeResp.ok)
        assertEquals("study", modeResp.notebookMode)
        assertEquals("subj-math", modeResp.workspace?.subjectId)

        val legacyReq = CreateSessionRequest(title = "旧签名构造")
        val legacyEncoded = JsonConfig.instance.encodeToString(legacyReq)
        assertFalse(legacyEncoded.contains("subject_id"))
        assertFalse(legacyEncoded.contains("scope_mode"))

        val fullReq = CreateSessionRequest(
            title = "学科会话",
            documentIds = listOf("doc-1"),
            subjectId = "subj-math",
            scopeMode = SessionScopeMode.PINNED,
        )
        val fullEncoded = JsonConfig.instance.encodeToString(fullReq)
        assertTrue(fullEncoded.contains("\"subject_id\":\"subj-math\""))
        assertTrue(fullEncoded.contains("\"scope_mode\":\"pinned\""))
    }
}
