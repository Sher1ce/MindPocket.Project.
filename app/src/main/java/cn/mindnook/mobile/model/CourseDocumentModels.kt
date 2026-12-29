package cn.mindnook.mobile.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 课程、双轨学科工作区（含英语阶段折叠）、资料与 OCR 进度、后台任务 WorkflowTask 模型。
 * 1:1 翻译自 `course.ts`、`document.ts`、`wisdomReport.ts`、`chat.ts`。
 */
@Serializable
enum class CourseStatus {
    @SerialName("draft") DRAFT,
    @SerialName("active") ACTIVE,
    @SerialName("completed") COMPLETED,
}

@Serializable
enum class LessonStatus {
    @SerialName("not_started") NOT_STARTED,
    @SerialName("in_progress") IN_PROGRESS,
    @SerialName("completed") COMPLETED,
    @SerialName("needs_review") NEEDS_REVIEW,
}

@Serializable
enum class GenerationStatus {
    @SerialName("pending") PENDING,
    @SerialName("researching") RESEARCHING,
    @SerialName("generating") GENERATING,
    @SerialName("ready") READY,
    @SerialName("failed") FAILED,
}

@Serializable
data class GenerationError(
    @SerialName("code") val code: String = "",
    @SerialName("message") val message: String = "",
    @SerialName("retryable") val retryable: Boolean = true,
)

@Serializable
data class LessonGeneration(
    @SerialName("lesson_id") val lessonId: String,
    @SerialName("order_index") val orderIndex: Int = 0,
    @SerialName("status") val status: GenerationStatus = GenerationStatus.PENDING,
    @SerialName("attempt") val attempt: Int = 0,
    @SerialName("error") val error: GenerationError? = null,
    @SerialName("notice") val notice: String? = null,
    @SerialName("retryable") val retryable: Boolean = false,
)

@Serializable
data class GenerationCounts(
    @SerialName("pending") val pending: Int = 0,
    @SerialName("researching") val researching: Int = 0,
    @SerialName("generating") val generating: Int = 0,
    @SerialName("ready") val ready: Int = 0,
    @SerialName("failed") val failed: Int = 0,
)

@Serializable
data class CourseGenerationSnapshot(
    @SerialName("course_id") val courseId: String,
    @SerialName("engine_version") val engineVersion: Int = 4,
    @SerialName("generation_version") val generationVersion: Int = 1,
    @SerialName("counts") val counts: GenerationCounts = GenerationCounts(),
    @SerialName("has_active") val hasActive: Boolean = false,
    @SerialName("lessons") val lessons: List<LessonGeneration> = emptyList(),
)

@Serializable
data class CourseLectureBlock(
    @SerialName("id") val id: String,
    @SerialName("block_kind") val blockKind: String,
    @SerialName("title") val title: String,
    @SerialName("content_md") val contentMd: String,
    @SerialName("order_index") val orderIndex: Int = 0,
    @SerialName("version") val version: Int = 1,
)

