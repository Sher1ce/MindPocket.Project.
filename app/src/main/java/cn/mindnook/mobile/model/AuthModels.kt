package cn.mindnook.mobile.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 认证与个人 LLM 配置模型，1:1 翻译自 `frontend/src/api/types/auth.ts` 与 `common.ts`。
 *
 * 隐私铁律：服务端仅返回掩码后的 `api_key_masked`，客户端永不回显明文 Key。
 */
@Serializable
enum class UserRole {
    @SerialName("admin") ADMIN,
    @SerialName("member") MEMBER,
}

@Serializable
data class AuthUser(
    @SerialName("user_id") val userId: String,
    @SerialName("username") val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("role") val role: UserRole = UserRole.MEMBER,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("last_login_at") val lastLoginAt: String? = null,
)

@Serializable
data class AuthQuota(
    @SerialName("daily_chat_used") val dailyChatUsed: Int = 0,
    @SerialName("daily_chat_limit") val dailyChatLimit: Int? = null,
    @SerialName("daily_web_used") val dailyWebUsed: Int = 0,
    @SerialName("daily_web_limit") val dailyWebLimit: Int? = null,
)

@Serializable
data class AuthStatus(
    @SerialName("auth_enabled") val authEnabled: Boolean = true,
    @SerialName("authenticated") val authenticated: Boolean = false,
    @SerialName("user") val user: AuthUser? = null,
    @SerialName("quota") val quota: AuthQuota? = null,
)

@Serializable
data class AuthLoginRequest(
    @SerialName("username") val username: String,
    @SerialName("password") val password: String,
)

@Serializable
data class AuthRegisterRequest(
    @SerialName("username") val username: String,
    @SerialName("password") val password: String,
    @SerialName("invite_code") val inviteCode: String,
    @SerialName("display_name") val displayName: String? = null,
)

@Serializable
data class AuthProfileUpdateRequest(
    @SerialName("username") val username: String? = null,
    @SerialName("display_name") val displayName: String? = null,
)

@Serializable
data class OkResponse(
    @SerialName("ok") val ok: Boolean = true,
)

@Serializable
enum class LLMEffectiveSource {
    @SerialName("personal") PERSONAL,
    @SerialName("shared") SHARED,
    @SerialName("none") NONE,
}

/** 个人 LLM 配置（服务端仅返回脱敏后的 `api_key_masked`，绝不回显明文 Key）。 */
@Serializable
data class UserLLMConfig(
    @SerialName("effective_source") val effectiveSource: LLMEffectiveSource = LLMEffectiveSource.NONE,
    @SerialName("tavily_effective_source") val tavilyEffectiveSource: LLMEffectiveSource = LLMEffectiveSource.NONE,
    @SerialName("allow_shared_llm_fallback") val allowSharedLlmFallback: Boolean = false,
    @SerialName("configured") val configured: Boolean = false,
    @SerialName("api_key_masked") val apiKeyMasked: String = "",
    @SerialName("base_url") val baseUrl: String = "",
    @SerialName("model") val model: String = "",
    @SerialName("fast_model") val fastModel: String = "",
    @SerialName("vision_enabled") val visionEnabled: Boolean = false,
    @SerialName("vision_model") val visionModel: String = "",
    @SerialName("tavily_configured") val tavilyConfigured: Boolean = false,
    @SerialName("tavily_key_masked") val tavilyKeyMasked: String = "",
)

/** 更新个人 LLM 配置请求体；仅在用户输入新 Key 时传递 `api_key`。 */
@Serializable
data class UserLLMConfigUpdate(
    @SerialName("api_key") val apiKey: String? = null,
    @SerialName("clear_api_key") val clearApiKey: Boolean? = null,
    @SerialName("base_url") val baseUrl: String? = null,
    @SerialName("model") val model: String? = null,
    @SerialName("fast_model") val fastModel: String? = null,
    @SerialName("vision_model") val visionModel: String? = null,
    @SerialName("vision_enabled") val visionEnabled: Boolean? = null,
    @SerialName("tavily_api_key") val tavilyApiKey: String? = null,
    @SerialName("clear_tavily_key") val clearTavilyKey: Boolean? = null,
)

@Serializable
enum class AvailableModelsSource {
    @SerialName("key_probe") KEY_PROBE,
    @SerialName("fallback") FALLBACK,
    @SerialName("unconfigured") UNCONFIGURED,
}

@Serializable
data class AvailableModelsOut(
    @SerialName("models") val models: List<String> = emptyList(),
    @SerialName("current_model") val currentModel: String = "",
    @SerialName("base_url") val baseUrl: String = "",
    @SerialName("source") val source: AvailableModelsSource = AvailableModelsSource.UNCONFIGURED,
)
