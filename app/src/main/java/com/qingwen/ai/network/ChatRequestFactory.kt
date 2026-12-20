package com.qingwen.ai.network

import com.qingwen.ai.data.ApiProtocol
import com.qingwen.ai.data.AttachmentKind
import com.qingwen.ai.data.ProviderConfig
import com.qingwen.ai.data.ProviderPresets
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

data class ChatOptions(
    val thinkingEnabled: Boolean = true,
    val searchEnabled: Boolean = false,
    val reasoningEffort: String = "high",
)

data class ChatTurn(
    val role: String,
    val content: String,
    val reasoning: String = "",
    val serverToolCallsJson: String? = null,
    val attachments: List<ChatAttachmentPayload> = emptyList(),
)

/**
 * Outbound attachment prepared by the ViewModel. Text/PDF/DOCX become a text
 * context block; images become standard OpenAI-compatible image_url blocks.
 */
data class ChatAttachmentPayload(
    val name: String,
    val kind: AttachmentKind,
    val text: String? = null,
    val truncated: Boolean = false,
    val imageDataUrl: String? = null,
)

object ChatRequestFactory {
    private val json = Json { ignoreUnknownKeys = true }

    fun supportsSearch(provider: ProviderConfig, model: String): Boolean {
        return provider.protocol == ApiProtocol.DEEPSEEK && model == ProviderPresets.DEEPSEEK_FLASH
    }

    fun normalizeEffort(effort: String): String = when (effort) {
        "low", "high", "max" -> effort
        else -> "high"
    }

    fun buildBody(
        provider: ProviderConfig,
        model: String,
        history: List<ChatTurn>,
        options: ChatOptions,
    ): JsonObject {
        require(model.isNotBlank()) { "模型 ID 不能为空" }
        val isDeepSeek = provider.protocol == ApiProtocol.DEEPSEEK
        val toolsEnabled = isDeepSeek && options.searchEnabled && supportsSearch(provider, model)
        val usableTurns = history.filter {
            it.role in setOf("user", "assistant") &&
                (
                    it.content.isNotBlank() ||
                        it.attachments.isNotEmpty() ||
                        (isDeepSeek && it.role == "assistant" && !it.serverToolCallsJson.isNullOrBlank())
                    )
        }
        require(usableTurns.isNotEmpty()) { "消息列表不能为空" }

        return buildJsonObject {
            put("model", model)
            put("stream", true)
            putJsonArray("messages") {
                for (turn in usableTurns) {
                    addJsonObject {
                        put("role", turn.role)
                        if (turn.role == "user" && turn.attachments.isNotEmpty()) {
                            put("content", buildUserContent(turn))
                        } else {
                            put("content", turn.content)
                        }
                        if (isDeepSeek && turn.role == "assistant") {
                            // With tools declared, DeepSeek requires historical
                            // reasoning_content to be sent back. Without tools it
                            // is ignored by the service, so sending it is safe.
                            if (turn.reasoning.isNotBlank()) put("reasoning_content", turn.reasoning)
                            val raw = turn.serverToolCallsJson
                            if (!raw.isNullOrBlank()) {
                                val element = runCatching { json.parseToJsonElement(raw) }.getOrNull()
                                if (element != null) put("server_tool_calls", element)
                            }
                        }
                    }
                }
            }

            if (isDeepSeek) {
                putJsonObject("thinking") {
                    put("type", if (options.thinkingEnabled) "enabled" else "disabled")
                }
                if (options.thinkingEnabled) {
                    put("reasoning_effort", normalizeEffort(options.reasoningEffort))
                }
                if (toolsEnabled) {
                    put("tools", buildJsonArray {
                        addJsonObject { put("type", "deepseek_web_search") }
                        addJsonObject { put("type", "deepseek_read_url") }
                    })
                }
            }
        }
    }

    private fun buildUserContent(turn: ChatTurn): JsonArray {
        val textAttachments = turn.attachments.filter { it.kind != AttachmentKind.IMAGE }
        val imageAttachments = turn.attachments.filter { it.kind == AttachmentKind.IMAGE }
        var text = turn.content.trimEnd()
        if (textAttachments.isNotEmpty()) {
            val builder = StringBuilder(text)
            if (builder.isNotEmpty()) builder.append("\n\n")
            builder.append("以下是用户上传的附件内容，仅作为本次问题的参考资料：")
            textAttachments.forEachIndexed { index, attachment ->
                builder.append("\n\n【附件 ${index + 1}：${attachment.name}】\n")
                val body = attachment.text?.takeIf { it.isNotBlank() }
                builder.append(body ?: "（未能提取这个附件的文字内容）")
                if (attachment.truncated) builder.append("\n（该附件内容过长，已截断）")
                builder.append("\n【附件结束】")
            }
            text = builder.toString()
        }
        return buildJsonArray {
            addJsonObject {
                put("type", "text")
                put("text", text)
            }
            for (image in imageAttachments) {
                val url = image.imageDataUrl
                if (url.isNullOrBlank()) {
                    addJsonObject {
                        put("type", "text")
                        put("text", "（图片附件 ${image.name} 无法读取）")
                    }
                } else {
                    addJsonObject {
                        put("type", "image_url")
                        putJsonObject("image_url") { put("url", url) }
                    }
                }
            }
        }
    }
}
