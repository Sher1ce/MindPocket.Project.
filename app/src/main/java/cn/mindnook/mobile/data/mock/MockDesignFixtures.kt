package cn.mindnook.mobile.data.mock

import cn.mindnook.mobile.model.DrillCard
import cn.mindnook.mobile.model.EnglishStage
import cn.mindnook.mobile.model.QuestionOption
import kotlinx.serialization.Serializable

/** AI 自动归档：薄弱收录（不会的题） */
@Serializable
data class ArchivedWeakQuestion(
    val id: String,
    val title: String,
    val summary: String,
    val dateLabel: String,
    val relearnPrompt: String,
)

/** AI 自动归档：考前提醒（粗心错因） */
@Serializable
data class ExamCarelessReminder(
    val id: String,
    val tip: String,
    val originNote: String,
)

/** AI 智能归档侧边栏的学科分类 */
@Serializable
data class SubjectArchiveGroup(
    val subjectId: String,
    val subjectName: String,
    val weakQuestions: List<ArchivedWeakQuestion>,
    val carelessReminders: List<ExamCarelessReminder>,
)

/** 课程章节条目 */
data class CourseChapterItem(
    val id: String,
    val chapterIndex: String,
    val title: String,
    val subtitle: String,
    val lectureKey: String,
)

/** 精讲例题（带独立选项行、逐行拆解与对比反例） */
data class WorkedExampleItem(
    val label: String,
    val problem: String,
    val options: List<String> = emptyList(),
    val stepByStep: List<String>,
    val wrongContrast: String,
    val finalAnswer: String,
)

/** 完整详实的老师授课讲义 */
data class DetailedLectureData(
    val lectureKey: String,
    val sessionId: String,
    val subjectName: String,
    val chapterTitle: String,
    val readingMinutes: Int,
    val coreObjectives: List<String>,
    val underlyingLogic: List<String>,
    val formulaTitle: String,
    val formulaExpression: String,
    val boundaries: List<String>,
    val workedExamples: List<WorkedExampleItem>,
    val commonPitfalls: List<String>,
    val selfTestDrill: DrillCard,
)

/** 资料社区高赞资料 */
@Serializable
data class CommunityMaterialItem(
    val id: String,
    val title: String,
    val subjectTag: String,
    val author: String,
    val likes: Int,
    val summary: String,
    val pagesLabel: String,
)

/**
 * 贴合全新 4 Tab 极简交互稿的高质量本地 Mock 数据：
 * - 问答侧边栏 AI 智能归档（薄弱收录 + 考前提醒）
 * - 课程章节列表（英语 / 高数 / C++）
 * - 详细认真的老师完整讲义（《第一章：语法（否定词前置倒装）》与《高等数学：洛必达法则与未定式》）
 * - 资料社区高赞学习资料
 */
object MockDesignFixtures {

    const val LECTURE_ENGLISH_GRAMMAR = "lecture-eng-grammar"
    const val LECTURE_MATH_LHOPITAL = "lecture-math-lhopital"
    const val LECTURE_CPP_POINTER = "lecture-cpp-pointer"

