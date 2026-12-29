package cn.mindnook.mobile

import cn.mindnook.mobile.data.network.ApiErrorKind
import cn.mindnook.mobile.data.network.ApiErrorParser
import org.junit.Assert.*
import org.junit.Test

class ApiErrorParserTest {

    @Test
    fun `parses legacy string detail for 404`() {
        val error = ApiErrorParser.parse(404, """{"detail":"未找到指定记录"}""")
        assertEquals(404, error.statusCode)
        assertEquals("未找到指定记录", error.detail)
        assertNull(error.code)
        assertEquals(ApiErrorKind.NOT_FOUND_404, error.kind)
        assertFalse(error.retryable)
    }

    @Test
    fun `parses structured detail object with code and message for 409`() {
        val error = ApiErrorParser.parse(
            409,
            """{"detail":{"code":"BUDGET_EXCEEDED","message":"已超出今日计划预算上限"}}""",
        )
        assertEquals(409, error.statusCode)
        assertEquals("BUDGET_EXCEEDED", error.code)
        assertEquals("已超出今日计划预算上限", error.detail)
        assertEquals(ApiErrorKind.CONFLICT_409, error.kind)
        assertFalse(error.retryable)
    }

    @Test
    fun `maps 422 502 503 504 semantics and retryability accurately`() {
        val e422 = ApiErrorParser.parse(422, """{"detail":{"code":"INVALID_TOKEN"}}""")
        assertEquals(ApiErrorKind.VALIDATION_422, e422.kind)
        assertTrue(e422.detail.contains("令牌"))
        assertFalse(e422.retryable)

        val e502 = ApiErrorParser.parse(502, null)
        assertEquals(ApiErrorKind.BAD_GATEWAY_502, e502.kind)
        assertTrue(e502.retryable)

        val e503 = ApiErrorParser.parse(503, """{"detail":{"code":"LLMNotConfigured"}}""")
        assertEquals(ApiErrorKind.SERVICE_UNAVAILABLE_503, e503.kind)
        assertTrue(e503.detail.contains("API Key"))
        assertTrue(e503.retryable)

        val e504 = ApiErrorParser.parse(504, "<html>Gateway Timeout</html>")
        assertEquals(ApiErrorKind.GATEWAY_TIMEOUT_504, e504.kind)
        assertTrue(e504.retryable)
    }
}
