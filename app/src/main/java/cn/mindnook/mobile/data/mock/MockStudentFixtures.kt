package cn.mindnook.mobile.data.mock

import cn.mindnook.mobile.model.*

/**
 * 贴合中国大学生的真实 Mock 样例数据：
 * - 《高等数学》：洛必达法则与未定式极限（含真实 CitationRef、不剧透 DrillCard、六档掌握度与证据链）；
 * - 《大学英语》：当前阶段 CET-6 长难句与倒装结构，支持折叠切换 CET-4/CET-6/考研/雅思/托福轨道。
 */
object MockStudentFixtures {

    const val SUBJECT_MATH_ID = "subj-gaoshu-01"
    const val SUBJECT_ENGLISH_ID = "subj-english-02"
    const val DOC_MATH_LHOPITAL_ID = "doc-gaoshu-ch3-01"
    const val DOC_ENG_CET6_ID = "doc-cet6-reading-02"
    const val SESSION_MATH_ID = "sess-lhopital-01"
    const val SESSION_ENGLISH_ID = "sess-cet6-clause-02"

    fun authStatus(): AuthStatus = AuthStatus(
        authEnabled = true,
        authenticated = true,
        user = AuthUser(
            userId = "user-student-01",
            username = "linxiaoyu",
            displayName = "林小宇",
            role = UserRole.MEMBER,
            isActive = true,
            createdAt = "2026-09-01T08:30:00Z",
            lastLoginAt = "2026-12-18T19:20:00Z",
        ),
        quota = AuthQuota(
            dailyChatUsed = 12,
            dailyChatLimit = 100,
            dailyWebUsed = 2,
            dailyWebLimit = 20,
        ),
    )

    /** 严格遵守隐私铁律：仅返回脱敏后的 `apiKeyMasked`，绝不回显明文 Key。 */
    fun llmConfig(): UserLLMConfig = UserLLMConfig(
        effectiveSource = LLMEffectiveSource.PERSONAL,
        tavilyEffectiveSource = LLMEffectiveSource.NONE,
        allowSharedLlmFallback = false,
        configured = true,
        apiKeyMasked = "sk-****8f2a",
        baseUrl = "https://api.deepseek.com/v1",
        model = "deepseek-chat",
        fastModel = "deepseek-chat",
        visionEnabled = true,
        visionModel = "qwen-vl-max",
        tavilyConfigured = false,
        tavilyKeyMasked = "",
    )

    fun availableModels(): AvailableModelsOut = AvailableModelsOut(
        models = listOf("deepseek-chat", "deepseek-reasoner", "qwen-vl-max"),
        currentModel = "deepseek-chat",
        baseUrl = "https://api.deepseek.com/v1",
        source = AvailableModelsSource.KEY_PROBE,
    )

    fun onboardingCompleted(): OnboardingStatusResponse = OnboardingStatusResponse(
        status = OnboardingState.COMPLETED,
        completedAt = "2026-09-02T10:00:00Z",
        profile = OnboardingProfileSnapshot(
            grade = "大一上",
            major = "计算机科学与技术",
            subjects = listOf(
                OnboardingSubjectInput(name = "高等数学", code = "MATH101", isGeneral = true),
                OnboardingSubjectInput(
                    name = "大学英语",
                    code = "ENG201",
                    isGeneral = true,
                    englishStage = EnglishStage.CET6,
                ),
            ),
            englishStage = EnglishStage.CET6,
            goalType = OnboardingGoalType.FINAL_SPRINT,
            goalLabel = "期末高数冲刺 90+ & 六级阅读稳过",
            targetDate = "2027-01-12",
            baselineLevel = BaselineLevel.INTERMEDIATE,
            dailyBudgetMinutes = 45,
            teachingPreference = TeachingPreference.EXAMPLES_FIRST,
        ),
        recommendedSubjects = listOf("高等数学", "大学英语", "程序设计"),
    )

    fun todayIntent(): TodayIntent = TodayIntent(
        date = "2026-12-18",
        subjectId = SUBJECT_MATH_ID,
        subjectName = "高等数学",
        goal = "吃透洛必达法则适用前提，不再盲用求导",
        dailyBudgetMinutes = 45,
        mode = "normal",
        updatedAt = "2026-12-18T08:15:00Z",
    )