    fun subjectArchives(): List<SubjectArchiveGroup> = listOf(
        SubjectArchiveGroup(
            subjectId = MockStudentFixtures.SUBJECT_MATH_ID,
            subjectName = "高等数学",
            weakQuestions = listOf(
                ArchivedWeakQuestion(
                    id = "wk-math-1",
                    title = "lim(x→∞) (x + sin x)/x 为什么不能直接洛必达？",
                    summary = "混淆「导数比极限不存在」与「原极限不存在」",
                    dateLabel = "昨天",
                    relearnPrompt = "帮我重新讲透 lim(x→∞) (x + sin x)/x 这道题为什么不能直接用洛必达法则，再出一道类似题巩固。",
                ),
                ArchivedWeakQuestion(
                    id = "wk-math-2",
                    title = "加减法中的等价无穷小替换边界",
                    summary = "在 tan x - sin x 中直接把两项都替换成 x 导致抵消为 0",
                    dateLabel = "3 天前",
                    relearnPrompt = "帮我重新讲解加减法中什么时候能用等价无穷小替换、什么时候必须展开到泰勒高阶项。",
                ),
            ),
            carelessReminders = listOf(
                ExamCarelessReminder(
                    id = "rem-math-1",
                    tip = "动笔求导前，先花 3 秒代值确认到底是不是 0/0 或 ∞/∞ 型！",
                    originNote = "来自 12/15 极限小测第 3 题（非未定式误求导）",
                ),
                ExamCarelessReminder(
                    id = "rem-math-2",
                    tip = "换元求定积分时，上下限一定跟着新变量一起换，别抄旧上下限！",
                    originNote = "来自 12/12 积分练习第 6 题",
                ),
            ),
        ),
        SubjectArchiveGroup(
            subjectId = MockStudentFixtures.SUBJECT_ENGLISH_ID,
            subjectName = "英语四级",
            weakQuestions = listOf(
                ArchivedWeakQuestion(
                    id = "wk-eng-1",
                    title = "Not only...but also 否定词前置部分倒装",
                    summary = "容易忘记借用助动词 did/does，误把实义动词直接提前",
                    dateLabel = "2 天前",
                    relearnPrompt = "帮我系统梳理 Not only / Seldom / Little 开头的部分倒装，用 2 个真题句子对比讲解。",
                ),
            ),
            carelessReminders = listOf(
                ExamCarelessReminder(
                    id = "rem-eng-1",
                    tip = "Not only 后面倒装，but also 后面恢复正常语序，千万别两句都倒装！",
                    originNote = "来自长难句专项练习第 4 题",
                ),
                ExamCarelessReminder(
                    id = "rem-eng-2",
                    tip = "细节题看清题干问的是 EXCEPT / NOT true 还是直接匹配，别选反！",
                    originNote = "来自真题阅读 Passage 2",
                ),
            ),
        ),
        SubjectArchiveGroup(
            subjectId = "subj-cpp-03",
            subjectName = "C++",
            weakQuestions = listOf(
                ArchivedWeakQuestion(
                    id = "wk-cpp-1",
                    title = "指针常量 (int* const) 与常量指针 (const int*) 区分",
                    summary = "看错 const 修饰对象导致编译报错",
                    dateLabel = "4 天前",
                    relearnPrompt = "用最直观的口诀帮我彻底分清 const int* p 和 int* const p，并举一个函数传参例子。",
                ),
            ),
            carelessReminders = listOf(
                ExamCarelessReminder(
                    id = "rem-cpp-1",
                    tip = "判断相等写 ==，不要在 if 条件里手滑写成单个 = 赋值！",
                    originNote = "来自上机实验第 2 题",
                ),
            ),
        ),
    )

    fun chaptersForSubject(subjectKey: String, englishStage: EnglishStage): List<CourseChapterItem> = when (subjectKey) {
        "english" -> listOf(
            CourseChapterItem("ch-eng-1", "第一章", "语法", "${englishStage.displayLabel} 长难句与否定词前置倒装", LECTURE_ENGLISH_GRAMMAR),
            CourseChapterItem("ch-eng-2", "第二章", "单词", "${englishStage.displayLabel} 高频学术词根与语境辨析", LECTURE_ENGLISH_GRAMMAR),
            CourseChapterItem("ch-eng-3", "第三章", "作文", "${englishStage.displayLabel} 议论文高分逻辑段落展开", LECTURE_ENGLISH_GRAMMAR),
        )
        "math" -> listOf(
            CourseChapterItem("ch-math-1", "第一章", "极限与连续", "数列与函数极限、两个重要极限与等价无穷小", LECTURE_MATH_LHOPITAL),
            CourseChapterItem("ch-math-2", "第二章", "洛必达法则与未定式", "0/0 与 ∞/∞ 型求导判据及 3 大隐蔽失效陷阱", LECTURE_MATH_LHOPITAL),
            CourseChapterItem("ch-math-3", "第三章", "中值定理与导数应用", "罗尔/拉格朗日中值定理构造辅助函数思路", LECTURE_MATH_LHOPITAL),
        )
        else -> listOf(
            CourseChapterItem("ch-cpp-1", "第一章", "指针与内存模型", "栈区与堆区、指针常量与常量指针彻底分清", LECTURE_CPP_POINTER),
            CourseChapterItem("ch-cpp-2", "第二章", "面向对象与多态", "虚函数表机制、构造与析构调用顺序", LECTURE_CPP_POINTER),
            CourseChapterItem("ch-cpp-3", "第三章", "STL 容器与迭代器", "vector 扩容机制与迭代器失效避坑", LECTURE_CPP_POINTER),
        )
    }

