package cn.mindnook.mobile.ui.state

import cn.mindnook.mobile.data.mock.MockStudentFixtures
import kotlinx.serialization.Serializable

/** 单章节阅读滚动进度（用于精准自动恢复上次阅读位置）。 */
@Serializable
data class ChapterReadProgress(
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0,
    val progressFraction: Float = 0f,
)

/**
 * 全局「笔记本 / 学科空间」模型（支持默认内置与用户动态新建）：
 * - 每本笔记本拥有独立的来源文件、勾选范围、保存笔记、学习目标与薄弱点。
 */
@Serializable
data class SubjectSpace(
    val id: String,
    val name: String,
    val subjectType: String = name,
    val goal: String = "",
    val backendSubjectId: String = id,
    val subjectGoals: List<String> = emptyList(),
    val subjectWeakPoints: List<String> = emptyList(),
) {
    val isBuiltIn: Boolean
        get() = id == ID_MATH || id == ID_ENGLISH || id == ID_CPP

    val displaySpaceName: String
        get() = name

    companion object {
        const val ID_MATH = "math"
        const val ID_ENGLISH = "english"
        const val ID_CPP = "cpp"

        fun defaultSpaces(): List<SubjectSpace> = listOf(
            SubjectSpace(
                id = ID_MATH,
                name = "高等数学 · 期末冲刺",
                subjectType = "高等数学",
                goal = "期末冲刺 90+",
                backendSubjectId = MockStudentFixtures.SUBJECT_MATH_ID,
                subjectGoals = listOf("期末冲刺 90+", "吃透极限与中值定理"),
                subjectWeakPoints = listOf("洛必达法则适用前提", "中值定理辅助函数构造"),
            ),
            SubjectSpace(
                id = ID_ENGLISH,
                name = "大学英语 · CET-6",
                subjectType = "大学英语",
                goal = "六级稳过 500+",
                backendSubjectId = MockStudentFixtures.SUBJECT_ENGLISH_ID,
                subjectGoals = listOf("六级稳过 500+", "阅读长难句提速"),
                subjectWeakPoints = listOf("CET-6 否定词前置倒装", "学术词根同义替换"),
            ),
            SubjectSpace(
                id = ID_CPP,
                name = "C++ 程序设计",
                subjectType = "C++",
                goal = "机试与期末通关",
                backendSubjectId = "subj-cpp-03",
                subjectGoals = listOf("机试与期末通关"),
                subjectWeakPoints = listOf("C++ const 指针辨析", "vector 迭代器失效"),
            ),
        )
    }
}

/** 笔记本内的单份参考来源（带 Checkbox 勾选状态，实时同步给「对话」页签）。 */
@Serializable
data class NotebookSourceItem(
    val id: String,
    val notebookId: String,
    val title: String,
    val typeLabel: String,
    val pagesLabel: String,
    val pageNumber: Int = 1,
    val excerpt: String,
    val checked: Boolean = true,
) {
    companion object {
        fun defaultSources(): List<NotebookSourceItem> = listOf(
            NotebookSourceItem(
                id = "src-math-01",
                notebookId = SubjectSpace.ID_MATH,
                title = "同济高数上册 · 第 3 章洛必达法则.pdf",
                typeLabel = "PDF 教材",
                pagesLabel = "18 页",
                pageNumber = 132,
                excerpt = "使用洛必达法则前必须依次确认：① 未定式类型为 0/0 或 ∞/∞；② 去心邻域内分子分母可导且分母导数不为 0；③ 求导后的比值极限存在或为无穷大。",
                checked = true,
            ),
            NotebookSourceItem(
                id = "src-math-02",
                notebookId = SubjectSpace.ID_MATH,
                title = "极限等价无穷小与中值定理笔记.pdf",
                typeLabel = "课堂笔记",
                pagesLabel = "9 页",
                pageNumber = 4,
                excerpt = "等价无穷小仅在乘除因子中可安全替换；遇到加减项时必须改用泰勒展开保留至首个非零阶项，避免丢失高阶项。",
                checked = true,
            ),
            NotebookSourceItem(
                id = "src-eng-01",
                notebookId = SubjectSpace.ID_ENGLISH,
                title = "CET-6 核心语法与长难句精讲.pdf",
                typeLabel = "PDF 讲义",
                pagesLabel = "24 页",
                pageNumber = 15,
                excerpt = "当 Never / Seldom / Little / Hardly / Not only 等否定或半否定词位于句首时，主句必须采用部分倒装，即把助动词、be 动词或情态动词提前到主语之前。",
                checked = true,
            ),
            NotebookSourceItem(
                id = "src-eng-02",
                notebookId = SubjectSpace.ID_ENGLISH,
                title = "六级高频学术词根与同义替换.pdf",
                typeLabel = "备考资料",
                pagesLabel = "16 页",
                pageNumber = 7,
                excerpt = "阅读同义替换高频组：undermine ≈ weaken / erode；substantial ≈ considerable / significant；alleviate ≈ ease / mitigate。",
                checked = true,
            ),
            NotebookSourceItem(
                id = "src-cpp-01",
                notebookId = SubjectSpace.ID_CPP,
                title = "C++ Primer · 指针与 const 内存模型.pdf",
                typeLabel = "PDF 教材",
                pagesLabel = "22 页",
                pageNumber = 64,
                excerpt = "区分 const 指针的「左值右向」法则：const 在 * 左侧修饰指向的值（值不可改），const 在 * 右侧修饰指针本身（指向不可改）。",
                checked = true,
            ),
            NotebookSourceItem(
                id = "src-cpp-02",
                notebookId = SubjectSpace.ID_CPP,
                title = "STL 容器扩容与迭代器失效笔记.pdf",
                typeLabel = "上机笔记",
                pagesLabel = "8 页",
                pageNumber = 3,
                excerpt = "遍历 vector 删除元素时不可直接执行 v.erase(it) 后继续 ++it，必须写为 it = v.erase(it) 接收下一个有效迭代器。",
                checked = true,
            ),
        )
    }
}

