package cn.mindnook.mobile

import cn.mindnook.mobile.data.network.DirectLlmClient
import cn.mindnook.mobile.data.network.DirectLlmConfig
import cn.mindnook.mobile.data.network.DirectLlmEvent
import cn.mindnook.mobile.data.network.DirectLlmException
import cn.mindnook.mobile.data.network.DirectLlmMessage
import cn.mindnook.mobile.data.network.JsonConfig
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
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

    @Test
    fun `chatOnce returns non-streaming reply text and redacts key on failure`() = runTest {
        val secretKey = "sk-chatonce-secret-55667788"
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(
                    """{"id":"chatcmpl-once","choices":[{"index":0,"message":{"role":"assistant","content":"[{\"kind\":\"preference\"}]"}}]}""",
                ),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .addHeader("Content-Type", "application/json")
                .setBody("""{"error":{"message":"Invalid key $secretKey"}}"""),
        )

        val config = DirectLlmConfig(
            baseUrl = server.url("/v1").toString(),
            apiKey = secretKey,
            model = "deepseek-chat",
            temperature = 0.1,
        )
        val ok = client.chatOnce(
            config = config,
            messages = listOf(DirectLlmMessage("user", "extract")),
        )
        assertTrue(ok.isSuccess)
        assertEquals("""[{"kind":"preference"}]""", ok.getOrThrow())

        val recorded = server.takeRequest()
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("\"stream\":false"))
        assertTrue(body.contains("\"temperature\":0.1"))

        val fail = client.chatOnce(
            config = config,
            messages = listOf(DirectLlmMessage("user", "extract")),
        )
        assertTrue(fail.isFailure)
        val errMsg = fail.exceptionOrNull()?.message.orEmpty()
        assertTrue(errMsg.contains("401"))
        assertFalse(errMsg.contains(secretKey))
    }

    @Test
    fun `plain text messages keep string content format without multimodal array`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(
                    """{"id":"chatcmpl-text","choices":[{"index":0,"message":{"role":"assistant","content":"ok"}}]}""",
                ),
        )

        val config = DirectLlmConfig(
            baseUrl = server.url("/v1").toString(),
            apiKey = "sk-plain-text-key-0001",
            model = "deepseek-chat",
        )
        val events = client.streamChat(
            config = config,
            messages = listOf(
                DirectLlmMessage(role = "system", content = "你是伴学助手"),
                DirectLlmMessage(role = "user", content = "请解释洛必达法则失效条件"),
            ),
        ).toList()
        assertTrue(events.any { it is DirectLlmEvent.Done })

        val bodyText = server.takeRequest().body.readUtf8()
        assertFalse("Wire JSON must not contain Kotlin field name imageDataUrl", bodyText.contains("imageDataUrl"))

        val root = JsonConfig.instance.parseToJsonElement(bodyText) as JsonObject
        val msgs = root["messages"] as JsonArray
        assertEquals(2, msgs.size)

        val sysContent = (msgs[0] as JsonObject)["content"]
        assertTrue(sysContent is JsonPrimitive && sysContent.isString)
        assertEquals("你是伴学助手", (sysContent as JsonPrimitive).content)

        val userContent = (msgs[1] as JsonObject)["content"]
        assertTrue(userContent is JsonPrimitive && userContent.isString)
        assertEquals("请解释洛必达法则失效条件", (userContent as JsonPrimitive).content)
    }

    @Test
    fun `message with valid imageDataUrl serializes as OpenAI Vision content array`() = runTest {
        val sampleBase64Payload = "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAA=="
        val dataUrl = "data:image/jpeg;base64,$sampleBase64Payload"
        val visionMsg = DirectLlmMessage(
            role = "user",
            content = "请分步解答这道极限题",
            imageDataUrl = dataUrl,
        )
        assertFalse(
            "DirectLlmMessage.toString must not leak raw base64 payload",
            visionMsg.toString().contains(sampleBase64Payload),
        )

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(
                    """{"id":"chatcmpl-vision","choices":[{"index":0,"message":{"role":"assistant","content":"已识别图片"}}]}""",
                ),
        )

        val config = DirectLlmConfig(
            baseUrl = server.url("/v1").toString(),
            apiKey = "sk-vision-key-0002",
            model = "gpt-4o-mini",
        )
        val events = client.streamChat(
            config = config,
            messages = listOf(
                DirectLlmMessage(role = "system", content = "你是数学助教"),
                visionMsg,
            ),
        ).toList()
        val done = events.filterIsInstance<DirectLlmEvent.Done>().single()
        assertEquals("已识别图片", done.fullText)

        val root = JsonConfig.instance.parseToJsonElement(server.takeRequest().body.readUtf8()) as JsonObject
        val msgs = root["messages"] as JsonArray
        assertEquals(2, msgs.size)

        // System message stays plain string
        val sysContent = (msgs[0] as JsonObject)["content"]
        assertTrue(sysContent is JsonPrimitive && sysContent.isString)

        // User message becomes OpenAI Vision array: [text, image_url]
        val userContent = (msgs[1] as JsonObject)["content"] as JsonArray
        assertEquals(2, userContent.size)

        val textPart = userContent[0] as JsonObject
        assertEquals("text", (textPart["type"] as JsonPrimitive).contentOrNull)
        assertEquals("请分步解答这道极限题", (textPart["text"] as JsonPrimitive).contentOrNull)

        val imagePart = userContent[1] as JsonObject
        assertEquals("image_url", (imagePart["type"] as JsonPrimitive).contentOrNull)
        val imageUrlObj = imagePart["image_url"] as JsonObject
        assertEquals(dataUrl, (imageUrlObj["url"] as JsonPrimitive).contentOrNull)
    }

    @Test
    fun `invalid imageDataUrl prefixes are safely ignored without crashing`() = runTest {
        val unsafeUrls = listOf(
            "https://evil.example.com/pic.jpg",
            "http://127.0.0.1/internal.png",
            "file:///etc/passwd",
            "javascript:alert(1)",
            "data:text/html;base64,PHNjcmlwdD4=",
            "data:image/jpeg;base64,",
            "data:image/jpeg,raw-not-base64",
            "   ",
        )
        unsafeUrls.forEach { bad ->
            assertNull("Expected unsafe URL to be rejected: $bad", DirectLlmClient.sanitizeImageDataUrl(bad))
        }

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(
                    """{"id":"chatcmpl-safe","choices":[{"index":0,"message":{"role":"assistant","content":"safe"}}]}""",
                ),
        )

        val config = DirectLlmConfig(
            baseUrl = server.url("/v1").toString(),
            apiKey = "sk-safe-prefix-key-0003",
            model = "gpt-4o-mini",
        )
        val events = client.streamChat(
            config = config,
            messages = listOf(
                DirectLlmMessage(
                    role = "user",
                    content = "纯文本保底问题",
                    imageDataUrl = "https://evil.example.com/pic.jpg",
                ),
            ),
        ).toList()
        assertTrue(events.any { it is DirectLlmEvent.Done })

        val rawReq = server.takeRequest().body.readUtf8()
        assertFalse(rawReq.contains("evil.example.com"))
        val root = JsonConfig.instance.parseToJsonElement(rawReq) as JsonObject
        val msgs = root["messages"] as JsonArray
        val userContent = (msgs[0] as JsonObject)["content"]
        assertTrue("Invalid image URL must fall back to plain string content", userContent is JsonPrimitive && userContent.isString)
        assertEquals("纯文本保底问题", (userContent as JsonPrimitive).content)
    }

    @Test
    fun `redacts echoed base64 and detects unsupported vision model errors`() = runTest {
        val secretKey = "sk-vision-secret-7788"
        val secretBase64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwC"
        val errorBody =
            """{"error":{"message":"Model does not support image_url input for key $secretKey payload data:image/png;base64,$secretBase64"}}"""

        server.enqueue(
            MockResponse()
                .setResponseCode(400)
                .addHeader("Content-Type", "application/json")
                .setBody(errorBody),
        )

        val config = DirectLlmConfig(
            baseUrl = server.url("/v1").toString(),
            apiKey = secretKey,
            model = "deepseek-chat",
        )
        val events = client.streamChat(
            config = config,
            messages = listOf(
                DirectLlmMessage(
                    role = "user",
                    content = "看图解题",
                    imageDataUrl = "data:image/png;base64,$secretBase64",
                ),
            ),
        ).toList()

        val err = events.filterIsInstance<DirectLlmEvent.Error>().single()
        assertEquals(400, err.code)
        assertFalse("Error must not leak API key", err.message.contains(secretKey))
        assertFalse("Error must not leak raw base64 image data", err.message.contains(secretBase64))
        assertTrue("Error should indicate redacted data image", err.message.contains("data:image/[REDACTED]"))
        assertTrue(DirectLlmClient.isUnsupportedImageError(err.code, err.message))
        assertFalse(DirectLlmClient.isUnsupportedImageError(401, "Invalid API key"))
    }
}