    fun homeDashboard(englishStage: EnglishStage = EnglishStage.CET6): HomeDashboard = HomeDashboard(
        onboardingStatus = OnboardingState.COMPLETED,
        greeting = HomeGreeting(
            headline = "晚上好，林小宇",
            subtitle = "今天先攻克 1 个高数高频易错点，再练 15 分钟六级长难句",
            countdownLabel = "距期末考试 25 天",
            daysLeft = 25,
        ),
        todayIntent = todayIntent(),
        recommendation = HomeRecommendation(
            id = "rec-lhopital-01",
            tagLabel = "薄弱点复测",
            tagTone = MineralTone.CINNABAR,
            title = "洛必达法则与 0/0 型未定式极限",
            reason = "近 3 天在「先化简还是先求导」与「分母导数为 0 时误用」上各错 1 次，建议先做 2 题对比变式再复测。",
            actionLabel = "开始针对性练习",
            actionHref = "/courses/course-gaoshu-01/lessons/lesson-lhopital",
            subjectId = SUBJECT_MATH_ID,
            subjectName = "高等数学",
            knowledgePointName = "洛必达法则适用条件",
            masteryTransition = MasteryTransition(
                fromLabel = MasteryStatus.GUIDED.label,
                fromTone = "amber",
                toLabel = MasteryStatus.INDEPENDENT.label,
                toTone = "jade",
                sourceNote = "基于 12 月 16 日测验与 12 月 17 日拍题证据",
            ),
            askWhyPrompt = "为什么今天优先建议我练「洛必达法则适用条件」？",
            alternativeIndex = 0,
            alternativesTotal = 3,
        ),
        profileSummary = HomeProfileSummary(
            selfReported = HomeProfileSelfReported(
                goalLabel = "期末高数冲刺 90+ & 六级阅读稳过",
                targetDate = "2027-01-12",
                daysLeft = 25,
                teachingPreferenceLabel = "先看例题再总结",
                dailyBudgetMinutes = 45,
                baselineLabel = "有基础需梳理",
            ),
            evidence = HomeProfileEvidence(
                dueRetestCount = 2,
                recentPromotionCount = 1,
                weakPoints = listOf("洛必达法则适用条件", "CET-6 虚拟语气倒装长难句"),
                recentPromotions = listOf("等价无穷小替换（能跟做 → 能独立做）"),
            ),
        ),
        subjects = listOf(
            HomeSubjectItem(
                id = SUBJECT_MATH_ID,
                name = "高等数学",
                trackLabel = "微积分上 · 第 3 章",
                isGeneral = true,
                tone = MineralTone.ACCENT,
                courseCount = 2,
                dueCount = 2,
            ),
            HomeSubjectItem(
                id = SUBJECT_ENGLISH_ID,
                name = "大学英语",
                trackLabel = "当前阶段：${englishStage.displayLabel}",
                englishStage = englishStage,
                isGeneral = true,
                tone = MineralTone.AMBER,
                courseCount = 1,
                dueCount = 1,
            ),
        ),
        courses = listOf(
            HomeCourseCard(
                id = "course-gaoshu-01",
                title = "高等数学上 · 微分中值定理与极限冲刺",
                subjectId = SUBJECT_MATH_ID,
                subjectName = "高等数学",
                progressPercent = 60,
                completedLessons = 3,
                totalLessons = 5,
                nextLessonTitle = "第 4 讲：洛必达法则的 3 个隐蔽失效陷阱",
                href = "/courses/course-gaoshu-01",
                tone = MineralTone.ACCENT,
            ),
            HomeCourseCard(
                id = "course-eng-cet6",
                title = "大学英语（${englishStage.displayLabel}）长难句结构拆解",
                subjectId = SUBJECT_ENGLISH_ID,
                subjectName = "大学英语",
                progressPercent = 40,
                completedLessons = 2,
                totalLessons = 5,
                nextLessonTitle = "第 3 讲：多重定语从句与否定前置倒装",
                href = "/courses/course-eng-cet6",
                tone = MineralTone.AMBER,
            ),
        ),
        toolOrder = listOf("chat", "photo", "workflows"),
    )

