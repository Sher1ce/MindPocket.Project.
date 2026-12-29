package cn.mindnook.mobile.data.mock

import cn.mindnook.mobile.model.*

/**
 * 智慧库画像、认知演化时间线、双向画像调节、对话、不剧透刷题卡与后台任务 Mock 样例。
 */
object MockWisdomChatFixtures {

    fun portrait(): Portrait = Portrait(
        headline = "例题驱动型理工科学习者：计算熟练度提升快，但公式前提条件容易跳过",
        traits = listOf(
            MemoryTrait("学习路径", "先看典型例题再反推定理条件，吸收效率明显高于纯定义推导"),
            MemoryTrait("高频失误模式", "遇到看似 0/0 的极限题习惯直接求导，偶尔忽略导数比极限不存在的反例"),
        ),
        dimensions = listOf(
            MemoryMetric("独立作答率", 7.6, 10.0, "近 7 天 14 题中 11 题未看提示独立完成"),
            MemoryMetric("跨日留存稳固度", 6.8, 10.0, "等价无穷小替换已通过 48h 延迟复测"),
        ),
        strengths = listOf("等价无穷小与泰勒展开结合熟练", "英语主干动词定位准确"),
        bottlenecks = listOf("洛必达法则适用前提核查", "CET-6 否定前置部分倒装辨识"),
        nextActions = listOf("完成 2 道洛必达反例对比题", "复测 1 篇 CET-6 真题长难句"),
        memoryCount = 18,
        generatedAt = "2026-12-18T19:00:00Z",
        disclaimer = "以上画像完全基于你近期的真实作答与对话证据生成，可在下方随时手动校准或撤销。",
    )

    fun wisdomReport(): WisdomReportPayload = WisdomReportPayload(
        subjectId = MockStudentFixtures.SUBJECT_MATH_ID,
        summary = WisdomReportSummary(
            activeWeakPoints = 2,
            disputedConflicts = 1,
            masteredTransitions = 3,
            dueRetestCount = 2,
            totalEvidenceCount = 14,
        ),
        timeline = listOf(
            CognitiveEvolutionItem(
                id = "evo-01",
                act = EvolutionActType.REJECT_FALSE_MASTERY,
                actLabel = "拒绝虚假掌握",
                title = "洛必达法则适用条件暂未晋升「能独立做」",
                summary = "你在看提示后算对了常规 0/0 题，但在反例 (x+sin x)/x 中仍直接求导，因此维持「能跟做」并安排 24h 后对比复测。",
                subjectId = MockStudentFixtures.SUBJECT_MATH_ID,
                subjectName = "高等数学",
                knowledgePointId = "kp-lhopital-cond",
                knowledgePointName = "洛必达法则适用条件",
                fromState = MasteryStatus.GUIDED.label,
                toState = MasteryStatus.GUIDED.label,
                createdAt = "2026-12-17T21:10:00Z",
                evidence = listOf(
                    EvidenceItem(
                        id = "ev-math-101",
                        source = EvidenceSourceKind.QUIZ,
                        sourceLabel = "随堂测验",
                        questionStem = "求极限 lim(x→∞) (x + sin x) / x，判断能否直接使用洛必达法则。",
                        userAnswer = "分子分母求导得 1 + cos x，所以极限不存在",
                        errorSignature = "混淆「导数比极限不存在」与「原极限不存在」",
                        independent = true,
                        usedHint = false,
                        occurredAt = "2026-12-17T21:05:00Z",
                        locator = "同济高数上 p.134",
                    ),
                ),
            ),
            CognitiveEvolutionItem(
                id = "evo-02",
                act = EvolutionActType.MASTERY_TRANSITION,
                actLabel = "掌握度跃迁",
                title = "等价无穷小替换跃迁至「能独立做」",
                summary = "连续 2 次无提示独立完成含乘除因子与加减慎用陷阱的极限题，且通过跨日复测。",
                subjectId = MockStudentFixtures.SUBJECT_MATH_ID,
                subjectName = "高等数学",
                knowledgePointId = "kp-equiv-inf",
                knowledgePointName = "等价无穷小替换",
                fromState = MasteryStatus.GUIDED.label,
                toState = MasteryStatus.INDEPENDENT.label,
                createdAt = "2026-12-16T20:30:00Z",
                evidence = listOf(
                    EvidenceItem(
                        id = "ev-math-098",
                        source = EvidenceSourceKind.RETEST,
                        sourceLabel = "跨时复测",
                        questionStem = "求 lim(x→0) (tan x - sin x) / x^3",
                        userAnswer = "提取 tan x(1 - cos x) ~ x · (x^2/2)，结果为 1/2",
                        independent = true,
                        usedHint = false,
                        occurredAt = "2026-12-16T20:28:00Z",
                        locator = "同济高数上 p.58",
                    ),
                ),
            ),
        ),
        knowledgePoints = listOf(
            ReportKnowledgePoint(
                id = "kp-lhopital-cond",
                name = "洛必达法则适用条件",
                subjectId = MockStudentFixtures.SUBJECT_MATH_ID,
                subjectName = "高等数学",
                status = KnowledgePointReportStatus.ACTIVE,
                masteryLevel = MasteryStatus.GUIDED.tierIndex,
                masteryLabel = MasteryStatus.GUIDED.label,
                evidenceCount = 4,
                dueRetest = true,
                lastEvidenceAt = "2026-12-17T21:05:00Z",
                note = "容易跳过导数比极限存在性校验",
            ),
            ReportKnowledgePoint(
                id = "kp-equiv-inf",
                name = "等价无穷小替换",
                subjectId = MockStudentFixtures.SUBJECT_MATH_ID,
                subjectName = "高等数学",
                status = KnowledgePointReportStatus.RESOLVED,
                masteryLevel = MasteryStatus.INDEPENDENT.tierIndex,
                masteryLabel = MasteryStatus.INDEPENDENT.label,
                evidenceCount = 6,
                dueRetest = false,
                lastEvidenceAt = "2026-12-16T20:28:00Z",
            ),
            ReportKnowledgePoint(
                id = "kp-eng-inversion",
                name = "CET-6 否定词前置部分倒装",
                subjectId = MockStudentFixtures.SUBJECT_ENGLISH_ID,
                subjectName = "大学英语",
                status = KnowledgePointReportStatus.DISPUTED,
                masteryLevel = MasteryStatus.SEEN.tierIndex,
                masteryLabel = MasteryStatus.SEEN.label,
                evidenceCount = 2,
                dueRetest = true,
                lastEvidenceAt = "2026-12-15T16:40:00Z",
                note = "长难句中 Not only...but also 与插入语混合时易漏看助动词提前",
            ),
        ),
        updatedAt = "2026-12-18T19:00:00Z",
    )

