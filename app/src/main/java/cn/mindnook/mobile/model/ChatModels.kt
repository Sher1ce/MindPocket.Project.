package cn.mindnook.mobile.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * 会话、消息、动态 RAG 来源条（scope_mode）、引用角标 CitationRef、`/` 技能参数、
 * AgentRun 审批与 SSE 流式事件契约。
 * 1:1 翻译自 `frontend/src/api/types/chat.ts` 与 `client/core.ts`。
 */
@Serializable
enum class SessionScopeMode {
    @SerialName("off") OFF,
    @SerialName("pinned") PINNED,
    @SerialName("auto") AUTO,
    @SerialName("library") LIBRARY,
    @SerialName("selected") SELECTED,
}

@Serializable
enum class ChatSkill(val slashCommand: String, val label: String) {
    @SerialName("draw") DRAW("/draw", "画图讲解"),
    @SerialName("quiz") QUIZ("/quiz", "随堂出题"),
    @SerialName("summary") SUMMARY("/summary", "总结要点"),
    @SerialName("course") COURSE("/course", "生成微课"),
    @SerialName("wrong_review") WRONG_REVIEW("/wrong_review", "错题复盘"),
}

@Serializable
enum class SessionBatchAction {
    @SerialName("delete") DELETE,
    @SerialName("archive") ARCHIVE,
    @SerialName("restore") RESTORE,
}

@Serializable
data class CreateSessionRequest(
    @SerialName("title") val title: String = "新对话",
    @SerialName("document_ids") val documentIds: List<String> = emptyList(),
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("scope_mode") val scopeMode: SessionScopeMode? = null,
)

@Serializable
data class RenameSessionRequest(
    @SerialName("title") val title: String,
)

@Serializable
data class UpdateSessionScopeInput(
    @SerialName("document_ids") val documentIds: List<String>,
    @SerialName("scope_mode") val scopeMode: SessionScopeMode? = null,
    @SerialName("excluded_ids") val excludedIds: List<String>? = null,
    @SerialName("subject_id") val subjectId: String? = null,
)

@Serializable
data class SessionBatchInput(
    @SerialName("session_ids") val sessionIds: List<String>,
    @SerialName("action") val action: SessionBatchAction,
)

@Serializable
data class SessionBatchResult(
    @SerialName("ok") val ok: Boolean = true,
    @SerialName("affected") val affected: Int? = null,
    @SerialName("affected_ids") val affectedIds: List<String> = emptyList(),
    @SerialName("deleted_ids") val deletedIds: List<String> = emptyList(),
    @SerialName("archived_ids") val archivedIds: List<String> = emptyList(),
    @SerialName("restored_ids") val restoredIds: List<String> = emptyList(),
)

@Serializable
data class RestoreSessionResult(
    @SerialName("ok") val ok: Boolean = true,
    @SerialName("id") val id: String? = null,
    @SerialName("session") val session: ChatSession? = null,
)

@Serializable
data class ChatSession(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("document_ids") val documentIds: List<String> = emptyList(),
    @SerialName("excluded_ids") val excludedIds: List<String> = emptyList(),
    @SerialName("scope_mode") val scopeMode: SessionScopeMode? = SessionScopeMode.AUTO,
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("archived") val archived: Boolean = false,
    @SerialName("archived_at") val archivedAt: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("message_count") val messageCount: Int = 0,
)

/** 引用角标 [1] 契约，严格包含 `document_id / page / chunk_id / quote`。 */
@Serializable
data class CitationRef(
    @SerialName("index") val index: Int,
    @SerialName("document_id") val documentId: String,
    @SerialName("document_title") val documentTitle: String = "资料",
    @SerialName("locator") val locator: String? = null,
    @SerialName("quote") val quote: String = "",
    @SerialName("chunk_id") val chunkId: String? = null,
    @SerialName("page") val page: Int? = null,
)

@Serializable
data class WebCitation(
    @SerialName("index") val index: Int,
    @SerialName("title") val title: String,
    @SerialName("url") val url: String,
    @SerialName("domain") val domain: String = "",
    @SerialName("fetched_at") val fetchedAt: String = "",
)

@Serializable
enum class RetrievalSourceStatus {
    @SerialName("cited") CITED,
    @SerialName("used") USED,
    @SerialName("searched") SEARCHED,
}

