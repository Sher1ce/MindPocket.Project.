package cn.mindnook.mobile.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * 练习题 DrillCard、测验 Quiz 与讲义学习闭环模型。
 * 1:1 翻译自 `quiz.ts`、`chat.ts`（`InChatDrill`）与 `learning.ts`。
 *
 * 答案不剧透铁律：
 * - [Question] 与 [DrillCard] 绝不包含 `answer`、`explanation` 或评分锚点字段；
 * - 答案与解析仅在用户提交作答或显式点击「查看答案/解析」后，通过 [DrillGrade] / [QuizQuestionResult] 揭示。
 */
@Serializable
enum class QuestionType {
    @SerialName("single_choice") SINGLE_CHOICE,
    @SerialName("true_false") TRUE_FALSE,
    @SerialName("short_answer") SHORT_ANSWER,
    @SerialName("calculation") CALCULATION,
}

@Serializable
data class QuestionOption(
    @SerialName("key") val key: String,
    @SerialName("text") val text: String,
)

@Serializable
data class KnowledgePointRef(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
)

/** 测验题目（下发不含答案与解析）。 */
@Serializable
data class Question(
    @SerialName("id") val id: String,
    @SerialName("ordinal") val ordinal: Int = 1,
    @SerialName("type") val type: QuestionType = QuestionType.SINGLE_CHOICE,
    @SerialName("stem") val stem: String,
    @SerialName("options") val options: List<QuestionOption> = emptyList(),
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("chapter_id") val chapterId: String? = null,
    @SerialName("chapter_name") val chapterName: String? = null,
    @SerialName("knowledge_points") val knowledgePoints: List<KnowledgePointRef> = emptyList(),
    @SerialName("source_document_id") val sourceDocumentId: String = "",
    @SerialName("source_quote") val sourceQuote: String = "",
)

/**
 * 随堂/对话内嵌刷题卡（1:1 对应 `InChatDrill`）。
 * 严格不携带答案或解析字段，仅在提交 [DrillSubmitRequest] 后由 [DrillGrade] 返回判分与反馈。
 */
@Serializable
data class DrillCard(
    @SerialName("drill_id") val drillId: String,
    @SerialName("question_id") val questionId: String,
    @SerialName("stem") val stem: String,
    @SerialName("options") val options: List<QuestionOption> = emptyList(),
    @SerialName("expires_at") val expiresAt: String = "",
    @SerialName("hint_available") val hintAvailable: Boolean = true,
)

@Serializable
data class DrillSubmitRequest(
    @SerialName("answer") val answer: String,
    @SerialName("used_hint") val usedHint: Boolean = false,
    @SerialName("used_answer") val usedAnswer: Boolean = false,
)

@Serializable
data class DrillGrade(
    @SerialName("drill_id") val drillId: String,
    @SerialName("question_id") val questionId: String,
    @SerialName("correct") val correct: Boolean,
    @SerialName("score") val score: Double = 0.0,
    @SerialName("independent") val independent: Boolean = true,
    @SerialName("evidence_ids") val evidenceIds: List<String> = emptyList(),
    @SerialName("redo_verified") val redoVerified: Boolean = false,
    @SerialName("correct_answer") val correctAnswer: String? = null,
    @SerialName("explanation") val explanation: String? = null,
)

@Serializable
data class QuizSummary(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("question_count") val questionCount: Int = 0,
    @SerialName("last_score") val lastScore: Double? = null,
)

@Serializable
data class Quiz(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("questions") val questions: List<Question> = emptyList(),
    @SerialName("activity_kind") val activityKind: String? = "practice",
    @SerialName("question_count") val questionCount: Int? = null,
    @SerialName("active_attempt_id") val activeAttemptId: String? = null,
)

@Serializable
data class QuizGenerateRequest(
    @SerialName("document_ids") val documentIds: List<String>,
    @SerialName("count") val count: Int = 5,
    @SerialName("types") val types: List<QuestionType> = listOf(QuestionType.SINGLE_CHOICE),
    @SerialName("difficulty") val difficulty: String = "medium",
)

@Serializable
data class QuizAnswerInput(
    @SerialName("question_id") val questionId: String,
    @SerialName("answer") val answer: String,
    @SerialName("used_hint") val usedHint: Boolean? = null,
    @SerialName("used_answer") val usedAnswer: Boolean? = null,
    @SerialName("duration_ms") val durationMs: Long? = null,
    @SerialName("confidence_level") val confidenceLevel: String? = null,
    @SerialName("self_note") val selfNote: String? = null,
)

