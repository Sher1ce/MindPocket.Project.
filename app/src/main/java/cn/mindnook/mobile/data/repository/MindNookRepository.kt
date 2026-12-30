package cn.mindnook.mobile.data.repository

import android.content.Context
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.RuntimeConfigSnapshot
import cn.mindnook.mobile.data.cache.DataStoreLocalDataCache
import cn.mindnook.mobile.data.cache.InMemoryLocalDataCache
import cn.mindnook.mobile.data.cache.LocalDataCache
import cn.mindnook.mobile.data.memory.InMemoryMemoryStore
import cn.mindnook.mobile.data.memory.LocalMemoryDatabase
import cn.mindnook.mobile.data.memory.LocalMemoryEngine
import cn.mindnook.mobile.data.memory.MemoryBackingStore
import cn.mindnook.mobile.data.memory.MemoryContextBundle
import cn.mindnook.mobile.data.memory.MemoryEntry
import cn.mindnook.mobile.data.memory.MemoryExtractor
import cn.mindnook.mobile.data.memory.MemoryPromptAssembler
import cn.mindnook.mobile.data.memory.MemoryUndoToken
import cn.mindnook.mobile.data.memory.MemoryUpsertResult
import cn.mindnook.mobile.data.mock.CommunityMaterialItem
import cn.mindnook.mobile.data.mock.MockMindNookDataSource
import cn.mindnook.mobile.data.mock.SubjectArchiveGroup
import cn.mindnook.mobile.data.network.ApiError
import cn.mindnook.mobile.data.network.ApiErrorKind
import cn.mindnook.mobile.data.network.ApiErrorParser
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.network.DirectLlmClient
import cn.mindnook.mobile.data.network.EmptyReason
import cn.mindnook.mobile.data.network.MindNookNetworkClient
import cn.mindnook.mobile.data.network.MultipartUploadHelper
import cn.mindnook.mobile.data.network.PersistentCookieJar
import cn.mindnook.mobile.data.network.SharedPreferencesCookieStorage
import cn.mindnook.mobile.data.source.LocalSourceCache
import cn.mindnook.mobile.data.source.LocalSourceEntry
import cn.mindnook.mobile.data.source.LocalSourceSaveResult
import cn.mindnook.mobile.data.source.LocalSourceSnippet
import cn.mindnook.mobile.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File

/**
 * MindNook 统一数据跑腿层接口（窗口 B 的所有 ViewModel 只能依赖本接口，严禁绕过 Repository 直连网络）。
 */
interface MindNookRepository {
    val localSourceCache: LocalSourceCache? get() = null

    suspend fun saveLocalSource(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        subjectId: String? = null,
        profileMode: String? = null,
        pageCount: Int? = null,
    ): LocalSourceSaveResult? = localSourceCache?.saveOrReuse(
        bytes, fileName, mimeType, pageCount, subjectId, profileMode,
    )

    suspend fun listLocalSources(subjectId: String? = null): List<LocalSourceEntry> =
        localSourceCache?.listSources(subjectId).orEmpty()

    suspend fun deleteLocalSource(sha256: String): Boolean =
        localSourceCache?.deleteSource(sha256) ?: false

    suspend fun deleteLocalSource(sha256: String, subjectId: String): Boolean =
        localSourceCache?.deleteSource(sha256, subjectId) ?: false

    suspend fun searchLocalSourceSnippets(query: String, subjectId: String? = null): List<LocalSourceSnippet> =
        localSourceCache?.searchCachedSnippets(query, subjectId).orEmpty()


    // ---- 运行期三模与分模块联调配置 ----
    fun currentRuntimeConfig(): RuntimeConfigSnapshot
    fun updateRuntimeConfig(
        baseUrl: String? = null,
        useRealBackend: Boolean? = null,
        useMockCommunity: Boolean? = null,
        connectionMode: ConnectionMode? = null,
        directBaseUrl: String? = null,
        directApiKey: String? = null,
        directModel: String? = null,
    ): RuntimeConfigSnapshot
    fun clearDirectApiKey(): RuntimeConfigSnapshot

