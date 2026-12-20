package com.qingwen.ai.network

import com.qingwen.ai.data.ProviderConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

class ChatApiClient(
    private val client: OkHttpClient = defaultClient(),
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    fun stream(
        provider: ProviderConfig,
        apiKey: String,
        model: String,
        history: List<ChatTurn>,
        options: ChatOptions,
    ): Flow<ChatStreamEvent> = flow {
        val key = apiKey.trim()
        require(key.isNotEmpty()) { "API Key 不能为空" }
        require(key.length <= 4096 && key.none { it.code < 0x20 || it.code == 0x7f }) {
            "API Key 格式无效"
        }
        val endpoint = EndpointResolver.chatEndpoint(provider.baseUrl)
        val body = ChatRequestFactory.buildBody(provider, model, history, options).toString()
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $key")
            .header("Accept", "text/event-stream")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "QingwenAI/1.0 (Android)")
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        emitAll(eventSourceFlow(request))
    }.catch { throwable ->
        if (throwable is CancellationException) throw throwable
        emit(ChatStreamEvent.Failed(ApiErrors.forThrowable(throwable)))
    }

    private fun eventSourceFlow(request: Request): Flow<ChatStreamEvent> = callbackFlow {
        val parser = ChatStreamParser(json)
        var finished = false
        val listener = object : EventSourceListener() {
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                if (finished) return
                val events = parser.feed(data)
                for (event in events) {
                    trySend(event)
                    if (event is ChatStreamEvent.Done || event is ChatStreamEvent.Failed) finished = true
                }
                if (finished) close()
            }

            override fun onClosed(eventSource: EventSource) {
                if (finished) return
                finished = true
                trySend(ChatStreamEvent.Done(parser.finishReason))
                close()
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                if (finished) return
                finished = true
                val message = ApiErrors.fromHttpOrThrowable(response, t)
                trySend(ChatStreamEvent.Failed(message))
                close()
            }
        }
        val source = EventSources.createFactory(client).newEventSource(request, listener)
        awaitClose { source.cancel() }
    }.buffer(Channel.UNLIMITED)

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.MINUTES)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS)
            // Do not follow redirects: never risk sending Authorization to another host.
            .followRedirects(false)
            .followSslRedirects(false)
            // Avoid silently replaying a paid POST request after a transport error.
            .retryOnConnectionFailure(false)
            .build()
    }
}

object ApiErrors {
    private val json = Json { ignoreUnknownKeys = true }
    private val whitespace = Regex("\\s+")

    fun fromHttpOrThrowable(response: Response?, t: Throwable?): String {
        if (response != null) {
            val body = runCatching { response.body?.string() }.getOrNull()
            return http(response.code, body)
        }
        return forThrowable(t)
    }

    fun http(code: Int, body: String?): String {
        val base = when (code) {
            400 -> "请求参数有误"
            401 -> "API Key 无效或已过期"
            402 -> "账户余额不足"
            403 -> "没有权限访问该接口"
            404 -> "接口地址或模型不存在"
            408 -> "请求超时"
            409 -> "请求发生冲突"
            413 -> "请求内容过长"
            422 -> "请求参数无法处理"
            429 -> "请求过于频繁，请稍后重试"
            in 500..599 -> "服务暂时不可用，请稍后重试"
            in 300..399 -> "接口地址发生重定向，请填写最终的 HTTPS 地址"
            else -> "请求失败（HTTP $code）"
        }
        val detail = extractServerMessage(body)
        return if (detail != null && code in setOf(400, 404, 409, 413, 422)) "$base：$detail" else base
    }

    fun forThrowable(t: Throwable?): String = when (t) {
        is SocketTimeoutException -> "请求超时，请检查网络后重试"
        is UnknownHostException -> "无法连接服务器，请检查网络或接口地址"
        is SSLException -> "HTTPS 安全连接失败，请检查接口地址与网络环境"
        is IllegalArgumentException -> t.message?.takeIf { it.isNotBlank() } ?: "请求参数有误"
        is IOException -> "网络连接中断，请稍后重试"
        else -> "请求失败，请稍后重试"
    }

    fun extractServerMessage(body: String?): String? {
        if (body.isNullOrBlank()) return null
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
        val error = root?.get("error")
        val raw = when (error) {
            is JsonObject -> (error["message"] as? JsonPrimitive)?.contentOrNull
            is JsonPrimitive -> error.contentOrNull
            else -> (root?.get("message") as? JsonPrimitive)?.contentOrNull
        } ?: return null
        return raw.replace(whitespace, " ").trim().take(300).takeIf { it.isNotBlank() }
    }
}
