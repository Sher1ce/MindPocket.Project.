package cn.mindnook.mobile.data.network

import cn.mindnook.mobile.model.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

/**
 * MindNook FastAPI 后端 Retrofit 接口声明。
 *
 * 最高事实源：所有路径、HTTP 方法与参数均 1:1 核对自 `MindNook-src` 的
 * `frontend/src/api/client/` 与 `backend/app/routers/knowledge/profile.py`。
 * 注意 Retrofit `baseUrl` 已包含 `/api/` 前缀，因此此处使用相对路径（不带前导 `/`）。
 */
interface MindNookApiService {

    // ---- 1. 认证与个人 LLM 配置 ----

    @GET("auth/status")
    suspend fun getAuthStatus(): Response<AuthStatus>

    @POST("auth/login")
    suspend fun login(@Body body: AuthLoginRequest): Response<AuthStatus>

    @POST("auth/register")
    suspend fun register(@Body body: AuthRegisterRequest): Response<AuthStatus>

    @POST("auth/logout")
    suspend fun logout(): Response<OkResponse>

    @PATCH("auth/profile")
    suspend fun updateAuthProfile(@Body body: AuthProfileUpdateRequest): Response<AuthUser>

    @GET("system/my-llm-config")
    suspend fun getMyLlmConfig(): Response<UserLLMConfig>

    @PUT("system/my-llm-config")
    suspend fun updateMyLlmConfig(@Body body: UserLLMConfigUpdate): Response<UserLLMConfig>

    @DELETE("system/my-llm-config")
    suspend fun deleteMyLlmConfig(): Response<UserLLMConfig>

    @GET("system/available-models")
    suspend fun getAvailableModels(): Response<AvailableModelsOut>

    // ---- 2. 4 步冷启动建档、今日意图与首页聚合（对齐 profile.py & client/home.ts） ----

    @GET("onboarding/status")
    suspend fun getOnboardingStatus(): Response<OnboardingStatusResponse>

    @POST("onboarding")
    suspend fun submitOnboarding(@Body body: OnboardingSubmitPayload): Response<OnboardingSubmitResponse>

    @GET("today-intent")
    suspend fun getTodayIntent(): Response<TodayIntent>

    @PUT("today-intent")
    suspend fun updateTodayIntent(@Body body: TodayIntentUpdate): Response<TodayIntent>

    @GET("home")
    suspend fun getHome(
        @Query("subject_id") subjectId: String? = null,
        @Query("alternative_index") alternativeIndex: Int? = null,
    ): Response<HomeDashboard>

    // ---- 3. 课程、学科工作区（含英语阶段折叠）与资料/OCR ----

    @GET("courses")
    suspend fun listCourses(): Response<List<Course>>

    @GET("courses/{course_id}")
    suspend fun getCourse(@Path("course_id") courseId: String): Response<Course>

    @GET("courses/{course_id}/generation")
    suspend fun getCourseGenerationStatus(@Path("course_id") courseId: String): Response<CourseGenerationSnapshot>

    @GET("subjects")
    suspend fun listSubjects(): Response<List<Subject>>

    @GET("subjects/{subject_id}/workspace")
    suspend fun getSubjectWorkspace(@Path("subject_id") subjectId: String): Response<SubjectWorkspacePayload>

    @PUT("subjects/{subject_id}/stage")
    suspend fun updateSubjectStage(
        @Path("subject_id") subjectId: String,
        @Body body: UpdateSubjectStageRequest,
    ): Response<SubjectWorkspacePayload>

    @PUT("subjects/{subject_id}/mode")
    suspend fun updateSubjectMode(
        @Path("subject_id") subjectId: String,
        @Body body: UpdateSubjectModeRequest,
    ): Response<UpdateSubjectModeResponse>

    @GET("documents")
    suspend fun listDocuments(
        @Query("q") query: String? = null,
        @Query("tag") tag: String? = null,
        @Query("subject_id") subjectId: String? = null,
    ): Response<List<DocumentItem>>

    @Multipart
    @POST("documents/upload")
    suspend fun uploadDocument(
        @Part file: MultipartBody.Part,
        @Part("tags") tags: RequestBody? = null,
        @Part("subject_id") subjectId: RequestBody? = null,
        @Part("auto_classify") autoClassify: RequestBody? = null,
        @Part("background") background: RequestBody? = null,
        @Part("ai_enhance") aiEnhance: RequestBody? = null,
    ): Response<DocumentItem>

    @Multipart
    @POST("ocr/preview")
    suspend fun previewOcr(
        @Part file: MultipartBody.Part,
        @Query("mode") mode: String = "fast",
    ): Response<OcrPreview>

    @GET("documents/parse-queue")
    suspend fun getParseQueue(): Response<ParseQueueOut>

    @POST("documents/{doc_id}/ocr/retry")
    suspend fun retryDocumentOcr(
        @Path("doc_id") documentId: String,
        @Body body: OcrRetryRequest = OcrRetryRequest(),
    ): Response<DocumentItem>

    @GET("documents/{doc_id}/context")
    suspend fun getDocumentContext(
        @Path("doc_id") documentId: String,
        @Query("page") page: Int? = null,
        @Query("chunk_id") chunkId: String? = null,
        @Query("quote") quote: String? = null,
    ): Response<DocumentContextOut>

    // ---- 4. 智慧报告、人物画像、记忆库、双向画像调节与撤销 ----

    @GET("wisdom/report")
    suspend fun getWisdomReport(@Query("subject_id") subjectId: String? = null): Response<WisdomReportPayload>