    // ---- 认证与个人 LLM 配置 ----
    suspend fun testServerConnection(overrideBaseUrl: String? = null): DataResult<AuthStatus>
    suspend fun getAuthStatus(): DataResult<AuthStatus>
    suspend fun login(username: String, password: String): DataResult<AuthStatus>
    suspend fun logout(): DataResult<OkResponse>
    suspend fun getMyLlmConfig(): DataResult<UserLLMConfig>
    suspend fun updateMyLlmConfig(update: UserLLMConfigUpdate): DataResult<UserLLMConfig>
    suspend fun getAvailableModels(): DataResult<AvailableModelsOut>

    // ---- 建档、首页与今日意图 ----
    suspend fun getOnboardingStatus(): DataResult<OnboardingStatusResponse>
    suspend fun submitOnboarding(payload: OnboardingSubmitPayload): DataResult<OnboardingSubmitResponse>
    suspend fun getHomeDashboard(subjectId: String? = null, alternativeIndex: Int? = null): DataResult<HomeDashboard>
    suspend fun getTodayIntent(): DataResult<TodayIntent>
    suspend fun updateTodayIntent(update: TodayIntentUpdate): DataResult<TodayIntent>

    // ---- 课程（含秒开缓存）、学科工作区、资料上传与拍题 OCR ----
    suspend fun listCourses(): DataResult<List<Course>>
    fun observeCourses(): Flow<DataResult<List<Course>>>
    suspend fun getSubjectWorkspace(subjectId: String): DataResult<SubjectWorkspacePayload>
    suspend fun updateSubjectStage(subjectId: String, stage: EnglishStage): DataResult<SubjectWorkspacePayload>
    suspend fun updateSubjectMode(subjectId: String, notebookMode: String): DataResult<UpdateSubjectModeResponse>
    suspend fun listDocuments(subjectId: String? = null): DataResult<List<DocumentItem>>
    suspend fun uploadDocument(
        file: File,
        subjectId: String? = null,
        autoClassify: Boolean = true,
        tags: String = "",
    ): DataResult<DocumentItem>
    suspend fun previewOcr(imageFile: File, mode: OcrMode = OcrMode.FAST): DataResult<OcrPreview>
    suspend fun getDocumentContext(
        documentId: String,
        page: Int? = null,
        chunkId: String? = null,
        quote: String? = null,
    ): DataResult<DocumentContextOut>
    suspend fun retryDocumentOcr(documentId: String, pages: List<Int>? = null): DataResult<DocumentItem>

    // ---- 资料社区（默认走 useMockCommunity 本地高质量假数据） & 错题归档（含秒开缓存） ----
    suspend fun listCommunityMaterials(): DataResult<List<CommunityMaterialItem>>
    fun observeMistakeArchives(): Flow<DataResult<List<SubjectArchiveGroup>>>

    // ---- 智慧报告、人物画像与双向调节 ----
    suspend fun getPortrait(): DataResult<Portrait>
    suspend fun getWisdomReport(subjectId: String? = null): DataResult<WisdomReportPayload>
    suspend fun getProfileCalibration(scope: String = "global", scopeId: String? = null): DataResult<ProfileCalibrationState>
    suspend fun createProfileAdjustment(payload: ProfileAdjustmentCreatePayload): DataResult<ProfileCalibrationState>
    suspend fun undoProfileAdjustment(adjustmentId: String): DataResult<ProfileCalibrationState>
    suspend fun listMemories(tier: String? = null, subjectId: String? = null): DataResult<MemoryListOut>
    suspend fun getMasteryOverview(): DataResult<MasteryOverview>