/** 笔记本内沉淀的单条学习笔记（可由「对话」页点击「存入笔记」生成）。 */
@Serializable
data class NotebookNoteItem(
    val id: String,
    val notebookId: String,
    val title: String,
    val content: String,
    val sourceSummary: String,
    val createdAtLabel: String,
) {
    companion object {
        fun defaultNotes(): List<NotebookNoteItem> = listOf(
            NotebookNoteItem(
                id = "note-math-01",
                notebookId = SubjectSpace.ID_MATH,
                title = "洛必达法则失效时的 2 种兜底思路",
                content = "看到 (x + sin x)/x 这类求导后出现 cos x 振荡的题目，不能说极限不存在，而应拆项为 1 + (sin x)/x，用有界函数乘无穷小直接得 1。",
                sourceSummary = "摘自对话总结 · 关联同济高数 p.132",
                createdAtLabel = "昨天",
            ),
            NotebookNoteItem(
                id = "note-math-02",
                notebookId = SubjectSpace.ID_MATH,
                title = "罗尔定理辅助函数速记",
                content = "结论出现 f'(ξ) + k·f(ξ) = 0 时，直接构造 F(x) = e^{kx}·f(x)，求导自然分离出原式。",
                sourceSummary = "摘自课堂精讲笔记",
                createdAtLabel = "2 天前",
            ),
            NotebookNoteItem(
                id = "note-eng-01",
                notebookId = SubjectSpace.ID_ENGLISH,
                title = "Not only...but also 倒装铁律",
                content = "牢记「前倒后不倒」：Not only 引导的前半句把助动词提前（如 did he meet），but also 后的半句恢复正常语序。",
                sourceSummary = "摘自对话总结 · 关联 CET-6 语法 p.15",
                createdAtLabel = "昨天",
            ),
            NotebookNoteItem(
                id = "note-cpp-01",
                notebookId = SubjectSpace.ID_CPP,
                title = "多态基类为什么必须写 virtual 析构",
                content = "用 Base* 指向 new Derived() 并 delete 时，若基类析构非虚函数，只会调用 ~Base()，派生类成员内存直接泄漏。",
                sourceSummary = "摘自上机复盘",
                createdAtLabel = "3 天前",
            ),
        )
    }
}

/** 笔记本内由勾选来源生成的「考点闪卡」（支持正面提问、翻转背面解析与掌握度持久化）。 */
@Serializable
data class NotebookFlashcardItem(
    val id: String,
    val notebookId: String,
    val frontPrompt: String,
    val backAnswer: String,
    val sourceLabel: String,
    val mastered: Boolean = false,
)

/** 用户在随堂自测答错后一键收入「错题本」的薄弱错题记录。 */
@Serializable
data class CustomWeakMistakeItem(
    val id: String,
    val notebookId: String,
    val title: String,
    val summary: String,
    val dateLabel: String,
    val relearnPrompt: String,
)