    fun initialCalibration(): ProfileCalibrationState = ProfileCalibrationState(
        difficultyLevel = 3,
        primaryGoal = OnboardingGoalType.FINAL_SPRINT,
        teachingPreference = TeachingPreference.EXAMPLES_FIRST,
        lockedFields = emptyList(),
        adjustments = listOf(
            ProfileAdjustmentRecord(
                id = "adj-ai-01",
                actor = "ai",
                action = ProfileAdjustmentAction.AUTO,
                scope = "subject",
                scopeId = MockStudentFixtures.SUBJECT_MATH_ID,
                field = "difficulty_level",
                fieldLabel = "题目难度",
                title = "高数极限题难度微调至 3 档（中等偏上）",
                oldValue = "2",
                newValue = "3",
                reason = "等价无穷小连续 2 次独立全对，适度提高变式复杂度",
                createdAt = "2026-12-16T20:35:00Z",
                undone = false,
                canUndo = true,
            ),
        ),
        updatedAt = "2026-12-18T19:00:00Z",
    )

    fun chatSessions(): List<ChatSession> = listOf(
        ChatSession(
            id = MockStudentFixtures.SESSION_MATH_ID,
            title = "洛必达法则为什么在 (x+sin x)/x 上失效？",
            documentIds = listOf(MockStudentFixtures.DOC_MATH_LHOPITAL_ID),
            excludedIds = emptyList(),
            scopeMode = SessionScopeMode.PINNED,
            subjectId = MockStudentFixtures.SUBJECT_MATH_ID,
            createdAt = "2026-12-17T21:15:00Z",
            updatedAt = "2026-12-18T19:10:00Z",
            messageCount = 2,
        ),
        ChatSession(
            id = MockStudentFixtures.SESSION_ENGLISH_ID,
            title = "CET-6 真题长难句倒装拆解",
            documentIds = listOf(MockStudentFixtures.DOC_ENG_CET6_ID),
            excludedIds = emptyList(),
            scopeMode = SessionScopeMode.AUTO,
            subjectId = MockStudentFixtures.SUBJECT_ENGLISH_ID,
            createdAt = "2026-12-16T15:00:00Z",
            updatedAt = "2026-12-16T15:25:00Z",
            messageCount = 2,
        ),
    )

