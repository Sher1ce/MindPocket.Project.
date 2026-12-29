package cn.mindnook.mobile.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * 智慧库动态人物画像、记忆项、认知演化时间线、判断依据证据与双向画像调节/撤销模型。
 * 1:1 翻译自 `memory.ts`、`wisdom.ts`、`wisdomReport.ts`、`knowledge.ts` 与 `profile.py`。
 */
@Serializable
enum class MemoryTier {
    @SerialName("core") CORE,
    @SerialName("subject") SUBJECT,
    @SerialName("chapter") CHAPTER,
    @SerialName("event") EVENT,
}

@Serializable
enum class MemoryEventKind {
    @SerialName("questioning") QUESTIONING,
    @SerialName("training") TRAINING,
    @SerialName("practice") PRACTICE,
    @SerialName("self_eval") SELF_EVAL,
}

@Serializable
enum class MemoryStatus {
    @SerialName("active") ACTIVE,
    @SerialName("resolved") RESOLVED,
    @SerialName("superseded") SUPERSEDED,
}

@Serializable
enum class ConfidenceLevel {
    @SerialName("solid") SOLID,
    @SerialName("eliminated") ELIMINATED,
    @SerialName("guessed") GUESSED,
}

@Serializable
data class LearnerMemory(
    @SerialName("id") val id: String,
    @SerialName("tier") val tier: MemoryTier = MemoryTier.EVENT,
    @SerialName("event_kind") val eventKind: MemoryEventKind? = null,
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("chapter_id") val chapterId: String? = null,
    @SerialName("knowledge_point_id") val knowledgePointId: String? = null,
    @SerialName("question_id") val questionId: String? = null,
    @SerialName("session_id") val sessionId: String? = null,
    @SerialName("title") val title: String = "",
    @SerialName("summary") val summary: String = "",
    @SerialName("error_tag") val errorTag: String? = null,
    @SerialName("confidence_level") val confidenceLevel: ConfidenceLevel? = null,
    @SerialName("self_note") val selfNote: String? = null,
    @SerialName("is_baseline") val isBaseline: Boolean = false,
    @SerialName("status") val status: MemoryStatus = MemoryStatus.ACTIVE,
    @SerialName("accuracy") val accuracy: Double? = null,
    @SerialName("attempt_count") val attemptCount: Int = 0,
    @SerialName("occurrence_count") val occurrenceCount: Int = 1,
    @SerialName("source_ref") val sourceRef: String? = null,
    @SerialName("detail") val detail: Map<String, JsonElement> = emptyMap(),
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class MemoryListOut(
    @SerialName("items") val items: List<LearnerMemory> = emptyList(),
    @SerialName("total") val total: Int = 0,
    @SerialName("by_tier") val byTier: Map<String, Int> = emptyMap(),
)

@Serializable
data class MemoryUpdateInput(
    @SerialName("title") val title: String? = null,
    @SerialName("summary") val summary: String? = null,
    @SerialName("error_tag") val errorTag: String? = null,
    @SerialName("confidence_level") val confidenceLevel: ConfidenceLevel? = null,
    @SerialName("self_note") val selfNote: String? = null,
    @SerialName("status") val status: MemoryStatus? = null,
)

@Serializable
data class MemoryTrait(
    @SerialName("dimension") val dimension: String,
    @SerialName("description") val description: String,
)

@Serializable
data class MemoryMetric(
    @SerialName("label") val label: String,
    @SerialName("score") val score: Double,
    @SerialName("max_score") val maxScore: Double,
    @SerialName("note") val note: String = "",
)

@Serializable
data class MemoryLayer(
    @SerialName("level") val level: Int,
    @SerialName("title") val title: String,
    @SerialName("subtitle") val subtitle: String = "",
)

/** 智慧库动态人物画像（1:1 对齐 `LearnerPortrait`）。 */
@Serializable
data class Portrait(
    @SerialName("headline") val headline: String,
    @SerialName("traits") val traits: List<MemoryTrait> = emptyList(),
    @SerialName("dimensions") val dimensions: List<MemoryMetric> = emptyList(),
    @SerialName("value_layers") val valueLayers: List<MemoryLayer> = emptyList(),
    @SerialName("strengths") val strengths: List<String> = emptyList(),
    @SerialName("bottlenecks") val bottlenecks: List<String> = emptyList(),
    @SerialName("next_actions") val nextActions: List<String> = emptyList(),
    @SerialName("memory_count") val memoryCount: Int = 0,
    @SerialName("generated_at") val generatedAt: String = "",
    @SerialName("disclaimer") val disclaimer: String = "",
)

@Serializable
enum class EvolutionActType {
    @SerialName("suspect_cause") SUSPECT_CAUSE,
    @SerialName("cross_verify") CROSS_VERIFY,
    @SerialName("reject_false_mastery") REJECT_FALSE_MASTERY,
    @SerialName("overturn_judgment") OVERTURN_JUDGMENT,
    @SerialName("mastery_transition") MASTERY_TRANSITION,
}

@Serializable
enum class EvidenceSourceKind {
    @SerialName("quiz") QUIZ,
    @SerialName("retest") RETEST,
    @SerialName("review") REVIEW,
    @SerialName("photo") PHOTO,
    @SerialName("ocr") OCR,
    @SerialName("micro_check") MICRO_CHECK,
    @SerialName("chat") CHAT,
    @SerialName("other") OTHER,
}

/** 判断依据证据条（1:1 对齐 `EvolutionEvidenceItem`）。 */
@Serializable
data class EvidenceItem(
    @SerialName("id") val id: String? = null,
    @SerialName("source") val source: EvidenceSourceKind = EvidenceSourceKind.OTHER,
    @SerialName("source_label") val sourceLabel: String = "学习证据",
    @SerialName("question_stem") val questionStem: String? = null,
    @SerialName("user_answer") val userAnswer: String? = null,
    @SerialName("error_signature") val errorSignature: String? = null,
    @SerialName("independent") val independent: Boolean = true,
    @SerialName("used_hint") val usedHint: Boolean = false,
    @SerialName("occurred_at") val occurredAt: String? = null,
    @SerialName("locator") val locator: String? = null,
)

@Serializable
data class CognitiveEvolutionItem(
    @SerialName("id") val id: String,
    @SerialName("act") val act: EvolutionActType = EvolutionActType.SUSPECT_CAUSE,
    @SerialName("act_label") val actLabel: String = "",
    @SerialName("title") val title: String,
    @SerialName("summary") val summary: String,
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("knowledge_point_id") val knowledgePointId: String? = null,
    @SerialName("knowledge_point_name") val knowledgePointName: String? = null,
    @SerialName("from_state") val fromState: String? = null,
    @SerialName("to_state") val toState: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("evidence") val evidence: List<EvidenceItem> = emptyList(),
)

@Serializable
enum class KnowledgePointReportStatus {
    @SerialName("active") ACTIVE,
    @SerialName("disputed") DISPUTED,
    @SerialName("resolved") RESOLVED,
}

@Serializable
data class ReportKnowledgePoint(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("status") val status: KnowledgePointReportStatus = KnowledgePointReportStatus.ACTIVE,
    @SerialName("mastery_level") val masteryLevel: Int = 0,
    @SerialName("mastery_label") val masteryLabel: String = "没接触过",
    @SerialName("evidence_count") val evidenceCount: Int = 0,
    @SerialName("due_retest") val dueRetest: Boolean = false,
    @SerialName("last_evidence_at") val lastEvidenceAt: String? = null,
    @SerialName("note") val note: String? = null,
) {
    fun masteryStatus(): MasteryStatus = MasteryStatus.fromRaw(masteryLabel)
}

@Serializable
data class WisdomReportSummary(
    @SerialName("active_weak_points") val activeWeakPoints: Int = 0,
    @SerialName("disputed_conflicts") val disputedConflicts: Int = 0,
    @SerialName("mastered_transitions") val masteredTransitions: Int = 0,
    @SerialName("due_retest_count") val dueRetestCount: Int = 0,
    @SerialName("total_evidence_count") val totalEvidenceCount: Int = 0,
)

@Serializable
data class WisdomReportPayload(
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("summary") val summary: WisdomReportSummary = WisdomReportSummary(),
    @SerialName("timeline") val timeline: List<CognitiveEvolutionItem> = emptyList(),
    @SerialName("knowledge_points") val knowledgePoints: List<ReportKnowledgePoint> = emptyList(),
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("degraded") val degraded: Boolean = false,
)

/**
 * 双向画像调节动作：
 * 后端 `profile.py` 定义 `lock | prefer | suppress`，前端 `wisdomReport.ts` 同时使用 `auto | dismiss`。
 */
@Serializable
enum class ProfileAdjustmentAction {
    @SerialName("lock") LOCK,
    @SerialName("prefer") PREFER,
    @SerialName("suppress") SUPPRESS,
    @SerialName("auto") AUTO,
    @SerialName("dismiss") DISMISS,
}

@Serializable
data class ProfileAdjustmentRecord(
    @SerialName("id") val id: String,
    @SerialName("actor") val actor: String = "user",
    @SerialName("action") val action: ProfileAdjustmentAction = ProfileAdjustmentAction.PREFER,
    @SerialName("scope") val scope: String = "global",
    @SerialName("scope_id") val scopeId: String? = null,
    @SerialName("field") val field: String,
    @SerialName("field_label") val fieldLabel: String = "",
    @SerialName("title") val title: String = "",
    @SerialName("old_value") val oldValue: String? = null,
    @SerialName("new_value") val newValue: String? = null,
    @SerialName("reason") val reason: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("undone") val undone: Boolean = false,
    @SerialName("can_undo") val canUndo: Boolean = true,
)

@Serializable
data class EffectiveProfileState(
    @SerialName("difficulty_level") val difficultyLevel: Int = 3,
    @SerialName("primary_goal") val primaryGoal: OnboardingGoalType = OnboardingGoalType.DAILY,
    @SerialName("teaching_preference") val teachingPreference: TeachingPreference = TeachingPreference.EXAMPLES_FIRST,
    @SerialName("locked_fields") val lockedFields: List<String> = emptyList(),
)

/** 对齐 `GET /api/profile/adjustments` 返回体（兼容 `state` / `effective_profile` 与平铺字段）。 */
@Serializable
data class ProfileCalibrationState(
    @SerialName("difficulty_level") val difficultyLevel: Int = 3,
    @SerialName("primary_goal") val primaryGoal: OnboardingGoalType = OnboardingGoalType.DAILY,
    @SerialName("teaching_preference") val teachingPreference: TeachingPreference = TeachingPreference.EXAMPLES_FIRST,
    @SerialName("locked_fields") val lockedFields: List<String> = emptyList(),
    @SerialName("state") val state: EffectiveProfileState? = null,
    @SerialName("effective_profile") val effectiveProfile: EffectiveProfileState? = null,
    @SerialName("adjustments") val adjustments: List<ProfileAdjustmentRecord> = emptyList(),
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun resolvedDifficulty(): Int = effectiveProfile?.difficultyLevel ?: state?.difficultyLevel ?: difficultyLevel
    fun resolvedGoal(): OnboardingGoalType = effectiveProfile?.primaryGoal ?: state?.primaryGoal ?: primaryGoal
    fun resolvedPreference(): TeachingPreference =
        effectiveProfile?.teachingPreference ?: state?.teachingPreference ?: teachingPreference
    fun resolvedLockedFields(): List<String> =
        effectiveProfile?.lockedFields ?: state?.lockedFields ?: lockedFields
}

/**
 * 对齐 `POST /api/profile/adjustments`（`backend/app/routers/knowledge/profile.py` `Adjustment`）：
 * - `action`: `"lock" | "prefer" | "suppress"`
 * - `scope`: `"global" | "subject" | "course" | "knowledge_point"`
 * - `field`: `"difficulty_level" | "primary_goal" | "teaching_preference" | "weakness_tag"`
 */
@Serializable
data class ProfileAdjustmentCreatePayload(
    @SerialName("action") val action: ProfileAdjustmentAction,
    @SerialName("scope") val scope: String = "global",
    @SerialName("scope_id") val scopeId: String? = null,
    @SerialName("field") val field: String,
    @SerialName("value") val value: JsonElement,
    @SerialName("reason") val reason: String? = null,
)

@Serializable
data class KnowledgePoint(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("summary") val summary: String = "",
    @SerialName("detail") val detail: String = "",
    @SerialName("importance") val importance: Int = 1,
    @SerialName("understanding_status") val understandingStatus: String? = null,
    @SerialName("evidence_count") val evidenceCount: Int = 0,
    @SerialName("calibrated") val calibrated: Boolean = false,
    @SerialName("status_reason") val statusReason: String? = null,
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("wrong_count") val wrongCount: Int = 0,
    @SerialName("review_count") val reviewCount: Int = 0,
    @SerialName("document_ids") val documentIds: List<String> = emptyList(),
    @SerialName("last_activity_at") val lastActivityAt: String? = null,
    @SerialName("created_at") val createdAt: String = "",
) {
    fun masteryStatus(): MasteryStatus = MasteryStatus.fromRaw(understandingStatus)
}

@Serializable
data class MasterySubjectRow(
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("subject_name") val subjectName: String,
    @SerialName("total") val total: Int = 0,
    @SerialName("counts") val counts: Map<String, Int> = emptyMap(),
    @SerialName("mastered") val mastered: Int = 0,
    @SerialName("changed_recently") val changedRecently: Int = 0,
)

@Serializable
data class MasteryOverviewSummary(
    @SerialName("total") val total: Int = 0,
    @SerialName("mastered") val mastered: Int = 0,
    @SerialName("changed_recently") val changedRecently: Int = 0,
    @SerialName("pending_learn") val pendingLearn: Int = 0,
)

@Serializable
data class MasteryOverview(
    @SerialName("subjects") val subjects: List<MasterySubjectRow> = emptyList(),
    @SerialName("summary") val summary: MasteryOverviewSummary = MasteryOverviewSummary(),
)

/** 公开微检验载荷（不含答案字段）。 */
@Serializable
data class WisdomMicroCheckPublic(
    @SerialName("check_id") val checkId: String,
    @SerialName("session_id") val sessionId: String = "",
    @SerialName("knowledge_point_id") val knowledgePointId: String? = null,
    @SerialName("direct_subskill_id") val directSubskillId: String? = null,
    @SerialName("family_id") val familyId: String = "",
    @SerialName("prompt_version") val promptVersion: String = "v1",
    @SerialName("public_prompt") val publicPrompt: String,
    @SerialName("kind") val kind: String = "material_exact",
    @SerialName("options") val options: List<QuestionOption> = emptyList(),
    @SerialName("status") val status: String = "issued",
    @SerialName("outcome") val outcome: String? = null,
    @SerialName("expires_at") val expiresAt: String = "",
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class WisdomDiagnosisSummary(
    @SerialName("id") val id: String,
    @SerialName("phase") val phase: String,
    @SerialName("version") val version: Int = 1,
    @SerialName("probe_count") val probeCount: Int = 0,
    @SerialName("drill_count") val drillCount: Int = 0,
    @SerialName("active_check_id") val activeCheckId: String? = null,
    @SerialName("locked_root_cause") val lockedRootCause: String? = null,
    @SerialName("closure_status") val closureStatus: String? = null,
)

@Serializable
data class WisdomStreamEvent(
    @SerialName("action") val action: String = "DIRECT_EXPLAIN",
    @SerialName("reason_code") val reasonCode: String = "",
    @SerialName("stage") val stage: String = "unknown",
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("matched_document_ids") val matchedDocumentIds: List<String> = emptyList(),
    @SerialName("degraded") val degraded: Boolean = false,
    @SerialName("degraded_reason") val degradedReason: String? = null,
    @SerialName("micro_check") val microCheck: WisdomMicroCheckPublic? = null,
    @SerialName("diagnosis") val diagnosis: WisdomDiagnosisSummary? = null,
)