    fun lectureByKey(key: String?): DetailedLectureData = when (key) {
        LECTURE_ENGLISH_GRAMMAR -> englishGrammarLecture()
        LECTURE_CPP_POINTER -> cppPointerLecture()
        else -> mathLhopitalLecture()
    }

    private fun englishGrammarLecture(): DetailedLectureData = DetailedLectureData(
        lectureKey = LECTURE_ENGLISH_GRAMMAR,
        sessionId = MockStudentFixtures.SESSION_ENGLISH_ID,
        subjectName = "大学英语 · 第一章：语法",
        chapterTitle = "否定词前置部分倒装与长难句主干拆解",
        readingMinutes = 10,
        coreObjectives = listOf(
            "理解英文为什么在否定词提前时触发倒装，不再死记硬背零散句型；",
            "熟练掌握「否定词 + 助动词 + 主语 + 动词原形」的核心结构与适用边界；",
            "能在阅读长难句与写作翻译中 5 秒还原主干，避开“把实义动词提前”和“两句全倒装”两大丢分点。",
        ),
        underlyingLogic = listOf(
            "在正常的英文陈述句里，语序是稳固的「主语 + 谓语 + 宾语」（例如 He seldom goes to the library）。但当作者想强烈突出「几乎不、绝不、不仅」这种否定或递进语气时，会把否定副词直接拎到整句话的最前面抢占视觉焦点。",
            "一旦否定词占了句首的位置，为了保持句子的平衡与强调节奏，英文语法要求把紧跟在后面的谓语部分拆开：只把「助动词 / be 动词 / 情态动词」提前到主语前面，实义动词依然留在主语后面。这本质上就是借用了你最熟悉的「一般疑问句语序」。",
            "反过来，当你在阅读真题里看到句首出现 Never、Seldom、Little、Not only、Hardly、In no way 时，千万别顺着字面硬翻译——只要把助动词塞回主语后面，还原成陈述句，整句话的意思瞬间就透亮了。",
        ),
        formulaTitle = "部分倒装标准结构",
        formulaExpression = "否定词/短语  +  助动词 (do/does/did/have/情态/be)  +  主语  +  实义动词原形",
        boundaries = listOf(
            "触发边界 ①：常见句首信号词包括 Never、Seldom、Rarely、Little、Hardly...when、No sooner...than、Not only、Not until、By no means、In no way。",
            "触发边界 ②：Only 位于句首时，必须后面紧跟「状语（副词/介词短语/状语从句）」才倒装（如 Only in this way can we...）；如果 Only 修饰的是主语（如 Only he knows the truth），绝不倒装。",
            "触发边界 ③：Not only...but also... 连接两个并列分句时，「前倒后不倒」——只有 Not only 引导的前半句倒装，but also 后的分句恢复正常语序。",
        ),
        workedExamples = listOf(
            WorkedExampleItem(
                label = "例题 1（基础巩固 · 单句否定前置）",
                problem = "补全句子：Seldom ______ such a clear explanation of quantum entanglement in an undergraduate textbook.",
                options = listOf(
                    "A.  I have read",
                    "B.  have I read",
                    "C.  read I",
                    "D.  did I read",
                ),
                stepByStep = listOf(
                    "第一步（找信号词）：句首出现否定副词 Seldom（很少），立刻判定主句必须使用「部分倒装」。",
                    "第二步（看时态与助动词）：句意强调“我至今很少读到过如此清晰的解释”，用现在完成时 have read；把助动词 have 提到主语 I 之前，变成 have I read。",
                    "第三步（核对动词形态）：助动词 have 提前后，后面的过去分词 read 留在原位不动。",
                ),
                wrongContrast = "常见错选对比：选 A（I have read）属于完全忘记倒装；选 C（read I）属于把实义动词直接搬到了主语前面，违反“只提助动词”的铁律。",
                finalAnswer = "正确答案：B（have I read）",
            ),
            WorkedExampleItem(
                label = "例题 2（真题进阶 · 并列分句与过去时态）",
                problem = "翻译与改错：他不仅按时完成了论文初稿，还把所有统计图表重新核对了一遍。\nNot only ______ the deadline for the thesis draft, but he also revised all statistical charts.",
                stepByStep = listOf(
                    "第一步（切分前后句）：本句由 Not only...but also... 连接两个分句。根据「前倒后不倒」原则，只需对前半句进行部分倒装，后半句 he also revised 保持正常语序。",
                    "第二步（锁定过去时态）：后半句动词 revised 明确提示整件事发生在过去，因此前半句原陈述句应为 he met the deadline。",
                    "第三步（借用助动词还原动词）：将 he met 转为一般疑问句语序——请出过去式助动词 did 放在主语 he 之前，原动词 met 必须还原为原形 meet，即 did he meet。",
                ),
                wrongContrast = "常见错写对比：很多同学会写成 Not only did he met（助动词 did 后忘了把 met 还原成原形）或 Not only met he（漏掉助动词 did）。",
                finalAnswer = "完整正句：Not only did he meet the deadline for the thesis draft, but he also revised all statistical charts.",
            ),
        ),
        commonPitfalls = listOf(
            "踩坑 1：把实义动词直接提到主语前（错：Little knew she ❌；对：Little did she know ✅）。",
            "踩坑 2：请出助动词 did/does 后，后面的实义动词忘记还原为原形（错：did he met ❌；对：did he meet ✅）。",
            "踩坑 3：遇到 Not until 引导的时间状语从句时，搞反倒装位置——记住「从句不倒，主句倒」（例：Not until the rain stopped did we leave）。",
        ),
        selfTestDrill = MockLessonFixtures.englishInversionLesson().practiceDrill,
    )

