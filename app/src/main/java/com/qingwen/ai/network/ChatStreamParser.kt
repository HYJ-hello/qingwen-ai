package com.qingwen.ai.network

import com.qingwen.ai.data.Citation
import com.qingwen.ai.data.ToolCallTrace
import com.qingwen.ai.data.ToolPage
import com.qingwen.ai.data.ToolSource
import com.qingwen.ai.data.UsageInfo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

sealed interface ChatStreamEvent {
    data class ReasoningDelta(val text: String) : ChatStreamEvent
    data class ContentDelta(val text: String) : ChatStreamEvent
    data class ToolProgress(val trace: ToolCallTrace) : ChatStreamEvent
    data class ToolsSnapshot(val rawJson: String, val traces: List<ToolCallTrace>) : ChatStreamEvent
    data class Citations(val citations: List<Citation>) : ChatStreamEvent
    data class UsageUpdate(val usage: UsageInfo) : ChatStreamEvent
    data class Finish(val finishReason: String) : ChatStreamEvent
    data class Done(val finishReason: String?) : ChatStreamEvent
    data class Failed(val message: String) : ChatStreamEvent
}

/**
 * Parses OpenAI-compatible streaming chunks and DeepSeek's Chat Completions
 * extensions: server_tool_event, server_tool_calls, annotations and usage.
 * Kept free of Android dependencies so the streaming logic is unit-testable.
 */
class ChatStreamParser(private val json: Json = Json { ignoreUnknownKeys = true }) {
    var finishReason: String? = null
        private set

    fun feed(data: String): List<ChatStreamEvent> {
        val trimmed = data.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed == "[DONE]") return listOf(ChatStreamEvent.Done(finishReason))

        val root = runCatching { json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
            ?: return listOf(ChatStreamEvent.Failed("响应解析失败，请稍后重试"))

        val events = mutableListOf<ChatStreamEvent>()
        val error = root["error"] as? JsonObject
        if (error != null) {
            val message = error.text("message")?.take(400)?.takeIf { it.isNotBlank() }
                ?: "服务返回了错误"
            events += ChatStreamEvent.Failed("请求失败：$message")
            return events
        }

        val usage = root["usage"] as? JsonObject
        if (usage != null) parseUsage(usage)?.let { events += ChatStreamEvent.UsageUpdate(it) }

        val choices = root["choices"] as? JsonArray
        if (choices.isNullOrEmpty()) return events
        val choice = choices.firstOrNull() as? JsonObject ?: return events
        val delta = (choice["delta"] as? JsonObject) ?: (choice["message"] as? JsonObject)

        if (delta != null) {
            val reasoning = delta.text("reasoning_content") ?: delta.text("reasoning")
            if (!reasoning.isNullOrEmpty()) events += ChatStreamEvent.ReasoningDelta(reasoning)

            val content = contentText(delta["content"])
            if (!content.isNullOrEmpty()) events += ChatStreamEvent.ContentDelta(content)

            val toolEvent = choice["server_tool_event"] as? JsonObject
            val call = toolEvent?.get("call") as? JsonObject
            if (toolEvent != null && call != null) {
                val eventType = toolEvent.text("type")
                val trace = parseTrace(call, if (eventType == "call_completed") "completed" else "running")
                events += ChatStreamEvent.ToolProgress(trace)
            }

            val serverToolCalls = delta["server_tool_calls"] as? JsonArray
            if (serverToolCalls != null) {
                events += ChatStreamEvent.ToolsSnapshot(
                    rawJson = serverToolCalls.toString(),
                    traces = flattenServerToolCalls(serverToolCalls),
                )
            }

            val annotations = (delta["annotations"] as? JsonArray) ?: (choice["annotations"] as? JsonArray)
            if (annotations != null) events += ChatStreamEvent.Citations(parseAnnotations(annotations))
        }

        val finish = choice.text("finish_reason")
        if (finish != null) {
            finishReason = finish
            events += ChatStreamEvent.Finish(finish)
        }
        return events
    }