@Serializable
data class RetrievalSourceItem(
    @SerialName("id") val id: String,
    @SerialName("source_type") val sourceType: String? = null,
    @SerialName("title") val title: String,
    @SerialName("page") val page: Int? = null,
    @SerialName("chunk_id") val chunkId: String? = null,
    @SerialName("status") val status: RetrievalSourceStatus = RetrievalSourceStatus.USED,
    @SerialName("locator") val locator: String? = null,
    @SerialName("quote") val quote: String? = null,
)

@Serializable
data class RetrievalSnapshot(
    @SerialName("mode") val mode: String? = null,
    @SerialName("rounds") val rounds: Int? = null,
    @SerialName("expanded") val expanded: Boolean = false,
    @SerialName("reason") val reason: String? = null,
    @SerialName("items") val items: List<RetrievalSourceItem> = emptyList(),
)

@Serializable
enum class WebSearchMode {
    @SerialName("auto") AUTO,
    @SerialName("off") OFF,
    @SerialName("fallback") FALLBACK,
}

@Serializable
enum class ResearchMode {
    @SerialName("auto") AUTO,
    @SerialName("material") MATERIAL,
    @SerialName("tutor") TUTOR,
}

@Serializable
enum class ResponseStyle {
    @SerialName("auto") AUTO,
    @SerialName("concise") CONCISE,
    @SerialName("detailed") DETAILED,
    @SerialName("visual") VISUAL,
}

@Serializable
data class ResearchStage(
    @SerialName("stage") val stage: String = "generate",
    @SerialName("detail") val detail: String? = null,
    @SerialName("tools") val tools: List<String>? = null,
    @SerialName("status") val status: String? = null,
    @SerialName("reason_code") val reasonCode: String? = null,
    @SerialName("current") val current: Int? = null,
    @SerialName("total") val total: Int? = null,
    @SerialName("page") val page: Int? = null,
)

@Serializable
data class ResearchMeta(
    @SerialName("web_search_used") val webSearchUsed: Boolean? = null,
    @SerialName("web_searches") val webSearches: Int? = null,
    @SerialName("pages_read") val pagesRead: Int? = null,
    @SerialName("coverage") val coverage: Double? = null,
    @SerialName("skip_reason") val skipReason: String? = null,
    @SerialName("usage_today") val usageToday: Int? = null,
    @SerialName("usage_limit") val usageLimit: Int? = null,
    @SerialName("mode_used") val modeUsed: ResearchMode? = null,
    @SerialName("retrieval_snapshot") val retrievalSnapshot: RetrievalSnapshot? = null,
)

@Serializable
data class ChatContext(
    @SerialName("page") val page: String,
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("knowledge_point_id") val knowledgePointId: String? = null,
    @SerialName("question_id") val questionId: String? = null,
    @SerialName("course_id") val courseId: String? = null,
    @SerialName("lesson_id") val lessonId: String? = null,
)

@Serializable
data class SendMessageInput(
    @SerialName("client_turn_id") val clientTurnId: String? = null,
    @SerialName("content") val content: String,
    @SerialName("document_ids") val documentIds: List<String> = emptyList(),
    @SerialName("exclude_document_ids") val excludeDocumentIds: List<String>? = null,
    @SerialName("web_search") val webSearch: WebSearchMode = WebSearchMode.OFF,
    @SerialName("mode") val mode: ResearchMode? = null,
    @SerialName("response_style") val responseStyle: ResponseStyle? = null,
    @SerialName("context") val context: ChatContext? = null,
    @SerialName("images") val images: List<String>? = null,
    @SerialName("skill") val skill: ChatSkill? = null,
    @SerialName("skill_args") val skillArgs: Map<String, JsonElement>? = null,
)

@Serializable
data class WorkspaceAction(
    @SerialName("kind") val kind: String,
    @SerialName("target_id") val targetId: String? = null,
    @SerialName("route") val route: String? = null,
    @SerialName("label") val label: String,
    @SerialName("reason_code") val reasonCode: String? = null,
    @SerialName("prompt") val prompt: String? = null,
)

@Serializable
data class AgentConfirmationPreview(
    @SerialName("path") val path: String? = null,
    @SerialName("diff") val diff: String? = null,
    @SerialName("format") val format: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("preview_excerpt") val previewExcerpt: String? = null,
    @SerialName("target_label") val targetLabel: String? = null,
    @SerialName("reversible") val reversible: Boolean? = null,
    @SerialName("expected_version") val expectedVersion: String? = null,
)