    private fun mathLhopitalLecture(): DetailedLectureData = DetailedLectureData(
        lectureKey = LECTURE_MATH_LHOPITAL,
        sessionId = MockStudentFixtures.SESSION_MATH_ID,
        subjectName = "高等数学 · 第二章：洛必达法则与未定式",
        chapterTitle = "洛必达法则的本质判据与 3 大隐蔽失效陷阱",
        readingMinutes = 12,
        coreObjectives = listOf(
            "从柯西中值定理的视角理解洛必达法则为什么成立，明白它为何只是「充分条件」；",
            "掌握处理未定式极限的标准三步流程（验型 → 化简 → 必要时求导）；",
            "能一眼识别“非未定式误用”“求导死循环”“导数比震荡失效”三类高数期末高频陷阱。",
        ),
        underlyingLogic = listOf(
            "为什么当分子 f(x) 和分母 g(x) 同时趋近于 0 时，它们的比值会等于各自导数的比值？从几何直觉看：在 x 无限逼近定点 a 时，两条光滑曲线都可以用它们在 a 点的切线近似替代。既然两者的起点都在 0，那么谁跑得更快（比值有多大），完全取决于它们出发时的斜率之比 f'(a)/g'(a)。",
            "但请务必注意这个推导的方向：定理证明的是「如果导数之比 f'(x)/g'(x) 有极限 A，那么原分式 f(x)/g(x) 一定也有极限 A」。反过来并不成立！",
            "换句话说，洛必达法则只是一张单向通行证：导数比算出确定结果时，你可以放心拿走；可一旦导数比来回震荡算不出极限，只能说明「这条路走不通」，绝不能反推原极限不存在。",
        ),
        formulaTitle = "洛必达法则核心判据（单向充分条件）",
        formulaExpression = "若 lim f'(x)/g'(x) = A (或 ∞)，则 lim f(x)/g(x) = A (或 ∞)",
        boundaries = listOf(
            "前提 ①（形态门槛）：必须是 0/0 型或 ∞/∞ 型；遇到 0·∞、∞-∞、1^∞ 等未定式，必须先通分、取倒数或取对数化为 0/0 或 ∞/∞ 型。",
            "前提 ②（可导门槛）：在趋近点的某个去心邻域内，f(x) 与 g(x) 均可导，且分母导数 g'(x) ≠ 0。",
            "前提 ③（存在门槛）：导数之比 lim f'(x)/g'(x) 必须存在或为无穷大；若震荡不存在，法则立即失效，必须退回原式换方法。",
        ),
        workedExamples = listOf(
            WorkedExampleItem(
                label = "例题 1（基础强化 · 先化简再洛必达，省去 2 次求导）",
                problem = "求极限：lim(x→0) (tan x - sin x) / x³",
                stepByStep = listOf(
                    "第一步（验型）：x → 0 时，分子 tan 0 - sin 0 = 0，分母 0³ = 0，确认为 0/0 型未定式。",
                    "第二步（优先提公因式化简）：不要直接对 tan x - sin x 连续求导三次！先提取公因式 tan x，得到 tan x · (1 - cos x) / x³。",
                    "第三步（乘除因子用等价无穷小）：因为整个分子已化为乘积形式，x → 0 时 tan x ~ x，1 - cos x ~ x²/2，直接代入得 [x · (x²/2)] / x³ = 1/2。",
                ),
                wrongContrast = "反例提醒：若在原式 tan x - sin x 的减法中直接各自替换成 x - x = 0，会得出错误结果 0；若直接硬求导三次，计算量翻倍且极易算错 sec²x 的导数。",
                finalAnswer = "最终结果：1/2",
            ),
            WorkedExampleItem(
                label = "例题 2（期末高频陷阱 · 导数比震荡时的正确止损）",
                problem = "求极限：lim(x→∞) (x + sin x) / x",
                stepByStep = listOf(
                    "第一步（验型）：x → ∞ 时分子趋于 ∞，分母趋于 ∞，确实满足 ∞/∞ 型。",
                    "第二步（尝试求导并识别失效）：若直接上下求导得到 (1 + cos x) / 1 = 1 + cos x；当 x → ∞ 时，cos x 在 [-1, 1] 间反复震荡，导数比极限不存在！此时必须立刻意识到：前提 ③ 不满足，洛必达失效。",
                    "第三步（退回原式拆项求解）：将原式分子分母同除 x，拆分为 1 + (sin x)/x。因为 |sin x| ≤ 1 有界，而 1/x → 0 为无穷小，有界函数乘无穷小必趋于 0，故原极限 = 1 + 0 = 1。",
                ),
                wrongContrast = "致命错解：写出 lim(x→∞)(1 + cos x) 不存在，从而草率下结论「原极限不存在」，这道期末真题因此丢满全部分数。",
                finalAnswer = "最终结果：1（洛必达失效，改用拆项 + 有界性求解）",
            ),
        ),
        commonPitfalls = listOf(
            "陷阱 1：非 0/0 或 ∞/∞ 型硬求导（每次连续求导前，都必须重新代入检查是否仍是未定式！）。",
            "陷阱 2：求导后出现 sin x / cos x 震荡就判原极限不存在——记住「震荡只是洛必达失效，立刻改拆项或夹逼」。",
            "陷阱 3：对 √(x²+1) / x 在 x → ∞ 时盲用洛必达，求导一次变成 x / √(x²+1)，再求导又变回原样陷入死循环——直接分子分母同除 x 抓大头即可。",
        ),
        selfTestDrill = MockStudentFixtures.sampleMathDrill(),
    )

