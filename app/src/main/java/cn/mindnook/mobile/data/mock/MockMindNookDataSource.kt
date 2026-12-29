package cn.mindnook.mobile.data.mock

import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.network.ApiError
import cn.mindnook.mobile.data.network.ApiErrorKind
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.network.EmptyReason
import cn.mindnook.mobile.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * 可交互的本地 Mock 数据源：
 * - 支持通过 [AppConfig.mockScenario] 一键切换「加载中 / 正常数据 / 空数据（未建档 vs 无资料） / 网络报错重试」；
 * - 支持在内存中真实变更英语阶段轨道、今日意图、双向画像调节/撤销、会话范围与刷题判分，便于窗口 B 完整跑通交互闭环。
 */
class MockMindNookDataSource {

    private var currentEnglishStage: EnglishStage = EnglishStage.CET6
    private var currentTodayIntent: TodayIntent = MockStudentFixtures.todayIntent()
    private var currentCalibration: ProfileCalibrationState = MockStudentFixtures.initialCalibration()
    private var currentOnboarding: OnboardingStatusResponse = MockStudentFixtures.onboardingCompleted()
    private val sessions: MutableList<ChatSession> = MockStudentFixtures.chatSessions().toMutableList()
    private val messagesBySession: MutableMap<String, MutableList<ChatMessage>> = mutableMapOf(
        MockStudentFixtures.SESSION_MATH_ID to MockStudentFixtures.mathSessionMessages().toMutableList(),
    )

    private suspend fun <T> withScenario(
        allowEmptyNoMaterials: Boolean = false,
        block: () -> T,
    ): DataResult<T> {
        if (AppConfig.mockLatencyMs > 0L) delay(AppConfig.mockLatencyMs)
        return when (AppConfig.mockScenario) {
            AppConfig.MockScenario.LOADING -> DataResult.Loading
            AppConfig.MockScenario.EMPTY_NOT_ONBOARDED -> DataResult.Empty(
                reason = EmptyReason.NOT_ONBOARDED,
                message = "还没有完成 30 秒冷启动建档，建档后即可生成你的今日学习建议。",
            )
            AppConfig.MockScenario.EMPTY_NO_MATERIALS -> if (allowEmptyNoMaterials) {
                DataResult.Empty(
                    reason = EmptyReason.NO_MATERIALS,
                    message = "当前还没有导入课程讲义或教材，点右上角导入 PDF 或拍题即可开始。",
                )
            } else {
                DataResult.Success(block())
            }
            AppConfig.MockScenario.NETWORK_ERROR -> DataResult.Error(
                ApiError(
                    detail = "无法连接后端，请检查校园网或局域网服务状态后重试。",
                    statusCode = 0,
                    code = "MOCK_NETWORK_ERROR",
                    kind = ApiErrorKind.NETWORK,
                    retryable = true,
                ),
            )
            AppConfig.MockScenario.NORMAL -> DataResult.Success(block())
        }
    }

    suspend fun getAuthStatus(): DataResult<AuthStatus> = withScenario { MockStudentFixtures.authStatus() }

    suspend fun getMyLlmConfig(): DataResult<UserLLMConfig> = withScenario { MockStudentFixtures.llmConfig() }

    suspend fun getAvailableModels(): DataResult<AvailableModelsOut> =
        withScenario { MockStudentFixtures.availableModels() }

    suspend fun getOnboardingStatus(): DataResult<OnboardingStatusResponse> = withScenario {
        if (AppConfig.mockScenario == AppConfig.MockScenario.EMPTY_NOT_ONBOARDED) {
            OnboardingStatusResponse(
                status = OnboardingState.PENDING,
                recommendedSubjects = listOf("高等数学", "大学英语", "程序设计"),
            )
        } else {
            currentOnboarding
        }
    }