@Serializable
data class AgentConfirmationRequired(
    @SerialName("run_id") val runId: String,
    @SerialName("step_id") val stepId: String,
    @SerialName("confirmation_id") val confirmationId: String,
    @SerialName("action_id") val actionId: String = "",
    @SerialName("tool_name") val toolName: String = "",
    @SerialName("expires_at") val expiresAt: String = "",
    @SerialName("preview") val preview: AgentConfirmationPreview = AgentConfirmationPreview(),
)

@Serializable
data class AgentRunVerification(
    @SerialName("verified") val verified: Boolean = false,
    @SerialName("path") val path: String? = null,
    @SerialName("summary") val summary: String? = null,
)

@Serializable
data class AgentRunConfirmRequest(
    @SerialName("confirmation_id") val confirmationId: String,
    @SerialName("decision") val decision: String,
)

@Serializable
data class AgentRunReviseInput(
    @SerialName("confirmation_id") val confirmationId: String? = null,
    @SerialName("step_id") val stepId: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("outline") val outline: String? = null,
    @SerialName("note") val note: String? = null,
)

@Serializable
data class AgentRunStepRequest(
    @SerialName("step_id") val stepId: String,
)

@Serializable
data class AgentRunActionResult(
    @SerialName("status") val status: String,
    @SerialName("verification") val verification: AgentRunVerification? = null,
    @SerialName("next_confirmation") val nextConfirmation: AgentConfirmationRequired? = null,
    @SerialName("pending_confirmation") val pendingConfirmation: AgentConfirmationRequired? = null,
    @SerialName("preview") val preview: AgentConfirmationPreview? = null,
)

@Serializable
data class ChatMessage(
    @SerialName("id") val id: String,
    @SerialName("session_id") val sessionId: String,
    @SerialName("role") val role: String,
    @SerialName("content") val content: String = "",
    @SerialName("client_turn_id") val clientTurnId: String? = null,
    @SerialName("images") val images: List<String> = emptyList(),
    @SerialName("citations") val citations: List<CitationRef> = emptyList(),
    @SerialName("web_citations") val webCitations: List<WebCitation> = emptyList(),
    @SerialName("agent_drills_json") val drills: List<DrillCard> = emptyList(),
    @SerialName("retrieval_snapshot") val retrievalSnapshot: RetrievalSnapshot? = null,
    @SerialName("confirmation_required") val confirmationRequired: AgentConfirmationRequired? = null,
    @SerialName("mode_used") val modeUsed: ResearchMode? = null,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class SendMessageResponse(
    @SerialName("user_message") val userMessage: ChatMessage,
    @SerialName("assistant_message") val assistantMessage: ChatMessage,
    @SerialName("confirmation_required") val confirmationRequired: AgentConfirmationRequired? = null,
    @SerialName("wisdom") val wisdom: WisdomStreamEvent? = null,
    @SerialName("retrieval_snapshot") val retrievalSnapshot: RetrievalSnapshot? = null,
)

/**
 * OkHttp SSE 流式事件统一模型，覆盖后端全部 10+ 种事件。
 */
sealed interface ChatStreamEvent {
    data class TurnProgress(val turnId: String?, val seq: Int) : ChatStreamEvent
    data class Stage(val stage: ResearchStage) : ChatStreamEvent
    data class Delta(val text: String) : ChatStreamEvent
    data class Citations(
        val citations: List<CitationRef> = emptyList(),
        val webCitations: List<WebCitation> = emptyList(),
    ) : ChatStreamEvent
    data class Meta(val meta: ResearchMeta) : ChatStreamEvent
    data class RetrievalSnapshotEvent(val snapshot: RetrievalSnapshot) : ChatStreamEvent
    data class Wisdom(val wisdom: WisdomStreamEvent) : ChatStreamEvent
    data class Drills(val messageId: String, val items: List<DrillCard>) : ChatStreamEvent
    data class Actions(val messageId: String, val items: List<WorkspaceAction>) : ChatStreamEvent
    data class ConfirmationRequired(val confirmation: AgentConfirmationRequired) : ChatStreamEvent
    data class Done(
        val messageId: String?,
        val userMessageId: String? = null,
        val sessionTitle: String? = null,
    ) : ChatStreamEvent
    data class Error(val detail: String, val code: String = "STREAM_SERVER_ERROR") : ChatStreamEvent
}