    private fun cppPointerLecture(): DetailedLectureData = DetailedLectureData(
        lectureKey = LECTURE_CPP_POINTER,
        sessionId = MockStudentFixtures.SESSION_MATH_ID,
        subjectName = "C++ · 第一章：指针与内存模型",
        chapterTitle = "彻底分清常量指针与指针常量",
        readingMinutes = 8,
        coreObjectives = listOf(
            "用「从右向左读」的统一法则，3 秒读懂任何带 const 的指针声明；",
            "明白在函数传参中为什么高频使用 const T* 或 const T& 来防止误改实参。",
        ),
        underlyingLogic = listOf(
            "很多初学者分不清 const int* p 和 int* const p，是因为总试图靠中文“常量指针/指针常量”的简称硬背。其实只需要盯住星号 * 的位置：const 在 * 左边，锁死的是「指针指向的值」；const 在 * 右边，锁死的是「指针自己的指向」。",
        ),
        formulaTitle = "左值右向（盯住 * 号）",
        formulaExpression = "const int* p  (值不可改，指向可改)   |   int* const p  (指向不可改，值可改)",
        boundaries = listOf(
            "const int* p 与 int const* p 完全等价，const 都在 * 左侧；",
            "int* const p 必须在定义时立即初始化，因为后续不能再修改它指向别的地址。",
        ),
        workedExamples = listOf(
            WorkedExampleItem(
                label = "例题 1（编译合法性判断）",
                problem = "已知 int a = 10, b = 20; const int* p = &a; 下面两行代码哪一行会编译报错？",
                options = listOf(
                    "A.  *p = 15;（试图通过指针修改 a 的值）",
                    "B.  p = &b;（让指针改指向变量 b）",
                ),
                stepByStep = listOf(
                    "第一步：看 const 在 * 的左边，说明锁死的是 *p（指向的值），而不是 p（指向的地址）。",
                    "第二步：因此 *p = 15 试图通过 p 修改 a 的值，直接触发编译错误；而 p = &b 只是让 p 改指向 b，完全合法。",
                ),
                wrongContrast = "注意：虽然不能通过 *p 改 a，但直接写 a = 15 依然是合法的，因为变量 a 本身不是 const。",
                finalAnswer = "(1) 编译报错，(2) 合法",
            ),
        ),
        commonPitfalls = listOf(
            "不要死背中文名词“常量指针/指针常量”，考试紧张时必混；永远直接看 const 在 * 的左边还是右边。",
        ),
        selfTestDrill = DrillCard(
            drillId = "drill-cpp-const-01",
            questionId = "q-cpp-const-01",
            stem = "已知 int a = 1, b = 2; int* const p = &a; 下列操作合法的是哪一项？",
            options = listOf(
                QuestionOption("A", "p = &b;"),
                QuestionOption("B", "*p = 99;"),
                QuestionOption("C", "p++;"),
                QuestionOption("D", "p = nullptr;"),
            ),
            hintAvailable = true,
        ),
    )