    /** 示例刷题卡：严格不携带答案/解析字段。 */
    fun sampleMathDrill(): DrillCard = DrillCard(
        drillId = "drill-lhopital-01",
        questionId = "q-lhopital-01",
        stem = "计算极限 lim(x→∞) (x + cos x) / x 时，下列做法中正确的是哪一项？",
        options = listOf(
            QuestionOption("A", "直接对分子分母求导得 1 - sin x，因为极限振荡不存在，所以原极限不存在"),
            QuestionOption("B", "先拆分为 1 + (cos x)/x，利用有界函数乘无穷小得极限为 1"),
            QuestionOption("C", "使用洛必达法则求导两次消去 cos x，得极限为 0"),
            QuestionOption("D", "分子分母同除 cos x 后再使用洛必达法则"),
        ),
        expiresAt = "2026-12-19T19:00:00Z",
        hintAvailable = true,
    )

    fun mathSessionMessages(): List<ChatMessage> = listOf(
        ChatMessage(
            id = "msg-u-01",
            sessionId = MockStudentFixtures.SESSION_MATH_ID,
            role = "user",
            content = "为什么 lim(x→∞) (x + sin x) / x 不能直接用洛必达法则得出极限不存在？",
            createdAt = "2026-12-17T21:15:00Z",
        ),
        ChatMessage(
            id = "msg-a-01",
            sessionId = MockStudentFixtures.SESSION_MATH_ID,
            role = "assistant",
            content = "洛必达法则给出的是**充分条件**而非必要条件 [1]。当分子分母求导后的比值极限不存在（且不是无穷大）时，只能说明**洛必达法则失效**，绝不能反推原极限不存在。\n\n本题直接同除 x 得 1 + (sin x)/x，因为 sin x 有界而 1/x → 0，所以原极限等于 1。",
            citations = listOf(
                CitationRef(
                    index = 1,
                    documentId = MockStudentFixtures.DOC_MATH_LHOPITAL_ID,
                    documentTitle = "同济高数上-第3章-洛必达法则讲义.pdf",
                    locator = "p.134",
                    quote = "注意：若 lim f'(x)/g'(x) 不存在（且非无穷大），不能断定 lim f(x)/g(x) 不存在，此时洛必达法则失效，需改用其他方法求极限。",
                    chunkId = "chunk-gaoshu-p134-02",
                    page = 134,
                ),
            ),
            drills = listOf(sampleMathDrill()),
            retrievalSnapshot = RetrievalSnapshot(
                mode = "pinned",
                rounds = 1,
                expanded = false,
                items = listOf(
                    RetrievalSourceItem(
                        id = MockStudentFixtures.DOC_MATH_LHOPITAL_ID,
                        sourceType = "pdf",
                        title = "同济高数上-第3章-洛必达法则讲义.pdf",
                        page = 134,
                        chunkId = "chunk-gaoshu-p134-02",
                        status = RetrievalSourceStatus.CITED,
                        locator = "p.134",
                    ),
                ),
            ),
            modeUsed = ResearchMode.TUTOR,
            createdAt = "2026-12-17T21:15:18Z",
        ),
    )

    fun workflows(): List<WorkflowTask> = listOf(
        WorkflowTask(
            id = "wf-ocr-cet6",
            workflowId = "wf-ocr-cet6",
            title = "CET-6 阅读真题长难句精选.pdf 补页 OCR",
            goal = "识别第 20–24 页扫描图并构建索引",
            kind = "document_ocr",
            status = "running",
            summary = "已完成 19/24 页",
            stepsTotal = 24,
            stepsCompleted = 19,
            createdAt = "2026-12-18T18:40:00Z",
            updatedAt = "2026-12-18T19:15:00Z",
        ),
        WorkflowTask(
            id = "wf-course-gaoshu",
            workflowId = "wf-course-gaoshu",
            runId = "run-confirm-01",
            sessionId = MockStudentFixtures.SESSION_MATH_ID,
            title = "生成《洛必达反例专项微课》大纲",
            goal = "将近 3 天错题整理为 2 节针对性微课",
            kind = "agent_run",
            status = "waiting_confirmation",
            summary = "已生成 2 节大纲预览，等待你批准写入课程表",
            stepsTotal = 3,
            stepsCompleted = 2,
            createdAt = "2026-12-18T19:05:00Z",
            updatedAt = "2026-12-18T19:06:00Z",
        ),
    )
}