    fun courses(englishStage: EnglishStage = EnglishStage.CET6): List<Course> = listOf(
        Course(
            id = "course-gaoshu-01",
            title = "高等数学上 · 微分中值定理与极限冲刺",
            description = "聚焦期末高频极限计算：等价无穷小、洛必达法则与泰勒公式配合。",
            subjectId = SUBJECT_MATH_ID,
            subjectName = "高等数学",
            goal = "期末极限大题零失误",
            status = CourseStatus.ACTIVE,
            sourceDocumentIds = listOf(DOC_MATH_LHOPITAL_ID),
            totalLessons = 5,
            completedLessons = 3,
            progressPercent = 60,
            nextLessonId = "lesson-lhopital",
            lessons = listOf(
                CourseLesson(
                    id = "lesson-lhopital",
                    courseId = "course-gaoshu-01",
                    orderIndex = 4,
                    title = "第 4 讲：洛必达法则的 3 个隐蔽失效陷阱",
                    chapter = "第三章 微分中值定理与导数的应用",
                    objectives = listOf(
                        "先验证 0/0 或 ∞/∞ 形态再求导",
                        "识别导数比极限振荡不存在的反例（如 (x+sin x)/x）",
                        "优先用等价无穷小消去乘除因子简化运算",
                    ),
                    status = LessonStatus.IN_PROGRESS,
                    estimatedMinutes = 20,
                    examWeight = "high",
                ),
            ),
        ),
        Course(
            id = "course-eng-cet6",
            title = "大学英语（${englishStage.displayLabel}）长难句结构拆解",
            description = "基于真题阅读原文拆解主干、插入语与倒装结构。",
            subjectId = SUBJECT_ENGLISH_ID,
            subjectName = "大学英语",
            goal = "${englishStage.displayLabel} 阅读长难句 15 秒抓主干",
            status = CourseStatus.ACTIVE,
            sourceDocumentIds = listOf(DOC_ENG_CET6_ID),
            totalLessons = 5,
            completedLessons = 2,
            progressPercent = 40,
            nextLessonId = "lesson-cet6-inversion",
        ),
    )

    fun englishWorkspace(stage: EnglishStage): SubjectWorkspacePayload {
        val stageTopic = when (stage) {
            EnglishStage.CET4 -> "四级高频基础从句与段落匹配"
            EnglishStage.CET6 -> "六级长难句主干拆解与倒装结构"
            EnglishStage.KAOYAN -> "考研英语一/二复杂嵌套句与逻辑衔接"
            EnglishStage.IELTS -> "雅思学术阅读同义替换与长句定位"
            EnglishStage.TOEFL -> "托福学术讲座长句与修辞目的题"
        }
        return SubjectWorkspacePayload(
            subjectId = SUBJECT_ENGLISH_ID,
            name = "大学英语",
            code = "ENG201",
            description = "通识英语多轨道工作区，按当前备考阶段动态切换课程与训练模块。",
            trackType = SubjectTrackType.GENERAL_ENGLISH,
            isGeneral = true,
            stage = stage,
            stageLabel = stage.displayLabel,
            stageProgressPercent = when (stage) {
                EnglishStage.CET6 -> 46
                EnglishStage.CET4 -> 88
                else -> 15
            },
            availableStages = EnglishStage.entries,
            stageModules = listOf(
                SubjectStageModuleCard(
                    id = "mod-${stage.name.lowercase()}-clause",
                    title = stageTopic,
                    subtitle = "优先训练「去修饰找主谓宾」，不背僵化模板",
                    badge = stage.displayLabel,
                    tone = MineralTone.AMBER,
                    metric = "待复测 1 项",
                    actionLabel = "开始拆句训练",
                    actionHref = "/courses/course-eng-cet6",
                ),
            ),
            courses = listOf(
                SubjectWorkspaceCourse(
                    id = "course-eng-cet6",
                    title = "大学英语（${stage.displayLabel}）长难句结构拆解",
                    progressPercent = 40,
                    completedLessons = 2,
                    totalLessons = 5,
                    nextLessonId = "lesson-cet6-inversion",
                    nextLessonTitle = "第 3 讲：多重定语从句与否定前置倒装",
                    href = "/courses/course-eng-cet6",
                ),
            ),
            documents = listOf(
                SubjectWorkspaceDocument(
                    id = DOC_ENG_CET6_ID,
                    title = "2025-2026 ${stage.displayLabel} 阅读真题长难句精选.pdf",
                    status = "ready",
                    chunkCount = 64,
                    updatedAt = "2026-12-15T14:20:00Z",
                ),
            ),
            weakPoints = listOf(
                SubjectWorkspaceWeakPoint(
                    id = "kp-eng-inversion",
                    name = "${stage.displayLabel} 否定词前置部分倒装",
                    status = "active",
                    masteryLabel = MasteryStatus.GUIDED.label,
                    dueRetest = true,
                ),
            ),
            countdown = SubjectCountdownInfo(
                label = "${stage.displayLabel} 目标备考",
                targetDate = "2027-06-14",
                daysLeft = 178,
            ),
        )
    }

