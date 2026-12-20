package com.qingwen.ai.data

import kotlinx.serialization.Serializable

@Serializable
enum class ApiProtocol {
    /** DeepSeek's official OpenAI-compatible endpoint, including thinking and server-side web tools. */
    DEEPSEEK,

    /** Generic OpenAI-compatible /chat/completions providers. */
    OPENAI_COMPATIBLE,
}

@Serializable
data class ProviderConfig(
    val id: String,
    val name: String,
    val baseUrl: String,
    val protocol: ApiProtocol = ApiProtocol.OPENAI_COMPATIBLE,
    val models: List<String> = emptyList(),
    val createdAt: Long = 0L,
)

@Serializable
data class AppSettings(
    val activeProviderId: String? = null,
    val activeModel: String? = null,
    val thinkingEnabled: Boolean = true,
    val searchEnabled: Boolean = false,
    val reasoningEffort: String = "high",
    /** Optional HTTPS URL of an update.json hosted on Cloudflare / another static host. */
    val updateManifestUrl: String = "",
)

@Serializable
data class Conversation(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messages: List<ChatMessage> = emptyList(),
)

@Serializable
data class ChatMessage(
    val id: String,
    val role: String,
    val content: String = "",
    val reasoning: String = "",
    val thinkingMs: Long = 0L,
    val toolCalls: List<ToolCallTrace> = emptyList(),
    val citations: List<Citation> = emptyList(),
    /**
     * The final `server_tool_calls` array, kept as JSON so it can be returned to
     * DeepSeek verbatim on the next turn. DeepSeek uses its signatures to
     * restore pages read in previous turns.
     */
    val serverToolCallsJson: String? = null,
    val model: String? = null,
    val providerName: String? = null,
    val createdAt: Long = 0L,
    val durationMs: Long = 0L,
    val error: String? = null,
    val finishReason: String? = null,
    val stopped: Boolean = false,
    val usage: UsageInfo? = null,
    /** Files attached to a user message. Empty for assistant messages and older history. */
    val attachments: List<Attachment> = emptyList(),
) {
    val isUser: Boolean get() = role == ROLE_USER

    companion object {
        const val ROLE_USER = "user"
        const val ROLE_ASSISTANT = "assistant"
    }
}

@Serializable
data class ToolCallTrace(
    val id: String,
    val type: String = "",
    val kind: String = "",
    val actionType: String = "",
    val queries: List<String> = emptyList(),
    val url: String? = null,
    val pattern: String? = null,
    val status: String = "running",
    val sources: List<ToolSource> = emptyList(),
    val page: ToolPage? = null,
    val error: String? = null,
)

@Serializable
data class ToolSource(
    val title: String = "",
    val url: String = "",
    val snippet: String = "",
    val siteName: String? = null,
    val publishedAt: String? = null,
)

@Serializable
data class ToolPage(
    val url: String = "",
    val title: String = "",
    val publishedAt: String? = null,
)

@Serializable
data class Citation(
    val url: String,
    val title: String = "",
    val startIndex: Int = 0,
    val endIndex: Int = 0,
)

@Serializable
data class UsageInfo(
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val totalTokens: Int = 0,
    val reasoningTokens: Int = 0,
    val cachedTokens: Int = 0,
    val searchCount: Int = 0,
)

/** Non-persisted provider form payload. */
data class ProviderInput(
    val id: String?,
    val name: String,
    val baseUrl: String,
    val protocol: ApiProtocol,
    val models: List<String>,
    val apiKey: String,
)

fun AppSettings.normalizedFor(providers: List<ProviderConfig>): AppSettings {
    if (providers.isEmpty()) {
        return copy(activeProviderId = null, activeModel = null, reasoningEffort = "high")
    }
    val provider = providers.firstOrNull { it.id == activeProviderId } ?: providers.first()
    val model = activeModel?.takeIf { it in provider.models } ?: provider.models.firstOrNull()
    return copy(
        activeProviderId = provider.id,
        activeModel = model,
        reasoningEffort = reasoningEffort.takeIf { it in EFFORTS } ?: "high",
    )
}

val EFFORTS = setOf("low", "high", "max")
