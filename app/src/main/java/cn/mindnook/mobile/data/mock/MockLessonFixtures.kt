package cn.mindnook.mobile.data.mock

import cn.mindnook.mobile.model.DrillCard
import cn.mindnook.mobile.model.MasteryStatus
import cn.mindnook.mobile.model.MasteryTransition
import cn.mindnook.mobile.model.QuestionOption

/** 独立公式 / 核心规则块 */
data class FormulaRuleBlock(
    val title: String,
    val expression: String,
    val preconditions: List<String>,
)

/** 分步推导 01 / 02 / 03 步骤卡片 */
data class DerivationStep(
    val number: String,
    val title: String,
    val detail: String,
    val exampleComparison: String? = null,
)

/** 高频避坑警示块（左侧 3dp 朱砂竖条） */
data class PitfallWarning(
    val headline: String,
    val explanation: String,
)

/** 第 3 步：10 秒互动微检查 Checkpoint */
data class LessonCheckpoint(
    val question: String,
    val hintTag: String,
    val tutorInsight: String,
    val keyTakeaway: String,
)

/** 4 阶段沉浸式随堂精讲课堂完整数据 */
data class StructuredLessonContent(
    val courseId: String,
    val sessionId: String,
    val subjectName: String,
    val lessonTag: String,
    val title: String,
    val estimatedMinutes: Int,
    // 第 1 步：痛点与直觉
    val whyItMatters: String,
    val commonMistakeStory: String,
    val intuitionAnalogy: String,
    // 第 2 步：逻辑拆解与富文本块
    val formulaBlock: FormulaRuleBlock,
    val derivationSteps: List<DerivationStep>,
    val pitfallWarning: PitfallWarning,
    // 第 3 步：随堂思考
    val checkpoint: LessonCheckpoint,
    // 第 4 步：实战检验（严守不剧透，DrillCard 不含答案）
    val practiceDrill: DrillCard,
    val masteryTransition: MasteryTransition,
)

/**
 * 高质量结构化课堂样例：
 * 1. 《高等数学：洛必达法则的 3 个隐蔽失效陷阱》
 * 2. 《大学英语 CET-6：否定词前置部分倒装》
 */
object MockLessonFixtures {

    const val COURSE_MATH_ID = "course-gaoshu-01"
    const val COURSE_ENGLISH_ID = "course-eng-cet6"
    const val DRILL_ENG_INVERSION_ID = "drill-cet6-inversion-02"

    fun lessonForCourse(courseId: String?): StructuredLessonContent = when (courseId) {
        COURSE_ENGLISH_ID -> englishInversionLesson()
        else -> mathLhopitalLesson()
    }

