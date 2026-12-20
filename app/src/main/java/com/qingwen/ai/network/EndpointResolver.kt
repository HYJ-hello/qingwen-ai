package com.qingwen.ai.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object EndpointResolver {
    private const val CHAT_SUFFIX = "/chat/completions"

    /**
     * Accepts a base URL (https://api.deepseek.com, https://host/v1) or a full
     * chat-completions URL, and always returns an HTTPS endpoint.
     */
    fun chatEndpoint(baseUrl: String): HttpUrl {
        val raw = baseUrl.trim()
        require(raw.isNotEmpty()) { "接口地址不能为空" }
        val parsed = raw.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("接口地址格式无效，请填写完整的 HTTPS 地址")
        require(parsed.scheme == "https") { "为保证 API Key 安全，接口地址必须使用 HTTPS" }
        require(parsed.username.isEmpty() && parsed.password.isEmpty()) {
            "接口地址不能包含用户名或密码"
        }
        require(parsed.query == null && parsed.fragment == null) {
            "接口地址不能包含查询参数或 # 片段"
        }
        val path = parsed.encodedPath.trimEnd('/')
        val finalPath = if (path.endsWith(CHAT_SUFFIX)) path else path + CHAT_SUFFIX
        return parsed.newBuilder()
            .encodedPath(finalPath.ifEmpty { CHAT_SUFFIX })
            .query(null)
            .fragment(null)
            .build()
    }

    fun validateMessage(baseUrl: String): String? {
        return runCatching { chatEndpoint(baseUrl) }.exceptionOrNull()?.message
            ?: if (baseUrl.isBlank()) "接口地址不能为空" else null
    }
}
