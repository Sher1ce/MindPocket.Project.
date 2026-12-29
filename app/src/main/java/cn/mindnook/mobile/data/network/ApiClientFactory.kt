package cn.mindnook.mobile.data.network

import cn.mindnook.mobile.data.AppConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.TimeUnit

/**
 * 网络客户端工厂与统一调用执行器：
 * - 自动挂载 [PersistentCookieJar]；
 * - 支持在手机端动态修改 [AppConfig.baseUrl] 后即时重建 Retrofit 与 SSE 客户端，无需重启 App；
 * - 统一用 [ApiErrorParser] 解析后端错误体，并在收到 401（非 `/auth/` 路径）时广播登录失效通知。
 */
class MindNookNetworkClient(
    initialBaseUrl: String = AppConfig.resolveBaseUrl(),
    val cookieJar: PersistentCookieJar,
    private val enableLogging: Boolean = false,
    autoObserveConfig: Boolean = true,
) {
    private val unauthorizedListeners = CopyOnWriteArraySet<() -> Unit>()
    private val lock = Any()

    @Volatile
    var baseUrl: String = AppConfig.normalizeBaseUrl(initialBaseUrl)
        private set

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .apply {
            if (enableLogging) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                    },
                )
            }
        }
        .build()

    /** SSE 专用客户端：共享同一 [cookieJar] 与连接池，但关闭 readTimeout 以支持长流式输出。 */
    val sseOkHttpClient: OkHttpClient = okHttpClient.newBuilder()
        .readTimeout(0, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    @Volatile
    var apiService: MindNookApiService = buildApiService(baseUrl)
        private set

    @Volatile
    var sseResumeClient: SseResumeClient = SseResumeClient(
        baseUrl = baseUrl,
        client = sseOkHttpClient,
    )
        private set

    private val unregisterConfigListener: (() -> Unit)? = if (autoObserveConfig) {
        AppConfig.addConfigListener { snapshot ->
            rebuildIfBaseUrlChanged(snapshot.baseUrl)
        }
    } else {
        null
    }

    /** 当手机设置页修改后端地址时，即时重建 Retrofit 与 SSE 客户端（共享同一持久化 CookieJar）。 */
    fun rebuildIfBaseUrlChanged(newBaseUrl: String): Boolean {
        val normalized = AppConfig.normalizeBaseUrl(newBaseUrl)
        synchronized(lock) {
            if (normalized == baseUrl) return false
            baseUrl = normalized
            apiService = buildApiService(normalized)
            sseResumeClient = SseResumeClient(baseUrl = normalized, client = sseOkHttpClient)
            return true
        }
    }

    fun close() {
        unregisterConfigListener?.invoke()
    }

    private fun buildApiService(url: String): MindNookApiService = Retrofit.Builder()
        .baseUrl(url)
        .client(okHttpClient)
        .addConverterFactory(JsonConfig.instance.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(MindNookApiService::class.java)

    fun addUnauthorizedListener(listener: () -> Unit): () -> Unit {
        unauthorizedListeners.add(listener)
        return { unauthorizedListeners.remove(listener) }
    }

    suspend fun <T> execute(
        isAuthEndpoint: Boolean = false,
        block: suspend () -> Response<T>,
    ): T {
        val response = try {
            block()
        } catch (t: Throwable) {
            throw ApiErrorParser.fromThrowable(t)
        }

        if (response.isSuccessful) {
            return response.body()
                ?: throw ApiError(
                    detail = "服务响应异常：返回内容为空，请稍后重试。",
                    statusCode = response.code(),
                    kind = ApiErrorKind.UNKNOWN,
                )
        }

        if (response.code() == 401 && !isAuthEndpoint) {
            unauthorizedListeners.forEach { it.invoke() }
        }
        val errorBody = runCatching { response.errorBody()?.string() }.getOrNull()
        throw ApiErrorParser.parse(response.code(), errorBody)
    }
}
