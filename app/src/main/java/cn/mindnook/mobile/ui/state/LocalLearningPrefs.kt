package cn.mindnook.mobile.ui.state

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class LocalLearningProfileState(
    val subjectSpaces: List<SubjectSpace> = SubjectSpace.defaultSpaces(),
    val activeSubjectSpaceId: String = SubjectSpace.ID_MATH,
    val notebookSources: List<NotebookSourceItem> = NotebookSourceItem.defaultSources(),
    val notebookNotes: List<NotebookNoteItem> = NotebookNoteItem.defaultNotes(),
    val notebookFlashcards: List<NotebookFlashcardItem> = emptyList(),
    val customWeakMistakes: List<CustomWeakMistakeItem> = emptyList(),
    val notebookLastChapterMap: Map<String, String> = mapOf(
        SubjectSpace.ID_MATH to "lecture-math-lhopital",
        SubjectSpace.ID_ENGLISH to "lecture-eng-grammar",
        SubjectSpace.ID_CPP to "lecture-cpp-pointer",
    ),
    val chapterProgressMap: Map<String, ChapterReadProgress> = emptyMap(),
    val uploadedDocSpaceMap: Map<String, String> = emptyMap(),
    val lastLectureKey: String = "lecture-math-lhopital",
    val lastSubjectLabel: String = "高等数学",
    val lastChapterLabel: String = "第二章：洛必达法则",
    val lastRemainingMinutes: Int = 8,
    val completedLectureKeys: Set<String> = emptySet(),
    val defaultLessonRequirement: String = "",
    val selectedStyles: List<String> = listOf("先看例题再总结"),
    val personalBioNote: String = "",
    val difficultyLevel: Int = 3,
) {
    val activeSpace: SubjectSpace
        get() = subjectSpaces.firstOrNull { it.id == activeSubjectSpaceId }
            ?: subjectSpaces.firstOrNull()
            ?: SubjectSpace.defaultSpaces().first()

    val selectedGoals: List<String>
        get() = activeSpace.subjectGoals

    val weakPoints: List<String>
        get() = activeSpace.subjectWeakPoints

    fun notebookById(notebookId: String): SubjectSpace =
        subjectSpaces.firstOrNull { it.id == notebookId } ?: activeSpace

    fun sourcesForNotebook(notebookId: String): List<NotebookSourceItem> =
        notebookSources.filter { it.notebookId == notebookId }

    fun checkedSourcesForNotebook(notebookId: String): List<NotebookSourceItem> =
        notebookSources.filter { it.notebookId == notebookId && it.checked }

    fun notesForNotebook(notebookId: String): List<NotebookNoteItem> =
        notebookNotes.filter { it.notebookId == notebookId }

    fun flashcardsForNotebook(notebookId: String): List<NotebookFlashcardItem> =
        notebookFlashcards.filter { it.notebookId == notebookId }

    fun customMistakesForNotebook(notebookId: String): List<CustomWeakMistakeItem> =
        customWeakMistakes.filter { it.notebookId == notebookId }

    fun lastChapterIdForNotebook(notebookId: String): String? =
        notebookLastChapterMap[notebookId]

    fun progressForChapter(lectureKey: String): ChapterReadProgress =
        chapterProgressMap[lectureKey] ?: ChapterReadProgress()

    /** 组装用于问答与课堂提问的笔记本学科 + 已勾选来源 + 个人偏好上下文前缀。 */
    fun buildContextPrefix(
        extraRequirement: String? = null,
        overrideSubjectName: String? = null,
        notebookId: String = activeSubjectSpaceId,
    ): String {
        val space = notebookById(notebookId)
        val subjectLabel = overrideSubjectName?.takeIf { it.isNotBlank() } ?: space.subjectType
        val checkedTitles = checkedSourcesForNotebook(space.id).map { it.title }
        val parts = mutableListOf("当前笔记本：$subjectLabel")
        if (checkedTitles.isNotEmpty()) {
            parts.add("已勾选参考来源：${checkedTitles.take(3).joinToString("、")}")
        }
        if (space.goal.isNotBlank()) parts.add("备考目标：${space.goal}")
        if (personalBioNote.isNotBlank()) parts.add("学生自述：${personalBioNote.trim()}")
        val req = extraRequirement?.takeIf { it.isNotBlank() } ?: defaultLessonRequirement
        if (req.isNotBlank()) parts.add("讲解要求：${req.trim()}")
        if (selectedStyles.isNotEmpty()) parts.add("偏好风格：${selectedStyles.joinToString("、")}")
        return "【${parts.joinToString("｜")}】"
    }
}