    // ---- 会话、动态 RAG 范围、刷题、后台任务与 SSE 断线续流 ----
    suspend fun listChatSessions(): DataResult<List<ChatSession>>
    suspend fun listChatMessages(sessionId: String): DataResult<List<ChatMessage>>
    suspend fun updateSessionScope(sessionId: String, body: UpdateSessionScopeInput): DataResult<ChatSession>
    suspend fun batchChatSessions(body: SessionBatchInput): DataResult<SessionBatchResult>
    suspend fun restoreChatSession(sessionId: String): DataResult<RestoreSessionResult>
    suspend fun submitDrill(drillId: String, body: DrillSubmitRequest): DataResult<DrillGrade>
    suspend fun listWorkflows(status: String? = null): DataResult<List<WorkflowTask>>
    fun streamChatMessage(sessionId: String, input: SendMessageInput): Flow<ChatStreamEvent>

    // ---- 本地结构化学习记忆库（SQLite + FTS5 + 2-gram，三模绝对隔离） ----
    val localMemoryEngine: LocalMemoryEngine
    val memoryPromptAssembler: MemoryPromptAssembler
    val memoryExtractor: MemoryExtractor

    fun buildLocalMemoryContext(
        subjectId: String? = null,
        userQuery: String = "",
        isExamMode: Boolean = false,
        maxChars: Int = MemoryPromptAssembler.DEFAULT_MAX_CHARS,
        profileMode: ConnectionMode = currentRuntimeConfig().connectionMode,
    ): MemoryContextBundle

    fun searchLocalMemories(
        query: String = "",
        subjectId: String? = null,
        includeArchived: Boolean = false,
        profileMode: ConnectionMode = currentRuntimeConfig().connectionMode,
    ): List<MemoryEntry>

    fun upsertLocalMemory(
        entry: MemoryEntry,
        dedupeKey: String? = null,
    ): MemoryUpsertResult

    fun deleteLocalMemory(
        id: String,
        profileMode: ConnectionMode = currentRuntimeConfig().connectionMode,
    ): MemoryUndoToken?

    fun restoreLocalMemory(token: MemoryUndoToken): Boolean

    fun toggleLocalMemoryPin(
        id: String,
        profileMode: ConnectionMode = currentRuntimeConfig().connectionMode,
    ): MemoryEntry?
}

/**
 * 统一 Repository 实现：
 * - 动态读取 [AppConfig.useRealBackend] 与 [AppConfig.useMockCommunity] 实现分模块切真；
 * - 若未显式注入 [networkClient] 且处于默认演示态，仍可零参数构造并开箱可用；
 * - Android 端推荐通过 [create] 注入 `Context`，自动启用持久化配置、持久化 CookieJar 与 DataStore 秒开缓存。
 */