    fun mathLhopitalLesson(): StructuredLessonContent = StructuredLessonContent(
        courseId = COURSE_MATH_ID,
        sessionId = MockStudentFixtures.SESSION_MATH_ID,
        subjectName = "高等数学",
        lessonTag = "第 4 讲 · 期末高频易错",
        title = "洛必达法则的 3 个隐蔽失效陷阱",
        estimatedMinutes = 8,
        whyItMatters = "高数上册期末计算大题里，未定式极限几乎必考（占 12–16 分）。大多数同学不是不会求导，而是见到分式就条件反射直接洛必达，结果算进死胡同或得出相反结论。",
        commonMistakeStory = "上周测验里，遇到 lim(x→∞) (x + sin x) / x 时，很多同学直接上下求导得到 1 + cos x，看到它来回震荡没有极限，就直接写了「原极限不存在」——结果整道题 0 分，正确答案其实是 1。",
        intuitionAnalogy = "把洛必达法则想象成「CT 拍片」：拍片清晰时，它能直接告诉你结果；但如果片子拍糊了（求导后震荡），只能说明这台机器看不清，绝不代表病人没结果——你得换一种检查方式（比如直接拆项或夹逼）。",
        formulaBlock = FormulaRuleBlock(
            title = "洛必达法则核心判据（充分条件）",
            expression = "lim [ f(x) / g(x) ]  =  lim [ f'(x) / g'(x) ]",
            preconditions = listOf(
                "前提 ①：必须是 0/0 型或 ∞/∞ 型未定式（非未定式绝不能用）",
                "前提 ②：在去心邻域内 f(x)、g(x) 均可导，且分母导数 g'(x) ≠ 0",
                "前提 ③：导数之比 lim f'(x)/g'(x) 必须「存在」或为「无穷大」",
            ),
        ),
        derivationSteps = listOf(
            DerivationStep(
                number = "01",
                title = "先代值验型，绝不闭眼求导",
                detail = "动笔前先花 3 秒把趋近点代入分子和分母。一旦分子非零、分母非零，直接代入就是答案，求导反而会把对的算错。",
                exampleComparison = "例：lim(x→0) (x + 1)/(x + 2) 直接得 1/2，切忌求导误得 1/1 = 1。",
            ),
            DerivationStep(
                number = "02",
                title = "乘除因子先化简，再决定求不求导",
                detail = "遇到 x·sin x、1 - cos x 这类整体乘除因子，先用等价无穷小或「抓大头」消掉多余项，能把 3 次求导压缩成 1 步口算。",
                exampleComparison = "例：lim(x→0) (tan x - sin x) / x³ 先提公因式 tan x(1 - cos x) ~ x·(x²/2)，秒得 1/2。",
            ),
            DerivationStep(
                number = "03",
                title = "求导后若震荡，立刻止损换方法",
                detail = "一旦发现导数比出现 sin x / cos x 来回震荡，说明前提 ③ 不满足，洛必达失效。立刻回到原式，用同除最高次幂（拆项）或夹逼定理收尾。",
                exampleComparison = "例：(x + sin x)/x 拆成 1 + (sin x)/x，有界 × 无穷小 → 0，原极限为 1。",
            ),
        ),
        pitfallWarning = PitfallWarning(
            headline = "求导后极限震荡 ≠ 原极限不存在！",
            explanation = "洛必达法则只是「充分条件」不是「必要条件」。导数比极限不存在（且非无穷大）只代表法则失效，此时必须退回原式改用拆项、有界性或泰勒展开。",
        ),
        checkpoint = LessonCheckpoint(
            question = "10 秒快思：面对 lim(x→∞) (x + cos x) / x，如果直接求导得到 1 - sin x 震荡不存在，你能断定原极限不存在吗？不用求导，怎么一眼看出答案？",
            hintTag = "先自己在脑中过一遍 3 秒，再看导师点评",
            tutorInsight = "不能断定原极限不存在！1 - sin x 震荡只说明洛必达法则在这里失效了。把原式拆成 1 + (cos x)/x：当 x → ∞ 时，cos x 永远被夹在 [-1, 1] 之间（有界），而 1/x → 0（无穷小），有界函数乘无穷小必趋近于 0，所以原极限一眼就是 1 + 0 = 1。",
            keyTakeaway = "遇到「多项式 + 三角函数」在 x → ∞ 时的极限，优先同除最高次幂，不要碰洛必达。",
        ),
        practiceDrill = MockStudentFixtures.sampleMathDrill(),
        masteryTransition = MasteryTransition(
            fromLabel = MasteryStatus.GUIDED.label,
            fromTone = "amber",
            toLabel = MasteryStatus.INDEPENDENT.label,
            toTone = "jade",
            sourceNote = "独立答对本节实战题后，将记入真实作答证据推进掌握度",
        ),
    )

