package cn.mindnook.mobile.data.network

import cn.mindnook.mobile.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.URLEncoder

/**
 * OkHttp SSE 流式解析与断线续流客户端。
 *
 * 严格对照 `MindNook-src/frontend/src/api/client/sseResume.ts` 与 `core.ts` 实现：
 * 1. 支持全量事件：`stage / delta / citations / meta / retrieval_snapshot / wisdom / drills / actions / confirmation_required / done / error`；
 * 2. 追踪 `x-agent-turn-id` / `turn_id` 与 `lastSeq`，按 `incomingSeq <= cursor.lastSeq` 去重；
 * 3. 意外断连时最多重试 [maxResumeAttempts] 次（默认 2 次），调用 `GET /api/agent/turns/{turn_id}/stream?after={seq}` 补拉；
 * 4. 遇到 `404/405/501`、`STREAM_SERVER_ERROR` 或 `STREAM_TURN_MISMATCH` 时停止重试并优雅降级抛出可读 [ApiError]。
 */
class SseResumeClient(
    private val baseUrl: String,
    private val client: OkHttpClient,
    private val maxResumeAttempts: Int = 2,
) {
    private data class StreamCursor(
        var turnId: String? = null,
        var lastSeq: Int = 0,
        var done: Boolean = false,
    )

    fun streamChatMessage(
        sessionId: String,
        body: SendMessageInput,
    ): Flow<ChatStreamEvent> = flow {
        val encodedSessionId = URLEncoder.encode(sessionId, Charsets.UTF_8.name())
        val initialUrl = "${normalizedBaseUrl()}chat/sessions/$encodedSessionId/messages/stream"
        val jsonBody = JsonConfig.instance.encodeToString(body)
        val initialRequest = Request.Builder()
            .url(initialUrl)
            .header("Accept", "text/event-stream")
            .header("Content-Type", "application/json")
            .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val initialResponse = executeOrThrow(initialRequest)
        validateStreamResponse(initialResponse)

        val cursor = StreamCursor(
            turnId = initialResponse.header("x-agent-turn-id")?.trim()?.takeIf { it.isNotEmpty() },
            lastSeq = 0,
            done = false,
        )

        try {
            initialResponse.use { resp ->
                consumeEventStream(resp, cursor, body.clientTurnId, this)
            }
        } catch (initialError: Throwable) {
            if (initialError is CancellationException) throw initialError
            val mappedInitial = ApiErrorParser.fromThrowable(initialError)
            if (cursor.turnId.isNullOrBlank() || !isResumableStreamError(mappedInitial)) {
                throw mappedInitial
            }

            var lastError: Throwable = mappedInitial
            for (attempt in 1..maxResumeAttempts) {
                currentCoroutineContext().ensureActive()
                emit(
                    ChatStreamEvent.Stage(
                        ResearchStage(
                            stage = "resume",
                            detail = "连接中断，正在补拉续传（第 $attempt 次）…",
                        ),
                    ),
                )

                val encodedTurnId = URLEncoder.encode(cursor.turnId!!, Charsets.UTF_8.name())
                val resumeUrl = "${normalizedBaseUrl()}agent/turns/$encodedTurnId/stream?after=${cursor.lastSeq}"
                val resumeRequest = Request.Builder()
                    .url(resumeUrl)
                    .header("Accept", "text/event-stream")
                    .get()
                    .build()

                val resumeResponse = try {
                    client.newCall(resumeRequest).execute()
                } catch (io: IOException) {
                    lastError = ApiErrorParser.fromThrowable(io)
                    continue
                }

                if (resumeResponse.code in setOf(404, 405, 501)) {
                    resumeResponse.close()
                    throw mappedInitial
                }
                val contentType = resumeResponse.header("Content-Type").orEmpty().lowercase()
                if (!resumeResponse.isSuccessful || !contentType.contains("text/event-stream")) {
                    resumeResponse.close()
                    throw mappedInitial
                }

                try {
                    resumeResponse.use { resp ->
                        consumeEventStream(resp, cursor, body.clientTurnId, this)
                    }
                    return@flow
                } catch (resumeError: Throwable) {
                    if (resumeError is CancellationException) throw resumeError
                    val mappedResume = ApiErrorParser.fromThrowable(resumeError)
                    if (!isResumableStreamError(mappedResume)) throw mappedResume
                    lastError = mappedResume
                }
            }
            throw lastError
        }
    }.flowOn(Dispatchers.IO)

    internal fun isResumableStreamError(error: ApiError): Boolean {
        return error.code != "STREAM_SERVER_ERROR" &&
            error.code != "STREAM_TURN_MISMATCH" &&
            error.code != "STREAM_UNSUPPORTED"
    }

    private fun executeOrThrow(request: Request): Response {
        return try {
            client.newCall(request).execute()
        } catch (io: IOException) {
            throw ApiErrorParser.fromThrowable(io)
        }
    }

    private fun validateStreamResponse(response: Response) {
        if (response.code in setOf(404, 405, 501)) {
            response.close()
            throw ApiError(
                detail = "当前服务暂不支持流式回答。",
                statusCode = response.code,
                code = "STREAM_UNSUPPORTED",
                kind = ApiErrorKind.STREAM_UNSUPPORTED,
                retryable = false,
            )
        }
        if (!response.isSuccessful) {
            val errorBody = runCatching { response.body?.string() }.getOrNull()
            response.close()
            throw ApiErrorParser.parse(response.code, errorBody)
        }
        val contentType = response.header("Content-Type").orEmpty().lowercase()
        if (!contentType.contains("text/event-stream")) {
            response.close()
            throw ApiError(
                detail = "服务端未返回 text/event-stream 流式响应。",
                statusCode = response.code,
                code = "STREAM_UNSUPPORTED",
                kind = ApiErrorKind.STREAM_UNSUPPORTED,
                retryable = false,
            )
        }
    }

    private suspend fun consumeEventStream(
        response: Response,
        cursor: StreamCursor,
        expectedClientTurnId: String?,
        collector: FlowCollector<ChatStreamEvent>,
    ) {
        val source = response.body?.source() ?: throw ApiError(
            detail = "流式响应体为空。",
            statusCode = response.code,
            code = "STREAM_UNSUPPORTED",
            kind = ApiErrorKind.STREAM_UNSUPPORTED,
        )

        var eventType = "message"
        var eventId: String? = null
        val dataLines = mutableListOf<String>()

        suspend fun dispatch() {
            val type = eventType.ifBlank { "message" }
            val idField = eventId
            val hasData = dataLines.isNotEmpty()
            val raw = dataLines.joinToString("\n")
            eventType = "message"
            eventId = null
            dataLines.clear()
            if (!hasData && type == "message") return

            val jsonObj = parsePayloadObject(raw)
            val incomingClientTurnId = jsonObj.stringOrNull("client_turn_id")
            if (expectedClientTurnId != null && incomingClientTurnId != null && incomingClientTurnId != expectedClientTurnId) {
                throw ApiError(
                    detail = "收到其他轮次的回答，请刷新对话。",
                    statusCode = 409,
                    code = "STREAM_TURN_MISMATCH",
                    kind = ApiErrorKind.STREAM_TURN_MISMATCH,
                    retryable = false,
                )
            }

            val incomingTurnId = jsonObj.stringOrNull("turn_id")
            if (!incomingTurnId.isNullOrBlank()) {
                cursor.turnId = incomingTurnId
            }
            val incomingSeq = jsonObj.intOrNull("seq") ?: idField?.toIntOrNull()
            if (incomingSeq != null) {
                if (incomingSeq <= cursor.lastSeq) return
                cursor.lastSeq = incomingSeq
                collector.emit(ChatStreamEvent.TurnProgress(cursor.turnId, cursor.lastSeq))
            } else if (!incomingTurnId.isNullOrBlank()) {
                collector.emit(ChatStreamEvent.TurnProgress(cursor.turnId, cursor.lastSeq))
            }

            dispatchTypedEvent(type, jsonObj, cursor, collector)
        }

        while (!cursor.done) {
            currentCoroutineContext().ensureActive()
            val rawLine = source.readUtf8Line() ?: break
            val line = rawLine.removeSuffix("\r")
            if (line.isEmpty()) {
                dispatch()
                continue
            }
            if (line.startsWith(":")) continue
            val colon = line.indexOf(':')
            val field = if (colon == -1) line else line.substring(0, colon)
            var value = if (colon == -1) "" else line.substring(colon + 1)
            if (value.startsWith(" ")) value = value.substring(1)
            when (field) {
                "event" -> eventType = value
                "id" -> eventId = value
                "data" -> dataLines.add(value)
            }
        }

        if (!cursor.done) {
            throw ApiError(
                detail = "流式连接中断，回答可能不完整，请重试。",
                statusCode = 0,
                code = "STREAM_EOF",
                kind = ApiErrorKind.NETWORK,
                retryable = true,
            )
        }
    }

    private suspend fun dispatchTypedEvent(
        type: String,
        data: JsonObject,
        cursor: StreamCursor,
        collector: FlowCollector<ChatStreamEvent>,
    ) {
        val json = JsonConfig.instance
        when (type) {
            "stage" -> {
                val stage = runCatching { json.decodeFromJsonElement<ResearchStage>(data) }
                    .getOrElse { ResearchStage(stage = data.stringOrNull("stage") ?: "generate", detail = data.stringOrNull("detail")) }
                collector.emit(ChatStreamEvent.Stage(stage))
            }
            "delta" -> {
                val text = data.stringOrNull("text").orEmpty()
                if (text.isNotEmpty()) collector.emit(ChatStreamEvent.Delta(text))
            }
            "citations" -> {
                val citations = (data["citations"] as? JsonArray)?.let {
                    runCatching { json.decodeFromJsonElement<List<CitationRef>>(it) }.getOrDefault(emptyList())
                }.orEmpty()
                val webCitations = (data["web_citations"] as? JsonArray)?.let {
                    runCatching { json.decodeFromJsonElement<List<WebCitation>>(it) }.getOrDefault(emptyList())
                }.orEmpty()
                collector.emit(ChatStreamEvent.Citations(citations, webCitations))
            }
            "meta" -> {
                val meta = runCatching { json.decodeFromJsonElement<ResearchMeta>(data) }.getOrNull()
                if (meta != null) {
                    collector.emit(ChatStreamEvent.Meta(meta))
                    meta.retrievalSnapshot?.let { collector.emit(ChatStreamEvent.RetrievalSnapshotEvent(it)) }
                }
            }
            "retrieval_snapshot" -> {
                val target = (data["retrieval_snapshot"] as? JsonObject) ?: data
                val snapshot = runCatching { json.decodeFromJsonElement<RetrievalSnapshot>(target) }.getOrNull()
                if (snapshot != null) collector.emit(ChatStreamEvent.RetrievalSnapshotEvent(snapshot))
            }
            "wisdom" -> {
                val wisdom = runCatching { json.decodeFromJsonElement<WisdomStreamEvent>(data) }.getOrNull()
                if (wisdom != null) collector.emit(ChatStreamEvent.Wisdom(wisdom))
            }
            "drills" -> {
                val messageId = data.stringOrNull("message_id").orEmpty()
                val items = (data["items"] as? JsonArray)?.let {
                    runCatching { json.decodeFromJsonElement<List<DrillCard>>(it) }.getOrDefault(emptyList())
                }.orEmpty()
                collector.emit(ChatStreamEvent.Drills(messageId, items))
            }
            "actions" -> {
                val messageId = data.stringOrNull("message_id").orEmpty()
                val items = (data["items"] as? JsonArray)?.let {
                    runCatching { json.decodeFromJsonElement<List<WorkspaceAction>>(it) }.getOrDefault(emptyList())
                }.orEmpty()
                collector.emit(ChatStreamEvent.Actions(messageId, items))
            }
            "confirmation_required" -> {
                val confirmation = runCatching { json.decodeFromJsonElement<AgentConfirmationRequired>(data) }.getOrNull()
                if (confirmation != null) collector.emit(ChatStreamEvent.ConfirmationRequired(confirmation))
            }
            "done" -> {
                cursor.done = true
                collector.emit(
                    ChatStreamEvent.Done(
                        messageId = data.stringOrNull("message_id"),
                        userMessageId = data.stringOrNull("user_message_id"),
                        sessionTitle = data.stringOrNull("session_title"),
                    ),
                )
            }
            "error" -> {
                val detail = data.stringOrNull("detail")
                    ?: data.stringOrNull("message")
                    ?: "研究助理暂时无法回答，请稍后重试。"
                collector.emit(ChatStreamEvent.Error(detail, "STREAM_SERVER_ERROR"))
                throw ApiError(
                    detail = detail,
                    statusCode = 200,
                    code = "STREAM_SERVER_ERROR",
                    kind = ApiErrorKind.STREAM_SERVER_ERROR,
                    retryable = false,
                )
            }
        }
    }

    private fun parsePayloadObject(raw: String): JsonObject {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return JsonObject(emptyMap())
        val element = runCatching { JsonConfig.instance.parseToJsonElement(trimmed) }.getOrElse {
            throw ApiError(
                detail = "服务响应异常：流式数据格式不正确，请稍后重试。",
                statusCode = 200,
                code = "STREAM_PARSE_ERROR",
                retryable = false,
                cause = it,
            )
        }
        return element as? JsonObject ?: throw ApiError(
            detail = "服务响应异常：流式数据不是合法 JSON 对象。",
            statusCode = 200,
            code = "STREAM_PARSE_ERROR",
            retryable = false,
        )
    }

    private fun normalizedBaseUrl(): String = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    private fun JsonObject.intOrNull(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull ?: stringOrNull(key)?.toIntOrNull()
}
