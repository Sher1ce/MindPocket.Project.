package cn.mindnook.mobile.data.network

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * 统一错误语义分类，严格对齐 `docs/project-brain/API_CONTRACTS.md` §1.2。
 */
enum class ApiErrorKind {
    NETWORK,
    UNAUTHORIZED_401,
    NOT_FOUND_404,
    CONFLICT_409,
    VALIDATION_422,
    BAD_GATEWAY_502,
    SERVICE_UNAVAILABLE_503,
    GATEWAY_TIMEOUT_504,
    STREAM_UNSUPPORTED,
    STREAM_SERVER_ERROR,
    STREAM_TURN_MISMATCH,
    UNKNOWN,
}

/**
 * MindNook 统一网络与业务异常。
 *
 * 铁律：绝不把后端报错吞成空数据；调用方必须区分 Empty 与 Error 并提供重试能力。
 */
class ApiError(
    val detail: String,
    val statusCode: Int,
    val code: String? = null,
    val kind: ApiErrorKind = ApiErrorParser.kindForStatus(statusCode, code),
    val retryable: Boolean = ApiErrorParser.isRetryable(statusCode, code),
    val rawPayload: JsonElement? = null,
    cause: Throwable? = null,
) : Exception(detail, cause)

/**
 * 空数据语义细分：严格区分「未建档」「无资料」与「暂无记录」。
 */
enum class EmptyReason {
    NOT_ONBOARDED,
    NO_MATERIALS,
    NO_ITEMS,
}

/**
 * 面向 Repository / ViewModel 的 4 态统一封装：
 * 加载中 / 正常数据 / 空数据（未建档 vs 无资料） / 网络或业务报错（带重试）。
 */
sealed interface DataResult<out T> {
    data object Loading : DataResult<Nothing>
    data class Success<T>(val data: T) : DataResult<T>
    data class Empty(
        val reason: EmptyReason,
        val message: String,
    ) : DataResult<Nothing>
    data class Error(val error: ApiError) : DataResult<Nothing>
}

/**
 * 统一错误解析器：
 * 同时兼容 FastAPI 旧接口 `{"detail": "中文说明"}` 与新接口 `{"detail": {"code": "...", "message": "..."}}`，
 * 并按 404 / 409 / 422 / 502 / 503 / 504 赋予明确中文语义，避免静默吞错。
 */
object ApiErrorParser {

    fun parse(statusCode: Int, responseBody: String?): ApiError {
        var detail: String? = null
        var code: String? = null
        var payload: JsonElement? = null

        val trimmed = responseBody?.trim().orEmpty()
        if (trimmed.isNotEmpty()) {
            runCatching { JsonConfig.instance.parseToJsonElement(trimmed) }.onSuccess { root ->
                payload = root
                if (root is JsonObject) {
                    when (val rawDetail = root["detail"]) {
                        is JsonPrimitive -> {
                            val text = rawDetail.contentOrNull?.trim()
                            if (!text.isNullOrEmpty()) detail = text
                        }
                        is JsonObject -> {
                            payload = rawDetail
                            val rawCode = (rawDetail["code"] as? JsonPrimitive)?.contentOrNull?.trim()
                            val rawMessage = (rawDetail["message"] as? JsonPrimitive)?.contentOrNull?.trim()
                            if (!rawCode.isNullOrEmpty()) code = rawCode
                            if (!rawMessage.isNullOrEmpty()) detail = rawMessage
                        }
                        else -> Unit
                    }
                    if (detail == null) {
                        val fallbackMessage = (root["message"] as? JsonPrimitive)?.contentOrNull?.trim()
                        if (!fallbackMessage.isNullOrEmpty()) detail = fallbackMessage
                    }
                }
            }
        }

        val resolvedDetail = detail
            ?: messageForCode(code)
            ?: defaultMessageForStatus(statusCode)

        return ApiError(
            detail = resolvedDetail,
            statusCode = statusCode,
            code = code,
            kind = kindForStatus(statusCode, code),
            retryable = isRetryable(statusCode, code),
            rawPayload = payload,
        )
    }