    suspend fun submitOnboarding(payload: OnboardingSubmitPayload): DataResult<OnboardingSubmitResponse> =
        withScenario {
            val state = if (payload.action == "skip") OnboardingState.SKIPPED else OnboardingState.COMPLETED
            payload.englishStage?.let { currentEnglishStage = it }
            val snapshot = OnboardingProfileSnapshot(
                grade = payload.grade ?: "大一上",
                major = payload.major ?: "计算机科学与技术",
                subjects = payload.subjects ?: emptyList(),
                englishStage = payload.englishStage ?: currentEnglishStage,
                goalType = payload.goalType ?: OnboardingGoalType.FINAL_SPRINT,
                goalLabel = payload.goalLabel,
                targetDate = payload.targetDate,
                baselineLevel = payload.baselineLevel ?: BaselineLevel.INTERMEDIATE,
                dailyBudgetMinutes = payload.dailyBudgetMinutes ?: 45,
                teachingPreference = payload.teachingPreference ?: TeachingPreference.EXAMPLES_FIRST,
            )
            currentOnboarding = OnboardingStatusResponse(status = state, profile = snapshot)
            OnboardingSubmitResponse(
                status = state,
                profile = snapshot,
                createdSubjectIds = listOf(MockStudentFixtures.SUBJECT_MATH_ID, MockStudentFixtures.SUBJECT_ENGLISH_ID),
            )
        }

    suspend fun getHomeDashboard(): DataResult<HomeDashboard> = withScenario(allowEmptyNoMaterials = false) {
        MockStudentFixtures.homeDashboard(currentEnglishStage).copy(todayIntent = currentTodayIntent)
    }

    suspend fun getTodayIntent(): DataResult<TodayIntent> = withScenario { currentTodayIntent }

    suspend fun updateTodayIntent(update: TodayIntentUpdate): DataResult<TodayIntent> = withScenario {
        currentTodayIntent = currentTodayIntent.copy(
            subjectId = update.subjectId ?: currentTodayIntent.subjectId,
            goal = update.goal ?: currentTodayIntent.goal,
            dailyBudgetMinutes = update.dailyBudgetMinutes ?: currentTodayIntent.dailyBudgetMinutes,
            mode = update.mode ?: currentTodayIntent.mode,
        )
        currentTodayIntent
    }

    suspend fun listCourses(): DataResult<List<Course>> = withScenario(allowEmptyNoMaterials = true) {
        MockStudentFixtures.courses(currentEnglishStage)
    }

    suspend fun getSubjectWorkspace(subjectId: String): DataResult<SubjectWorkspacePayload> =
        withScenario(allowEmptyNoMaterials = true) {
            if (subjectId == MockStudentFixtures.SUBJECT_ENGLISH_ID) {
                MockStudentFixtures.englishWorkspace(currentEnglishStage)
            } else {
                MockStudentFixtures.mathWorkspace()
            }
        }

    suspend fun updateSubjectStage(subjectId: String, stage: EnglishStage): DataResult<SubjectWorkspacePayload> =
        withScenario {
            if (subjectId == MockStudentFixtures.SUBJECT_ENGLISH_ID) {
                currentEnglishStage = stage
            }
            MockStudentFixtures.englishWorkspace(currentEnglishStage)
        }

    suspend fun listDocuments(): DataResult<List<DocumentItem>> = withScenario(allowEmptyNoMaterials = true) {
        MockStudentFixtures.documents()
    }

    suspend fun getDocumentContext(documentId: String, page: Int?): DataResult<DocumentContextOut> = withScenario {
        DocumentContextOut(
            documentId = documentId,
            hasPdf = true,
            chunks = listOf(
                DocumentContextChunk(
                    chunkId = "chunk-gaoshu-p134-02",
                    ordinal = 2,
                    locator = "p.${page ?: 134}",
                    page = page ?: 134,
                    text = "注意：若 lim f'(x)/g'(x) 不存在（且非无穷大），不能断定 lim f(x)/g(x) 不存在，此时洛必达法则失效，需改用其他方法求极限。",
                    target = true,
                    highlight = HighlightRange(start = 3, end = 44),
                ),
            ),
        )
    }

    suspend fun getPortrait(): DataResult<Portrait> = withScenario { MockStudentFixtures.portrait() }

    suspend fun getWisdomReport(): DataResult<WisdomReportPayload> = withScenario { MockStudentFixtures.wisdomReport() }

    suspend fun getProfileCalibration(): DataResult<ProfileCalibrationState> = withScenario { currentCalibration }

