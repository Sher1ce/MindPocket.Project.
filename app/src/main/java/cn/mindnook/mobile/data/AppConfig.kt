package cn.mindnook.mobile.data

import android.content.Context
import android.content.SharedPreferences
import cn.mindnook.mobile.BuildConfig
import cn.mindnook.mobile.data.network.JsonConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.util.concurrent.CopyOnWriteArraySet

/**
 * 运行期连接模式：
 * - [MOCK]：离线本地演示模式（默认，开箱可用）；
 * - [DIRECT_LLM]：直连 OpenAI 兼容大模型 API（本地输入 Key，不依赖自建后端）；
 * - [BACKEND]：连接真实 MindNook FastAPI 后端。
 */
@Serializable
enum class ConnectionMode {
    MOCK,
    DIRECT_LLM,
    BACKEND,
}

/**
 * 手机端动态联调与三模切换配置快照（可持久化存储，重启不丢失）。
 *
 * - [baseUrl]：默认生产地址 `https://mindnook.cn/api/`，支持手机设置页随时改为局域网地址并即时生效；
 * - [useRealBackend]：向后兼容字段，同步反映 `connectionMode == ConnectionMode.BACKEND`；
 * - [useMockCommunity]：资料社区默认保留高质量本地假数据，待后端补充社区接口后再切真；
 * - [connectionMode]：三模切换开关，默认 [ConnectionMode.MOCK] 确保首次启动开箱可用；
 * - [directBaseUrl] / [directApiKey] / [directModel]：OpenAI 兼容直连参数，纯用户本地输入保存，绝不硬编码任何真实 Key。
 */
@Serializable
data class RuntimeConfigSnapshot(
    val baseUrl: String = AppConfig.RELEASE_BASE_URL,
    val useRealBackend: Boolean = false,
    val useMockCommunity: Boolean = true,
    val connectionMode: ConnectionMode = ConnectionMode.MOCK,
    val directBaseUrl: String = AppConfig.DEFAULT_DIRECT_BASE_URL,
    val directApiKey: String = "",
    val directModel: String = AppConfig.DEFAULT_DIRECT_MODEL,
) {
    /** 脱敏展示直连 API Key（永不暴露完整明文）。 */
    val maskedApiKey: String
        get() = AppConfig.maskApiKey(directApiKey)

    /** 兼容旧版快照 JSON（仅含 `useRealBackend`、不含 `connectionMode`）并归一化字段。 */
    fun reconciled(): RuntimeConfigSnapshot {
        val resolvedMode = when {
            connectionMode == ConnectionMode.BACKEND -> ConnectionMode.BACKEND
            useRealBackend && connectionMode == ConnectionMode.MOCK -> ConnectionMode.BACKEND
            else -> connectionMode
        }
        val resolvedUseReal = resolvedMode == ConnectionMode.BACKEND
        return copy(
            baseUrl = if (baseUrl.isBlank()) AppConfig.RELEASE_BASE_URL else AppConfig.normalizeBaseUrl(baseUrl),
            useRealBackend = resolvedUseReal,
            connectionMode = resolvedMode,
            directBaseUrl = directBaseUrl.trim().ifEmpty { AppConfig.DEFAULT_DIRECT_BASE_URL },
            directApiKey = directApiKey.trim(),
            directModel = directModel.trim().ifEmpty { AppConfig.DEFAULT_DIRECT_MODEL },
        )
    }

    /** 禁止在日志、异常信息或调试打印中输出明文 [directApiKey]。 */
    override fun toString(): String =
        "RuntimeConfigSnapshot(" +
            "baseUrl=$baseUrl, " +
            "useRealBackend=$useRealBackend, " +
            "useMockCommunity=$useMockCommunity, " +
            "connectionMode=$connectionMode, " +
            "directBaseUrl=$directBaseUrl, " +
            "directApiKey=${maskedApiKey.ifEmpty { "<empty>" }}, " +
            "directModel=$directModel" +
            ")"
}

interface ConfigStorage {
    fun load(): RuntimeConfigSnapshot?
    fun save(snapshot: RuntimeConfigSnapshot)
    fun clear()
}

class SharedPreferencesConfigStorage(
    context: Context,
    prefsName: String = "mindnook_runtime_config",
) : ConfigStorage {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    override fun load(): RuntimeConfigSnapshot? {
        val raw = prefs.getString(KEY_CONFIG, null) ?: return null
        return runCatching {
            JsonConfig.instance.decodeFromString<RuntimeConfigSnapshot>(raw).reconciled()
        }.getOrNull()
    }

    override fun save(snapshot: RuntimeConfigSnapshot) {
        val encoded = JsonConfig.instance.encodeToString(snapshot)
        prefs.edit().putString(KEY_CONFIG, encoded).apply()
    }

    override fun clear() {
        prefs.edit().remove(KEY_CONFIG).apply()
    }

    private companion object {
        const val KEY_CONFIG = "runtime_config_json"
    }
}

