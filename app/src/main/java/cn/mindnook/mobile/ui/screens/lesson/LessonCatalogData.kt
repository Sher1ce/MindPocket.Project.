package cn.mindnook.mobile.ui.screens.lesson

import cn.mindnook.mobile.data.mock.DetailedLectureData
import cn.mindnook.mobile.data.mock.MockDesignFixtures
import cn.mindnook.mobile.data.mock.MockLessonFixtures
import cn.mindnook.mobile.data.mock.MockStudentFixtures
import cn.mindnook.mobile.data.mock.WorkedExampleItem
import cn.mindnook.mobile.model.DrillCard
import cn.mindnook.mobile.model.EnglishStage
import cn.mindnook.mobile.model.QuestionOption

data class ChapterNavLink(
    val lectureKey: String,
    val shortTitle: String,
)

data class ResolvedLectureBundle(
    val subjectKey: String,
    val subjectShortName: String,
    val chapterShortLabel: String,
    val lecture: DetailedLectureData,
    val prevChapter: ChapterNavLink? = null,
    val nextChapter: ChapterNavLink? = null,
)

/**
 * 扩展多章节深度讲义目录与连贯跳转链（位于 ui/screens/lesson/，不修改 data/network/ 或 backend/）：
 * - 每章均包含：核心直觉（大白话理解）→ 完整规则与边界 → 至少 2 道逐行拆解例题（含错选对比）→ 高频踩坑 → 随堂自测。
 */
object LessonCatalogData {

    const val ENG_GRAMMAR = MockDesignFixtures.LECTURE_ENGLISH_GRAMMAR
    const val ENG_VOCAB = "lecture-eng-vocab"
    const val ENG_WRITING = "lecture-eng-writing"

    const val MATH_LIMIT = "lecture-math-limit"
    const val MATH_LHOPITAL = MockDesignFixtures.LECTURE_MATH_LHOPITAL
    const val MATH_MVT = "lecture-math-mvt"

    const val CPP_POINTER = MockDesignFixtures.LECTURE_CPP_POINTER
    const val CPP_OOP = "lecture-cpp-oop"
    const val CPP_STL = "lecture-cpp-stl"

    fun chaptersForSubject(subjectKey: String, stage: EnglishStage): List<Triple<String, String, String>> =
        when (subjectKey) {
            "english" -> listOf(
                Triple(ENG_GRAMMAR, "第一章：语法", "${stage.displayLabel} 否定词前置倒装与长难句主干拆解"),
                Triple(ENG_VOCAB, "第二章：单词", "${stage.displayLabel} 高频学术词根与同义替换辨析"),
                Triple(ENG_WRITING, "第三章：作文", "${stage.displayLabel} 议论文高分逻辑段落展开"),
            )
            "math" -> listOf(
                Triple(MATH_LIMIT, "第一章：极限与连续", "等价无穷小乘除化简与加减慎用边界"),
                Triple(MATH_LHOPITAL, "第二章：洛必达法则与未定式", "0/0 与 ∞/∞ 判据及 3 大隐蔽失效陷阱"),
                Triple(MATH_MVT, "第三章：中值定理与导数应用", "罗尔与拉格朗日中值定理辅助函数构造"),
            )
            "cpp" -> listOf(
                Triple(CPP_POINTER, "第一章：指针与内存模型", "常量指针与指针常量彻底分清"),
                Triple(CPP_OOP, "第二章：面向对象与多态", "虚函数表机制与析构函数为何要加 virtual"),
                Triple(CPP_STL, "第三章：STL 容器与迭代器", "vector 扩容与遍历删除迭代器失效避坑"),
            )
            else -> emptyList()
        }