    fun englishInversionLesson(): StructuredLessonContent = StructuredLessonContent(
        courseId = COURSE_ENGLISH_ID,
        sessionId = MockStudentFixtures.SESSION_ENGLISH_ID,
        subjectName = "大学英语 · CET-6",
        lessonTag = "第 3 讲 · 阅读长难句攻坚",
        title = "否定词前置部分倒装与主干秒抓",
        estimatedMinutes = 7,
        whyItMatters = "六级阅读仔细阅读和翻译高频出现 Not only / Seldom / Little / Only by 开头的高级句式。看不出倒装结构，就会把助动词和主语看岔，整句逻辑直接反着理解。",
        commonMistakeStory = "很多同学在写作或选词填空中，习惯按中文语序写成「Not only he finished...」（漏倒装），或者过度反应把实义动词整个搬到前面写成「Not only finished he...」（错用全部倒装）。",
        intuitionAnalogy = "把部分倒装想象成「把句子改成一般疑问句的语序」：你平时问人会说 Did he finish? 而不是 Finished he?——只要否定词冲到句首抢镜头，后面紧跟的半句就借用这个「疑问句语序」。",
        formulaBlock = FormulaRuleBlock(
            title = "否定词前置 · 部分倒装公式",
            expression = "否定词/短语  +  助动词(do/does/did/have/情态)  +  主语  +  动词原形",
            preconditions = listOf(
                "前提 ①：否定意义副词/短语位于「句首」（Not only / Never / Seldom / Little / Hardly / In no way）",
                "前提 ②：只提前「助动词 / be 动词 / 情态动词」，实义动词留在主语后面",
                "前提 ③：Not only...but also... 连接两句时，前倒后不倒",
            ),
        ),
        derivationSteps = listOf(
            DerivationStep(
                number = "01",
                title = "一眼锁定句首否定信号词",
                detail = "阅读时只要句首蹦出 Never、Seldom、Little、Not until、Not only、By no means，立刻在心里亮起「倒装警报」。",
                exampleComparison = "信号词：Not only / Seldom / Little / Hardly...when / Only + 状语",
            ),
            DerivationStep(
                number = "02",
                title = "套用一般疑问句语序（只提助动词）",
                detail = "先想正常语序 He met the deadline，再把它变成一般疑问句 did he meet the deadline，前面拼上 Not only 就大功告成。",
                exampleComparison = "正常：He met... → 倒装：Not only did he meet the deadline...",
            ),
            DerivationStep(
                number = "03",
                title = "看清边界：but also 后半句恢复正常语序",
                detail = "不要两个分句都倒装！but also 后面的分句老老实实保持「主语 + 谓语」正常语序即可。",
                exampleComparison = "Not only did he meet the deadline, but he also revised all charts.",
            ),
        ),
        pitfallWarning = PitfallWarning(
            headline = "绝不把实义动词直接搬到主语前面！",
            explanation = "「Not only met he ❌」是最常见的考场失分点。英语实义动词必须请出助动词 do/does/did 站在主语前面，原动词恢复原形（did he meet ✅）。",
        ),
        checkpoint = LessonCheckpoint(
            question = "10 秒快思：补全句子「Little ______ that the experiment had already succeeded.」，应该填 did she know 还是 she knew？如果主句是过去时，助动词怎么选？",
            hintTag = "在心里先套一下「一般疑问句语序」再揭晓",
            tutorInsight = "应填 did she know！因为 Little（几乎不）是否定副词放在句首，触发部分倒装；从句 had already succeeded 提示主句为一般过去时，所以请出过去式助动词 did 提前到主语 she 之前，实义动词 know 保持原形。",
            keyTakeaway = "否定词站句首 = 后面紧跟「一般疑问句语序」，时态看助动词，原动词还原。",
        ),
        practiceDrill = DrillCard(
            drillId = DRILL_ENG_INVERSION_ID,
            questionId = "q-cet6-inversion-02",
            stem = "Not only ______ the deadline for the thesis draft, but he also revised all statistical charts.",
            options = listOf(
                QuestionOption("A", "he met"),
                QuestionOption("B", "did he meet"),
                QuestionOption("C", "met he"),
                QuestionOption("D", "he did meet"),
            ),
            expiresAt = "2026-12-20T19:00:00Z",
            hintAvailable = true,
        ),
        masteryTransition = MasteryTransition(
            fromLabel = MasteryStatus.SEEN.label,
            fromTone = "cinnabar",
            toLabel = MasteryStatus.GUIDED.label,
            toTone = "amber",
            sourceNote = "答对本节真题变式后，将把「否定词前置倒装」从见过推进至能跟做",
        ),
    )
}
