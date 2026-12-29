package cn.mindnook.mobile

import cn.mindnook.mobile.data.network.InMemoryCookieStorage
import cn.mindnook.mobile.data.network.PersistentCookieJar
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test

class PersistentCookieJarTest {

    @Test
    fun `persists HttpOnly session cookie across jar recreation`() {
        val storage = InMemoryCookieStorage()
        var now = 1_700_000_000_000L
        val url = "https://mindnook.cn/api/auth/login".toHttpUrl()

        val jar1 = PersistentCookieJar(storage) { now }
        val sessionCookie = Cookie.Builder()
            .name("mindnook_session")
            .value("opaque-session-token")
            .domain("mindnook.cn")
            .path("/")
            .httpOnly()
            .secure()
            .expiresAt(now + 3_600_000L)
            .build()

        jar1.saveFromResponse(url, listOf(sessionCookie))

        // 模拟杀掉 App 重开：重新实例化 CookieJar 读取同一持久化存储
        val jar2 = PersistentCookieJar(storage) { now + 60_000L }
        val loaded = jar2.loadForRequest("https://mindnook.cn/api/home".toHttpUrl())
        assertEquals(1, loaded.size)
        assertEquals("mindnook_session", loaded.first().name)
        assertEquals("opaque-session-token", loaded.first().value)
        assertTrue(loaded.first().httpOnly)

        // 过期后自动清理
        now += 7_200_000L
        val afterExpiry = jar2.loadForRequest("https://mindnook.cn/api/home".toHttpUrl())
        assertTrue(afterExpiry.isEmpty())
    }
}