    @GET("profile/adjustments")
    suspend fun getProfileAdjustments(
        @Query("scope") scope: String = "global",
        @Query("scope_id") scopeId: String? = null,
    ): Response<ProfileCalibrationState>

    @POST("profile/adjustments")
    suspend fun createProfileAdjustment(
        @Body body: ProfileAdjustmentCreatePayload,
    ): Response<ProfileCalibrationState>

    @POST("profile/adjustments/{adjustment_id}/undo")
    suspend fun undoProfileAdjustment(
        @Path("adjustment_id") adjustmentId: String,
    ): Response<ProfileCalibrationState>

    @GET("memories")
    suspend fun listMemories(
        @Query("tier") tier: String? = null,
        @Query("subject_id") subjectId: String? = null,
        @Query("status") status: String? = null,
        @Query("limit") limit: Int? = null,
    ): Response<MemoryListOut>

    @PATCH("memories/{memory_id}")
    suspend fun updateMemory(
        @Path("memory_id") memoryId: String,
        @Body body: MemoryUpdateInput,
    ): Response<LearnerMemory>

    @DELETE("memories/{memory_id}")
    suspend fun deleteMemory(@Path("memory_id") memoryId: String): Response<OkResponse>

    @GET("memories/portrait")
    suspend fun getMemoryPortrait(): Response<Portrait>

    @POST("memories/portrait/refresh")
    suspend fun refreshMemoryPortrait(): Response<Portrait>

    @GET("knowledge-points")
    suspend fun listKnowledgePoints(
        @Query("subject_id") subjectId: String? = null,
        @Query("q") query: String? = null,
    ): Response<List<KnowledgePoint>>

    @GET("knowledge-points/{point_id}/evidence")
    suspend fun getKnowledgeEvidence(@Path("point_id") pointId: String): Response<List<EvidenceItem>>

    @GET("mastery/overview")
    suspend fun getMasteryOverview(): Response<MasteryOverview>

    // ---- 5. 会话、动态 RAG 范围、刷题/测验与后台任务 ----

    @GET("chat/sessions")
    suspend fun listChatSessions(): Response<List<ChatSession>>

    @POST("chat/sessions")
    suspend fun createChatSession(@Body body: CreateSessionRequest): Response<ChatSession>

    @GET("chat/sessions/{session_id}/messages")
    suspend fun listChatMessages(@Path("session_id") sessionId: String): Response<List<ChatMessage>>

    @POST("chat/sessions/{session_id}/messages")
    suspend fun sendChatMessage(
        @Path("session_id") sessionId: String,
        @Body body: SendMessageInput,
    ): Response<SendMessageResponse>

    @PATCH("chat/sessions/{session_id}")
    suspend fun renameChatSession(
        @Path("session_id") sessionId: String,
        @Body body: RenameSessionRequest,
    ): Response<ChatSession>

    @PATCH("chat/sessions/{session_id}/scope")
    suspend fun updateChatSessionScope(
        @Path("session_id") sessionId: String,
        @Body body: UpdateSessionScopeInput,
    ): Response<ChatSession>

    @DELETE("chat/sessions/{session_id}")
    suspend fun deleteChatSession(@Path("session_id") sessionId: String): Response<OkResponse>

    @POST("chat/sessions/{session_id}/restore")
    suspend fun restoreChatSession(@Path("session_id") sessionId: String): Response<RestoreSessionResult>

    @POST("chat/sessions/batch")
    suspend fun batchChatSessions(@Body body: SessionBatchInput): Response<SessionBatchResult>

    @POST("chat/sessions/drills/{drill_id}/submit")
    suspend fun submitChatDrill(
        @Path("drill_id") drillId: String,
        @Body body: DrillSubmitRequest,
    ): Response<DrillGrade>

    @GET("quizzes")
    suspend fun listQuizzes(@Query("subject_id") subjectId: String? = null): Response<List<QuizSummary>>

    @POST("quizzes/generate")
    suspend fun generateQuiz(@Body body: QuizGenerateRequest): Response<Quiz>

    @GET("quizzes/{quiz_id}")
    suspend fun getQuiz(@Path("quiz_id") quizId: String): Response<Quiz>

    @POST("quizzes/{quiz_id}/submit")
    suspend fun submitQuiz(
        @Path("quiz_id") quizId: String,
        @Body body: QuizSubmitRequest,
    ): Response<QuizResult>

    @GET("workflows")
    suspend fun listWorkflows(
        @Query("status") status: String? = null,
        @Query("limit") limit: Int? = null,
    ): Response<WorkflowListResponse>

    @POST("agent/runs/{run_id}/confirm")
    suspend fun confirmAgentRun(
        @Path("run_id") runId: String,
        @Body body: AgentRunConfirmRequest,
    ): Response<AgentRunActionResult>

    @POST("agent/runs/{run_id}/revise")
    suspend fun reviseAgentRun(
        @Path("run_id") runId: String,
        @Body body: AgentRunReviseInput,
    ): Response<AgentRunActionResult>

    @POST("agent/runs/{run_id}/undo")
    suspend fun undoAgentRun(
        @Path("run_id") runId: String,
        @Body body: AgentRunStepRequest,
    ): Response<AgentRunActionResult>

    @POST("agent/runs/{run_id}/retry")
    suspend fun retryAgentRun(
        @Path("run_id") runId: String,
        @Body body: AgentRunStepRequest,
    ): Response<AgentRunActionResult>
}
