package cn.mindnook.mobile.data.network

import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.RuntimeConfigSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * OpenAI 兼容直连调用参数。
 *
 * 覆盖 [toString]，严禁在日志或异常栈中输出明文 [apiKey]。
 */
data class DirectLlmConfig(
    val baseUrl: String = AppConfig.DEFAULT_DIRECT_BASE_URL,
    val apiKey: String = "",
    val model: String = AppConfig.DEFAULT_DIRECT_MODEL,
    val temperature: Double? = null,
) {
    val maskedApiKey: String
        get() = AppConfig.maskApiKey(apiKey)

    override fun toString(): String =
        "DirectLlmConfig(" +
            "baseUrl=$baseUrl, " +
            "apiKey=${maskedApiKey.ifEmpty { "<empty>" }}, " +
            "model=$model, " +
            "temperature=$temperature" +
            ")"

    companion object {
        fun fromSnapshot(snapshot: RuntimeConfigSnapshot = AppConfig.configFlow.value): DirectLlmConfig =
            DirectLlmConfig(
                baseUrl = snapshot.directBaseUrl,
                apiKey = snapshot.directApiKey,
                model = snapshot.directModel,
            )
    }
}

/**
 * OpenAI Chat Completions 消息项。
 *
 * - 当 [imageDataUrl] 为空或未通过 `data:image/...;base64,...` 安全校验时，序列化为标准纯文本 `"content": "..."`；
 * - 当 [imageDataUrl] 合法时，序列化为 OpenAI Vision 多模态 `"content"` 数组；
 * - 覆盖 [toString]，严禁在日志或异常栈中输出完整 Base64 图片数据。
 */
@Serializable
data class DirectLlmMessage(
    @SerialName("role") val role: String,
    @SerialName("content") val content: String,
    val imageDataUrl: String? = null,
) {
    override fun toString(): String =
        "DirectLlmMessage(role=$role, contentLength=${content.length}, hasImage=${!imageDataUrl.isNullOrBlank()})"
}

/** OpenAI 兼容流式事件。 */
sealed interface DirectLlmEvent {
    data class Delta(val text: String) : DirectLlmEvent
    data class Done(val fullText: String) : DirectLlmEvent
    data class Error(val message: String, val code: Int? = null) : DirectLlmEvent
}