@Serializable
data class QuizSubmitRequest(
    @SerialName("answers") val answers: List<QuizAnswerInput>,
    @SerialName("source") val source: String = "quiz",
)

@Serializable
data class QuizQuestionResult(
    @SerialName("question_id") val questionId: String,
    @SerialName("correct") val correct: Boolean,
    @SerialName("your_answer") val yourAnswer: String = "",
    @SerialName("my_answer") val myAnswer: String = "",
    @SerialName("score") val score: Double? = null,
    @SerialName("grading_status") val gradingStatus: String? = "graded",
    @SerialName("correct_answer") val correctAnswer: String = "",
    @SerialName("explanation") val explanation: String = "",
    @SerialName("source_quote") val sourceQuote: String? = null,
    @SerialName("reference_answer") val referenceAnswer: String? = null,
    @SerialName("reference_steps") val referenceSteps: List<String> = emptyList(),
)

@Serializable
data class LessonGuidance(
    @SerialName("action") val action: String,
    @SerialName("question_id") val questionId: String? = null,
)

@Serializable
data class QuizResult(
    @SerialName("quiz_id") val quizId: String,
    @SerialName("score") val score: Double = 0.0,
    @SerialName("correct_count") val correctCount: Int? = null,
    @SerialName("total") val total: Int = 0,
    @SerialName("attempt_id") val attemptId: String? = null,
    @SerialName("graded_count") val gradedCount: Int? = null,
    @SerialName("pending_count") val pendingCount: Int? = null,
    @SerialName("lesson_guidance") val lessonGuidance: LessonGuidance? = null,
    @SerialName("results") val results: List<QuizQuestionResult> = emptyList(),
)

@Serializable
enum class LearningDepth {
    @SerialName("auto") AUTO,
    @SerialName("concise") CONCISE,
    @SerialName("standard") STANDARD,
    @SerialName("deep") DEEP,
}

@Serializable
enum class LearningStyle {
    @SerialName("default") DEFAULT,
    @SerialName("analogy_first") ANALOGY_FIRST,
    @SerialName("example_first") EXAMPLE_FIRST,
    @SerialName("formal_first") FORMAL_FIRST,
}

@Serializable
data class LearningBlockSummary(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("order_index") val orderIndex: Int = 0,
    @SerialName("has_teaching") val hasTeaching: Boolean = false,
)

@Serializable
data class LearningQuestion(
    @SerialName("id") val id: String,
    @SerialName("stem") val stem: String,
    @SerialName("type") val type: String = "single_choice",
    @SerialName("options") val options: JsonElement? = null,
)

@Serializable
data class LearningCheckpoint(
    @SerialName("id") val id: String,
    @SerialName("after_paragraph") val afterParagraph: Int? = null,
    @SerialName("prompt") val prompt: String,
    @SerialName("hint") val hint: String? = null,
    @SerialName("options") val options: JsonElement? = null,
)

@Serializable
data class LearningTeachRequest(
    @SerialName("depth") val depth: LearningDepth = LearningDepth.AUTO,
    @SerialName("style") val style: LearningStyle = LearningStyle.DEFAULT,
)

@Serializable
data class LearningTeach(
    @SerialName("block_id") val blockId: String? = null,
    @SerialName("lecture_md") val lectureMd: String = "",
    @SerialName("questions") val questions: List<LearningQuestion> = emptyList(),
    @SerialName("depth") val depth: LearningDepth? = null,
    @SerialName("style") val style: LearningStyle? = null,
    @SerialName("checkpoints") val checkpoints: List<LearningCheckpoint> = emptyList(),
)

@Serializable
data class LearningSubmitInput(
    @SerialName("answer") val answer: String,
    @SerialName("question_id") val questionId: String? = null,
    @SerialName("used_hint") val usedHint: Boolean = false,
    @SerialName("duration_ms") val durationMs: Long = 0L,
    @SerialName("idempotency_key") val idempotencyKey: String,
)

@Serializable
data class LearningRemedy(
    @SerialName("type") val type: String? = null,
    @SerialName("advice") val advice: String? = null,
    @SerialName("next_action") val nextAction: String? = null,
)

@Serializable
data class LearningSubmitResult(
    @SerialName("correct") val correct: Boolean? = null,
    @SerialName("feedback") val feedback: String = "",
    @SerialName("explanation") val explanation: String? = null,
    @SerialName("reason") val reason: String? = null,
    @SerialName("pitfall") val pitfall: String? = null,
    @SerialName("event_id") val eventId: String? = null,
    @SerialName("next_block_id") val nextBlockId: String? = null,
    @SerialName("remedy") val remedy: LearningRemedy? = null,
)