    fun mathWorkspace(): SubjectWorkspacePayload = SubjectWorkspacePayload(
        subjectId = SUBJECT_MATH_ID,
        name = "高等数学",
        code = "MATH101",
        description = "同济第八版《高等数学上》期末复习工作区。",
        trackType = SubjectTrackType.GENERAL_MATH,
        isGeneral = true,
        stage = null,
        stageLabel = "微积分（上）",
        stageProgressPercent = 62,
        availableStages = emptyList(),
        courses = listOf(
            SubjectWorkspaceCourse(
                id = "course-gaoshu-01",
                title = "高等数学上 · 微分中值定理与极限冲刺",
                progressPercent = 60,
                completedLessons = 3,
                totalLessons = 5,
                nextLessonId = "lesson-lhopital",
                nextLessonTitle = "第 4 讲：洛必达法则的 3 个隐蔽失效陷阱",
                href = "/courses/course-gaoshu-01",
            ),
        ),
        documents = listOf(
            SubjectWorkspaceDocument(
                id = DOC_MATH_LHOPITAL_ID,
                title = "同济高数上-第3章-洛必达法则讲义.pdf",
                status = "ready",
                chunkCount = 86,
                updatedAt = "2026-12-14T20:10:00Z",
            ),
        ),
        weakPoints = listOf(
            SubjectWorkspaceWeakPoint(
                id = "kp-lhopital-cond",
                name = "洛必达法则适用条件",
                status = "active",
                masteryLabel = MasteryStatus.GUIDED.label,
                dueRetest = true,
            ),
        ),
        quickCards = listOf(
            SubjectQuickCard(
                id = "qc-lhopital",
                title = "洛必达法则三条件",
                content = "1) 0/0 或 ∞/∞ 型；2) 去心邻域内均可导且分母导数不为 0；3) 导数之比极限存在或为无穷大。",
                tag = "高数第3章",
            ),
        ),
        countdown = SubjectCountdownInfo(
            label = "高数上期末考试",
            targetDate = "2027-01-12",
            daysLeft = 25,
        ),
    )

    fun documents(): List<DocumentItem> = listOf(
        DocumentItem(
            id = DOC_MATH_LHOPITAL_ID,
            title = "同济高数上-第3章-洛必达法则讲义.pdf",
            filename = "gaoshu_ch3_lhopital.pdf",
            sourceType = "pdf",
            subjectId = SUBJECT_MATH_ID,
            subjectName = "高等数学",
            tags = listOf("教材讲义", "第3章"),
            status = "ready",
            summaryStatus = "ready",
            chunkCount = 86,
            charCount = 24500,
            ocrStatus = "completed",
            totalPages = 18,
            indexedPages = 18,
            pendingPages = emptyList(),
            createdAt = "2026-12-14T20:10:00Z",
        ),
        DocumentItem(
            id = DOC_ENG_CET6_ID,
            title = "2025-2026 CET-6 阅读真题长难句精选.pdf",
            filename = "cet6_long_sentences.pdf",
            sourceType = "pdf",
            subjectId = SUBJECT_ENGLISH_ID,
            subjectName = "大学英语",
            tags = listOf("CET-6", "长难句"),
            status = "processing",
            summaryStatus = "none",
            chunkCount = 42,
            charCount = 15200,
            ocrStatus = "partial",
            totalPages = 24,
            indexedPages = 19,
            pendingPages = listOf(20, 21, 22, 23, 24),
            createdAt = "2026-12-18T18:40:00Z",
        ),
    )

    fun portrait(): Portrait = MockWisdomChatFixtures.portrait()
    fun wisdomReport(): WisdomReportPayload = MockWisdomChatFixtures.wisdomReport()
    fun initialCalibration(): ProfileCalibrationState = MockWisdomChatFixtures.initialCalibration()
    fun chatSessions(): List<ChatSession> = MockWisdomChatFixtures.chatSessions()
    fun sampleMathDrill(): DrillCard = MockWisdomChatFixtures.sampleMathDrill()
    fun mathSessionMessages(): List<ChatMessage> = MockWisdomChatFixtures.mathSessionMessages()
    fun workflows(): List<WorkflowTask> = MockWisdomChatFixtures.workflows()
}