/**
 * 轻量本地学习偏好与笔记本工作台持久化存储（SharedPreferences + StateFlow）：
 * - 持久化保存：笔记本列表、当前激活笔记本、每本笔记本的来源文件与勾选态、
 *   存入笔记列表、已学完章节、默认讲解要求与分学科学习画像。
 */
object LocalLearningPrefs {

    private const val PREFS_NAME = "mindnook_local_learning_prefs"
    private const val DELIM = "\u001F"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private var prefs: SharedPreferences? = null

    private val _state = MutableStateFlow(LocalLearningProfileState())
    val state: StateFlow<LocalLearningProfileState> = _state.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp

        val restoredSpaces = readSpaces(sp)
        val savedActiveId = sp.getString("active_subject_space_id", SubjectSpace.ID_MATH)
            ?: SubjectSpace.ID_MATH
        val validActiveId = if (restoredSpaces.any { it.id == savedActiveId }) {
            savedActiveId
        } else {
            restoredSpaces.first().id
        }

        _state.value = LocalLearningProfileState(
            subjectSpaces = restoredSpaces,
            activeSubjectSpaceId = validActiveId,
            notebookSources = readSources(sp),
            notebookNotes = readNotes(sp),
            notebookFlashcards = readFlashcards(sp),
            customWeakMistakes = readCustomMistakes(sp),
            notebookLastChapterMap = readStringMap(
                sp,
                "notebook_last_chapter_map_json",
                mapOf(
                    SubjectSpace.ID_MATH to "lecture-math-lhopital",
                    SubjectSpace.ID_ENGLISH to "lecture-eng-grammar",
                    SubjectSpace.ID_CPP to "lecture-cpp-pointer",
                ),
            ),
            chapterProgressMap = readChapterProgressMap(sp),
            uploadedDocSpaceMap = readDocSpaceMap(sp),
            lastLectureKey = sp.getString("last_lecture_key", "lecture-math-lhopital") ?: "lecture-math-lhopital",
            lastSubjectLabel = sp.getString("last_subject_label", "高等数学") ?: "高等数学",
            lastChapterLabel = sp.getString("last_chapter_label", "第二章：洛必达法则") ?: "第二章：洛必达法则",
            lastRemainingMinutes = sp.getInt("last_remaining_minutes", 8),
            completedLectureKeys = sp.getStringSet("completed_lectures", emptySet())?.toSet() ?: emptySet(),
            defaultLessonRequirement = sp.getString("default_lesson_req", "") ?: "",
            selectedStyles = readList(sp, "styles", listOf("先看例题再总结")),
            personalBioNote = sp.getString("personal_bio", "") ?: "",
            difficultyLevel = sp.getInt("difficulty_level", 3),
        )
    }

    fun selectSubjectSpace(spaceId: String) {
        update { cur ->
            if (cur.subjectSpaces.any { it.id == spaceId }) {
                cur.copy(activeSubjectSpaceId = spaceId)
            } else {
                cur
            }
        }
    }

    fun createSubjectSpace(
        name: String,
        goal: String = "",
        subjectType: String = name,
    ): SubjectSpace {
        val cleanName = name.trim()
        val cleanType = subjectType.trim().ifBlank { cleanName }
        val cleanGoal = goal.trim()
        val existing = _state.value.subjectSpaces.firstOrNull {
            it.name.equals(cleanName, ignoreCase = true)
        }
        if (existing != null) {
            selectSubjectSpace(existing.id)
            return existing
        }
        val newId = "nb_${System.currentTimeMillis()}"
        val created = SubjectSpace(
            id = newId,
            name = cleanName,
            subjectType = cleanType,
            goal = cleanGoal,
            backendSubjectId = newId,
            subjectGoals = if (cleanGoal.isNotBlank()) listOf(cleanGoal) else emptyList(),
            subjectWeakPoints = emptyList(),
        )
        update { cur ->
            cur.copy(
                subjectSpaces = cur.subjectSpaces + created,
                activeSubjectSpaceId = created.id,
            )
        }
        return created
    }

    fun toggleSourceChecked(sourceId: String) {
        update { cur ->
            cur.copy(
                notebookSources = cur.notebookSources.map { src ->
                    if (src.id == sourceId) src.copy(checked = !src.checked) else src
                },
            )
        }
    }

    fun setAllSourcesChecked(notebookId: String, checked: Boolean) {
        update { cur ->
            cur.copy(
                notebookSources = cur.notebookSources.map { src ->
                    if (src.notebookId == notebookId) src.copy(checked = checked) else src
                },
            )
        }
    }

    fun addSourceToNotebook(
        notebookId: String,
        title: String,
        typeLabel: String,
        pagesLabel: String,
        excerpt: String,
        pageNumber: Int = 1,
    ): NotebookSourceItem {
        val cleanTitle = title.trim()
        val existing = _state.value.notebookSources.firstOrNull {
            it.notebookId == notebookId && it.title.equals(cleanTitle, ignoreCase = true)
        }
        if (existing != null) return existing
        val created = NotebookSourceItem(
            id = "src_${System.currentTimeMillis()}_${(100..999).random()}",
            notebookId = notebookId,
            title = cleanTitle,
            typeLabel = typeLabel,
            pagesLabel = pagesLabel,
            pageNumber = pageNumber,
            excerpt = excerpt.ifBlank { "已导入资料《$cleanTitle》，勾选后将作为本笔记本 AI 回答的优先参考依据。" },
            checked = true,
        )
        update { cur ->
            cur.copy(notebookSources = listOf(created) + cur.notebookSources)
        }
        return created
    }

    fun saveNoteToNotebook(
        notebookId: String,
        title: String,
        content: String,
        sourceSummary: String,
    ): NotebookNoteItem {
        val created = NotebookNoteItem(
            id = "note_${System.currentTimeMillis()}",
            notebookId = notebookId,
            title = title.trim().ifBlank { "对话要点笔记" },
            content = content.trim(),
            sourceSummary = sourceSummary,
            createdAtLabel = "刚刚",
        )
        update { cur ->
            cur.copy(notebookNotes = listOf(created) + cur.notebookNotes)
        }
        return created
    }

    fun deleteNote(noteId: String) {
        update { cur ->
            cur.copy(notebookNotes = cur.notebookNotes.filterNot { it.id == noteId })
        }
    }

    fun saveGeneratedFlashcards(notebookId: String, generated: List<NotebookFlashcardItem>) {
        if (generated.isEmpty()) return
        update { cur ->
            val existingById = cur.notebookFlashcards.associateBy { it.id }
            val preservedOthers = cur.notebookFlashcards.filterNot { it.notebookId == notebookId }
            val merged = generated.map { card ->
                val old = existingById[card.id]
                if (old != null) card.copy(mastered = old.mastered) else card
            }
            cur.copy(notebookFlashcards = merged + preservedOthers)
        }
    }

    fun setFlashcardMastered(cardId: String, mastered: Boolean) {
        update { cur ->
            cur.copy(
                notebookFlashcards = cur.notebookFlashcards.map { card ->
                    if (card.id == cardId) card.copy(mastered = mastered) else card
                },
            )
        }
    }

    fun addCustomWeakMistake(
        notebookId: String,
        title: String,
        summary: String,
        relearnPrompt: String,
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        update { cur ->
            val alreadyExists = cur.customWeakMistakes.any {
                it.notebookId == notebookId && it.title == cleanTitle
            }
            if (alreadyExists) {
                cur
            } else {
                val created = CustomWeakMistakeItem(
                    id = "wm_${System.currentTimeMillis()}_${(100..999).random()}",
                    notebookId = notebookId,
                    title = cleanTitle,
                    summary = summary.trim(),
                    dateLabel = "刚刚自测收录",
                    relearnPrompt = relearnPrompt,
                )
                cur.copy(customWeakMistakes = listOf(created) + cur.customWeakMistakes)
            }
        }
    }

    fun bindUploadedDocumentToActiveSpace(docId: String) {
        if (docId.isBlank()) return
        update { cur ->
            cur.copy(uploadedDocSpaceMap = cur.uploadedDocSpaceMap + (docId to cur.activeSubjectSpaceId))
        }
    }

    fun recordLastStudied(
        lectureKey: String,
        subjectLabel: String,
        chapterLabel: String,
        remainingMinutes: Int,
        notebookId: String? = null,
    ) {
        update { cur ->
            val resolvedNotebookId = notebookId ?: cur.activeSubjectSpaceId
            cur.copy(
                notebookLastChapterMap = cur.notebookLastChapterMap + (resolvedNotebookId to lectureKey),
                lastLectureKey = lectureKey,
                lastSubjectLabel = subjectLabel,
                lastChapterLabel = chapterLabel,
                lastRemainingMinutes = remainingMinutes,
            )
        }
    }

    fun setNotebookActiveChapter(notebookId: String, lectureKey: String) {
        if (notebookId.isBlank() || lectureKey.isBlank()) return
        update { cur ->
            cur.copy(notebookLastChapterMap = cur.notebookLastChapterMap + (notebookId to lectureKey))
        }
    }

    fun recordChapterScrollProgress(
        notebookId: String,
        lectureKey: String,
        scrollIndex: Int,
        scrollOffset: Int,
        progressFraction: Float,
    ) {
        val clamped = progressFraction.coerceIn(0f, 1f)
        update { cur ->
            cur.copy(
                notebookLastChapterMap = cur.notebookLastChapterMap + (notebookId to lectureKey),
                chapterProgressMap = cur.chapterProgressMap + (
                    lectureKey to ChapterReadProgress(
                        scrollIndex = scrollIndex.coerceAtLeast(0),
                        scrollOffset = scrollOffset.coerceAtLeast(0),
                        progressFraction = clamped,
                    )
                ),
            )
        }
    }

    fun markLectureCompleted(lectureKey: String) {
        update { it.copy(completedLectureKeys = it.completedLectureKeys + lectureKey) }
    }

    fun saveDefaultLessonRequirement(requirement: String) {
        update { it.copy(defaultLessonRequirement = requirement.trim()) }
    }

    fun updatePortrait(
        goals: List<String>? = null,
        styles: List<String>? = null,
        weakPoints: List<String>? = null,
        bioNote: String? = null,
        difficulty: Int? = null,
        defaultLessonReq: String? = null,
        targetSpaceId: String? = null,
    ) {
        update { cur ->
            val spaceId = targetSpaceId ?: cur.activeSubjectSpaceId
            val updatedSpaces = if (goals != null || weakPoints != null) {
                cur.subjectSpaces.map { sp ->
                    if (sp.id == spaceId) {
                        val nextGoals = goals ?: sp.subjectGoals
                        sp.copy(
                            subjectGoals = nextGoals,
                            goal = nextGoals.firstOrNull() ?: sp.goal,
                            subjectWeakPoints = weakPoints ?: sp.subjectWeakPoints,
                        )
                    } else {
                        sp
                    }
                }
            } else {
                cur.subjectSpaces
            }
            cur.copy(
                subjectSpaces = updatedSpaces,
                selectedStyles = styles ?: cur.selectedStyles,
                personalBioNote = bioNote ?: cur.personalBioNote,
                difficultyLevel = difficulty ?: cur.difficultyLevel,
                defaultLessonRequirement = defaultLessonReq ?: cur.defaultLessonRequirement,
            )
        }
    }

    private fun update(transform: (LocalLearningProfileState) -> LocalLearningProfileState) {
        val next = transform(_state.value)
        _state.value = next
        prefs?.edit()?.apply {
            putString("subject_spaces_json", json.encodeToString(next.subjectSpaces))
            putString("active_subject_space_id", next.activeSubjectSpaceId)
            putString("notebook_sources_json", json.encodeToString(next.notebookSources))
            putString("notebook_notes_json", json.encodeToString(next.notebookNotes))
            putString("notebook_flashcards_json", json.encodeToString(next.notebookFlashcards))
            putString("custom_weak_mistakes_json", json.encodeToString(next.customWeakMistakes))
            putString("notebook_last_chapter_map_json", json.encodeToString(next.notebookLastChapterMap))
            putString("chapter_progress_map_json", json.encodeToString(next.chapterProgressMap))
            putString("uploaded_doc_space_map_json", json.encodeToString(next.uploadedDocSpaceMap))
            putString("last_lecture_key", next.lastLectureKey)
            putString("last_subject_label", next.lastSubjectLabel)
            putString("last_chapter_label", next.lastChapterLabel)
            putInt("last_remaining_minutes", next.lastRemainingMinutes)
            putStringSet("completed_lectures", next.completedLectureKeys)
            putString("default_lesson_req", next.defaultLessonRequirement)
            putString("styles", next.selectedStyles.joinToString(DELIM))
            putString("personal_bio", next.personalBioNote)
            putInt("difficulty_level", next.difficultyLevel)
            apply()
        }
    }

    private fun readSpaces(sp: SharedPreferences): List<SubjectSpace> {
        val raw = sp.getString("subject_spaces_json", null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<List<SubjectSpace>>(raw) }.getOrNull()
            if (!decoded.isNullOrEmpty()) return decoded
        }
        return SubjectSpace.defaultSpaces()
    }

    private fun readSources(sp: SharedPreferences): List<NotebookSourceItem> {
        val raw = sp.getString("notebook_sources_json", null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<List<NotebookSourceItem>>(raw) }.getOrNull()
            if (decoded != null) return decoded
        }
        return NotebookSourceItem.defaultSources()
    }

    private fun readNotes(sp: SharedPreferences): List<NotebookNoteItem> {
        val raw = sp.getString("notebook_notes_json", null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<List<NotebookNoteItem>>(raw) }.getOrNull()
            if (decoded != null) return decoded
        }
        return NotebookNoteItem.defaultNotes()
    }

    private fun readFlashcards(sp: SharedPreferences): List<NotebookFlashcardItem> {
        val raw = sp.getString("notebook_flashcards_json", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<NotebookFlashcardItem>>(raw) }.getOrDefault(emptyList())
    }

    private fun readCustomMistakes(sp: SharedPreferences): List<CustomWeakMistakeItem> {
        val raw = sp.getString("custom_weak_mistakes_json", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<CustomWeakMistakeItem>>(raw) }.getOrDefault(emptyList())
    }

    private fun readDocSpaceMap(sp: SharedPreferences): Map<String, String> =
        readStringMap(sp, "uploaded_doc_space_map_json", emptyMap())

    private fun readStringMap(
        sp: SharedPreferences,
        key: String,
        fallback: Map<String, String>,
    ): Map<String, String> {
        val raw = sp.getString(key, null) ?: return fallback
        return runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(fallback)
    }

    private fun readChapterProgressMap(sp: SharedPreferences): Map<String, ChapterReadProgress> {
        val raw = sp.getString("chapter_progress_map_json", null) ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, ChapterReadProgress>>(raw) }.getOrDefault(emptyMap())
    }

    private fun readList(sp: SharedPreferences, key: String, fallback: List<String>): List<String> {
        val raw = sp.getString(key, null) ?: return fallback
        if (raw.isEmpty()) return emptyList()
        return raw.split(DELIM).filter { it.isNotBlank() }
    }
}
