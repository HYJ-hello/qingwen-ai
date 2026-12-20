package com.qingwen.ai.network

import com.qingwen.ai.data.ApiProtocol
import com.qingwen.ai.data.AttachmentKind
import com.qingwen.ai.data.ProviderConfig
import com.qingwen.ai.data.ProviderPresets
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatRequestFactoryTest {
    private val deepSeek = ProviderConfig(
        id = "deepseek",
        name = "DeepSeek",
        baseUrl = "https://api.deepseek.com",
        protocol = ApiProtocol.DEEPSEEK,
        models = listOf("deepseek-flash", "deepseek-v4-pro"),
    )
    private val generic = ProviderConfig(
        id = "generic",
        name = "Generic",
        baseUrl = "https://api.example.com/v1",
        protocol = ApiProtocol.OPENAI_COMPATIBLE,
        models = listOf("example-model"),
    )
    private val userTurn = ChatTurn("user", "你好")
    private val assistantTurn = ChatTurn(
        role = "assistant",
        content = "之前的回答",
        reasoning = "之前的思考",
        serverToolCallsJson = """[{"index":0,"calls":[{"index":0,"id":"call_1","signature":"keep-me"}]}]""",
    )

    @Test
    fun deepSeekFlashWithSearchAndThinkingUsesOfficialExtensions() {
        val body = ChatRequestFactory.buildBody(
            provider = deepSeek,
            model = "deepseek-flash",
            history = listOf(userTurn, assistantTurn, ChatTurn("user", "再查一下")),
            options = ChatOptions(thinkingEnabled = true, searchEnabled = true, reasoningEffort = "max"),
        )
        assertEquals("deepseek-flash", body["model"]?.jsonPrimitive?.content)
        assertEquals(true, body["stream"]?.jsonPrimitive?.boolean)
        assertEquals("enabled", body["thinking"]?.jsonObject?.get("type")?.jsonPrimitive?.content)
        assertEquals("max", body["reasoning_effort"]?.jsonPrimitive?.content)

        val tools = body["tools"] as JsonArray
        assertEquals(2, tools.size)
        assertEquals("deepseek_web_search", tools[0].jsonObject["type"]?.jsonPrimitive?.content)
        assertEquals("deepseek_read_url", tools[1].jsonObject["type"]?.jsonPrimitive?.content)
        // Server tools are declared by type only; no local function definitions.
        assertNull(tools[0].jsonObject["function"])

        val messages = body["messages"]!!.jsonArray
        assertEquals(3, messages.size)
        val assistant = messages[1].jsonObject
        assertEquals("assistant", assistant["role"]?.jsonPrimitive?.content)
        assertEquals("之前的回答", assistant["content"]?.jsonPrimitive?.content)
        assertEquals("之前的思考", assistant["reasoning_content"]?.jsonPrimitive?.content)
        val serverToolCalls = assistant["server_tool_calls"]!!.jsonArray
        assertEquals("keep-me", serverToolCalls[0].jsonObject["calls"]!!.jsonArray[0].jsonObject["signature"]?.jsonPrimitive?.content)
    }

    @Test
    fun deepSeekThinkingDisabledOmitsEffortAndKeepsSearchWorking() {
        val body = ChatRequestFactory.buildBody(
            provider = deepSeek,
            model = "deepseek-flash",
            history = listOf(userTurn),
            options = ChatOptions(thinkingEnabled = false, searchEnabled = true, reasoningEffort = "low"),
        )
        assertEquals("disabled", body["thinking"]?.jsonObject?.get("type")?.jsonPrimitive?.content)
        assertNull(body["reasoning_effort"])
        assertTrue(body.containsKey("tools"))
    }

    @Test
    fun searchIsOnlyDeclaredForDeepSeekFlash() {
        assertTrue(ChatRequestFactory.supportsSearch(deepSeek, "deepseek-flash"))
        assertFalse(ChatRequestFactory.supportsSearch(deepSeek, "deepseek-v4-pro"))
        assertFalse(ChatRequestFactory.supportsSearch(generic, "deepseek-flash"))

        val proBody = ChatRequestFactory.buildBody(
            provider = deepSeek,
            model = "deepseek-v4-pro",
            history = listOf(userTurn),
            options = ChatOptions(thinkingEnabled = true, searchEnabled = true, reasoningEffort = "high"),
        )
        assertFalse(proBody.containsKey("tools"))
        assertTrue(proBody.containsKey("thinking"))
    }

    @Test
    fun genericProviderUsesOnlyStandardOpenAiFields() {
        val body = ChatRequestFactory.buildBody(
            provider = generic,
            model = "example-model",
            history = listOf(userTurn, assistantTurn, ChatTurn("user", "继续")),
            options = ChatOptions(thinkingEnabled = true, searchEnabled = true, reasoningEffort = "max"),
        )
        assertEquals("example-model", body["model"]?.jsonPrimitive?.content)
        assertEquals(true, body["stream"]?.jsonPrimitive?.boolean)
        assertFalse(body.containsKey("thinking"))
        assertFalse(body.containsKey("reasoning_effort"))
        assertFalse(body.containsKey("tools"))
        val assistant = body["messages"]!!.jsonArray[1].jsonObject
        assertFalse(assistant.containsKey("reasoning_content"))
        assertFalse(assistant.containsKey("server_tool_calls"))
        assertEquals("之前的回答", assistant["content"]?.jsonPrimitive?.content)
    }

    @Test
    fun rejectsEmptyHistoryAndBlankModel() {
        assertThrows(IllegalArgumentException::class.java) {
            ChatRequestFactory.buildBody(deepSeek, "deepseek-flash", emptyList(), ChatOptions())
        }
        assertThrows(IllegalArgumentException::class.java) {
            ChatRequestFactory.buildBody(deepSeek, "  ", listOf(userTurn), ChatOptions())
        }
    }

    @Test
    fun endpointResolverAcceptsBaseOrFullChatEndpoint() {
        assertEquals(
            "https://api.deepseek.com/chat/completions",
            EndpointResolver.chatEndpoint("https://api.deepseek.com").toString(),
        )
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            EndpointResolver.chatEndpoint("https://api.deepseek.com/v1/").toString(),
        )
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            EndpointResolver.chatEndpoint("https://api.openai.com/v1/chat/completions").toString(),
        )
        assertEquals(
            "https://api.example.com/chat/completions",
            EndpointResolver.chatEndpoint("  https://api.example.com/chat/completions/ ").toString(),
        )
    }

    @Test
    fun endpointResolverRejectsUnsafeUrls() {
        val invalid = listOf(
            "",
            "http://api.deepseek.com",
            "api.deepseek.com",
            "https://user:pass@api.deepseek.com",
            "https://api.deepseek.com?key=value",
            "https://api.deepseek.com/v1#frag",
        )
        for (url in invalid) {
            assertNotNullMessage(url)
        }
    }

    private fun assertNotNullMessage(url: String) {
        val error = runCatching { EndpointResolver.chatEndpoint(url) }.exceptionOrNull()
        assertTrue("expected rejection for $url", error is IllegalArgumentException)
        assertTrue(!error?.message.isNullOrBlank())
        assertTrue(EndpointResolver.validateMessage(url) != null)
    }

    @Test
    fun textAttachmentsAreAddedAsOneTextContextBlock() {
        val body = ChatRequestFactory.buildBody(
            provider = deepSeek,
            model = "deepseek-flash",
            history = listOf(
                ChatTurn(
                    role = "user",
                    content = "请总结这份文档",
                    attachments = listOf(
                        ChatAttachmentPayload(
                            name = "notes.txt",
                            kind = AttachmentKind.TEXT,
                            text = "第一行\n第二行",
                            truncated = true,
                        ),
                    ),
                ),
            ),
            options = ChatOptions(thinkingEnabled = false, searchEnabled = false),
        )
        val content = body["messages"]!!.jsonArray[0].jsonObject["content"] as JsonArray
        assertEquals(1, content.size)
        assertEquals("text", content[0].jsonObject["type"]?.jsonPrimitive?.content)
        val text = content[0].jsonObject["text"]?.jsonPrimitive?.content.orEmpty()
        assertTrue(text.contains("请总结这份文档"))
        assertTrue(text.contains("notes.txt"))
        assertTrue(text.contains("第一行\n第二行"))
        assertTrue(text.contains("已截断"))
    }

    @Test
    fun textAndImageAttachmentsUseOpenAiCompatibleContentArray() {
        val body = ChatRequestFactory.buildBody(
            provider = generic,
            model = "example-model",
            history = listOf(
                ChatTurn(
                    role = "user",
                    content = "看图并读文档",
                    attachments = listOf(
                        ChatAttachmentPayload(
                            name = "doc.pdf",
                            kind = AttachmentKind.PDF,
                            text = "PDF 中提取的正文",
                        ),
                        ChatAttachmentPayload(
                            name = "photo.png",
                            kind = AttachmentKind.IMAGE,
                            imageDataUrl = "data:image/png;base64,AAAA",
                        ),
                    ),
                ),
            ),
            options = ChatOptions(),
        )
        val content = body["messages"]!!.jsonArray[0].jsonObject["content"] as JsonArray
        assertEquals(2, content.size)
        val textBlock = content[0].jsonObject
        assertEquals("text", textBlock["type"]?.jsonPrimitive?.content)
        val text = textBlock["text"]?.jsonPrimitive?.content.orEmpty()
        assertTrue(text.contains("看图并读文档"))
        assertTrue(text.contains("doc.pdf"))
        assertTrue(text.contains("PDF 中提取的正文"))
        val imageBlock = content[1].jsonObject
        assertEquals("image_url", imageBlock["type"]?.jsonPrimitive?.content)
        assertEquals(
            "data:image/png;base64,AAAA",
            imageBlock["image_url"]?.jsonObject?.get("url")?.jsonPrimitive?.content,
        )
        assertFalse(body.containsKey("thinking"))
    }

    @Test
    fun attachmentOnlyMessageIsNotFilteredOut() {
        val body = ChatRequestFactory.buildBody(
            provider = deepSeek,
            model = "deepseek-flash",
            history = listOf(
                ChatTurn(
                    role = "user",
                    content = "请阅读并分析我上传的附件。",
                    attachments = listOf(
                        ChatAttachmentPayload(
                            name = "scan.png",
                            kind = AttachmentKind.IMAGE,
                            imageDataUrl = "data:image/png;base64,BBBB",
                        ),
                    ),
                ),
            ),
            options = ChatOptions(thinkingEnabled = true, searchEnabled = false),
        )
        val content = body["messages"]!!.jsonArray[0].jsonObject["content"] as JsonArray
        assertEquals(2, content.size)
        assertTrue(body["thinking"]?.jsonObject?.get("type")?.jsonPrimitive?.content == "enabled")
    }
}