    fun resolve(lectureKey: String?): ResolvedLectureBundle = when (lectureKey) {
        ENG_VOCAB -> ResolvedLectureBundle(
            subjectKey = "english",
            subjectShortName = "大学英语",
            chapterShortLabel = "第二章：单词",
            lecture = englishVocabLecture(),
            prevChapter = ChapterNavLink(ENG_GRAMMAR, "第一章：语法"),
            nextChapter = ChapterNavLink(ENG_WRITING, "第三章：作文"),
        )
        ENG_WRITING -> ResolvedLectureBundle(
            subjectKey = "english",
            subjectShortName = "大学英语",
            chapterShortLabel = "第三章：作文",
            lecture = englishWritingLecture(),
            prevChapter = ChapterNavLink(ENG_VOCAB, "第二章：单词"),
            nextChapter = null,
        )
        MATH_LIMIT -> ResolvedLectureBundle(
            subjectKey = "math",
            subjectShortName = "高等数学",
            chapterShortLabel = "第一章：极限与连续",
            lecture = mathLimitLecture(),
            prevChapter = null,
            nextChapter = ChapterNavLink(MATH_LHOPITAL, "第二章：洛必达法则"),
        )
        MATH_LHOPITAL -> ResolvedLectureBundle(
            subjectKey = "math",
            subjectShortName = "高等数学",
            chapterShortLabel = "第二章：洛必达法则与未定式",
            lecture = MockDesignFixtures.lectureByKey(MATH_LHOPITAL),
            prevChapter = ChapterNavLink(MATH_LIMIT, "第一章：极限与连续"),
            nextChapter = ChapterNavLink(MATH_MVT, "第三章：中值定理"),
        )
        MATH_MVT -> ResolvedLectureBundle(
            subjectKey = "math",
            subjectShortName = "高等数学",
            chapterShortLabel = "第三章：中值定理与导数应用",
            lecture = mathMvtLecture(),
            prevChapter = ChapterNavLink(MATH_LHOPITAL, "第二章：洛必达法则"),
            nextChapter = null,
        )
        CPP_POINTER -> ResolvedLectureBundle(
            subjectKey = "cpp",
            subjectShortName = "C++",
            chapterShortLabel = "第一章：指针与内存模型",
            lecture = enhancedCppPointerLecture(),
            prevChapter = null,
            nextChapter = ChapterNavLink(CPP_OOP, "第二章：面向对象与多态"),
        )
        CPP_OOP -> ResolvedLectureBundle(
            subjectKey = "cpp",
            subjectShortName = "C++",
            chapterShortLabel = "第二章：面向对象与多态",
            lecture = cppOopLecture(),
            prevChapter = ChapterNavLink(CPP_POINTER, "第一章：指针与内存"),
            nextChapter = ChapterNavLink(CPP_STL, "第三章：STL 与迭代器"),
        )
        CPP_STL -> ResolvedLectureBundle(
            subjectKey = "cpp",
            subjectShortName = "C++",
            chapterShortLabel = "第三章：STL 容器与迭代器",
            lecture = cppStlLecture(),
            prevChapter = ChapterNavLink(CPP_OOP, "第二章：面向对象"),
            nextChapter = null,
        )
        else -> ResolvedLectureBundle(
            subjectKey = "english",
            subjectShortName = "大学英语",
            chapterShortLabel = "第一章：语法",
            lecture = MockDesignFixtures.lectureByKey(ENG_GRAMMAR),
            prevChapter = null,
            nextChapter = ChapterNavLink(ENG_VOCAB, "第二章：单词"),
        )
    }