    suspend fun createProfileAdjustment(
        payload: ProfileAdjustmentCreatePayload,
    ): DataResult<ProfileCalibrationState> = withScenario {
        val valueStr = (payload.value as? JsonPrimitive)?.contentOrNull ?: payload.value.toString()
        val record = ProfileAdjustmentRecord(
            id = "adj-user-${currentCalibration.adjustments.size + 1}",
            actor = "user",
            action = payload.action,
            scope = payload.scope,
            scopeId = payload.scopeId,
            field = payload.field,
            fieldLabel = when (payload.field) {
                "difficulty_level" -> "题目难度"
                "primary_goal" -> "主攻目标"
                "teaching_preference" -> "教学偏好"
                "weakness_tag" -> "薄弱点状态"
                else -> payload.field
            },
            title = payload.reason ?: "用户手动校准 ${payload.field}",
            newValue = valueStr,
            reason = payload.reason,
            createdAt = "2026-12-18T19:50:00Z",
            undone = false,
            canUndo = true,
        )
        val newDifficulty = if (payload.field == "difficulty_level") {
            (payload.value as? JsonPrimitive)?.intOrNull ?: currentCalibration.difficultyLevel
        } else {
            currentCalibration.difficultyLevel
        }
        val locked = if (payload.action == ProfileAdjustmentAction.LOCK) {
            (currentCalibration.lockedFields + payload.field).distinct()
        } else {
            currentCalibration.lockedFields
        }
        currentCalibration = currentCalibration.copy(
            difficultyLevel = newDifficulty,
            lockedFields = locked,
            adjustments = listOf(record) + currentCalibration.adjustments,
        )
        currentCalibration
    }

    suspend fun undoProfileAdjustment(adjustmentId: String): DataResult<ProfileCalibrationState> = withScenario {
        val updated = currentCalibration.adjustments.map { item ->
            if (item.id == adjustmentId) item.copy(undone = true, canUndo = false) else item
        }
        currentCalibration = currentCalibration.copy(adjustments = updated)
        currentCalibration
    }

    suspend fun listChatSessions(): DataResult<List<ChatSession>> = withScenario { sessions.toList() }

    suspend fun listChatMessages(sessionId: String): DataResult<List<ChatMessage>> = withScenario {
        messagesBySession[sessionId]?.toList().orEmpty()
    }

    suspend fun updateSessionScope(
        sessionId: String,
        body: UpdateSessionScopeInput,
    ): DataResult<ChatSession> = withScenario {
        val idx = sessions.indexOfFirst { it.id == sessionId }
        val existing = sessions.getOrNull(idx) ?: sessions.first()
        val updated = existing.copy(
            documentIds = body.documentIds,
            scopeMode = body.scopeMode ?: existing.scopeMode,
            excludedIds = body.excludedIds ?: existing.excludedIds,
            subjectId = body.subjectId ?: existing.subjectId,
        )
        if (idx >= 0) sessions[idx] = updated
        updated
    }

    suspend fun submitDrill(drillId: String, body: DrillSubmitRequest): DataResult<DrillGrade> = withScenario {
        val isCorrect = body.answer.trim().equals("B", ignoreCase = true)
        if (drillId == MockLessonFixtures.DRILL_ENG_INVERSION_ID) {
            DrillGrade(
                drillId = drillId,
                questionId = "q-cet6-inversion-02",
                correct = isCorrect,
                score = if (isCorrect) 1.0 else 0.0,
                independent = !body.usedHint && !body.usedAnswer,
                evidenceIds = listOf("ev-mock-drill-eng-02"),
                redoVerified = false,
                correctAnswer = "B",
                explanation = "Not only 位于句首触发部分倒装，需借用过去式助动词 did 提前到主语 he 之前，实义动词还原为 meet（did he meet）；A 漏倒装，C 错把实义动词提前。",
            )
        } else {
            DrillGrade(
                drillId = drillId,
                questionId = "q-lhopital-01",
                correct = isCorrect,
                score = if (isCorrect) 1.0 else 0.0,
                independent = !body.usedHint && !body.usedAnswer,
                evidenceIds = listOf("ev-mock-drill-01"),
                redoVerified = false,
                correctAnswer = "B",
                explanation = "拆分为 1 + (cos x)/x 后，因 |cos x| <= 1 且 1/x → 0，极限为 1；直接求导后 1 - sin x 振荡，仅说明洛必达法则不适用。",
            )
        }
    }

    suspend fun listWorkflows(): DataResult<List<WorkflowTask>> = withScenario { MockStudentFixtures.workflows() }