class InMemoryConfigStorage(
    private var snapshot: RuntimeConfigSnapshot? = null,
) : ConfigStorage {
    override fun load(): RuntimeConfigSnapshot? = snapshot
    override fun save(snapshot: RuntimeConfigSnapshot) {
        this.snapshot = snapshot
    }
    override fun clear() {
        snapshot = null
    }
}

/**
 * 全局动态联调与三模切换配置中心：
 * - 向下兼容旧版 `USE_MOCK_DATA`、`useRealBackend`、`debugBaseUrlOverride` 与 `MockScenario`；
 * - 支持在手机端动态修改 `connectionMode` / `baseUrl` / `directBaseUrl` / `directApiKey` / `directModel` / `useMockCommunity` 并持久化；
 * - 变更时自动广播重建网络客户端，严禁在日志或 `toString` 中打印明文 API Key。
 */
object AppConfig {
    const val DEBUG_LAN_BASE_URL: String = "http://192.168.1.100:8000/api/"
    const val RELEASE_BASE_URL: String = "https://mindnook.cn/api/"
    const val DEFAULT_DIRECT_BASE_URL: String = "https://api.openai.com/v1"
    const val DEFAULT_DIRECT_MODEL: String = "gpt-4o-mini"

    private val BEARER_TOKEN_REGEX = Regex("""(?i)\bBearer\s+\S+""")

    @Volatile
    private var storage: ConfigStorage = InMemoryConfigStorage()

    @Volatile
    private var baseUrlManuallyOverridden: Boolean = false

    private val _configFlow = MutableStateFlow(RuntimeConfigSnapshot())
    val configFlow: StateFlow<RuntimeConfigSnapshot> = _configFlow.asStateFlow()

    private val listeners = CopyOnWriteArraySet<(RuntimeConfigSnapshot) -> Unit>()

    /** 当前生效的后端基准地址（自动补齐末尾 `/`）。 */
    val baseUrl: String get() = _configFlow.value.baseUrl

    /** 当前连接模式（默认 [ConnectionMode.MOCK]，开箱可用）。 */
    val connectionMode: ConnectionMode get() = _configFlow.value.connectionMode

    /** 核心模块（登录、LLM 配置、SSE 对话、资料上传、画像与课程）是否走真实后端。 */
    val useRealBackend: Boolean get() = _configFlow.value.connectionMode == ConnectionMode.BACKEND

    /** 资料社区模块是否继续使用本地高质量假数据（默认 true）。 */
    val useMockCommunity: Boolean get() = _configFlow.value.useMockCommunity

    /** 向下兼容既有 UI 读取：当核心模块未切真时返回 `true`。 */
    val USE_MOCK_DATA: Boolean get() = !useRealBackend

    /** OpenAI 兼容直连 Base URL。 */
    val directBaseUrl: String get() = _configFlow.value.directBaseUrl

    /** OpenAI 兼容直连 API Key（纯本地输入保存，严禁日志明文打印）。 */
    val directApiKey: String get() = _configFlow.value.directApiKey

    /** OpenAI 兼容直连默认模型名。 */
    val directModel: String get() = _configFlow.value.directModel

    /** 脱敏显示的直连 API Key。 */
    val maskedApiKey: String get() = _configFlow.value.maskedApiKey

    /** 是否已配置直连 API Key。 */
    val hasDirectApiKey: Boolean get() = _configFlow.value.directApiKey.isNotBlank()

    /** 允许在 debug 联调期临时覆写局域网地址（同步更新 [baseUrl]）。 */
    @Volatile
    var debugBaseUrlOverride: String? = null
        set(value) {
            field = value
            if (!value.isNullOrBlank()) {
                updateConfig(baseUrl = value)
            }
        }

    /**
     * Mock 模式下的 4 态场景开关，便于窗口 B 在开发期一键验证：
     * 加载中 / 正常数据 / 空数据（未建档 vs 无资料） / 网络报错重试。
     */
    enum class MockScenario {
        NORMAL,
        LOADING,
        EMPTY_NOT_ONBOARDED,
        EMPTY_NO_MATERIALS,
        NETWORK_ERROR,
    }

    @Volatile
    var mockScenario: MockScenario = MockScenario.NORMAL

    /** Mock 模式下模拟的网络耗时（毫秒）；单元测试中可置为 0。 */
    @Volatile
    var mockLatencyMs: Long = 180L

    /** 在 Application / MainActivity 启动时调用一次，恢复上次持久化的联调配置。 */
    fun init(context: Context) {
        init(SharedPreferencesConfigStorage(context))
    }

    fun init(configStorage: ConfigStorage) {
        storage = configStorage
        val loaded = configStorage.load()
        baseUrlManuallyOverridden = loaded != null &&
            loaded.baseUrl.isNotBlank() &&
            normalizeBaseUrl(loaded.baseUrl) != RELEASE_BASE_URL
        val restored = loaded?.reconciled() ?: RuntimeConfigSnapshot()
        _configFlow.value = restored
        listeners.forEach { it.invoke(restored) }
    }