    private fun englishVocabLecture() = DetailedLectureData(
        lectureKey = ENG_VOCAB,
        sessionId = MockStudentFixtures.SESSION_ENGLISH_ID,
        subjectName = "大学英语 · 第二章：单词",
        chapterTitle = "高频学术词根拆解与真题同义替换",
        readingMinutes = 9,
        coreObjectives = listOf(
            "不再死背字母顺序，学会用「前缀方向 + 词根含义 + 后缀词性」3 秒猜出陌生学术词；",
            "掌握六级阅读最爱考的「原文长难词 ↔ 选项朴素词」同义替换规律。",
        ),
        underlyingLogic = listOf(
            "背单词最痛苦的是今天背明天忘，因为你把每个单词当成了毫无关联的乱码。英语 70% 的四六级高分学术词，其实就像中文的偏旁部首——比如词根 **tract（拉）**：at-tract（拉向自己 = 吸引）、dis-tract（往两边拉 = 分心）、ex-tract（往外拉 = 提取）。",
            "考场上阅读题正确选项几乎不会原封不动照抄原文词，而是把原文里的学术词（如 **undermine / curb / foster**）换成更日常的表达（weaken / limit / encourage）。你只要记住核心动词的情感极性（正向促进 vs 负向削弱），做题速度就能翻倍。",
        ),
        formulaTitle = "学术词拆解三段式",
        formulaExpression = "前缀 (方向/正负)  +  词根 (核心动作)  +  后缀 (决定词性)",
        boundaries = listOf(
            "规则 ①：见到 de- / dis- / un- / counter- / under- 开头，先标记为「负向或削弱」，排除正向选项。",
            "规则 ②：熟词僻义是六级高频陷阱，如 address（处理/解决）、harbor（心怀某种想法）、subject（使遭受）。",
        ),
        workedExamples = listOf(
            WorkedExampleItem(
                label = "例题 1（词根秒猜 + 语境判断）",
                problem = "原文：Excessive screen time before bed can seriously undermine students' sleep quality. 下列哪项最贴近 undermine 的含义？",
                options = listOf("A.  improve", "B.  weaken", "C.  monitor", "D.  restore"),
                stepByStep = listOf(
                    "第一步（拆词根）：under（在下面）+ mine（挖矿/埋雷）→ 从地基下面悄悄挖空 → 暗中削弱、破坏。",
                    "第二步（看情感极性）：Excessive（过度的）+ seriously（严重地）说明后面接负向影响，锁定 weaken。",
                ),
                wrongContrast = "错选提醒：不要因为看到 mine 就联想到「我的（my）」或「矿产」，必须结合 under 的方向感理解。",
                finalAnswer = "正确答案：B（weaken）",
            ),
            WorkedExampleItem(
                label = "例题 2（熟词僻义辨析）",
                problem = "句子：The committee proposed three practical steps to address the shortage of lab equipment. 句中 address 的意思是？",
                options = listOf("A.  寄送地址", "B.  处理、解决", "C.  发表演讲", "D.  回避问题"),
                stepByStep = listOf(
                    "第一步（看宾语搭配）：address 后直接跟「the shortage（短缺问题）」，只有「解决/应对短缺」逻辑通顺。",
                    "第二步（积累固定替换）：六级中 address = tackle = cope with = deal with（处理问题）。",
                ),
                wrongContrast = "错选提醒：看到 address 习惯性选 A（地址）是典型的脱离上下文直译失误。",
                finalAnswer = "正确答案：B（处理、解决）",
            ),
        ),
        commonPitfalls = listOf(
            "踩坑 1：只背第一个中文释义，忽略真题里高频考查的动词用法（如 address / weather / bridge）。",
            "踩坑 2：阅读时看到原词重现就激动选上去——六级里原词照搬往往是拼凑干扰项，同义替换才是正解。",
        ),
        selfTestDrill = DrillCard(
            drillId = "drill-eng-vocab-01",
            questionId = "q-eng-vocab-01",
            stem = "In academic writing, the verb 'curb' in 'curb carbon emissions' is closest in meaning to:",
            options = listOf(
                QuestionOption("A", "accelerate"),
                QuestionOption("B", "control and limit"),
                QuestionOption("C", "ignore completely"),
                QuestionOption("D", "celebrate"),
            ),
            hintAvailable = true,
        ),
    )

