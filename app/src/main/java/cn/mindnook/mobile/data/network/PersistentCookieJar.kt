package cn.mindnook.mobile.data.network

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * 持久化 Cookie 存储抽象：
 * - Android 运行期使用 [SharedPreferencesCookieStorage]，确保后端下发的 `HttpOnly Cookie`
 *   在杀掉 App 进程重开后依然有效；
 * - JVM 单元测试使用 [InMemoryCookieStorage]，无需 Robolectric 即可验证持久化与过期清理。
 */
interface CookieStorage {
    fun loadAll(): List<StoredCookie>
    fun saveAll(cookies: List<StoredCookie>)
    fun clear()
}

@Serializable
data class StoredCookie(
    val name: String,
    val value: String,
    val expiresAt: Long,
    val domain: String,
    val path: String,
    val secure: Boolean,
    val httpOnly: Boolean,
    val hostOnly: Boolean,
) {
    fun toOkHttpCookie(): Cookie {
        val builder = Cookie.Builder()
            .name(name)
            .value(value)
            .expiresAt(expiresAt)
            .path(path)
        if (hostOnly) builder.hostOnlyDomain(domain) else builder.domain(domain)
        if (secure) builder.secure()
        if (httpOnly) builder.httpOnly()
        return builder.build()
    }

    fun uniqueKey(): String = "$domain|$path|$name"

    companion object {
        fun fromOkHttpCookie(cookie: Cookie): StoredCookie = StoredCookie(
            name = cookie.name,
            value = cookie.value,
            expiresAt = cookie.expiresAt,
            domain = cookie.domain,
            path = cookie.path,
            secure = cookie.secure,
            httpOnly = cookie.httpOnly,
            hostOnly = cookie.hostOnly,
        )
    }
}

class SharedPreferencesCookieStorage(
    context: Context,
    prefsName: String = "mindnook_http_cookies",
) : CookieStorage {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    override fun loadAll(): List<StoredCookie> {
        val raw = prefs.getString(KEY_COOKIES, null) ?: return emptyList()
        return runCatching {
            JsonConfig.instance.decodeFromString<List<StoredCookie>>(raw)
        }.getOrDefault(emptyList())
    }

    override fun saveAll(cookies: List<StoredCookie>) {
        val encoded = JsonConfig.instance.encodeToString(cookies)
        prefs.edit().putString(KEY_COOKIES, encoded).apply()
    }

    override fun clear() {
        prefs.edit().remove(KEY_COOKIES).apply()
    }

    private companion object {
        const val KEY_COOKIES = "cookies_json"
    }
}

class InMemoryCookieStorage : CookieStorage {
    private var snapshot: List<StoredCookie> = emptyList()

    override fun loadAll(): List<StoredCookie> = snapshot

    override fun saveAll(cookies: List<StoredCookie>) {
        snapshot = cookies.toList()
    }

    override fun clear() {
        snapshot = emptyList()
    }
}

/**
 * 持久化 OkHttp [CookieJar]：
 * - 持久化后端认证下发的 `HttpOnly` 会话 Cookie（即使后端未显式设置 Max-Age，也保留会话 Cookie 直至主动登出或过期）；
 * - 每次加载与写入均自动清理已过期 Cookie，并按 `domain|path|name` 去重覆盖。
 */
class PersistentCookieJar(
    private val storage: CookieStorage,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
) : CookieJar {

    private val lock = Any()
    private val cache: MutableMap<String, StoredCookie> = LinkedHashMap()

    init {
        synchronized(lock) {
            val now = clockMillis()
            storage.loadAll()
                .filter { it.expiresAt > now }
                .forEach { cache[it.uniqueKey()] = it }
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        synchronized(lock) {
            val now = clockMillis()
            for (cookie in cookies) {
                val stored = StoredCookie.fromOkHttpCookie(cookie)
                if (stored.expiresAt <= now) {
                    cache.remove(stored.uniqueKey())
                } else {
                    cache[stored.uniqueKey()] = stored
                }
            }
            pruneExpiredLocked(now)
            storage.saveAll(cache.values.toList())
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        synchronized(lock) {
            val now = clockMillis()
            val changed = pruneExpiredLocked(now)
            if (changed) {
                storage.saveAll(cache.values.toList())
            }
            return cache.values
                .map { it.toOkHttpCookie() }
                .filter { it.matches(url) }
        }
    }

    fun clearAll() {
        synchronized(lock) {
            cache.clear()
            storage.clear()
        }
    }

    private fun pruneExpiredLocked(now: Long): Boolean {
        val before = cache.size
        val iterator = cache.entries.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().value.expiresAt <= now) {
                iterator.remove()
            }
        }
        return cache.size != before
    }
}