    private fun parseTrace(call: JsonObject, defaultStatus: String): ToolCallTrace {
        val action = call["action"] as? JsonObject
        val pageObj = call["page"] as? JsonObject
        val error = when (val value = call["error"]) {
            is JsonObject -> value.text("code") ?: value.text("message")
            is JsonPrimitive -> value.contentOrNull
            else -> null
        }
        val actionType = action?.text("type") ?: action?.text("action") ?: ""
        val url = action?.text("url") ?: pageObj?.text("url")
        val page = pageObj?.let {
            ToolPage(
                url = it.text("url") ?: "",
                title = it.text("title") ?: "",
                publishedAt = it.text("published_at"),
            )
        }
        val sources = (call["sources"] as? JsonArray)?.mapNotNull { element ->
            val source = element as? JsonObject ?: return@mapNotNull null
            val sourceUrl = source.text("url") ?: return@mapNotNull null
            ToolSource(
                title = source.text("title") ?: sourceUrl,
                url = sourceUrl,
                snippet = source.text("snippet") ?: "",
                siteName = source.text("site_name"),
                publishedAt = source.text("published_at") ?: source.text("page_age"),
            )
        }.orEmpty()
        val queries = (action?.get("queries") as? JsonArray)?.mapNotNull {
            (it as? JsonPrimitive)?.contentOrNull?.takeIf { q -> q.isNotBlank() }
        }.orEmpty()
        val status = call.text("status") ?: if (error != null) "failed" else defaultStatus
        return ToolCallTrace(
            id = call.text("id") ?: call.text("call_id") ?: "call-${call.text("index") ?: "0"}",
            type = call.text("type") ?: "",
            kind = call.text("kind") ?: "",
            actionType = actionType,
            queries = queries,
            url = url,
            pattern = action?.text("pattern"),
            status = status,
            sources = sources,
            page = page,
            error = error,
        )
    }

    private fun flattenServerToolCalls(steps: JsonArray): List<ToolCallTrace> {
        val traces = mutableListOf<ToolCallTrace>()
        for (stepElement in steps) {
            val step = stepElement as? JsonObject ?: continue
            val calls = step["calls"] as? JsonArray ?: continue
            for (callElement in calls) {
                val call = callElement as? JsonObject ?: continue
                traces += parseTrace(call, "completed")
            }
        }
        return traces
    }

    private fun parseAnnotations(annotations: JsonArray): List<Citation> {
        return annotations.mapNotNull { element ->
            val annotation = element as? JsonObject ?: return@mapNotNull null
            val payload = (annotation["url_citation"] as? JsonObject) ?: annotation
            val url = payload.text("url") ?: return@mapNotNull null
            Citation(
                url = url,
                title = payload.text("title") ?: url,
                startIndex = payload.int("start_index"),
                endIndex = payload.int("end_index"),
            )
        }
    }

    private fun parseUsage(usage: JsonObject): UsageInfo? {
        val prompt = usage.int("prompt_tokens")
        val completion = usage.int("completion_tokens")
        val total = usage.int("total_tokens").takeIf { it > 0 } ?: (prompt + completion)
        val completionDetails = usage["completion_tokens_details"] as? JsonObject
        val promptDetails = usage["prompt_tokens_details"] as? JsonObject
        val server = usage["server_tool_use"] as? JsonObject
        val reasoning = completionDetails?.int("reasoning_tokens") ?: usage.int("reasoning_tokens")
        val cached = usage.int("prompt_cache_hit_tokens").takeIf { it > 0 }
            ?: promptDetails?.int("cached_tokens") ?: 0
        val search = server?.int("tool_search") ?: 0
        if (prompt == 0 && completion == 0 && total == 0 && search == 0 && reasoning == 0) return null
        return UsageInfo(
            inputTokens = prompt,
            outputTokens = completion,
            totalTokens = total,
            reasoningTokens = reasoning,
            cachedTokens = cached,
            searchCount = search,
        )
    }

    private fun contentText(element: JsonElement?): String? {
        return when (element) {
            is JsonPrimitive -> element.contentOrNull
            is JsonArray -> element.mapNotNull { part ->
                val obj = part as? JsonObject ?: return@mapNotNull null
                obj.text("text") ?: obj.text("content")
            }.joinToString("").takeIf { it.isNotEmpty() }
            else -> null
        }
    }

    private fun JsonObject.text(key: String): String? {
        val value = this[key] ?: return null
        if (value is JsonNull) return null
        return (value as? JsonPrimitive)?.contentOrNull
    }

    private fun JsonObject.int(key: String): Int {
        val value = this[key] ?: return 0
        if (value is JsonNull) return 0
        return (value as? JsonPrimitive)?.intOrNull ?: 0
    }
}