    private fun englishWritingLecture() = DetailedLectureData(
        lectureKey = ENG_WRITING,
        sessionId = MockStudentFixtures.SESSION_ENGLISH_ID,
        subjectName = "大学英语 · 第三章：作文",
        chapterTitle = "议论文高分逻辑段落展开（总-因-例-结）",
        readingMinutes = 8,
        coreObjectives = listOf(
            "告别假大空背模板，用「主题句 → 因果解释 → 具体例证」写出考官一眼给高分的论证段；",
            "学会在正文自然嵌入 1 句倒装句或强调句，稳拿句式加分。",
        ),
        underlyingLogic = listOf(
            "很多同学作文分数卡在及格线，不是词汇不够难，而是整段都在车轱辘话重复同一个观点（比如反复说“它很重要、非常有意义”）。",
            "阅卷老师平均 30 秒看一篇作文，最看重的是「逻辑推进」：第一句亮观点，第二句讲为什么（因果），第三句给个具体场景（学生/职场/校园），整段立刻有血有肉。",
        ),
        formulaTitle = "高分论证段四步骨架",
        formulaExpression = "Topic Sentence (观点)  →  Reason (为什么)  →  Example (场景)  →  Mini-Conclusion",
        boundaries = listOf(
            "字数控制：主体段每段 4–5 句话最清爽，约 60–75 词，避免整篇糊成一大坨。",
            "高级句式：全篇用好 1 句 Not only 倒装 + 1 句非限制性定语从句即可，切忌为了炫技写错语法。",
        ),
        workedExamples = listOf(
            WorkedExampleItem(
                label = "例题 1（把空洞句改成高分论证句）",
                problem = "原句：AI tools are very useful for college students. It helps us a lot. 下列哪种改写更有说服力？",
                options = listOf(
                    "A.  AI tools are extremely good and very helpful for every student.",
                    "B.  By breaking down complex concepts into clear steps, AI tools enable students to pinpoint weak spots faster.",
                    "C.  Everyone knows AI tools are important in modern society.",
                    "D.  AI tools help us study, and we like AI tools very much.",
                ),
                stepByStep = listOf(
                    "第一步（看信息密度）：A/C/D 都是同义反复的空话，没有任何具体机制。",
                    "第二步（看逻辑手段）：B 用 By doing... 讲清楚了「如何起作用（把复杂概念拆步）」，再落到「精准定位薄弱点」。",
                ),
                wrongContrast = "避坑：把 very useful 换成 extremely good 只是换形容词，依然没有论证内容。",
                finalAnswer = "推荐改写：B",
            ),
            WorkedExampleItem(
                label = "例题 2（自然嵌入倒装提分句）",
                problem = "将「阅读纸质书不仅能提升专注力，还能缓解屏幕疲劳」译成考场亮点句：",
                options = listOf(
                    "A.  Not only reading paper books improves focus, but also it relieves eye strain.",
                    "B.  Not only does reading paper books sharpen focus, but it also eases screen fatigue.",
                ),
                stepByStep = listOf(
                    "第一步：主语是动名词短语 reading paper books（视为单数），所以助动词用 does 提到主语前。",
                    "第二步：原动词 sharpen 恢复原形，后半句 but it also eases 保持正常语序。",
                ),
                wrongContrast = "对比：A 忘记倒装，属于无效炫技反而扣分。",
                finalAnswer = "亮点译文：B",
            ),
        ),
        commonPitfalls = listOf(
            "踩坑 1：开头段写太长，导致真正得分的主体论证段仓促收尾。",
            "踩坑 2：中式逐字硬译（如 open the computer），平时多积累地道动宾搭配（sharpen focus / ease fatigue）。",
        ),
        selfTestDrill = MockLessonFixtures.englishInversionLesson().practiceDrill,
    )

    private fun mathLimitLecture() = DetailedLectureData(
        lectureKey = MATH_LIMIT,
        sessionId = MockStudentFixtures.SESSION_MATH_ID,
        subjectName = "高等数学 · 第一章：极限与连续",
        chapterTitle = "等价无穷小替换的乘除法则与加减边界",
        readingMinutes = 10,
        coreObjectives = listOf(
            "背熟高数最核心的 6 组等价无穷小，并彻底搞懂为什么乘除随便换、加减不能乱换；",
            "学会遇到加减抵消时，先提公因式或用泰勒展开到高一阶，彻底告别“算出 0”的惨案。",
        ),
        underlyingLogic = listOf(
            "当 x → 0 时，sin x 和 x 几乎贴在一起，所以我们敢把乘除里的 sin x 直接换成 x。但在**减法**（比如 tan x - sin x）里，两个几乎相等的数一相减，主部 x - x 直接抵消成 0 了，真正决定结果的其实是藏在后面的高阶项（x³ 项）！",
            "所以一句大白话记住：**乘除因子大胆换，加减只要没抵消（系数比 ≠ -1）也能换，一旦抵消立刻提公因式或泰勒展开。**",
        ),
        formulaTitle = "x → 0 核心等价无穷小与加减判据",
        formulaExpression = "sin x ~ x,  tan x ~ x,  1 - cos x ~ x²/2,  ln(1+x) ~ x,  eˣ - 1 ~ x",
        boundaries = listOf(
            "边界 ①：只有整体乘除因子才能无条件替换。",
            "边界 ②：对于 α(x) - β(x)，若 lim α/β ≠ 1，可以替换；若 lim α/β = 1（主部完全抵消），严禁直接替换！",
        ),
        workedExamples = listOf(
            WorkedExampleItem(
                label = "例题 1（经典加减陷阱 · 提公因式秒杀）",
                problem = "求极限：$$\\lim_{x \\to 0} \\frac{\\tan x - \\sin x}{x^3}$$",
                options = listOf("A.  0", "B.  1/2", "C.  1", "D.  1/6"),
                stepByStep = listOf(
                    "第一步（识别抵消）：分子 tan x ~ x，sin x ~ x，一减主部抵消为 0，绝不能直接替换！",
                    "第二步（提公因式变乘积）：tan x - sin x = tan x · (1 - cos x)。",
                    "第三步（乘积大胆换）：x → 0 时 tan x ~ x，1 - cos x ~ x²/2，分子等价于 x · (x²/2) = x³/2，除以 x³ 得 1/2。",
                ),
                wrongContrast = "错选 A 剖析：直接把 tan x 和 sin x 都换成 x，得出 (x - x)/x³ = 0，这是大一高数期中失分率最高的坑。",
                finalAnswer = "正确答案：B（1/2）",
            ),
            WorkedExampleItem(
                label = "例题 2（未抵消的加减可直接替换）",
                problem = "求极限：$$\\lim_{x \\to 0} \\frac{\\sin 3x + \\tan 2x}{x}$$",
                options = listOf("A.  1", "B.  5", "C.  6", "D.  0"),
                stepByStep = listOf(
                    "第一步：拆成两项之和 sin(3x)/x + tan(2x)/x，两项极限分别存在且为 3 与 2。",
                    "第二步：没有发生主部抵消，直接相加得 3 + 2 = 5。",
                ),
                wrongContrast = "提醒：拆项求和的前提是「拆开后的每一项极限都存在」。",
                finalAnswer = "正确答案：B（5）",
            ),
        ),
        commonPitfalls = listOf(
            "踩坑 1：只记住了 x → 0 时的等价，遇到 x → ∞ 时也把 sin x 换成 x（大错特错！必须是趋于 0 的整体）。",
            "踩坑 2：遇到 tan x - sin x 直接写 0，忘记先提取公因式化加减为乘除。",
        ),
        selfTestDrill = MockStudentFixtures.sampleMathDrill(),
    )

