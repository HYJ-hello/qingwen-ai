package com.qingwen.ai.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatStreamParserTest {

    @Test
    fun parsesDeepSeekReasoningContentToolsCitationsAndUsage() {
        val parser = ChatStreamParser()

        val first = parser.feed(
            """{"choices":[{"index":0,"delta":{"content":null,"reasoning_content":"先想一想。"},"finish_reason":null}]}""",
        )
        assertEquals(listOf(ChatStreamEvent.ReasoningDelta("先想一想。")), first)

        val started = parser.feed(
            """{"choices":[{"index":0,"delta":{},"server_tool_event":{"type":"call_started","step":0,"call":{"id":"call_1","type":"deepseek_web_search","kind":"deep_search","action":{"type":"search","queries":["DeepSeek 更新","价格"]}}}}]}""",
        )
        val progress = started.filterIsInstance<ChatStreamEvent.ToolProgress>().single()
        assertEquals("call_1", progress.trace.id)
        assertEquals("search", progress.trace.actionType)
        assertEquals("deep_search", progress.trace.kind)
        assertEquals(listOf("DeepSeek 更新", "价格"), progress.trace.queries)
        assertEquals("running", progress.trace.status)

        val completed = parser.feed(
            """{"choices":[{"index":0,"delta":{},"server_tool_event":{"type":"call_completed","step":0,"call":{"id":"call_1","status":"completed","sources":[{"title":"官方文档","url":"https://api-docs.deepseek.com/","snippet":"更新说明","site_name":"DeepSeek","published_at":"2026-12-14T00:00:00Z"}]}}}]}""",
        )
        val done = completed.filterIsInstance<ChatStreamEvent.ToolProgress>().single().trace
        assertEquals("completed", done.status)
        assertEquals(1, done.sources.size)
        assertEquals("官方文档", done.sources[0].title)
        assertEquals("DeepSeek", done.sources[0].siteName)

        val finalEvents = parser.feed(
            """{"choices":[{"index":0,"delta":{"content":"","server_tool_calls":[{"index":0,"reasoning_content":"","calls":[{"index":0,"id":"call_1","type":"deepseek_web_search","kind":"deep_search","action":{"type":"search","queries":["DeepSeek 更新","价格"]},"status":"completed","sources":[{"title":"官方文档","url":"https://api-docs.deepseek.com/","snippet":"更新说明","site_name":"DeepSeek"}]}]}],"annotations":[{"type":"url_citation","url_citation":{"start_index":0,"end_index":4,"url":"https://api-docs.deepseek.com/","title":"官方文档"}}]},"finish_reason":"stop"}],"usage":{"prompt_tokens":100,"completion_tokens":50,"total_tokens":150,"prompt_cache_hit_tokens":20,"completion_tokens_details":{"reasoning_tokens":30},"server_tool_use":{"tool_search":1}}}""",
        )
        val snapshot = finalEvents.filterIsInstance<ChatStreamEvent.ToolsSnapshot>().single()
        assertEquals(1, snapshot.traces.size)
        assertEquals("completed", snapshot.traces[0].status)
        assertTrue(snapshot.rawJson.startsWith("["))
        val citation = finalEvents.filterIsInstance<ChatStreamEvent.Citations>().single().citations.single()
        assertEquals("https://api-docs.deepseek.com/", citation.url)
        assertEquals(0, citation.startIndex)
        assertEquals(4, citation.endIndex)
        val usage = finalEvents.filterIsInstance<ChatStreamEvent.UsageUpdate>().single().usage
        assertEquals(100, usage.inputTokens)
        assertEquals(50, usage.outputTokens)
        assertEquals(150, usage.totalTokens)
        assertEquals(30, usage.reasoningTokens)
        assertEquals(20, usage.cachedTokens)
        assertEquals(1, usage.searchCount)
        assertEquals(listOf(ChatStreamEvent.Finish("stop")), finalEvents.filterIsInstance<ChatStreamEvent.Finish>())

        val end = parser.feed("[DONE]")
        assertEquals(listOf(ChatStreamEvent.Done("stop")), end)
        assertEquals("stop", parser.finishReason)
    }

    @Test
    fun parsesGenericReasoningAliasAndContentInChunks() {
        val parser = ChatStreamParser()
        val events = parser.feed(
            """{"choices":[{"index":0,"delta":{"reasoning":"先规划","content":"你好"},"finish_reason":null}]}""",
        )
        assertEquals(
            listOf(ChatStreamEvent.ReasoningDelta("先规划"), ChatStreamEvent.ContentDelta("你好")),
            events,
        )
        val tail = parser.feed(
            """{"choices":[{"index":0,"delta":{"content":"，世界"},"finish_reason":"length"}]}""",
        )
        assertEquals(listOf(ChatStreamEvent.ContentDelta("，世界"), ChatStreamEvent.Finish("length")), tail)
    }

    @Test
    fun reportsInBandErrorAndEmptyChoicesUsage() {
        val parser = ChatStreamParser()
        val error = parser.feed(
            """{"error":{"message":"The model failed to generate a complete response.","type":"api_error"}}""",
        )
        val failed = error.filterIsInstance<ChatStreamEvent.Failed>().single()
        assertTrue(failed.message.contains("请求失败"))
        assertTrue(failed.message.contains("The model failed"))

        val usageOnly = parser.feed(
            """{"choices":[],"usage":{"prompt_tokens":10,"completion_tokens":5,"total_tokens":15}}""",
        )
        val usage = usageOnly.filterIsInstance<ChatStreamEvent.UsageUpdate>().single().usage
        assertEquals(15, usage.totalTokens)
    }

    @Test
    fun parsesPageAndOpenPageActionFromFinalToolCalls() {
        val parser = ChatStreamParser()
        val events = parser.feed(
            """{"choices":[{"index":0,"delta":{"server_tool_calls":[{"index":1,"calls":[{"index":0,"id":"call_2","type":"deepseek_web_search","kind":"deep_search","action":{"type":"open_page","url":"https://example.com/a"},"status":"completed","page":{"url":"https://example.com/a","title":"Example A","published_at":"2026-01-02"}}]}]},"finish_reason":"stop"}]}""",
        )
        val trace = events.filterIsInstance<ChatStreamEvent.ToolsSnapshot>().single().traces.single()
        assertEquals("open_page", trace.actionType)
        assertEquals("https://example.com/a", trace.url)
        assertNotNull(trace.page)
        assertEquals("Example A", trace.page?.title)
    }
}
