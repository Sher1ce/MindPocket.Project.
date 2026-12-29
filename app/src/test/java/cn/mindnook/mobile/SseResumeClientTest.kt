package cn.mindnook.mobile

import cn.mindnook.mobile.data.network.ApiError
import cn.mindnook.mobile.data.network.ApiErrorKind
import cn.mindnook.mobile.data.network.SseResumeClient
import cn.mindnook.mobile.model.ChatStreamEvent
import cn.mindnook.mobile.model.SendMessageInput
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SseResumeClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: SseResumeClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = SseResumeClient(
            baseUrl = server.url("/api/").toString(),
            client = OkHttpClient(),
            maxResumeAttempts = 2,
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `resumes interrupted stream with after seq and deduplicates events`() = runTest {
        // 首次响应：输出 seq=1,2 后提前断开（无 done）
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "text/event-stream")
                .addHeader("x-agent-turn-id", "turn-abc")
                .setBody(
                    "event: delta\nid: 1\ndata: {\"seq\":1,\"turn_id\":\"turn-abc\",\"text\":\"你好，\"}\n\n" +
                        "event: delta\nid: 2\ndata: {\"seq\":2,\"turn_id\":\"turn-abc\",\"text\":\"洛必达\"}\n\n",
                ),
        )
        // 续流响应：服务端重发 seq=2（应去重）并补发 seq=3 与 done
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "text/event-stream")
                .setBody(
                    "event: delta\nid: 2\ndata: {\"seq\":2,\"turn_id\":\"turn-abc\",\"text\":\"洛必达\"}\n\n" +
                        "event: delta\nid: 3\ndata: {\"seq\":3,\"turn_id\":\"turn-abc\",\"text\":\"法则\"}\n\n" +
                        "event: done\nid: 4\ndata: {\"seq\":4,\"turn_id\":\"turn-abc\",\"message_id\":\"msg-1\"}\n\n",
                ),
        )

        val events = client.streamChatMessage(
            sessionId = "sess-1",
            body = SendMessageInput(content = "讲讲洛必达法则"),
        ).toList()

        val deltas = events.filterIsInstance<ChatStreamEvent.Delta>().joinToString("") { it.text }
        assertEquals("你好，洛必达法则", deltas)
        assertTrue(events.any { it is ChatStreamEvent.Stage && it.stage.stage == "resume" })
        assertTrue(events.any { it is ChatStreamEvent.Done && it.messageId == "msg-1" })

        val req1 = server.takeRequest()
        assertEquals("/api/chat/sessions/sess-1/messages/stream", req1.path)
        val req2 = server.takeRequest()
        assertEquals("/api/agent/turns/turn-abc/stream?after=2", req2.path)
    }

    @Test
    fun `does not retry on STREAM_SERVER_ERROR`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "text/event-stream")
                .addHeader("x-agent-turn-id", "turn-err")
                .setBody(
                    "event: error\ndata: {\"detail\":\"个人 API Key 配额不足\"}\n\n",
                ),
        )

        val thrown = runCatching {
            client.streamChatMessage("sess-1", SendMessageInput(content = "hi")).toList()
        }.exceptionOrNull()

        assertTrue(thrown is ApiError)
        val apiErr = thrown as ApiError
        assertEquals(ApiErrorKind.STREAM_SERVER_ERROR, apiErr.kind)
        assertEquals("个人 API Key 配额不足", apiErr.detail)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `degrades gracefully when resume endpoint returns 404`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "text/event-stream")
                .addHeader("x-agent-turn-id", "turn-404")
                .setBody("event: delta\nid: 1\ndata: {\"seq\":1,\"text\":\"半截\"}\n\n"),
        )
        server.enqueue(MockResponse().setResponseCode(404))

        val thrown = runCatching {
            client.streamChatMessage("sess-1", SendMessageInput(content = "hi")).toList()
        }.exceptionOrNull()

        assertTrue(thrown is ApiError)
        assertEquals(2, server.requestCount)
    }
}