    private fun mathMvtLecture() = DetailedLectureData(
        lectureKey = MATH_MVT,
        sessionId = MockStudentFixtures.SESSION_MATH_ID,
        subjectName = "高等数学 · 第三章：中值定理与导数应用",
        chapterTitle = "罗尔定理与拉格朗日中值定理辅助函数构造",
        readingMinutes = 11,
        coreObjectives = listOf(
            "一眼看穿证明题该用罗尔定理还是拉格朗日中值定理；",
            "掌握「还原法」构造辅助函数 F(x)，遇到含 f'(ξ) + k·f(ξ) = 0 的证明题 10 秒写出辅助函数。",
        ),
        underlyingLogic = listOf(
            "罗尔定理的直觉非常简单：你从山脚出发爬山，最后又回到了同样海拔的高度（f(a) = f(b)），那么路上一定至少有一个山顶或山谷，你的瞬时坡度是平的（f'(ξ) = 0）。",
            "而拉格朗日中值定理就是把罗尔定理「斜着看」：两点连线的平均坡度，路上一定有一刻你的瞬时坡度恰好等于它。",
        ),
        formulaTitle = "高频辅助函数还原公式",
        formulaExpression = "f'(x) + k·f(x) = 0  ⟹  构造 F(x) = e^{kx} · f(x)",
        boundaries = listOf(
            "必检三条件：闭区间 [a, b] 连续、开区间 (a, b) 可导，罗尔定理还需验证端点值 F(a) = F(b)。",
        ),
        workedExamples = listOf(
            WorkedExampleItem(
                label = "例题 1（积分还原构造辅助函数）",
                problem = "要证明存在 ξ ∈ (a, b) 使 f'(ξ) + 2f(ξ) = 0，应构造哪个辅助函数 F(x)？",
                options = listOf("A.  F(x) = x²·f(x)", "B.  F(x) = e^{2x}·f(x)", "C.  F(x) = e^{-2x}·f(x)", "D.  F(x) = 2x + f(x)"),
                stepByStep = listOf(
                    "第一步：对照公式 f'(x) + k·f(x) = 0，这里 k = 2。",
                    "第二步：两边同乘积分因子 e^{2x}，左边正好是 [e^{2x}·f(x)]' 的导数，故构造 F(x) = e^{2x}·f(x)。",
                ),
                wrongContrast = "验算技巧：把你选的 F(x) 求一次导，看提公因式后括号里是不是正好等于要证的式子。",
                finalAnswer = "正确答案：B",
            ),
            WorkedExampleItem(
                label = "例题 2（拉格朗日秒证不等式）",
                problem = "证明：当 x > 0 时，ln(1 + x) < x。",
                stepByStep = listOf(
                    "第一步：设 f(t) = ln(1 + t)，在区间 [0, x] 上应用拉格朗日中值定理。",
                    "第二步：得 ln(1 + x) - ln 1 = x / (1 + ξ)，其中 0 < ξ < x。",
                    "第三步：因为 ξ > 0，所以 1 + ξ > 1，从而 x / (1 + ξ) < x，原不等式成立。",
                ),
                wrongContrast = "思路要点：看到 f(b) - f(a) 或形如 ln(1+x) - 0 的差值不等式，优先联想到拉格朗日中值定理。",
                finalAnswer = "证毕（关键区间取 [0, x]）",
            ),
        ),
        commonPitfalls = listOf(
            "踩坑：大题证明不写「F(x) 在 [a, b] 上连续，在 (a, b) 内可导」和「F(a) = F(b)」，直接扣步骤分。",
        ),
        selfTestDrill = MockStudentFixtures.sampleMathDrill(),
    )