/** 直连连通性探测失败异常（错误信息已完成 API Key 脱敏）。 */
class DirectLlmException(
    override val message: String,
    val statusCode: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

@Serializable
private data class DirectWireMessage(
    @SerialName("role") val role: String,
    @SerialName("content") val content: JsonElement,
)

@Serializable
private data class DirectChatCompletionRequest(
    @SerialName("model") val model: String,
    @SerialName("messages") val messages: List<DirectWireMessage>,
    @SerialName("stream") val stream: Boolean,
    @SerialName("max_tokens") val maxTokens: Int? = null,
    @SerialName("temperature") val temperature: Double? = null,
)

/**
 * 轻量级 OpenAI 兼容直连客户端：
 * - 复用 OkHttp 与 `JsonConfig.instance`，零额外依赖；
 * - 支持流式 SSE (`stream: true`) 逐行解析 `choices[0].delta.content` 与 `[DONE]`；
 * - 协程取消时自动 `call.cancel()` 释放连接防泄漏；
 * - 所有错误消息严格脱敏，绝不回显明文 API Key。
 */
class DirectLlmClient(
    baseClient: OkHttpClient = defaultOkHttpClient(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val streamClient: OkHttpClient = baseClient.newBuilder()
        .readTimeout(0, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val probeClient: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    fun streamChat(
        config: RuntimeConfigSnapshot,
        messages: List<DirectLlmMessage>,
    ): Flow<DirectLlmEvent> = streamChat(DirectLlmConfig.fromSnapshot(config), messages)

    fun streamChat(
        config: DirectLlmConfig,
        messages: List<DirectLlmMessage>,
    ): Flow<DirectLlmEvent> = callbackFlow {
        val validationError = validateConfig(config, requireMessages = true, messages = messages)
        if (validationError != null) {
            trySend(DirectLlmEvent.Error(message = validationError, code = null))
            close()
            return@callbackFlow
        }

        val targetUrl = try {
            normalizeChatCompletionsUrl(config.baseUrl)
        } catch (e: IllegalArgumentException) {
            trySend(
                DirectLlmEvent.Error(
                    message = sanitizeErrorText(e.message ?: "接口地址格式不正确，请检查 Base URL。", config.apiKey),
                    code = null,
                ),
            )
            close()
            return@callbackFlow
        }

        val payload = encodeCompletionRequest(
            model = config.model.trim(),
            messages = messages,
            stream = true,
            temperature = config.temperature,
        )

        val request = Request.Builder()
            .url(targetUrl)
            .header("Authorization", "Bearer ${config.apiKey.trim()}")
            .header("Accept", "text/event-stream")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val call = streamClient.newCall(request)
        val worker = launch(ioDispatcher) {
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        val rawError = runCatching { response.body?.string() }.getOrNull()
                        send(
                            DirectLlmEvent.Error(
                                message = formatHttpError(response.code, rawError, config.apiKey),
                                code = response.code,
                            ),
                        )
                        return@use
                    }

                    val body = response.body
                    if (body == null) {
                        send(DirectLlmEvent.Error(message = "模型服务返回空响应体。", code = response.code))
                        return@use
                    }

                    val fullText = StringBuilder()
                    val contentType = response.header("Content-Type").orEmpty().lowercase()
                    if (contentType.contains("application/json") && !contentType.contains("text/event-stream")) {
                        val rawJson = body.string()
                        val content = extractNonStreamContent(rawJson)
                        if (content != null) {
                            if (content.isNotEmpty()) {
                                fullText.append(content)
                                send(DirectLlmEvent.Delta(content))
                            }
                            send(DirectLlmEvent.Done(fullText.toString()))
                        } else {
                            val errDetail = extractErrorDetail(rawJson, config.apiKey)
                                ?: "模型返回了无法解析的响应内容。"
                            send(DirectLlmEvent.Error(message = errDetail, code = response.code))
                        }
                        return@use
                    }

                    val source = body.source()
                    var failed = false
                    while (isActive) {
                        val rawLine = source.readUtf8Line() ?: break
                        val line = rawLine.removeSuffix("\r").trim()
                        if (line.isEmpty() || line.startsWith(":")) continue
                        if (!line.startsWith("data:")) continue

                        val data = line.removePrefix("data:").trim()
                        if (data.isEmpty()) continue
                        if (data == "[DONE]") break

                        val parsed = parseSsePayload(data, config.apiKey)
                        if (parsed.errorMessage != null) {
                            send(DirectLlmEvent.Error(message = parsed.errorMessage, code = parsed.errorCode))
                            failed = true
                            break
                        }
                        val deltaText = parsed.deltaText
                        if (!deltaText.isNullOrEmpty()) {
                            fullText.append(deltaText)
                            send(DirectLlmEvent.Delta(deltaText))
                        }
                    }

                    if (!failed && isActive) {
                        send(DirectLlmEvent.Done(fullText.toString()))
                    }
                }
            } catch (ce: CancellationException) {
                call.cancel()
                throw ce
            } catch (t: Throwable) {
                if (!call.isCanceled() && isActive) {
                    send(
                        DirectLlmEvent.Error(
                            message = formatThrowableError(t, config.apiKey),
                            code = null,
                        ),
                    )
                }
            } finally {
                close()
            }
        }

        awaitClose {
            call.cancel()
            worker.cancel()
        }
    }

    suspend fun testConnection(config: RuntimeConfigSnapshot): Result<String> =
        testConnection(DirectLlmConfig.fromSnapshot(config))

    suspend fun chatOnce(
        config: RuntimeConfigSnapshot,
        messages: List<DirectLlmMessage>,
        maxTokens: Int? = 512,
        temperature: Double? = 0.1,
    ): Result<String> = chatOnce(
        config = DirectLlmConfig.fromSnapshot(config).copy(temperature = temperature),
        messages = messages,
        maxTokens = maxTokens,
    )

    /**
     * 非流式单轮调用（`stream: false`），供异步学习记忆提炼等后台轻量任务使用。
     * 所有错误均做 API Key 脱敏，协程取消时自动取消底层 OkHttp Call。
     */
    suspend fun chatOnce(
        config: DirectLlmConfig,
        messages: List<DirectLlmMessage>,
        maxTokens: Int? = 512,
    ): Result<String> {
        val validationError = validateConfig(config, requireMessages = true, messages = messages)
        if (validationError != null) {
            return Result.failure(DirectLlmException(validationError))
        }

        val targetUrl = try {
            normalizeChatCompletionsUrl(config.baseUrl)
        } catch (e: IllegalArgumentException) {
            val safeMsg = sanitizeErrorText(e.message ?: "接口地址格式不正确，请检查 Base URL。", config.apiKey)
            return Result.failure(DirectLlmException(safeMsg, cause = e))
        }

        val payload = encodeCompletionRequest(
            model = config.model.trim(),
            messages = messages,
            stream = false,
            maxTokens = maxTokens,
            temperature = config.temperature,
        )
        val request = Request.Builder()
            .url(targetUrl)
            .header("Authorization", "Bearer ${config.apiKey.trim()}")
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return withContext(ioDispatcher) {
            suspendCancellableCoroutine { continuation ->
                val call = probeClient.newCall(request)
                continuation.invokeOnCancellation { call.cancel() }
                call.enqueue(
                    object : Callback {
                        override fun onFailure(call: Call, e: IOException) {
                            if (!continuation.isActive) return
                            val msg = formatThrowableError(e, config.apiKey)
                            continuation.resume(Result.failure(DirectLlmException(msg, cause = e)))
                        }

                        override fun onResponse(call: Call, response: Response) {
                            response.use { resp ->
                                if (!continuation.isActive) return
                                val rawBody = runCatching { resp.body?.string() }.getOrNull().orEmpty()
                                if (!resp.isSuccessful) {
                                    val msg = formatHttpError(resp.code, rawBody, config.apiKey)
                                    continuation.resume(
                                        Result.failure(DirectLlmException(msg, statusCode = resp.code)),
                                    )
                                    return
                                }
                                val reply = extractNonStreamContent(rawBody)
                                if (reply == null) {
                                    val errDetail = extractErrorDetail(rawBody, config.apiKey)
                                        ?: "服务端返回非标准 OpenAI 响应，请检查接口地址是否正确。"
                                    continuation.resume(
                                        Result.failure(DirectLlmException(errDetail, statusCode = resp.code)),
                                    )
                                    return
                                }
                                continuation.resume(Result.success(reply))
                            }
                        }
                    },
                )
            }
        }
    }

    /**
     * 发送最小非流式请求验证连通性与鉴权，供设置页「测试连接」按钮使用。
     * 任何失败均返回清晰的中文提示，绝不泄漏 [DirectLlmConfig.apiKey]。
     */
    suspend fun testConnection(config: DirectLlmConfig): Result<String> {
        val validationError = validateConfig(config, requireMessages = false)
        if (validationError != null) {
            return Result.failure(DirectLlmException(validationError))
        }

        val targetUrl = try {
            normalizeChatCompletionsUrl(config.baseUrl)
        } catch (e: IllegalArgumentException) {
            val safeMsg = sanitizeErrorText(e.message ?: "接口地址格式不正确，请检查 Base URL。", config.apiKey)
            return Result.failure(DirectLlmException(safeMsg, cause = e))
        }

        val payload = encodeCompletionRequest(
            model = config.model.trim(),
            messages = listOf(DirectLlmMessage(role = "user", content = "ping")),
            stream = false,
            maxTokens = 8,
        )
        val request = Request.Builder()
            .url(targetUrl)
            .header("Authorization", "Bearer ${config.apiKey.trim()}")
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return withContext(ioDispatcher) {
            suspendCancellableCoroutine { continuation ->
                val call = probeClient.newCall(request)
                continuation.invokeOnCancellation { call.cancel() }
                call.enqueue(
                    object : Callback {
                        override fun onFailure(call: Call, e: IOException) {
                            if (!continuation.isActive) return
                            val msg = formatThrowableError(e, config.apiKey)
                            continuation.resume(Result.failure(DirectLlmException(msg, cause = e)))
                        }

                        override fun onResponse(call: Call, response: Response) {
                            response.use { resp ->
                                if (!continuation.isActive) return
                                val rawBody = runCatching { resp.body?.string() }.getOrNull().orEmpty()
                                if (!resp.isSuccessful) {
                                    val msg = formatHttpError(resp.code, rawBody, config.apiKey)
                                    continuation.resume(
                                        Result.failure(DirectLlmException(msg, statusCode = resp.code)),
                                    )
                                    return
                                }
                                val reply = extractNonStreamContent(rawBody)
                                val respondedModel = extractModelName(rawBody) ?: config.model.trim()
                                if (reply == null) {
                                    val errDetail = extractErrorDetail(rawBody, config.apiKey)
                                    if (errDetail != null) {
                                        continuation.resume(
                                            Result.failure(DirectLlmException(errDetail, statusCode = resp.code)),
                                        )
                                        return
                                    }
                                    continuation.resume(
                                        Result.failure(
                                            DirectLlmException(
                                                "服务端返回非标准 OpenAI 响应，请检查接口地址是否正确。",
                                                statusCode = resp.code,
                                            ),
                                        ),
                                    )
                                    return
                                }
                                continuation.resume(Result.success("连接成功 · 模型：$respondedModel"))
                            }
                        }
                    },
                )
            }
        }
    }

    private data class ParsedSseChunk(
        val deltaText: String? = null,
        val errorMessage: String? = null,
        val errorCode: Int? = null,
    )

    private fun parseSsePayload(rawJson: String, apiKey: String): ParsedSseChunk {
        val element = runCatching { JsonConfig.instance.parseToJsonElement(rawJson) }.getOrNull()
            as? JsonObject ?: return ParsedSseChunk()

        val errorObj = element["error"] as? JsonObject
        if (errorObj != null) {
            val detail = (errorObj["message"] as? JsonPrimitive)?.contentOrNull?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: "模型流式返回错误，请稍后重试。"
            val code = (errorObj["code"] as? JsonPrimitive)?.intOrNull
            return ParsedSseChunk(
                errorMessage = sanitizeErrorText(detail, apiKey),
                errorCode = code,
            )
        }

        val choices = element["choices"] as? JsonArray ?: return ParsedSseChunk()
        val firstChoice = choices.firstOrNull() as? JsonObject ?: return ParsedSseChunk()
        val delta = firstChoice["delta"] as? JsonObject
        val content = (delta?.get("content") as? JsonPrimitive)?.contentOrNull
            ?: ((firstChoice["message"] as? JsonObject)?.get("content") as? JsonPrimitive)?.contentOrNull
        return ParsedSseChunk(deltaText = content)
    }

    private fun extractNonStreamContent(rawJson: String): String? {
        val root = runCatching { JsonConfig.instance.parseToJsonElement(rawJson) }.getOrNull()
            as? JsonObject ?: return null
        val choices = root["choices"] as? JsonArray ?: return null
        val firstChoice = choices.firstOrNull() as? JsonObject ?: return null
        val message = firstChoice["message"] as? JsonObject
        val content = (message?.get("content") as? JsonPrimitive)?.contentOrNull
        if (content != null) return content
        val text = (firstChoice["text"] as? JsonPrimitive)?.contentOrNull
        return text
    }

    private fun extractModelName(rawJson: String): String? {
        val root = runCatching { JsonConfig.instance.parseToJsonElement(rawJson) }.getOrNull()
            as? JsonObject ?: return null
        return (root["model"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun extractErrorDetail(rawBody: String?, apiKey: String): String? {
        val trimmed = rawBody?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val root = runCatching { JsonConfig.instance.parseToJsonElement(trimmed) }.getOrNull() as? JsonObject
        val rawDetail = when {
            root == null -> trimmed.take(200)
            root["error"] is JsonObject -> {
                val errObj = root["error"] as JsonObject
                (errObj["message"] as? JsonPrimitive)?.contentOrNull
                    ?: (errObj["detail"] as? JsonPrimitive)?.contentOrNull
            }
            root["error"] is JsonPrimitive -> (root["error"] as JsonPrimitive).contentOrNull
            root["detail"] is JsonPrimitive -> (root["detail"] as JsonPrimitive).contentOrNull
            root["message"] is JsonPrimitive -> (root["message"] as JsonPrimitive).contentOrNull
            else -> null
        }?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return sanitizeErrorText(rawDetail, apiKey)
    }

    private fun formatHttpError(statusCode: Int, rawBody: String?, apiKey: String): String {
        val detail = extractErrorDetail(rawBody, apiKey)
        val prefix = when (statusCode) {
            400 -> "请求参数错误 (400)"
            401 -> "API Key 无效或未授权 (401)"
            403 -> "访问被拒绝或模型无权限 (403)"
            404 -> "接口地址或模型不存在 (404)"
            429 -> "请求过于频繁或额度不足 (429)"
            in 500..599 -> "模型服务端异常 ($statusCode)"
            else -> "模型请求失败 ($statusCode)"
        }
        return if (detail.isNullOrBlank()) prefix else "$prefix：$detail"
    }

    private fun formatThrowableError(throwable: Throwable, apiKey: String): String {
        val base = when (throwable) {
            is SocketTimeoutException -> "连接或响应超时，请检查网络或模型服务状态。"
            is UnknownHostException -> "无法解析服务器域名，请检查 Base URL 或网络连接。"
            is IOException -> "网络连接失败，请检查 Base URL 与网络状态。"
            else -> throwable.message?.takeIf { it.isNotBlank() } ?: "直连调用失败，请稍后重试。"
        }
        return sanitizeErrorText(base, apiKey)
    }

    private fun encodeCompletionRequest(
        model: String,
        messages: List<DirectLlmMessage>,
        stream: Boolean,
        maxTokens: Int? = null,
        temperature: Double? = null,
    ): String = JsonConfig.instance.encodeToString(
        DirectChatCompletionRequest(
            model = model,
            messages = messages.map { it.toWireMessage() },
            stream = stream,
            maxTokens = maxTokens,
            temperature = temperature,
        ),
    )

    private fun DirectLlmMessage.toWireMessage(): DirectWireMessage {
        val safeImageUrl = sanitizeImageDataUrl(imageDataUrl)
        if (safeImageUrl == null) {
            return DirectWireMessage(
                role = role,
                content = JsonPrimitive(content),
            )
        }
        val parts = buildJsonArray {
            addJsonObject {
                put("type", "text")
                put("text", content)
            }
            addJsonObject {
                put("type", "image_url")
                putJsonObject("image_url") {
                    put("url", safeImageUrl)
                }
            }
        }
        return DirectWireMessage(
            role = role,
            content = parts,
        )
    }

    private fun validateConfig(
        config: DirectLlmConfig,
        requireMessages: Boolean,
        messages: List<DirectLlmMessage> = emptyList(),
    ): String? {
        if (config.apiKey.isBlank()) return "请先填写 API Key。"
        if (config.model.isBlank()) return "请先填写模型名称。"
        if (requireMessages && messages.isEmpty()) return "对话消息不能为空。"
        return null
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val CHAT_COMPLETIONS_SUFFIX = "/chat/completions"
        private val SAFE_IMAGE_DATA_URL_REGEX =
            Regex("""^data:image/[a-z0-9][a-z0-9.+-]*;base64,[A-Za-z0-9+/=]+$""", RegexOption.IGNORE_CASE)
        private val DATA_IMAGE_BASE64_SCRUB_REGEX =
            Regex("""data:image/[a-z0-9.+-]+;base64,[A-Za-z0-9+/=]+""", RegexOption.IGNORE_CASE)
        private val VISION_UNSUPPORTED_KEYWORDS = listOf(
            "image_url",
            "image",
            "vision",
            "multimodal",
            "multi-modal",
            "不支持图片",
            "不支持图像",
            "不支持视觉",
            "不支持多模态",
            "非视觉",
            "untagged enum",
            "expected a string",
            "must be a string",
        )

        /** 默认单例，便于 UI 层轻量复用连接池。 */
        val default: DirectLlmClient by lazy { DirectLlmClient() }

        /**
         * 校验并规范化图片 Data URL，仅放行安全前缀 `data:image/...;base64,...` 且包含有效 Base64 载荷的字符串；
         * 非法前缀（如 `http://`、`file://`、`data:text/html;...` 或空载荷）一律返回 `null` 安全忽略。
         */
        fun sanitizeImageDataUrl(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val compact = raw.trim().replace("\r", "").replace("\n", "")
            return compact.takeIf { SAFE_IMAGE_DATA_URL_REGEX.matches(it) }
        }

        /** 对错误文本同时脱敏明文 API Key 与任何回显的 Base64 图片载荷。 */
        fun sanitizeErrorText(text: String, apiKey: String): String {
            val withoutKey = AppConfig.redactApiKey(text, apiKey)
            return DATA_IMAGE_BASE64_SCRUB_REGEX.replace(withoutKey, "data:image/[REDACTED]")
        }

        /** 判断直连报错是否源于当前模型不支持多模态图片输入。 */
        fun isUnsupportedImageError(statusCode: Int?, errorMessage: String): Boolean {
            if (statusCode != null && statusCode !in setOf(400, 415, 422)) return false
            val lower = errorMessage.lowercase()
            return VISION_UNSUPPORTED_KEYWORDS.any { lower.contains(it) }
        }

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        /**
         * 将用户输入的 Base URL 归一化为完整的 OpenAI `chat/completions` 接口地址：
         * - `https://api.deepseek.com` -> `https://api.deepseek.com/v1/chat/completions`
         * - `https://api.deepseek.com/v1` -> `https://api.deepseek.com/v1/chat/completions`
         * - `https://api.deepseek.com/v1/` -> `https://api.deepseek.com/v1/chat/completions`
         * - `https://api.deepseek.com/v1/chat/completions` -> 原样保留
         * - `https://open.bigmodel.cn/api/paas/v4` -> `https://open.bigmodel.cn/api/paas/v4/chat/completions`
         */
        fun normalizeChatCompletionsUrl(rawBaseUrl: String): String {
            val trimmed = rawBaseUrl.trim()
            val candidate = if (trimmed.isEmpty()) AppConfig.DEFAULT_DIRECT_BASE_URL else trimmed
            val withScheme = when {
                candidate.startsWith("http://", ignoreCase = true) ||
                    candidate.startsWith("https://", ignoreCase = true) -> candidate
                candidate.startsWith("localhost", ignoreCase = true) ||
                    candidate.startsWith("127.") ||
                    candidate.startsWith("10.") ||
                    candidate.startsWith("192.168.") -> "http://$candidate"
                else -> "https://$candidate"
            }.trimEnd('/')

            val uri = try {
                URI(withScheme)
            } catch (e: Exception) {
                throw IllegalArgumentException("接口地址格式不正确，请检查 Base URL。", e)
            }
            if (uri.host.isNullOrBlank()) {
                throw IllegalArgumentException("接口地址缺少有效主机名，请检查 Base URL。")
            }

            if (withScheme.endsWith(CHAT_COMPLETIONS_SUFFIX, ignoreCase = true)) {
                return withScheme
            }

            val path = uri.rawPath.orEmpty().trimEnd('/')
            return if (path.isEmpty()) {
                "$withScheme/v1$CHAT_COMPLETIONS_SUFFIX"
            } else {
                "$withScheme$CHAT_COMPLETIONS_SUFFIX"
            }
        }
    }
}
