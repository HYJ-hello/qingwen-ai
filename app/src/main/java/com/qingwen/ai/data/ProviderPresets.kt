package com.qingwen.ai.data

data class ProviderPreset(
    val id: String,
    val name: String,
    val baseUrl: String,
    val protocol: ApiProtocol,
    val models: List<String>,
    val description: String,
)

/**
 * Convenience presets only pre-fill the endpoint. Model IDs change frequently,
 * so all presets except DeepSeek's official one are editable and leave the
 * model list for the user to fill from the vendor's documentation.
 */
object ProviderPresets {
    const val DEEPSEEK_FLASH = "deepseek-flash"
    const val DEEPSEEK_PRO = "deepseek-v4-pro"
    const val CUSTOM_ID = "custom"

    val deepSeek = ProviderPreset(
        id = "deepseek",
        name = "DeepSeek 官方",
        baseUrl = "https://api.deepseek.com",
        protocol = ApiProtocol.DEEPSEEK,
        models = listOf(DEEPSEEK_FLASH, DEEPSEEK_PRO),
        description = "官方协议 · 深度思考 · 联网搜索",
    )

    val all: List<ProviderPreset> = listOf(
        deepSeek,
        ProviderPreset(
            id = "openai",
            name = "OpenAI",
            baseUrl = "https://api.openai.com/v1",
            protocol = ApiProtocol.OPENAI_COMPATIBLE,
            models = emptyList(),
            description = "OpenAI 兼容接口",
        ),
        ProviderPreset(
            id = "openrouter",
            name = "OpenRouter",
            baseUrl = "https://openrouter.ai/api/v1",
            protocol = ApiProtocol.OPENAI_COMPATIBLE,
            models = emptyList(),
            description = "聚合多个模型厂商",
        ),
        ProviderPreset(
            id = "siliconflow",
            name = "硅基流动",
            baseUrl = "https://api.siliconflow.cn/v1",
            protocol = ApiProtocol.OPENAI_COMPATIBLE,
            models = emptyList(),
            description = "OpenAI 兼容接口",
        ),
        ProviderPreset(
            id = "moonshot",
            name = "月之暗面 Kimi",
            baseUrl = "https://api.moonshot.cn/v1",
            protocol = ApiProtocol.OPENAI_COMPATIBLE,
            models = emptyList(),
            description = "OpenAI 兼容接口",
        ),
        ProviderPreset(
            id = "dashscope",
            name = "阿里云百炼",
            baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
            protocol = ApiProtocol.OPENAI_COMPATIBLE,
            models = emptyList(),
            description = "OpenAI 兼容模式",
        ),
        ProviderPreset(
            id = "zhipu",
            name = "智谱 AI",
            baseUrl = "https://open.bigmodel.cn/api/paas/v4",
            protocol = ApiProtocol.OPENAI_COMPATIBLE,
            models = emptyList(),
            description = "OpenAI 兼容接口",
        ),
        ProviderPreset(
            id = "gemini",
            name = "Google Gemini",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
            protocol = ApiProtocol.OPENAI_COMPATIBLE,
            models = emptyList(),
            description = "Gemini OpenAI 兼容层",
        ),
        ProviderPreset(
            id = CUSTOM_ID,
            name = "自定义厂商",
            baseUrl = "",
            protocol = ApiProtocol.OPENAI_COMPATIBLE,
            models = emptyList(),
            description = "任意 OpenAI 兼容接口",
        ),
    )

    fun byId(id: String?): ProviderPreset = all.firstOrNull { it.id == id } ?: all.last()

    fun matchingId(config: ProviderConfig): String {
        return all.firstOrNull {
            it.protocol == config.protocol && it.baseUrl.trimEnd('/') == config.baseUrl.trimEnd('/')
        }?.id ?: CUSTOM_ID
    }

    fun deepSeekDefault(now: Long = System.currentTimeMillis()): ProviderConfig = ProviderConfig(
        id = "deepseek-official",
        name = deepSeek.name,
        baseUrl = deepSeek.baseUrl,
        protocol = ApiProtocol.DEEPSEEK,
        models = deepSeek.models,
        createdAt = now,
    )
}