    fun streamChatMessage(sessionId: String, input: SendMessageInput): Flow<ChatStreamEvent> = flow {
        if (AppConfig.mockScenario == AppConfig.MockScenario.NETWORK_ERROR) {
            throw ApiError("模拟弱网断开：无法连接流式服务。", 0, code = "MOCK_NETWORK_ERROR")
        }
        val raw = input.content
        val cleanQuestion = raw.substringAfter("】", raw).trim()
        val lower = raw.lowercase()
        val isEnglishContext = sessionId == MockStudentFixtures.SESSION_ENGLISH_ID ||
            listOf("英语", "语法", "倒装", "seldom", "not only", "cet", "have i read", "did he meet").any { it in lower }
        val isCppContext = listOf("c++", "指针", "内存", "const", "stl", "虚函数").any { it in lower }
        val isMathContext = listOf("高数", "数学", "洛必达", "极限", "等价无穷小", "导数", "sin x", "tan x").any { it in lower }

        val turnId = "mock-turn-${System.currentTimeMillis()}"
        emit(ChatStreamEvent.TurnProgress(turnId, 1))

        when {
            isEnglishContext -> {
                emit(ChatStreamEvent.Stage(ResearchStage(stage = "local_search", detail = "正在结合大学英语语法讲义为你拆解…")))
                if (AppConfig.mockLatencyMs > 0L) delay(AppConfig.mockLatencyMs)
                val isExample1 = listOf("例题一", "例题 1", "例1", "seldom", "第一道").any { it in lower }
                val isExample2 = listOf("例题二", "例题 2", "例2", "not only", "第二道").any { it in lower }
                val reply = when {
                    isExample1 ->
                        "关于例题 1（Seldom ______ such a clear explanation...），我们用 3 步彻底看懂为什么选 B（have I read）：\n\n" +
                            "1. 看句首信号词：Seldom（很少）是否定副词跑到了句首，只要它站句首，后面就必须用「一般疑问句语序（部分倒装）」——所以先排除没倒装的 A（I have read）。\n\n" +
                            "2. 只提前助动词：英语不能把实义动词 read 直接搬到主语前面，所以 C（read I）直接淘汰。\n\n" +
                            "3. 选对时态：这句话表达“我至今很少读到过这么清晰的解释”，强调整段经历的积累，用现在完成时 have read，把助动词 have 提前就是 B（have I read）；而 D（did I read）只表示过去某一次动作，语境不如完成时准确。"
                    isExample2 ->
                        "关于例题 2（Not only ______ the deadline...）：\n\n" +
                            "1. Not only...but also... 遵守「前倒后不倒」，只需把前半句变成疑问句语序；\n\n" +
                            "2. 后半句 revised 是过去时，所以前半句请出过去式助动词 did 放在主语 he 前面；\n\n" +
                            "3. 助动词 did 已经承担了过去时态，后面的动词 met 必须还原成原形 meet，所以正确答案是 did he meet。"
                    else ->
                        "判断这类倒装句，记住核心口诀就够了：\n\n" +
                            "1. 只要 Never / Seldom / Little / Not only 这些否定词站在句首，后面紧跟的半句就照搬「一般疑问句语序」；\n\n" +
                            "2. 把助动词（do / does / did / have / 情态动词）提到主语前面，实义动词留在原位并还原。\n\n" +
                            "把具体卡住的句子发给我，我带你逐词还原语序。"
                }
                emit(ChatStreamEvent.TurnProgress(turnId, 2))
                emit(ChatStreamEvent.Delta(reply))
                emit(ChatStreamEvent.TurnProgress(turnId, 3))
                emit(ChatStreamEvent.Done(messageId = "msg-mock-eng-${System.currentTimeMillis()}", userMessageId = "msg-u-eng"))
            }

            isCppContext -> {
                emit(ChatStreamEvent.Stage(ResearchStage(stage = "local_search", detail = "正在结合 C++ 内存与指针讲义拆解…")))
                if (AppConfig.mockLatencyMs > 0L) delay(AppConfig.mockLatencyMs)
                val reply = "区分 `const` 指针，记住最稳的「盯住星号 *」法则：\n\n" +
                    "1. `const` 在 `*` 左边（`const int* p`）：锁死的是 `*p`（指向的值），所以 `*p = 15` 报错，但 `p = &b` 可以改指向；\n\n" +
                    "2. `const` 在 `*` 右边（`int* const p`）：锁死的是 `p`（指针自己的指向），所以 `p = &b` 报错，但 `*p = 99` 可以改值。\n\n" +
                    "读声明时从右往左念，一眼就能判断哪行会编译报错。"
                emit(ChatStreamEvent.TurnProgress(turnId, 2))
                emit(ChatStreamEvent.Delta(reply))
                emit(ChatStreamEvent.TurnProgress(turnId, 3))
                emit(ChatStreamEvent.Done(messageId = "msg-mock-cpp-${System.currentTimeMillis()}", userMessageId = "msg-u-cpp"))
            }

            isMathContext -> {
                emit(ChatStreamEvent.Stage(ResearchStage(stage = "local_search", detail = "正在结合高数极限讲义为你拆解…")))
                if (AppConfig.mockLatencyMs > 0L) delay(AppConfig.mockLatencyMs)
                val reply = "求这类极限按下面 3 步排查最稳妥：\n\n" +
                    "1. 先代值确认是不是 0/0 或 ∞/∞ 型，非未定式千万别直接求导；\n\n" +
                    "2. 整体乘除因子优先用等价无穷小或提公因式化简（例如 tan x - sin x 先提 tan x）；\n\n" +
                    "3. 求导后一旦出现 sin x / cos x 震荡，说明洛必达法则失效（不是原极限不存在），退回原式改用同除最高次幂或夹逼定理。"
                emit(ChatStreamEvent.TurnProgress(turnId, 2))
                emit(ChatStreamEvent.Delta(reply))
                emit(ChatStreamEvent.TurnProgress(turnId, 3))
                emit(ChatStreamEvent.Done(messageId = "msg-mock-math-${System.currentTimeMillis()}", userMessageId = "msg-u-math"))
            }

            else -> {
                emit(ChatStreamEvent.Stage(ResearchStage(stage = "generate", detail = "正在整理清晰思路…")))
                if (AppConfig.mockLatencyMs > 0L) delay(AppConfig.mockLatencyMs)
                val reply = "可以按下面 2 步快速拆透这道题：\n\n" +
                    "1. 先抓核心条件：圈出已知条件与目标问法，确认考查的核心定义或公式前提；\n\n" +
                    "2. 分步代入验证：把原题拍张照，或者告诉我你卡在哪一步，我顺着你的思路一步步带你推导。"
                emit(ChatStreamEvent.TurnProgress(turnId, 2))
                emit(ChatStreamEvent.Delta(reply))
                emit(ChatStreamEvent.TurnProgress(turnId, 3))
                emit(ChatStreamEvent.Done(messageId = "msg-mock-gen-${System.currentTimeMillis()}", userMessageId = "msg-u-gen"))
            }
        }
    }