    private fun enhancedCppPointerLecture(): DetailedLectureData {
        val base = MockDesignFixtures.lectureByKey(CPP_POINTER)
        return base.copy(
            workedExamples = base.workedExamples + WorkedExampleItem(
                label = "例题 2（函数传参保护原数据）",
                problem = "写一个只读打印数组的函数 `void printArr(const int* arr, int n)`，为什么要加 `const`？",
                options = listOf(
                    "A.  让数组运行速度变快 10 倍",
                    "B.  防止函数内部手滑写出 arr[0] = 0 意外篡改调用者的原数组",
                    "C.  防止指针 arr 在循环里执行 arr++",
                ),
                stepByStep = listOf(
                    "第一步：`const` 在 `*` 左侧，锁死的是数组元素的值，函数内任何修改 `arr[i]` 的代码都会在编译期被拦下。",
                    "第二步：函数里依然可以让指针向后移动遍历，而且调用者既可以传普通数组也可以传 const 数组。",
                ),
                wrongContrast = "对比：选 C 搞反了 const 位置；锁死指针移动的是 `int* const`。",
                finalAnswer = "正确答案：B",
            ),
        )
    }

    private fun cppOopLecture() = DetailedLectureData(
        lectureKey = CPP_OOP,
        sessionId = MockStudentFixtures.SESSION_MATH_ID,
        subjectName = "C++ · 第二章：面向对象与多态",
        chapterTitle = "虚函数多态机制与虚析构函数避坑",
        readingMinutes = 9,
        coreObjectives = listOf(
            "理解基类指针指向派生类对象时，加不加 `virtual` 的本质区别；",
            "明白为什么多态基类的析构函数必须声明为 `virtual`，否则会导致内存泄漏。",
        ),
        underlyingLogic = listOf(
            "如果没有 `virtual`，编译器在编译期只看指针表面类型（比如 `Animal*`），直接写死调用基类函数；加上 `virtual` 后，对象头里会藏一张「虚函数表指针（vptr）」，运行时再去查表，真正根据对象实际身份（如 `Cat`）调用对应版本。",
        ),
        formulaTitle = "多态基类必备写法",
        formulaExpression = "class Base { public: virtual void speak(); virtual ~Base() = default; };",
        boundaries = listOf(
            "条件 ①：必须通过基类「指针」或「引用」调用，值传递会发生对象切片失去多态。",
            "条件 ②：派生类重写函数建议使用 `override` 关键字，让编译器帮你检查签名是否拼错。",
        ),
        workedExamples = listOf(
            WorkedExampleItem(
                label = "例题 1（delete 基类指针的经典内存泄漏）",
                problem = "若 `Base* p = new Derived(); delete p;`，但 `~Base()` 没有加 `virtual`，会发生什么？",
                options = listOf(
                    "A.  先调 ~Derived() 再调 ~Base()",
                    "B.  只调用 ~Base()，~Derived() 根本不执行，导致派生类资源泄漏",
                    "C.  编译直接报错",
                ),
                stepByStep = listOf(
                    "第一步：因为 `~Base()` 不是虚函数，`delete p` 按静态类型 `Base*` 静态绑定，只执行 `~Base()`。",
                    "第二步：派生类里申请的堆内存/文件句柄全部漏释放，成为隐蔽内存泄漏。",
                ),
                wrongContrast = "铁律：只要一个类打算被继承并用于多态，析构函数一律写 `virtual ~ClassName() = default;`。",
                finalAnswer = "正确答案：B",
            ),
            WorkedExampleItem(
                label = "例题 2（构造与析构顺序）",
                problem = "创建并销毁一个 `Derived` 对象时，构造与析构的调用顺序是？",
                stepByStep = listOf(
                    "第一步（先盖地基再盖楼）：构造顺序为 `Base()` → `Derived()`。",
                    "第二步（先拆顶楼再拆地基）：析构顺序正好相反，为 `~Derived()` → `~Base()`。",
                ),
                wrongContrast = "注意：千万别在构造函数里调用虚函数，此时派生类还没构造完，不会发生多态。",
                finalAnswer = "构造先基后派，析构先派后基",
            ),
        ),
        commonPitfalls = listOf(
            "踩坑 1：忘记给多态基类加 `virtual` 析构函数。",
            "踩坑 2：派生类重写时漏写 `const` 导致签名不一致，变成隐藏而非重写（加 `override` 可彻底杜绝）。",
        ),
        selfTestDrill = MockDesignFixtures.lectureByKey(CPP_POINTER).selfTestDrill,
    )