class MindNookRepositoryImpl(
    private val networkClient: MindNookNetworkClient? = null,
    private val mockDataSource: MockMindNookDataSource = MockMindNookDataSource(),
    private val localCache: LocalDataCache = InMemoryLocalDataCache(),
    private val useMockDataOverride: Boolean? = null,
    private val memoryStore: MemoryBackingStore = InMemoryMemoryStore(),
    private val directLlmClient: DirectLlmClient = DirectLlmClient.default,
    override val localSourceCache: LocalSourceCache? = null,
) : MindNookRepository {

    override val localMemoryEngine: LocalMemoryEngine = LocalMemoryEngine(memoryStore)
    override val memoryPromptAssembler: MemoryPromptAssembler = MemoryPromptAssembler(memoryStore)
    override val memoryExtractor: MemoryExtractor = MemoryExtractor(
        engine = localMemoryEngine,
        directLlmClient = directLlmClient,
    )

    /** 兼容旧版单元测试构造方法 `(networkClient, mockDataSource, useMockData)`。 */
    constructor(
        networkClient: MindNookNetworkClient? = null,
        mockDataSource: MockMindNookDataSource = MockMindNookDataSource(),
        useMockData: Boolean,
    ) : this(
        networkClient = networkClient,
        mockDataSource = mockDataSource,
        localCache = InMemoryLocalDataCache(),
        useMockDataOverride = useMockData,
    )

    private fun shouldUseMockCore(): Boolean = useMockDataOverride ?: !AppConfig.useRealBackend

    private fun shouldUseMockCommunity(): Boolean = useMockDataOverride ?: AppConfig.useMockCommunity

    private fun requireNetwork(): MindNookNetworkClient =
        networkClient ?: throw ApiError(
            detail = "尚未初始化真实网络客户端，请在设置中检查联调配置或使用 MindNookRepositoryImpl.create(context)。",
            statusCode = 0,
            code = "NETWORK_NOT_INITIALIZED",
            kind = ApiErrorKind.NETWORK,
            retryable = false,
        )

    private suspend fun <T> remoteCall(
        isAuthEndpoint: Boolean = false,
        emptyCheck: ((T) -> DataResult.Empty?)? = null,
        block: suspend (MindNookNetworkClient) -> T,
    ): DataResult<T> = try {
        val data = block(requireNetwork())
        emptyCheck?.invoke(data) ?: DataResult.Success(data)
    } catch (t: Throwable) {
        DataResult.Error(ApiErrorParser.fromThrowable(t))
    }

    override fun currentRuntimeConfig(): RuntimeConfigSnapshot = AppConfig.configFlow.value

    override fun updateRuntimeConfig(
        baseUrl: String?,
        useRealBackend: Boolean?,
        useMockCommunity: Boolean?,
        connectionMode: ConnectionMode?,
        directBaseUrl: String?,
        directApiKey: String?,
        directModel: String?,
    ): RuntimeConfigSnapshot {
        val updated = AppConfig.updateConfig(
            baseUrl = baseUrl,
            useRealBackend = useRealBackend,
            useMockCommunity = useMockCommunity,
            connectionMode = connectionMode,
            directBaseUrl = directBaseUrl,
            directApiKey = directApiKey,
            directModel = directModel,
        )
        networkClient?.rebuildIfBaseUrlChanged(updated.baseUrl)
        return updated
    }

    override fun clearDirectApiKey(): RuntimeConfigSnapshot = AppConfig.clearDirectApiKey()

    override suspend fun testServerConnection(overrideBaseUrl: String?): DataResult<AuthStatus> {
        if (!overrideBaseUrl.isNullOrBlank()) {
            updateRuntimeConfig(baseUrl = overrideBaseUrl)
        }
        return remoteCall(isAuthEndpoint = true) { client ->
            client.execute(true) { client.apiService.getAuthStatus() }
        }
    }

    override suspend fun getAuthStatus(): DataResult<AuthStatus> =
        if (shouldUseMockCore()) mockDataSource.getAuthStatus()
        else remoteCall(isAuthEndpoint = true) { it.execute(true) { it.apiService.getAuthStatus() } }

    override suspend fun login(username: String, password: String): DataResult<AuthStatus> =
        if (shouldUseMockCore()) mockDataSource.getAuthStatus()
        else remoteCall(isAuthEndpoint = true) {
            it.execute(true) { it.apiService.login(AuthLoginRequest(username, password)) }
        }

    override suspend fun logout(): DataResult<OkResponse> =
        if (shouldUseMockCore()) DataResult.Success(OkResponse(true))
        else remoteCall(isAuthEndpoint = true) { client ->
            val res = client.execute(true) { client.apiService.logout() }
            client.cookieJar.clearAll()
            res
        }

    override suspend fun getMyLlmConfig(): DataResult<UserLLMConfig> =
        if (shouldUseMockCore()) mockDataSource.getMyLlmConfig()
        else remoteCall { it.execute { it.apiService.getMyLlmConfig() } }

    override suspend fun updateMyLlmConfig(update: UserLLMConfigUpdate): DataResult<UserLLMConfig> =
        if (shouldUseMockCore()) mockDataSource.getMyLlmConfig()
        else remoteCall { it.execute { it.apiService.updateMyLlmConfig(update) } }

    override suspend fun getAvailableModels(): DataResult<AvailableModelsOut> =
        if (shouldUseMockCore()) mockDataSource.getAvailableModels()
        else remoteCall { it.execute { it.apiService.getAvailableModels() } }

    override suspend fun getOnboardingStatus(): DataResult<OnboardingStatusResponse> =
        if (shouldUseMockCore()) mockDataSource.getOnboardingStatus()
        else remoteCall { it.execute { it.apiService.getOnboardingStatus() } }

    override suspend fun submitOnboarding(payload: OnboardingSubmitPayload): DataResult<OnboardingSubmitResponse> =
        if (shouldUseMockCore()) mockDataSource.submitOnboarding(payload)
        else remoteCall { it.execute { it.apiService.submitOnboarding(payload) } }

    override suspend fun getHomeDashboard(subjectId: String?, alternativeIndex: Int?): DataResult<HomeDashboard> =
        if (shouldUseMockCore()) mockDataSource.getHomeDashboard()
        else remoteCall(
            emptyCheck = { home ->
                if (home.onboardingStatus == OnboardingState.PENDING) {
                    DataResult.Empty(EmptyReason.NOT_ONBOARDED, "请先完成 30 秒建档以生成今日学习建议。")
                } else null
            },
        ) { it.execute { it.apiService.getHome(subjectId, alternativeIndex) } }

    override suspend fun getTodayIntent(): DataResult<TodayIntent> =
        if (shouldUseMockCore()) mockDataSource.getTodayIntent()
        else remoteCall { it.execute { it.apiService.getTodayIntent() } }

    override suspend fun updateTodayIntent(update: TodayIntentUpdate): DataResult<TodayIntent> =
        if (shouldUseMockCore()) mockDataSource.updateTodayIntent(update)
        else remoteCall { it.execute { it.apiService.updateTodayIntent(update) } }

    override suspend fun listCourses(): DataResult<List<Course>> {
        val result = if (shouldUseMockCore()) {
            mockDataSource.listCourses()
        } else {
            remoteCall(
                emptyCheck = { list ->
                    if (list.isEmpty()) DataResult.Empty(EmptyReason.NO_MATERIALS, "还没有课程，先导入一份讲义或教材吧。")
                    else null
                },
            ) { it.execute { it.apiService.listCourses() } }
        }
        if (result is DataResult.Success) {
            localCache.saveCourses(result.data)
        }
        return result
    }

    /** 秒开课程列表：命中缓存先立刻返回，随后后台拉新并自动覆盖本地缓存。 */
    override fun observeCourses(): Flow<DataResult<List<Course>>> = flow {
        val cached = localCache.getCachedCourses()
        if (!cached.isNullOrEmpty()) {
            emit(DataResult.Success(cached))
        } else {
            emit(DataResult.Loading)
        }
        val fresh = listCourses()
        if (fresh is DataResult.Success || cached.isNullOrEmpty() || fresh is DataResult.Error) {
            emit(fresh)
        }
    }

    override suspend fun getSubjectWorkspace(subjectId: String): DataResult<SubjectWorkspacePayload> =
        if (shouldUseMockCore()) mockDataSource.getSubjectWorkspace(subjectId)
        else remoteCall { it.execute { it.apiService.getSubjectWorkspace(subjectId) } }

    override suspend fun updateSubjectStage(subjectId: String, stage: EnglishStage): DataResult<SubjectWorkspacePayload> =
        if (shouldUseMockCore()) mockDataSource.updateSubjectStage(subjectId, stage)
        else remoteCall {
            it.execute { it.apiService.updateSubjectStage(subjectId, UpdateSubjectStageRequest(stage)) }
        }

    override suspend fun updateSubjectMode(
        subjectId: String,
        notebookMode: String,
    ): DataResult<UpdateSubjectModeResponse> =
        if (shouldUseMockCore()) DataResult.Success(UpdateSubjectModeResponse(ok = true, notebookMode = notebookMode))
        else remoteCall {
            it.execute { it.apiService.updateSubjectMode(subjectId, UpdateSubjectModeRequest(notebookMode)) }
        }

    override suspend fun listDocuments(subjectId: String?): DataResult<List<DocumentItem>> =
        if (shouldUseMockCore()) mockDataSource.listDocuments()
        else remoteCall(
            emptyCheck = { docs ->
                if (docs.isEmpty()) DataResult.Empty(EmptyReason.NO_MATERIALS, "暂无已导入资料。")
                else null
            },
        ) { it.execute { it.apiService.listDocuments(subjectId = subjectId) } }

    /**
     * 上传学习资料（`POST /api/documents/upload`）：
     * 上传前严格校验文件体积 ≤ 10MB，超限直接返回明确中文错误。
     */
    override suspend fun uploadDocument(
        file: File,
        subjectId: String?,
        autoClassify: Boolean,
        tags: String,
    ): DataResult<DocumentItem> {
        runCatching { MultipartUploadHelper.validateFileForUpload(file) }.onFailure { err ->
            return DataResult.Error(ApiErrorParser.fromThrowable(err))
        }
        return if (shouldUseMockCore()) {
            mockDataSource.uploadDocument(file.name, subjectId)
        } else {
            remoteCall { client ->
                val filePart = MultipartUploadHelper.buildFilePart(file)
                val tagsPart = MultipartUploadHelper.textPart(tags)
                val subjectPart = subjectId?.takeIf { it.isNotBlank() && it != "none" }
                    ?.let { MultipartUploadHelper.textPart(it) }
                val autoClassifyPart = MultipartUploadHelper.textPart(autoClassify.toString())
                client.execute {
                    client.apiService.uploadDocument(
                        file = filePart,
                        tags = tagsPart,
                        subjectId = subjectPart,
                        autoClassify = autoClassifyPart,
                    )
                }
            }
        }
    }

    /**
     * 拍题识图 OCR 预览（`POST /api/ocr/preview`）：
     * 建议先调用 `ImageCompressor.compressToJpegUnderLimit` 压缩至 `<= 1MB` 后传入。
     */
    override suspend fun previewOcr(imageFile: File, mode: OcrMode): DataResult<OcrPreview> {
        runCatching { MultipartUploadHelper.validateFileForUpload(imageFile) }.onFailure { err ->
            return DataResult.Error(ApiErrorParser.fromThrowable(err))
        }
        return if (shouldUseMockCore()) {
            mockDataSource.previewOcr(imageFile.name, mode)
        } else {
            remoteCall { client ->
                val part = MultipartUploadHelper.buildFilePart(imageFile)
                client.execute { client.apiService.previewOcr(file = part, mode = mode.wireValue) }
            }
        }
    }

    override suspend fun getDocumentContext(
        documentId: String,
        page: Int?,
        chunkId: String?,
        quote: String?,
    ): DataResult<DocumentContextOut> =
        if (shouldUseMockCore()) mockDataSource.getDocumentContext(documentId, page)
        else remoteCall { it.execute { it.apiService.getDocumentContext(documentId, page, chunkId, quote) } }

    override suspend fun retryDocumentOcr(documentId: String, pages: List<Int>?): DataResult<DocumentItem> =
        if (shouldUseMockCore()) mockDataSource.listDocuments().let { res ->
            when (res) {
                is DataResult.Success -> DataResult.Success(res.data.first { it.id == documentId })
                is DataResult.Empty -> res
                is DataResult.Error -> res
                DataResult.Loading -> DataResult.Loading
            }
        }
        else remoteCall { it.execute { it.apiService.retryDocumentOcr(documentId, OcrRetryRequest(pages)) } }

    override suspend fun listCommunityMaterials(): DataResult<List<CommunityMaterialItem>> =
        if (shouldUseMockCommunity()) mockDataSource.listCommunityMaterials()
        else DataResult.Empty(
            reason = EmptyReason.NO_ITEMS,
            message = "资料社区后端接口正在接入中，请在设置中保持「社区使用本地示例数据」开启。",
        )

    /** 秒开错题归档：先吐本地缓存，后台拉新后自动覆盖缓存。 */
    override fun observeMistakeArchives(): Flow<DataResult<List<SubjectArchiveGroup>>> = flow {
        val cached = localCache.getCachedMistakeArchives()
        if (!cached.isNullOrEmpty()) {
            emit(DataResult.Success(cached))
        } else {
            emit(DataResult.Loading)
        }
        val fresh = mockDataSource.listMistakeArchives()
        if (fresh is DataResult.Success) {
            localCache.saveMistakeArchives(fresh.data)
            emit(fresh)
        } else if (cached.isNullOrEmpty() || fresh is DataResult.Error) {
            emit(fresh)
        }
    }

    override suspend fun getPortrait(): DataResult<Portrait> =
        if (shouldUseMockCore()) mockDataSource.getPortrait()
        else remoteCall { it.execute { it.apiService.getMemoryPortrait() } }

    override suspend fun getWisdomReport(subjectId: String?): DataResult<WisdomReportPayload> =
        if (shouldUseMockCore()) mockDataSource.getWisdomReport()
        else remoteCall { it.execute { it.apiService.getWisdomReport(subjectId) } }

    override suspend fun getProfileCalibration(scope: String, scopeId: String?): DataResult<ProfileCalibrationState> =
        if (shouldUseMockCore()) mockDataSource.getProfileCalibration()
        else remoteCall { it.execute { it.apiService.getProfileAdjustments(scope, scopeId) } }

    override suspend fun createProfileAdjustment(
        payload: ProfileAdjustmentCreatePayload,
    ): DataResult<ProfileCalibrationState> =
        if (shouldUseMockCore()) mockDataSource.createProfileAdjustment(payload)
        else remoteCall { it.execute { it.apiService.createProfileAdjustment(payload) } }

    override suspend fun undoProfileAdjustment(adjustmentId: String): DataResult<ProfileCalibrationState> =
        if (shouldUseMockCore()) mockDataSource.undoProfileAdjustment(adjustmentId)
        else remoteCall { it.execute { it.apiService.undoProfileAdjustment(adjustmentId) } }

    override suspend fun listMemories(tier: String?, subjectId: String?): DataResult<MemoryListOut> =
        if (shouldUseMockCore()) DataResult.Success(MemoryListOut())
        else remoteCall { it.execute { it.apiService.listMemories(tier = tier, subjectId = subjectId) } }

    override suspend fun getMasteryOverview(): DataResult<MasteryOverview> =
        if (shouldUseMockCore()) DataResult.Success(MasteryOverview())
        else remoteCall { it.execute { it.apiService.getMasteryOverview() } }

    override suspend fun listChatSessions(): DataResult<List<ChatSession>> =
        if (shouldUseMockCore()) mockDataSource.listChatSessions()
        else remoteCall { it.execute { it.apiService.listChatSessions() } }

    override suspend fun listChatMessages(sessionId: String): DataResult<List<ChatMessage>> =
        if (shouldUseMockCore()) mockDataSource.listChatMessages(sessionId)
        else remoteCall { it.execute { it.apiService.listChatMessages(sessionId) } }

    override suspend fun updateSessionScope(
        sessionId: String,
        body: UpdateSessionScopeInput,
    ): DataResult<ChatSession> =
        if (shouldUseMockCore()) mockDataSource.updateSessionScope(sessionId, body)
        else remoteCall { it.execute { it.apiService.updateChatSessionScope(sessionId, body) } }

    override suspend fun batchChatSessions(body: SessionBatchInput): DataResult<SessionBatchResult> =
        if (shouldUseMockCore()) DataResult.Success(SessionBatchResult(ok = true, affected = body.sessionIds.size))
        else remoteCall { it.execute { it.apiService.batchChatSessions(body) } }

    override suspend fun restoreChatSession(sessionId: String): DataResult<RestoreSessionResult> =
        if (shouldUseMockCore()) DataResult.Success(RestoreSessionResult(ok = true, id = sessionId))
        else remoteCall { it.execute { it.apiService.restoreChatSession(sessionId) } }

    override suspend fun submitDrill(drillId: String, body: DrillSubmitRequest): DataResult<DrillGrade> =
        if (shouldUseMockCore()) mockDataSource.submitDrill(drillId, body)
        else remoteCall { it.execute { it.apiService.submitChatDrill(drillId, body) } }

    override suspend fun listWorkflows(status: String?): DataResult<List<WorkflowTask>> =
        if (shouldUseMockCore()) mockDataSource.listWorkflows()
        else remoteCall { it.execute { it.apiService.listWorkflows(status = status) }.normalizedItems() }

    override fun streamChatMessage(sessionId: String, input: SendMessageInput): Flow<ChatStreamEvent> =
        if (shouldUseMockCore()) mockDataSource.streamChatMessage(sessionId, input)
        else requireNetwork().sseResumeClient.streamChatMessage(sessionId, input)

    override fun buildLocalMemoryContext(
        subjectId: String?,
        userQuery: String,
        isExamMode: Boolean,
        maxChars: Int,
        profileMode: ConnectionMode,
    ): MemoryContextBundle = memoryPromptAssembler.buildContext(
        profileMode = profileMode,
        subjectId = subjectId,
        userQuery = userQuery,
        isExamMode = isExamMode,
        maxChars = maxChars,
    )

    override fun searchLocalMemories(
        query: String,
        subjectId: String?,
        includeArchived: Boolean,
        profileMode: ConnectionMode,
    ): List<MemoryEntry> = localMemoryEngine.search(
        profileMode = profileMode,
        query = query,
        subjectId = subjectId,
        includeArchived = includeArchived,
    )

    override fun upsertLocalMemory(
        entry: MemoryEntry,
        dedupeKey: String?,
    ): MemoryUpsertResult = localMemoryEngine.upsert(entry = entry, dedupeKey = dedupeKey)

    override fun deleteLocalMemory(
        id: String,
        profileMode: ConnectionMode,
    ): MemoryUndoToken? = localMemoryEngine.delete(id = id, profileMode = profileMode)

    override fun restoreLocalMemory(token: MemoryUndoToken): Boolean =
        localMemoryEngine.restore(token)

    override fun toggleLocalMemoryPin(
        id: String,
        profileMode: ConnectionMode,
    ): MemoryEntry? = localMemoryEngine.togglePin(id = id, profileMode = profileMode)

    companion object {
        /** Android 端推荐工厂：自动初始化持久化配置、持久化 CookieJar、DataStore 本地缓存与 SQLite FTS5 本地记忆库。 */
        fun create(context: Context, enableLogging: Boolean = false): MindNookRepositoryImpl {
            val appContext = context.applicationContext
            AppConfig.init(appContext)
            val cookieJar = PersistentCookieJar(SharedPreferencesCookieStorage(appContext))
            val client = MindNookNetworkClient(
                initialBaseUrl = AppConfig.baseUrl,
                cookieJar = cookieJar,
                enableLogging = enableLogging,
                autoObserveConfig = true,
            )
            return MindNookRepositoryImpl(
                networkClient = client,
                localCache = DataStoreLocalDataCache.create(appContext),
                memoryStore = LocalMemoryDatabase(appContext),
                localSourceCache = LocalSourceCache.create(appContext),
            )
        }
    }
}