    suspend fun uploadDocument(
        filename: String,
        subjectId: String?,
    ): DataResult<DocumentItem> = withScenario {
        DocumentItem(
            id = "doc-mock-upload-${System.currentTimeMillis()}",
            title = filename.substringBeforeLast('.').ifBlank { filename },
            filename = filename,
            sourceType = filename.substringAfterLast('.', "pdf").lowercase(),
            subjectId = subjectId ?: MockStudentFixtures.SUBJECT_MATH_ID,
            subjectName = if (subjectId == MockStudentFixtures.SUBJECT_ENGLISH_ID) "大学英语" else "高等数学",
            status = "ready",
            summaryStatus = "ready",
            chunkCount = 12,
            charCount = 3600,
            ocrStatus = "completed",
            totalPages = 4,
            indexedPages = 4,
            createdAt = "2026-12-19T11:30:00Z",
        )
    }

    suspend fun previewOcr(filename: String, mode: OcrMode): DataResult<OcrPreview> = withScenario {
        val text = "求极限：lim(x→0) (tan x - sin x) / x^3，请写出完整推导步骤并说明等价无穷小替换边界。"
        OcrPreview(
            text = text,
            lineCount = 2,
            elapsedMs = 420L,
            width = 1280,
            height = 720,
            calibrated = true,
            blocks = listOf(OcrBlock(type = "text", text = text)),
            modeUsed = mode,
            avgConfidence = 0.96,
            lowConfidence = false,
            visionAvailable = true,
        )
    }

    suspend fun listMistakeArchives(): DataResult<List<SubjectArchiveGroup>> =
        withScenario { MockDesignFixtures.subjectArchives() }

    suspend fun listCommunityMaterials(): DataResult<List<CommunityMaterialItem>> =
        withScenario { MockDesignFixtures.communityMaterials() }
}
