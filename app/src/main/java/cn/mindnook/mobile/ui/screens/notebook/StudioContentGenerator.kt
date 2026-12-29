package cn.mindnook.mobile.ui.screens.notebook

import cn.mindnook.mobile.ui.state.NotebookFlashcardItem
import cn.mindnook.mobile.ui.state.NotebookSourceItem
import cn.mindnook.mobile.ui.state.SubjectSpace

/** 工坊生成的单道不剧透随堂自测题（前端渲染时必须严格隐藏答案与解析直到用户作答或显式揭晓）。 */
data class StudioQuizQuestion(
    val id: String,
    val knowledgePoint: String,
    val sourceLabel: String,
    val stem: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

/**
 * 基于当前笔记本学科与已勾选来源，本地生成高频考点闪卡（5 张）与针对性随堂自测（3 题）。
 */
object StudioContentGenerator {

    fun generateFlashcards(
        notebook: SubjectSpace,
        checkedSources: List<NotebookSourceItem>,
    ): List<NotebookFlashcardItem> {
        val primarySource = checkedSources.firstOrNull()?.title?.removeSuffix(".pdf") ?: notebook.name
        val secondSource = checkedSources.getOrNull(1)?.title?.removeSuffix(".pdf") ?: primarySource

        return when (notebook.id) {
            SubjectSpace.ID_MATH -> listOf(
                NotebookFlashcardItem(
                    id = "fc-math-1",
                    notebookId = notebook.id,
                    frontPrompt = "使用洛必达法则前，必须先核对哪 3 个前提条件？",
                    backAnswer = "口诀「先验型、再看导、最后看极限」：\n1. 必须是 0/0 或 ∞/∞ 未定式；\n2. 去心邻域内分子分母可导且分母导数不为 0；\n3. 求导后比值的极限存在（或为 ∞）。",
                    sourceLabel = "来自：$primarySource",
                ),
                NotebookFlashcardItem(
                    id = "fc-math-2",
                    notebookId = notebook.id,
                    frontPrompt = "求导后极限振荡不存在（如 (x + sin x)/x），能否直接断定原极限不存在？",
                    backAnswer = "绝对不能！洛必达法则是充分条件而非必要条件。遇到三角振荡应拆项：1 + (sin x)/x，利用「有界函数 × 无穷小 = 0」直接得极限为 1。",
                    sourceLabel = "来自：$primarySource",
                ),
                NotebookFlashcardItem(
                    id = "fc-math-3",
                    notebookId = notebook.id,
                    frontPrompt = "等价无穷小替换在什么运算中可以直接用，什么时候最容易踩坑？",
                    backAnswer = "口诀「乘除放心换，加减别乱换」。\n遇到加减项（如 tan x - sin x）若直接替换会消掉主部，必须先提公因子或改用泰勒展开到首个非零阶。",
                    sourceLabel = "来自：$secondSource",
                ),
                NotebookFlashcardItem(
                    id = "fc-math-4",
                    notebookId = notebook.id,
                    frontPrompt = "证明题结论出现 f'(ξ) + k·f(ξ) = 0 时，辅助函数怎么秒构造？",
                    backAnswer = "直接构造 F(x) = e^{kx}·f(x)。\n对 F(x) 求导得 e^{kx}[f'(x) + k·f(x)]，再验证端点相等套罗尔定理即可。",
                    sourceLabel = "来自：$secondSource",
                ),
                NotebookFlashcardItem(
                    id = "fc-math-5",
                    notebookId = notebook.id,
                    frontPrompt = "遇到 1^∞ 型未定式（如 (1 + u)^v），最稳妥的化简第一步是什么？",
                    backAnswer = "先做指数化：e^{v·ln(1+u)}，再对幂指数用等价无穷小 ln(1+u) ~ u，瞬间转化为求 lim(u·v) 的普通极限。",
                    sourceLabel = "来自：$primarySource",
                ),
            )

            SubjectSpace.ID_ENGLISH -> listOf(
                NotebookFlashcardItem(
                    id = "fc-eng-1",
                    notebookId = notebook.id,
                    frontPrompt = "Never / Seldom / Little 放在句首时，主句语序怎么变？",
                    backAnswer = "触发「部分倒装」：只把助动词（do/does/did/have/情态动词）提前到主语前，实义动词留在主语后并还原原形。",
                    sourceLabel = "来自：$primarySource",
                ),
                NotebookFlashcardItem(
                    id = "fc-eng-2",
                    notebookId = notebook.id,
                    frontPrompt = "Not only...but also... 位于句首时，哪一半需要倒装？",
                    backAnswer = "铁律「前倒后不倒」：Not only 引导的前半句必须部分倒装（如 did he meet），but also 后的半句保持正常陈述语序。",
                    sourceLabel = "来自：$primarySource",
                ),
                NotebookFlashcardItem(
                    id = "fc-eng-3",
                    notebookId = notebook.id,
                    frontPrompt = "Only + 状语在句首 vs Only + 主语在句首，倒装规则有什么区别？",
                    backAnswer = "Only 修饰状语（如 Only by doing / Only then）才倒装；Only 修饰主语（如 Only Tom knows）绝对不倒装！",
                    sourceLabel = "来自：$primarySource",
                ),
                NotebookFlashcardItem(
                    id = "fc-eng-4",
                    notebookId = notebook.id,
                    frontPrompt = "六级阅读高频词 undermine 与 alleviate 各自最常被替换成什么词？",
                    backAnswer = "undermine（削弱）≈ weaken / erode / impair；\nalleviate（缓解）≈ ease / mitigate / relieve。",
                    sourceLabel = "来自：$secondSource",
                ),
                NotebookFlashcardItem(
                    id = "fc-eng-5",
                    notebookId = notebook.id,
                    frontPrompt = "拆解六级阅读 40 词长难句时，最快的 2 步抓主干法是什么？",
                    backAnswer = "1. 先括号划掉介词短语、非谓语和定语从句；\n2. 找唯一没被引导词管辖的谓语动词，锁定核心主谓宾。",
                    sourceLabel = "来自：$primarySource",
                ),
            )

            SubjectSpace.ID_CPP -> listOf(
                NotebookFlashcardItem(
                    id = "fc-cpp-1",
                    notebookId = notebook.id,
                    frontPrompt = "const int* p 与 int* const p 到底哪个不能改值、哪个不能改指向？",
                    backAnswer = "口诀「左值右向」：\n• const 在 * 左边（const int* p）：指向的值不能改；\n• const 在 * 右边（int* const p）：指针本身的指向不能改。",
                    sourceLabel = "来自：$primarySource",
                ),
                NotebookFlashcardItem(
                    id = "fc-cpp-2",
                    notebookId = notebook.id,
                    frontPrompt = "多态基类的析构函数为什么必须声明为 virtual？",
                    backAnswer = "用 Base* 指向 new Derived() 并 delete 时，若基类析构非虚函数，只会调用 ~Base() 而跳过 ~Derived()，直接导致派生类资源泄漏。",
                    sourceLabel = "来自：$primarySource",
                ),
                NotebookFlashcardItem(
                    id = "fc-cpp-3",
                    notebookId = notebook.id,
                    frontPrompt = "遍历 std::vector 删除满足条件的元素时，为什么不能在 for 头部直接 ++it？",
                    backAnswer = "v.erase(it) 会使当前迭代器立即失效。正确写法：if (cond) it = v.erase(it); else ++it;（接收返回的新有效迭代器）。",
                    sourceLabel = "来自：$secondSource",
                ),
                NotebookFlashcardItem(
                    id = "fc-cpp-4",
                    notebookId = notebook.id,
                    frontPrompt = "vector 的 reserve(100) 和 resize(100) 有什么本质区别？",
                    backAnswer = "reserve(100) 只开辟底层容量（size 仍为 0，不能直接下标访问）；resize(100) 会真正构造 100 个元素（size 变为 100）。",
                    sourceLabel = "来自：$secondSource",
                ),
                NotebookFlashcardItem(
                    id = "fc-cpp-5",
                    notebookId = notebook.id,
                    frontPrompt = "继承体系中，基类与派生类的构造顺序和析构顺序分别是怎样的？",
                    backAnswer = "口诀「盖楼先地基，拆楼先顶楼」：\n构造顺序 Base → Derived；析构顺序严格相反 Derived → Base。",
                    sourceLabel = "来自：$primarySource",
                ),
            )

            else -> {
                val baseCards = checkedSources.take(4).mapIndexed { idx, src ->
                    NotebookFlashcardItem(
                        id = "fc-${notebook.id}-${idx + 1}",
                        notebookId = notebook.id,
                        frontPrompt = "结合《${src.title}》，本资料最核心的概念边界是什么？",
                        backAnswer = "核心摘录要点：${src.excerpt}\n建议复述时先说适用前提，再补一个反例验证。",
                        sourceLabel = "来自：${src.title.removeSuffix(".pdf")}",
                    )
                }
                baseCards + NotebookFlashcardItem(
                    id = "fc-${notebook.id}-summary",
                    notebookId = notebook.id,
                    frontPrompt = "「${notebook.name}」考前冲刺最容易丢分的 2 类失误是什么？",
                    backAnswer = "1. 忽略公式/定理的成立前提直接套用；\n2. 审题漏看限定词或边界条件。建议做题前先圈出条件再动笔。",
                    sourceLabel = "来自：$primarySource",
                )
            }
        }
    }

    fun generateSelfQuiz(
        notebook: SubjectSpace,
        checkedSources: List<NotebookSourceItem>,
    ): List<StudioQuizQuestion> {
        val srcTitle = checkedSources.firstOrNull()?.title?.removeSuffix(".pdf") ?: notebook.name
        return when (notebook.id) {
            SubjectSpace.ID_MATH -> listOf(
                StudioQuizQuestion(
                    id = "qz-math-1",
                    knowledgePoint = "洛必达法则失效判据",
                    sourceLabel = "来源：$srcTitle",
                    stem = "求极限 lim(x→∞) (x + cos x) / x 时，直接对分子分母求导得到 1 - sin x（振荡），由此可得原极限：",
                    options = listOf("A. 因求导后极限不存在，故原极限不存在", "B. 原极限存在且等于 1", "C. 原极限等于 0"),
                    correctIndex = 1,
                    explanation = "洛必达法则只是充分条件。将原式拆为 1 + (cos x)/x，由于 |cos x| ≤ 1 且 1/x → 0，原极限为 1。",
                ),
                StudioQuizQuestion(
                    id = "qz-math-2",
                    knowledgePoint = "等价无穷小加减边界",
                    sourceLabel = "来源：$srcTitle",
                    stem = "计算 lim(x→0) (tan x - sin x) / x³ 时，以下哪种做法是正确的？",
                    options = listOf("A. 直接把 tan x 和 sin x 都换为 x 得 0", "B. 提公因子 tan x(1 - cos x) 后再等价替换得 1/2", "C. 直接对分母求导忽略分子"),
                    correctIndex = 1,
                    explanation = "加减项直接替换会消去主部导致错误；提公因子转化为乘积 tan x·(1 - cos x) ~ x·(x²/2) = x³/2，极限为 1/2。",
                ),
                StudioQuizQuestion(
                    id = "qz-math-3",
                    knowledgePoint = "罗尔定理辅助函数构造",
                    sourceLabel = "来源：$srcTitle",
                    stem = "要证明存在 ξ∈(a,b) 使 f'(ξ) + 2f(ξ) = 0，应优先构造哪个辅助函数？",
                    options = listOf("A. F(x) = e^{2x} · f(x)", "B. F(x) = x² · f(x)", "C. F(x) = e^{-2x} · f(x)"),
                    correctIndex = 0,
                    explanation = "对 F(x) = e^{2x}·f(x) 求导得 e^{2x}[f'(x) + 2f(x)]，与待证结论完全吻合。",
                ),
            )

            SubjectSpace.ID_ENGLISH -> listOf(
                StudioQuizQuestion(
                    id = "qz-eng-1",
                    knowledgePoint = "否定词前置部分倒装",
                    sourceLabel = "来源：$srcTitle",
                    stem = "Seldom ______ such a concise explanation of this grammar rule before.",
                    options = listOf("A. I have read", "B. have I read", "C. read I"),
                    correctIndex = 1,
                    explanation = "Seldom 位于句首触发部分倒装，需把完成时助动词 have 提到主语 I 之前，即 have I read。",
                ),
                StudioQuizQuestion(
                    id = "qz-eng-2",
                    knowledgePoint = "Not only...but also 前倒后不倒",
                    sourceLabel = "来源：$srcTitle",
                    stem = "Not only ______ the deadline, but he also polished every single chart.",
                    options = listOf("A. he met", "B. did he meet", "C. did he met"),
                    correctIndex = 1,
                    explanation = "Not only 句首触发部分倒装，借用过去式助动词 did 提前，实义动词必须还原为原形 meet。",
                ),
                StudioQuizQuestion(
                    id = "qz-eng-3",
                    knowledgePoint = "Only 修饰主语不倒装",
                    sourceLabel = "来源：$srcTitle",
                    stem = "Only a handful of students ______ aware of the subtle distinction.",
                    options = listOf("A. are", "B. do they be", "C. be"),
                    correctIndex = 0,
                    explanation = "Only 修饰主语 a handful of students 时绝对不倒装，按正常陈述句选 are。",
                ),
            )

            SubjectSpace.ID_CPP -> listOf(
                StudioQuizQuestion(
                    id = "qz-cpp-1",
                    knowledgePoint = "const 指针左值右向法则",
                    sourceLabel = "来源：$srcTitle",
                    stem = "已知 int a = 1, b = 2; const int* p = &a; 下面哪行代码会触发编译错误？",
                    options = listOf("A. p = &b;", "B. *p = 10;", "C. int c = *p;"),
                    correctIndex = 1,
                    explanation = "const 在 * 左侧，修饰指向的值不可修改，因此 *p = 10 报错；指针 p 自身可以改指 &b。",
                ),
                StudioQuizQuestion(
                    id = "qz-cpp-2",
                    knowledgePoint = "vector 遍历删除防崩溃",
                    sourceLabel = "来源：$srcTitle",
                    stem = "在遍历 std::vector<int> v 删除偶数时，以下哪种迭代器更新写法安全？",
                    options = listOf("A. v.erase(it); ++it;", "B. it = v.erase(it);", "C. delete it;"),
                    correctIndex = 1,
                    explanation = "erase 会让当前迭代器失效，但返回值指向下一个有效元素，必须用 it = v.erase(it) 承接且本轮不再 ++it。",
                ),
                StudioQuizQuestion(
                    id = "qz-cpp-3",
                    knowledgePoint = "多态基类虚析构函数",
                    sourceLabel = "来源：$srcTitle",
                    stem = "若 Base* ptr = new Derived(); 执行 delete ptr; 时希望正确释放派生类成员，基类析构必须：",
                    options = listOf("A. 声明为 private", "B. 声明为 virtual", "C. 声明为 static"),
                    correctIndex = 1,
                    explanation = "只有将基类析构声明为 virtual，delete 基类指针时才会先调用 ~Derived() 再调用 ~Base()。",
                ),
            )

            else -> listOf(
                StudioQuizQuestion(
                    id = "qz-${notebook.id}-1",
                    knowledgePoint = "${notebook.subjectType}核心前提",
                    sourceLabel = "来源：$srcTitle",
                    stem = "在应用《$srcTitle》中的核心公式或定理前，第一步最应该确认的是什么？",
                    options = listOf("A. 直接代入数值计算", "B. 先核对定理的适用前提与边界条件", "C. 跳过推导直接背结论"),
                    correctIndex = 1,
                    explanation = "任何学科解题的第一铁律都是先验条件再套方法，能避免绝大多数概念性失分。",
                ),
                StudioQuizQuestion(
                    id = "qz-${notebook.id}-2",
                    knowledgePoint = "错题归因与复盘",
                    sourceLabel = "来源：$srcTitle",
                    stem = "一道题因为漏看题目中的限定词做错，这类错误更适合归类到哪里？",
                    options = listOf("A. 考前提醒（粗心避坑）", "B. 直接忽略不记录", "C. 重新抄写整本教材"),
                    correctIndex = 0,
                    explanation = "审题漏条件属于典型粗心失误，放进「考前提醒」在考前 10 分钟速览最有效。",
                ),
                StudioQuizQuestion(
                    id = "qz-${notebook.id}-3",
                    knowledgePoint = "主动回忆检验",
                    sourceLabel = "来源：$srcTitle",
                    stem = "检验自己是否真正掌握一节讲义的最可靠标准是什么？",
                    options = listOf("A. 看着答案觉得很顺眼", "B. 合上解析能独立做对变式题并讲出关键一步", "C. 把讲义完整滑动到底部"),
                    correctIndex = 1,
                    explanation = "看懂答案只是「见过」，不看提示独立完成变式题才是真正的「能独立做」。",
                ),
            )
        }
    }
}