@Serializable
data class CourseLesson(
    @SerialName("id") val id: String,
    @SerialName("course_id") val courseId: String? = null,
    @SerialName("order_index") val orderIndex: Int = 0,
    @SerialName("title") val title: String,
    @SerialName("chapter") val chapter: String? = null,
    @SerialName("objectives") val objectives: List<String> = emptyList(),
    @SerialName("content_md") val contentMd: String = "",
    @SerialName("status") val status: LessonStatus = LessonStatus.NOT_STARTED,
    @SerialName("quiz_id") val quizId: String? = null,
    @SerialName("estimated_minutes") val estimatedMinutes: Int? = null,
    @SerialName("grounding_mode") val groundingMode: String? = null,
    @SerialName("grounding_notice") val groundingNotice: String? = null,
    @SerialName("exam_weight") val examWeight: String? = null,
    @SerialName("attached_document_ids") val attachedDocumentIds: List<String> = emptyList(),
    @SerialName("generation") val generation: LessonGeneration? = null,
    @SerialName("lecture_blocks") val lectureBlocks: List<CourseLectureBlock> = emptyList(),
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class Course(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("description") val description: String? = null,
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("goal") val goal: String? = null,
    @SerialName("status") val status: CourseStatus = CourseStatus.ACTIVE,
    @SerialName("source_document_ids") val sourceDocumentIds: List<String> = emptyList(),
    @SerialName("total_lessons") val totalLessons: Int = 0,
    @SerialName("completed_lessons") val completedLessons: Int = 0,
    @SerialName("percent") val percent: Int? = null,
    @SerialName("progress_percent") val progressPercent: Int? = null,
    @SerialName("next_lesson_id") val nextLessonId: String? = null,
    @SerialName("grounding_mode") val groundingMode: String? = null,
    @SerialName("lessons") val lessons: List<CourseLesson> = emptyList(),
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class Subject(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("description") val description: String = "",
    @SerialName("color") val color: String = "",
    @SerialName("icon") val icon: String = "",
    @SerialName("document_count") val documentCount: Int = 0,
    @SerialName("chunk_count") val chunkCount: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("notebook_mode") val notebookMode: String? = null,
)

@Serializable
enum class SubjectTrackType {
    @SerialName("general_english") GENERAL_ENGLISH,
    @SerialName("general_math") GENERAL_MATH,
    @SerialName("general_cs") GENERAL_CS,
    @SerialName("general_other") GENERAL_OTHER,
    @SerialName("custom") CUSTOM,
}

@Serializable
data class SubjectLayoutModule(
    @SerialName("key") val key: String,
    @SerialName("title") val title: String,
    @SerialName("description") val description: String? = null,
    @SerialName("enabled") val enabled: Boolean = true,
    @SerialName("order") val order: Int = 0,
)

@Serializable
data class SubjectStageModuleCard(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("subtitle") val subtitle: String = "",
    @SerialName("badge") val badge: String? = null,
    @SerialName("tone") val tone: MineralTone = MineralTone.ACCENT,
    @SerialName("metric") val metric: String? = null,
    @SerialName("action_label") val actionLabel: String = "进入练习",
    @SerialName("action_href") val actionHref: String = "",
)

@Serializable
data class SubjectWorkspaceCourse(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("progress_percent") val progressPercent: Int = 0,
    @SerialName("completed_lessons") val completedLessons: Int = 0,
    @SerialName("total_lessons") val totalLessons: Int = 0,
    @SerialName("next_lesson_id") val nextLessonId: String? = null,
    @SerialName("next_lesson_title") val nextLessonTitle: String? = null,
    @SerialName("href") val href: String = "",
)

@Serializable
data class SubjectWorkspaceDocument(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("status") val status: String = "ready",
    @SerialName("chunk_count") val chunkCount: Int = 0,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class SubjectWorkspaceWeakPoint(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("status") val status: String = "active",
    @SerialName("mastery_label") val masteryLabel: String = "能跟做",
    @SerialName("due_retest") val dueRetest: Boolean = false,
)

@Serializable
data class SubjectQuickCard(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("content") val content: String,
    @SerialName("tag") val tag: String? = null,
)

@Serializable
data class SubjectCountdownInfo(
    @SerialName("label") val label: String,
    @SerialName("target_date") val targetDate: String? = null,
    @SerialName("days_left") val daysLeft: Int? = null,
)

@Serializable
data class SubjectNotebookSession(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String = "",
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("scope_mode") val scopeMode: String? = null,
    @SerialName("message_count") val messageCount: Int = 0,
)

@Serializable
data class SubjectNotebookMaterial(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String = "",
    @SerialName("status") val status: String = "ready",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("has_pdf") val hasPdf: Boolean = false,
    @SerialName("page_count") val pageCount: Int? = null,
)

/** 学科双轨工作区（含英语等通识学科的阶段折叠 `stage`、`available_stages` 及笔记本摘要字段）。 */
@Serializable
data class SubjectWorkspacePayload(
    @SerialName("subject_id") val subjectId: String,
    @SerialName("name") val name: String,
    @SerialName("code") val code: String? = null,
    @SerialName("description") val description: String? = null,
    @SerialName("track_type") val trackType: SubjectTrackType = SubjectTrackType.CUSTOM,
    @SerialName("is_general") val isGeneral: Boolean = false,
    @SerialName("stage") val stage: EnglishStage? = null,
    @SerialName("stage_label") val stageLabel: String? = null,
    @SerialName("stage_progress_percent") val stageProgressPercent: Int = 0,
    @SerialName("available_stages") val availableStages: List<EnglishStage> = EnglishStage.entries,
    @SerialName("stage_modules") val stageModules: List<SubjectStageModuleCard> = emptyList(),
    @SerialName("layout") val layout: List<SubjectLayoutModule> = emptyList(),
    @SerialName("courses") val courses: List<SubjectWorkspaceCourse> = emptyList(),
    @SerialName("documents") val documents: List<SubjectWorkspaceDocument> = emptyList(),
    @SerialName("weak_points") val weakPoints: List<SubjectWorkspaceWeakPoint> = emptyList(),
    @SerialName("quick_cards") val quickCards: List<SubjectQuickCard> = emptyList(),
    @SerialName("countdown") val countdown: SubjectCountdownInfo? = null,
    @SerialName("degraded") val degraded: Boolean = false,
    @SerialName("notebook_mode") val notebookMode: String? = null,
    @SerialName("sessions") val sessions: List<SubjectNotebookSession>? = null,
    @SerialName("materials") val materials: List<SubjectNotebookMaterial>? = null,
    @SerialName("notes_count") val notesCount: Int? = null,
    @SerialName("ai_draft_notes_count") val aiDraftNotesCount: Int? = null,
)

@Serializable
data class UpdateSubjectStageRequest(
    @SerialName("stage") val stage: EnglishStage,
)

@Serializable
data class UpdateSubjectModeRequest(
    @SerialName("notebook_mode") val notebookMode: String,
)

@Serializable
data class UpdateSubjectModeResponse(
    @SerialName("ok") val ok: Boolean = true,
    @SerialName("notebook_mode") val notebookMode: String? = null,
    @SerialName("workspace") val workspace: SubjectWorkspacePayload? = null,
)

/** 资料实体与页级 OCR 进度。 */
@Serializable
data class DocumentItem(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("filename") val filename: String? = null,
    @SerialName("source_type") val sourceType: String = "pdf",
    @SerialName("source_url") val sourceUrl: String? = null,
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("chapter_id") val chapterId: String? = null,
    @SerialName("chapter_name") val chapterName: String? = null,
    @SerialName("tags") val tags: List<String> = emptyList(),
    @SerialName("status") val status: String = "ready",
    @SerialName("summary_status") val summaryStatus: String = "none",
    @SerialName("chunk_count") val chunkCount: Int = 0,
    @SerialName("char_count") val charCount: Int = 0,
    @SerialName("error") val error: String? = null,
    @SerialName("stale") val stale: Boolean = false,
    @SerialName("ocr_status") val ocrStatus: String? = null,
    @SerialName("total_pages") val totalPages: Int? = null,
    @SerialName("indexed_pages") val indexedPages: Int? = null,
    @SerialName("pending_pages") val pendingPages: List<Int> = emptyList(),
    @SerialName("doc_role") val docRole: String? = null,
    @SerialName("warnings") val warnings: List<String> = emptyList(),
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class ParseQueueItem(
    @SerialName("document_id") val documentId: String,
    @SerialName("title") val title: String,
    @SerialName("filename") val filename: String? = null,
    @SerialName("size_bytes") val sizeBytes: Long? = null,
    @SerialName("status") val status: String = "queued",
    @SerialName("position") val position: Int? = null,
    @SerialName("error") val error: String? = null,
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class ParseQueueOut(
    @SerialName("concurrency") val concurrency: Int = 1,
    @SerialName("items") val items: List<ParseQueueItem> = emptyList(),
)

@Serializable
data class OcrRetryRequest(
    @SerialName("pages") val pages: List<Int>? = null,
)

/** 对齐 `frontend/src/api/types/document.ts` `OcrMode` / `OcrPreview`。 */
@Serializable
enum class OcrMode(val wireValue: String) {
    @SerialName("fast") FAST("fast"),
    @SerialName("vision") VISION("vision"),
}

@Serializable
data class OcrBlock(
    @SerialName("type") val type: String = "text",
    @SerialName("text") val text: String = "",
)

@Serializable
data class OcrPreview(
    @SerialName("text") val text: String = "",
    @SerialName("line_count") val lineCount: Int = 0,
    @SerialName("elapsed_ms") val elapsedMs: Long = 0L,
    @SerialName("width") val width: Int = 0,
    @SerialName("height") val height: Int = 0,
    @SerialName("calibrated") val calibrated: Boolean? = null,
    @SerialName("blocks") val blocks: List<OcrBlock> = emptyList(),
    @SerialName("mode_used") val modeUsed: OcrMode? = null,
    @SerialName("avg_confidence") val avgConfidence: Double? = null,
    @SerialName("low_confidence") val lowConfidence: Boolean? = null,
    @SerialName("vision_available") val visionAvailable: Boolean? = null,
)

@Serializable
data class HighlightRange(
    @SerialName("start") val start: Int,
    @SerialName("end") val end: Int,
)

@Serializable
data class DocumentBBox(
    @SerialName("page") val page: Int,
    @SerialName("x0") val x0: Double,
    @SerialName("y0") val y0: Double,
    @SerialName("x1") val x1: Double,
    @SerialName("y1") val y1: Double,
)

@Serializable
data class DocumentContextChunk(
    @SerialName("chunk_id") val chunkId: String,
    @SerialName("ordinal") val ordinal: Int = 0,
    @SerialName("locator") val locator: String? = null,
    @SerialName("page") val page: Int? = null,
    @SerialName("text") val text: String,
    @SerialName("target") val target: Boolean = false,
    @SerialName("highlight") val highlight: HighlightRange? = null,
)

@Serializable
data class DocumentContextOut(
    @SerialName("document_id") val documentId: String,
    @SerialName("chunks") val chunks: List<DocumentContextChunk> = emptyList(),
    @SerialName("has_pdf") val hasPdf: Boolean = false,
    @SerialName("pdf_url") val pdfUrl: String? = null,
    @SerialName("bboxes") val bboxes: List<DocumentBBox> = emptyList(),
)

/** 统一后台任务项（聚合 AgentRun、建课与 OCR 解析任务），对齐 `WorkflowItem`。 */
@Serializable
data class WorkflowTask(
    @SerialName("id") val id: String? = null,
    @SerialName("workflow_id") val workflowId: String? = null,
    @SerialName("run_id") val runId: String? = null,
    @SerialName("session_id") val sessionId: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("goal") val goal: String? = null,
    @SerialName("kind") val kind: String? = null,
    @SerialName("status") val status: String = "running",
    @SerialName("summary") val summary: String? = null,
    @SerialName("steps_total") val stepsTotal: Int? = null,
    @SerialName("steps_completed") val stepsCompleted: Int? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    val stableId: String get() = workflowId ?: runId ?: id ?: ""
}

@Serializable
data class WorkflowListResponse(
    @SerialName("workflows") val workflows: List<WorkflowTask>? = null,
    @SerialName("items") val items: List<WorkflowTask>? = null,
    @SerialName("runs") val runs: List<WorkflowTask>? = null,
) {
    fun normalizedItems(): List<WorkflowTask> = workflows ?: items ?: runs ?: emptyList()
}