    fun fromThrowable(throwable: Throwable): ApiError {
        if (throwable is ApiError) return throwable
        return when (throwable) {
            is SocketTimeoutException -> ApiError(
                detail = "请求超时，请检查网络或稍后重试。",
                statusCode = 504,
                code = "NETWORK_TIMEOUT",
                kind = ApiErrorKind.GATEWAY_TIMEOUT_504,
                retryable = true,
                cause = throwable,
            )
            is IOException -> ApiError(
                detail = "无法连接后端，请检查网络或服务是否已启动。",
                statusCode = 0,
                code = "NETWORK_ERROR",
                kind = ApiErrorKind.NETWORK,
                retryable = true,
                cause = throwable,
            )
            else -> ApiError(
                detail = throwable.message?.takeIf { it.isNotBlank() } ?: "发生未知异常，请稍后重试。",
                statusCode = -1,
                kind = ApiErrorKind.UNKNOWN,
                retryable = false,
                cause = throwable,
            )
        }
    }

    fun kindForStatus(statusCode: Int, code: String? = null): ApiErrorKind {
        when (code) {
            "STREAM_UNSUPPORTED" -> return ApiErrorKind.STREAM_UNSUPPORTED
            "STREAM_SERVER_ERROR" -> return ApiErrorKind.STREAM_SERVER_ERROR
            "STREAM_TURN_MISMATCH" -> return ApiErrorKind.STREAM_TURN_MISMATCH
        }
        return when (statusCode) {
            0 -> ApiErrorKind.NETWORK
            401 -> ApiErrorKind.UNAUTHORIZED_401
            404 -> ApiErrorKind.NOT_FOUND_404
            409 -> ApiErrorKind.CONFLICT_409
            422 -> ApiErrorKind.VALIDATION_422
            502 -> ApiErrorKind.BAD_GATEWAY_502
            503 -> ApiErrorKind.SERVICE_UNAVAILABLE_503
            504 -> ApiErrorKind.GATEWAY_TIMEOUT_504
            else -> ApiErrorKind.UNKNOWN
        }
    }

    fun isRetryable(statusCode: Int, code: String? = null): Boolean {
        if (code == "STREAM_SERVER_ERROR" || code == "STREAM_TURN_MISMATCH" || code == "STREAM_UNSUPPORTED") {
            return false
        }
        return statusCode == 0 || statusCode == 502 || statusCode == 503 || statusCode == 504
    }

    private fun messageForCode(code: String?): String? = when (code) {
        "GENERATION_CONFLICT" -> "课时生成状态已更新，请查看最新状态。"
        "LESSON_NOT_READY" -> "本节讲义尚未生成就绪，请等待生成完成。"
        "IDEMPOTENCY_CONFLICT" -> "重复提交的参数与之前不一致，请刷新后重试。"
        "BUDGET_EXCEEDED" -> "已超出今日计划预算上限，请调整预算后重试。"
        "INVALID_TOKEN" -> "任务令牌已失效（可能已跨日），请刷新今日计划。"
        "EXAM_ALREADY_ACTIVE" -> "当前已有进行中的考试，请先完成或交卷。"
        "LLMNotConfigured" -> "尚未配置个人大模型 API Key，请先前往设置完成配置。"
        else -> code?.let { "请求失败（$it）" }
    }

    private fun defaultMessageForStatus(statusCode: Int): String = when (statusCode) {
        401 -> "登录状态已失效，请重新登录。"
        404 -> "未找到对应记录，或该功能开关当前未开启。"
        409 -> "当前状态发生冲突（可能正在生成中、版本已更新或存在操作锁），请刷新后重试。"
        422 -> "请求参数或前置条件不满足，请检查输入内容后重试。"
        502 -> "模型输出校验未通过或服务网关异常（未保存），请重试。"
        503 -> "大模型尚未配置或外部服务繁忙，请检查设置或稍后重试。"
        504 -> "文档解析或模型处理超时，请稍后重试。"
        else -> "请求失败（$statusCode），请稍后重试。"
    }
}