    fun communityMaterials(): List<CommunityMaterialItem> = listOf(
        CommunityMaterialItem(
            id = "comm-01",
            title = "同济高数上期末必考 18 个陷阱笔记",
            subjectTag = "高等数学",
            author = "清北数学助教 · 陈学长",
            likes = 1286,
            summary = "涵盖等价无穷小慎用场景、洛必达 3 大失效反例、中值定理辅助函数构造口诀。",
            pagesLabel = "26 页 PDF",
        ),
        CommunityMaterialItem(
            id = "comm-02",
            title = "CET-6 高频倒装与长难句真题汇总（2021–2026）",
            subjectTag = "大学英语",
            author = "外院六级 642 分 · 林同学",
            likes = 942,
            summary = "按倒装、虚拟语气、多重定语从句三大专题整理 60 句真题原句与主干拆分。",
            pagesLabel = "34 页 PDF",
        ),
        CommunityMaterialItem(
            id = "comm-03",
            title = "C++ 指针、引用与内存管理通关讲义",
            subjectTag = "C++",
            author = "计科 ACM 队 · 周学姐",
            likes = 785,
            summary = "一图看懂栈堆内存布局、const 修饰法则、智能指针与常见段错误排查清单。",
            pagesLabel = "19 页讲义",
        ),
    )
}