    /**
     * 动态更新联调与三模配置并立即持久化，同时通知网络层重建客户端。
     *
     * 向后兼容规则：
     * - 显式传入 [connectionMode] 时，自动同步 `useRealBackend = (connectionMode == BACKEND)`；
     * - 仅传入旧参数 [useRealBackend] 时，自动联动 [connectionMode]（`true -> BACKEND`，`false -> MOCK` 当且仅当原模式为 `BACKEND`）。
     */
    fun updateConfig(
        baseUrl: String? = null,
        useRealBackend: Boolean? = null,
        useMockCommunity: Boolean? = null,
        connectionMode: ConnectionMode? = null,
        directBaseUrl: String? = null,
        directApiKey: String? = null,
        directModel: String? = null,
    ): RuntimeConfigSnapshot {
        val current = _configFlow.value
        val resolvedMode = when {
            connectionMode != null -> connectionMode
            useRealBackend == true -> ConnectionMode.BACKEND
            useRealBackend == false -> if (current.connectionMode == ConnectionMode.BACKEND) ConnectionMode.MOCK else current.connectionMode
            else -> current.connectionMode
        }
        val resolvedUseReal = resolvedMode == ConnectionMode.BACKEND
        val resolvedBaseUrl = if (baseUrl != null) {
            baseUrlManuallyOverridden = baseUrl.isNotBlank()
            normalizeBaseUrl(baseUrl)
        } else {
            current.baseUrl
        }
        val updated = current.copy(
            baseUrl = resolvedBaseUrl,
            useRealBackend = resolvedUseReal,
            useMockCommunity = useMockCommunity ?: current.useMockCommunity,
            connectionMode = resolvedMode,
            directBaseUrl = directBaseUrl?.trim()?.ifEmpty { DEFAULT_DIRECT_BASE_URL } ?: current.directBaseUrl,
            directApiKey = directApiKey?.trim() ?: current.directApiKey,
            directModel = directModel?.trim()?.ifEmpty { DEFAULT_DIRECT_MODEL } ?: current.directModel,
        )
        _configFlow.value = updated
        storage.save(updated)
        listeners.forEach { it.invoke(updated) }
        return updated
    }

    /** 清除本地保存的直连 API Key 并持久化。 */
    fun clearDirectApiKey(): RuntimeConfigSnapshot = updateConfig(directApiKey = "")

    /** 将 API Key 脱敏为便于辨识但不暴露明文的展示串。 */
    fun maskApiKey(rawKey: String): String {
        val trimmed = rawKey.trim()
        return when {
            trimmed.isEmpty() -> ""
            trimmed.length <= 6 -> "****"
            trimmed.length <= 10 -> "${trimmed.take(2)}****${trimmed.takeLast(2)}"
            else -> "${trimmed.take(4)}****${trimmed.takeLast(4)}"
        }
    }

    /** 清理错误文本中可能被服务端回显的明文 Key 或 Bearer Token。 */
    fun redactApiKey(text: String, apiKey: String = directApiKey): String {
        var sanitized = BEARER_TOKEN_REGEX.replace(text, "Bearer [REDACTED]")
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isNotEmpty()) {
            sanitized = sanitized.replace(trimmedKey, "[REDACTED]")
        }
        return sanitized
    }

    fun addConfigListener(listener: (RuntimeConfigSnapshot) -> Unit): () -> Unit {
        listeners.add(listener)
        return { listeners.remove(listener) }
    }

    /**
     * 解析当前生效的后端 Base URL：
     * - 若用户已在运行期手动覆写非空 `baseUrl`，优先使用覆写值；
     * - 否则（`baseUrl` 为空或未手动覆写时），优先检查 `debugBaseUrlOverride`，再读取 `BuildConfig.API_BASE_URL`，最后兜底 [RELEASE_BASE_URL]。
     */
    fun resolveBaseUrl(
        isDebug: Boolean = BuildConfig.DEBUG,
        buildConfigApiBaseUrl: String = BuildConfig.API_BASE_URL,
    ): String {
        val configured = _configFlow.value.baseUrl.trim()
        if (baseUrlManuallyOverridden && configured.isNotEmpty()) {
            return normalizeBaseUrl(configured)
        }
        val raw = when {
            isDebug && !debugBaseUrlOverride.isNullOrBlank() -> debugBaseUrlOverride!!.trim()
            buildConfigApiBaseUrl.isNotBlank() -> buildConfigApiBaseUrl.trim()
            configured.isNotEmpty() -> configured
            else -> RELEASE_BASE_URL
        }
        return normalizeBaseUrl(raw)
    }

    fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return RELEASE_BASE_URL
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }

    /** 仅用于单元测试重置状态。 */
    fun resetForTests() {
        storage = InMemoryConfigStorage()
        baseUrlManuallyOverridden = false
        debugBaseUrlOverride = null
        mockScenario = MockScenario.NORMAL
        mockLatencyMs = 180L
        _configFlow.value = RuntimeConfigSnapshot()
        listeners.clear()
    }
}