    private fun cppStlLecture() = DetailedLectureData(
        lectureKey = CPP_STL,
        sessionId = MockStudentFixtures.SESSION_MATH_ID,
        subjectName = "C++ · 第三章：STL 容器与迭代器",
        chapterTitle = "vector 扩容机制与迭代器失效避坑",
        readingMinutes = 8,
        coreObjectives = listOf(
            "理解 `vector` 满容时重新申请更大连续内存并搬家的过程；",
            "掌握遍历删除元素的正确写法 `it = v.erase(it)`，告别悬空迭代器崩溃。",
        ),
        underlyingLogic = listOf(
            "`std::vector` 底层是一块连续数组。当元素塞满时，它会找一块 1.5~2 倍大的新空地把所有元素搬过去，旧地址立刻作废——如果你手里还攥着旧地址的迭代器或引用，它瞬间就变成了野指针。",
        ),
        formulaTitle = "遍历删除安全写法",
        formulaExpression = "if (needErase) it = vec.erase(it); else ++it;",
        boundaries = listOf(
            "提前知道元素大概数量时，先调用 `vec.reserve(n)` 一次性预留空间，避免反复搬家与迭代器失效。",
        ),
        workedExamples = listOf(
            WorkedExampleItem(
                label = "例题 1（遍历删除崩溃排查）",
                problem = "在 `for (auto it = v.begin(); it != v.end(); ++it)` 中直接写 `v.erase(it);` 为什么会崩溃？",
                options = listOf(
                    "A.  vector 不支持 erase",
                    "B.  erase 后当前 it 立即失效，循环尾部的 ++it 访问了失效迭代器",
                    "C.  必须从后往前遍历才能删",
                ),
                stepByStep = listOf(
                    "第一步：`v.erase(it)` 会让 `it` 及其之后的所有迭代器失效，但它的**返回值**指向下一个有效元素。",
                    "第二步：因此必须接收返回值 `it = v.erase(it)`，并且删完本轮不要再执行 `++it`。",
                ),
                wrongContrast = "更现代的写法：C++20 可直接用 `std::erase_if(v, pred)` 一行搞定。",
                finalAnswer = "正确答案：B",
            ),
            WorkedExampleItem(
                label = "例题 2（size 与 capacity 的区别）",
                problem = "调用 `v.reserve(100)` 后，`v.size()` 和 `v.capacity()` 分别是多少？",
                stepByStep = listOf(
                    "第一步：`reserve(100)` 只开辟底层容量不构造元素，所以 `capacity() >= 100`，但 `size()` 仍为 0。",
                    "第二步：此时不能直接写 `v[0] = 5`（越界未定义行为），必须用 `push_back` 或改用 `resize(100)`。",
                ),
                wrongContrast = "避坑：需要直接下标访问时用 `resize`，仅预分配防扩容时用 `reserve`。",
                finalAnswer = "size 为 0，capacity 至少为 100",
            ),
        ),
        commonPitfalls = listOf(
            "踩坑：`push_back` 触发扩容后继续使用之前保存的 `&v[0]` 或旧迭代器。",
        ),
        selfTestDrill = MockDesignFixtures.lectureByKey(CPP_POINTER).selfTestDrill,
    )
}
