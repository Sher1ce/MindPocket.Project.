package cn.mindnook.mobile

import cn.mindnook.mobile.data.network.DirectLlmClient
import cn.mindnook.mobile.data.network.DirectLlmConfig
import cn.mindnook.mobile.data.network.DirectLlmEvent
import cn.mindnook.mobile.data.network.DirectLlmException
import cn.mindnook.mobile.data.network.DirectLlmMessage
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class DirectLlmClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: DirectLlmClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = DirectLlmClient(baseClient = OkHttpClient())
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `normalizes various OpenAI-compatible base URL formats`() {
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            DirectLlmClient.normalizeChatCompletionsUrl("https://api.deepseek.com"),
        )
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            DirectLlmClient.normalizeChatCompletionsUrl("https://api.deepseek.com/"),
        )
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            DirectLlmClient.normalizeChatCompletionsUrl("https://api.deepseek.com/v1"),
        )
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            DirectLlmClient.normalizeChatCompletionsUrl("https://api.deepseek.com/v1/"),
        )
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            DirectLlmClient.normalizeChatCompletionsUrl("https://api.deepseek.com/v1/chat/completions"),
        )
        assertEquals(
            "https://open.bigmodel.cn/api/paas/v4/chat/completions",
            DirectLlmClient.normalizeChatCompletionsUrl("https://open.bigmodel.cn/api/paas/v4/"),
        )
    }

    @Test
    fun `streams SSE deltas and assembles full text until DONE`() = runTest {
        val sseBody = buildString {
            append(": keep-alive\n\n")
            append("data: {\"id\":\"chatcmpl-1\",\"choices\":[{\"index\":0,\"delta\":{\"role\":\"assistant\"}}]}\n\n")
            append("data: {\"id\":\"chatcmpl-1\",\"choices\":[{\"index\":0,\"delta\":{\"content\":\"洛必达\"}}]}\n\n")
            append("data: {\"id\":\"chatcmpl-1\",\"choices\":[{\"index\":0,\"delta\":{\"content\":\"法则适用\"}}]}\n\n")
            append("data: {\"id\":\"chatcmpl-1\",\"choices\":[{\"index\":0,\"delta\":{\"content\":\"于 0/0 型。\"},\"finish_reason\":\"stop\"}]}\n\n")
            append("data: [DONE]\n\n")
        }
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "text/event-stream; charset=utf-8")
                .setBody(sseBody),
        )

        val config = DirectLlmConfig(
            baseUrl = server.url("/v1").toString(),
            apiKey = "sk-test-stream-key-1234",
            model = "deepseek-chat",
        )
        val events = client.streamChat(
            config = config,
            messages = listOf(
                DirectLlmMessage(role = "system", content = "你是学习导师"),
                DirectLlmMessage(role = "user", content = "简述洛必达法则"),
            ),
        ).toList()

        val deltas = events.filterIsInstance<DirectLlmEvent.Delta>().map { it.text }
        assertEquals(listOf("洛必达", "法则适用", "于 0/0 型。"), deltas)

        val done = events.filterIsInstance<DirectLlmEvent.Done>().single()
        assertEquals("洛必达法则适用于 0/0 型。", done.fullText)
        assertTrue(events.none { it is DirectLlmEvent.Error })

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/v1/chat/completions", recorded.path)
        assertEquals("Bearer sk-test-stream-key-1234", recorded.getHeader("Authorization"))
        val requestBody = recorded.body.readUtf8()
        assertTrue(requestBody.contains("\"stream\":true"))
        assertTrue(requestBody.contains("\"model\":\"deepseek-chat\""))
    }

    @Test
    fun `redacts API key from HTTP 401 error messages in stream and connection test`() = runTest {
        val secretKey = "sk-secret-401-must-not-leak-9999"
        val errorBody = """{"error":{"message":"Incorrect API key provided: $secretKey. Header Bearer $secretKey rejected."}}"""

        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .addHeader("Content-Type", "application/json")
                .setBody(errorBody),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .addHeader("Content-Type", "application/json")
                .setBody(errorBody),
        )

        val config = DirectLlmConfig(
            baseUrl = server.url("/").toString(),
            apiKey = secretKey,
            model = "gpt-4o-mini",
        )
        assertFalse(config.toString().contains(secretKey))

        val streamEvents = client.streamChat(
            config = config,
            messages = listOf(DirectLlmMessage("user", "hello")),
        ).toList()
        val errorEvent = streamEvents.filterIsInstance<DirectLlmEvent.Error>().single()
        assertEquals(401, errorEvent.code)
        assertTrue(errorEvent.message.contains("401"))
        assertFalse("Error message must not contain raw API key", errorEvent.message.contains(secretKey))
        assertTrue(errorEvent.message.contains("[REDACTED]"))

        val probeResult = client.testConnection(config)
        assertTrue(probeResult.isFailure)
        val ex = probeResult.exceptionOrNull() as DirectLlmException
        assertEquals(401, ex.statusCode)
        assertFalse("Probe error must not contain raw API key", ex.message.contains(secretKey))
    }

    @Test
    fun `testConnection succeeds on valid non-streaming response and fails cleanly when key is blank`() = runTest {
        val missingKey = client.testConnection(
            DirectLlmConfig(baseUrl = server.url("/v1").toString(), apiKey = "   ", model = "gpt-4o-mini"),
        )
        assertTrue(missingKey.isFailure)
        assertTrue(missingKey.exceptionOrNull()?.message.orEmpty().contains("API Key"))
        assertEquals(0, server.requestCount)

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(
                    """{"id":"chatcmpl-ok","model":"gpt-4o-mini","choices":[{"index":0,"message":{"role":"assistant","content":"pong"}}]}""",
                ),
        )

        val result = client.testConnection(
            DirectLlmConfig(
                baseUrl = server.url("/").toString(),
                apiKey = "sk-valid-key-0001",
                model = "gpt-4o-mini",
            ),
        )
        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().contains("gpt-4o-mini"))

        val recorded = server.takeRequest()
        assertEquals("/v1/chat/completions", recorded.path)
        assertTrue(recorded.body.readUtf8().contains("\"stream\":false"))
    }
}
