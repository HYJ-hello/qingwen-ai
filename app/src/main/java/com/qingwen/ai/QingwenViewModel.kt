package com.qingwen.ai

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.qingwen.ai.data.ApiProtocol
import com.qingwen.ai.data.AppRepository
import com.qingwen.ai.data.AppSettings
import com.qingwen.ai.data.Attachment
import com.qingwen.ai.data.AttachmentException
import com.qingwen.ai.data.AttachmentKind
import com.qingwen.ai.data.AttachmentLimits
import com.qingwen.ai.data.ChatMessage
import com.qingwen.ai.data.Conversation
import com.qingwen.ai.data.ProviderConfig
import com.qingwen.ai.data.ProviderInput
import com.qingwen.ai.data.ProviderPresets
import com.qingwen.ai.data.ProviderValidation
import com.qingwen.ai.data.ToolCallTrace
import com.qingwen.ai.data.normalizedFor
import com.qingwen.ai.network.ApiErrors
import com.qingwen.ai.network.ChatApiClient
import com.qingwen.ai.network.ChatAttachmentPayload
import com.qingwen.ai.network.ChatOptions
import com.qingwen.ai.network.ChatStreamEvent
import com.qingwen.ai.network.ChatTurn
import com.qingwen.ai.network.EndpointResolver
import com.qingwen.ai.network.UpdateCheckException
import com.qingwen.ai.network.UpdateCheckResult
import com.qingwen.ai.network.UpdateChecker
import com.qingwen.ai.network.UpdateParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class AppUiState(
    val loading: Boolean = true,
    val providers: List<ProviderConfig> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val conversations: List<Conversation> = emptyList(),
    val activeConversationId: String? = null,
    val keysConfigured: Set<String> = emptySet(),
    val streamingConversationId: String? = null,
    val streamingMessageId: String? = null,
    val notice: String? = null,
    val pendingAttachments: List<Attachment> = emptyList(),
    val importingAttachments: Boolean = false,
    val updateChecking: Boolean = false,
    val updateResult: UpdateCheckResult? = null,
    val updateError: String? = null,
) {
    val activeProvider: ProviderConfig?
        get() = providers.firstOrNull { it.id == settings.activeProviderId }

    val currentModel: String?
        get() {
            val provider = activeProvider ?: return null
            return settings.activeModel?.takeIf { it in provider.models } ?: provider.models.firstOrNull()
        }

    val activeConversation: Conversation?
        get() = conversations.firstOrNull { it.id == activeConversationId }

    val isStreaming: Boolean get() = streamingMessageId != null

    val hasActiveKey: Boolean
        get() = activeProvider?.id?.let { it in keysConfigured } == true

    val searchAvailable: Boolean
        get() = activeProvider?.protocol == ApiProtocol.DEEPSEEK &&
            currentModel == ProviderPresets.DEEPSEEK_FLASH

    val searchEffective: Boolean get() = settings.searchEnabled && searchAvailable
}

class QingwenViewModel(
    private val repository: AppRepository,
    private val chatApi: ChatApiClient,
    private val updateChecker: UpdateChecker = UpdateChecker(),
) : ViewModel() {

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private var streamJob: Job? = null

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val data = runCatching { repository.load() }.getOrElse {
            _state.update { s -> s.copy(loading = false, notice = "读取本地数据失败，请重启应用重试") }
            return
        }
        val now = System.currentTimeMillis()
        var needSaveProviders = false
        var providers = data.providers
        if (providers.isEmpty()) {
            providers = listOf(ProviderPresets.deepSeekDefault(now))
            needSaveProviders = true
        }
        val settings = data.settings.normalizedFor(providers)
        val referenced = data.conversations
            .flatMap { it.messages }
            .flatMap { it.attachments }
            .map { it.storedName }
            .toSet()
        runCatching {
            withContext(Dispatchers.IO) { repository.attachments.cleanupOrphans(referenced) }
        }
        if (needSaveProviders || settings != data.settings) {
            runCatching {
                if (needSaveProviders) repository.saveProviders(providers)
                repository.saveSettings(settings)
            }
        }
        _state.update {
            it.copy(
                loading = false,
                providers = providers,
                settings = settings,
                conversations = data.conversations,
                keysConfigured = data.keysConfigured,
            )
        }
    }

    fun consumeNotice() {
        _state.update { it.copy(notice = null) }
    }

    private fun notify(message: String) {
        _state.update { it.copy(notice = message) }
    }

    // ---------------------------------------------------------------------
    // Settings and providers
    // ---------------------------------------------------------------------

    fun setThinkingEnabled(enabled: Boolean) = updateSettings { it.copy(thinkingEnabled = enabled) }

    fun setSearchEnabled(enabled: Boolean) = updateSettings { it.copy(searchEnabled = enabled) }

    fun setReasoningEffort(effort: String) {
        if (effort !in setOf("low", "high", "max")) return
        updateSettings { it.copy(reasoningEffort = effort) }
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = _state.value
        val next = transform(current.settings).normalizedFor(current.providers)
        if (next == current.settings) return
        _state.update { it.copy(settings = next) }
        viewModelScope.launch { runCatching { repository.saveSettings(next) } }
    }

    fun selectModel(providerId: String, model: String) {
        val current = _state.value
        val provider = current.providers.firstOrNull { it.id == providerId } ?: return
        if (model !in provider.models) return
        val next = current.settings.copy(activeProviderId = providerId, activeModel = model)
        if (next == current.settings) return
        _state.update { it.copy(settings = next) }
        viewModelScope.launch { runCatching { repository.saveSettings(next) } }
    }

    /** Saves an optional custom update manifest URL (for Cloudflare or another HTTPS host). */
    fun saveUpdateManifestUrl(url: String): String? {
        val trimmed = url.trim()
        if (trimmed.isNotEmpty() && !UpdateParser.isSecureUpdateUrl(trimmed)) {
            return "请输入以 https:// 开头的更新清单地址，或留空使用默认更新源"
        }
        val current = _state.value
        if (current.settings.updateManifestUrl == trimmed) return null
        val next = current.settings.copy(updateManifestUrl = trimmed)
        _state.update { it.copy(settings = next, updateResult = null, updateError = null) }
        viewModelScope.launch { runCatching { repository.saveSettings(next) } }
        return null
    }

    fun checkForUpdates() {
        val current = _state.value
        if (current.updateChecking) return
        _state.update { it.copy(updateChecking = true, updateError = null) }
        viewModelScope.launch {
            try {
                val result = updateChecker.check(
                    customManifestUrl = current.settings.updateManifestUrl,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    currentVersionName = BuildConfig.VERSION_NAME,
                )
                _state.update { it.copy(updateChecking = false, updateResult = result, updateError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateCheckException) {
                _state.update {
                    it.copy(updateChecking = false, updateError = e.message ?: "检查更新失败，请稍后重试")
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(updateChecking = false, updateError = "检查更新失败，请检查网络后重试")
                }
            }
        }
    }

    /**
     * Validates and persists a provider. Returns a Chinese error message on
     * failure, or null when the provider and optional new key were saved.
     */
    suspend fun saveProvider(input: ProviderInput): String? {
        val before = _state.value
        val existing = input.id?.let { id -> before.providers.firstOrNull { it.id == id } }
        val name = input.name.trim()
        val baseUrl = input.baseUrl.trim().trimEnd('/')
        val key = input.apiKey.trim()

        ProviderValidation.validateName(name)?.let { return it }
        EndpointResolver.validateMessage(baseUrl)?.let { return it }
        val models = input.models.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        ProviderValidation.validateModels(models)?.let { return it }
        val hasExistingKey = existing?.id?.let { it in before.keysConfigured } == true
        ProviderValidation.validateApiKey(key, hasExistingKey)?.let { return it }

        val id = existing?.id ?: UUID.randomUUID().toString()
        val config = ProviderConfig(
            id = id,
            name = name,
            baseUrl = baseUrl,
            protocol = input.protocol,
            models = models,
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
        )
        val providers = if (existing == null) {
            before.providers + config
        } else {
            before.providers.map { if (it.id == id) config else it }
        }
        val settings = before.settings
            .copy(activeProviderId = before.settings.activeProviderId ?: id)
            .normalizedFor(providers)
        val keys = if (key.isNotEmpty()) before.keysConfigured + id else before.keysConfigured

        _state.update { it.copy(providers = providers, settings = settings, keysConfigured = keys) }
        return try {
            if (key.isNotEmpty()) repository.putApiKey(id, key)
            repository.saveProviders(providers)
            repository.saveSettings(settings)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    providers = before.providers,
                    settings = before.settings,
                    keysConfigured = before.keysConfigured,
                )
            }
            "保存失败，请检查存储空间后重试"
        }
    }

    suspend fun deleteProvider(providerId: String): String? {
        if (_state.value.isStreaming) return "请先停止当前回答"
        val before = _state.value
        val target = before.providers.firstOrNull { it.id == providerId } ?: return null
        val providers = before.providers.filterNot { it.id == providerId }
        val settings = before.settings.normalizedFor(providers)
        val keys = before.keysConfigured - providerId
        _state.update { it.copy(providers = providers, settings = settings, keysConfigured = keys) }
        return try {
            repository.deleteApiKey(target.id)
            repository.saveProviders(providers)
            repository.saveSettings(settings)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    providers = before.providers,
                    settings = before.settings,
                    keysConfigured = before.keysConfigured,
                )
            }
            "删除失败，请稍后重试"
        }
    }

    // ---------------------------------------------------------------------
    // Conversation management
    // ---------------------------------------------------------------------

    fun startNewChat() {
        if (_state.value.isStreaming) {
            notify("请先停止当前回答")
            return
        }
        clearPendingAttachments()
        _state.update { it.copy(activeConversationId = null) }
    }

    fun selectConversation(conversationId: String) {
        if (_state.value.isStreaming) {
            notify("请先停止当前回答")
            return
        }
        if (_state.value.conversations.none { it.id == conversationId }) return
        if (_state.value.activeConversationId == conversationId) return
        clearPendingAttachments()
        _state.update { it.copy(activeConversationId = conversationId) }
    }

    fun deleteConversation(conversationId: String) {
        val current = _state.value
        if (current.isStreaming && current.streamingConversationId == conversationId) {
            notify("请先停止当前回答")
            return
        }
        val removedFiles = current.conversations
            .firstOrNull { it.id == conversationId }
            ?.messages
            ?.flatMap { it.attachments }
            .orEmpty()
        if (current.activeConversationId == conversationId) clearPendingAttachments()
        val conversations = current.conversations.filterNot { it.id == conversationId }
        _state.update {
            it.copy(
                conversations = conversations,
                activeConversationId = if (it.activeConversationId == conversationId) null else it.activeConversationId,
            )
        }
        viewModelScope.launch {
            runCatching { repository.saveConversations(conversations) }
            withContext(Dispatchers.IO) {
                runCatching { repository.attachments.deleteAttachments(removedFiles) }
            }
        }
    }

    fun clearAllConversations() {
        if (_state.value.isStreaming) {
            notify("请先停止当前回答")
            return
        }
        _state.update {
            it.copy(
                conversations = emptyList(),
                activeConversationId = null,
                pendingAttachments = emptyList(),
            )
        }
        viewModelScope.launch {
            runCatching { repository.saveConversations(emptyList()) }
                .onFailure { notify("清空失败，请稍后重试") }
            withContext(Dispatchers.IO) {
                runCatching { repository.attachments.clearAll() }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Attachments
    // ---------------------------------------------------------------------

    suspend fun importAttachments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val current = _state.value
        if (current.isStreaming) {
            notify("请先停止当前回答")
            return
        }
        if (current.importingAttachments) return
        val slots = AttachmentLimits.MAX_FILES - current.pendingAttachments.size
        if (slots <= 0) {
            notify("每条消息最多添加 ${AttachmentLimits.MAX_FILES} 个附件")
            return
        }
        _state.update { it.copy(importingAttachments = true) }
        val added = mutableListOf<Attachment>()
        val errors = mutableListOf<String>()
        var totalBytes = current.pendingAttachments.sumOf { it.sizeBytes }
        var totalChars = current.pendingAttachments.sumOf { it.extractedText?.length ?: 0 }
        try {
            for (uri in uris.take(slots)) {
                try {
                    val attachment = repository.attachments.import(uri)
                    if (totalBytes + attachment.sizeBytes > AttachmentLimits.MAX_TOTAL_BYTES) {
                        errors += "${attachment.name}：附件总大小超过 ${AttachmentLimits.MAX_TOTAL_BYTES / 1024 / 1024} MB，未添加"
                        withContext(Dispatchers.IO) { repository.attachments.deleteStored(attachment.storedName) }
                        continue
                    }
                    val chars = attachment.extractedText?.length ?: 0
                    if (totalChars + chars > AttachmentLimits.MAX_TOTAL_TEXT_CHARS) {
                        errors += "${attachment.name}：附件文本总量过长，未添加"
                        withContext(Dispatchers.IO) { repository.attachments.deleteStored(attachment.storedName) }
                        continue
                    }
                    added += attachment
                    totalBytes += attachment.sizeBytes
                    totalChars += chars
                } catch (e: AttachmentException) {
                    errors += e.message ?: "解析附件失败"
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    errors += "读取附件失败，请重试"
                }
            }
            if (uris.size > slots) {
                errors += "每条消息最多添加 ${AttachmentLimits.MAX_FILES} 个附件，多余的已忽略"
            }
        } finally {
            _state.update {
                it.copy(
                    pendingAttachments = it.pendingAttachments + added,
                    importingAttachments = false,
                )
            }
            if (errors.isNotEmpty()) notify(errors.distinct().joinToString("；"))
        }
    }

    fun removePendingAttachment(attachmentId: String) {
        val target = _state.value.pendingAttachments.firstOrNull { it.id == attachmentId } ?: return
        _state.update { state ->
            state.copy(pendingAttachments = state.pendingAttachments.filterNot { it.id == attachmentId })
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.attachments.deleteStored(target.storedName) }
        }
    }

    private fun clearPendingAttachments() {
        val pending = _state.value.pendingAttachments
        if (pending.isEmpty()) return
        _state.update { it.copy(pendingAttachments = emptyList()) }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.attachments.deleteAttachments(pending) }
        }
    }

    suspend fun loadAttachmentBitmap(attachment: Attachment): Bitmap? {
        if (attachment.kind != AttachmentKind.IMAGE) return null
        return withContext(Dispatchers.IO) { repository.attachments.loadPreviewBitmap(attachment) }
    }

    // ---------------------------------------------------------------------
    // Chat generation
    // ---------------------------------------------------------------------

    fun sendMessage(text: String): Boolean {
        val current = _state.value
        if (current.loading || current.isStreaming) return false
        if (current.importingAttachments) {
            notify("附件正在处理中，请稍候")
            return false
        }
        val trimmed = text.trim()
        val attachments = current.pendingAttachments
        if (trimmed.isEmpty() && attachments.isEmpty()) return false

        val provider = current.activeProvider
        if (provider == null) {
            notify("请先在设置中添加一个厂商")
            return false
        }
        val model = current.currentModel
        if (model.isNullOrBlank()) {
            notify("请先在设置中为该厂商填写模型 ID")
            return false
        }
        if (provider.id !in current.keysConfigured) {
            notify("请先在设置中填写 ${provider.name} 的 API Key")
            return false
        }
        if (attachments.size > AttachmentLimits.MAX_FILES) {
            notify("每条消息最多添加 ${AttachmentLimits.MAX_FILES} 个附件")
            return false
        }
        if (attachments.sumOf { it.sizeBytes } > AttachmentLimits.MAX_TOTAL_BYTES) {
            notify("附件总大小不能超过 ${AttachmentLimits.MAX_TOTAL_BYTES / 1024 / 1024} MB，请移除部分附件")
            return false
        }
        if (attachments.sumOf { it.extractedText?.length ?: 0 } > AttachmentLimits.MAX_TOTAL_TEXT_CHARS) {
            notify("附件文本总量过长，请减少附件或缩短内容后再试")
            return false
        }
        if (provider.protocol == ApiProtocol.DEEPSEEK &&
            model != ProviderPresets.DEEPSEEK_FLASH &&
            attachments.any { it.kind == AttachmentKind.IMAGE }
        ) {
            notify("DeepSeek 官方仅 deepseek-flash 支持图片输入，请切换模型或移除图片")
            return false
        }

        val now = System.currentTimeMillis()
        val promptText = trimmed.ifEmpty { "请阅读并分析我上传的附件。" }
        val userMessage = ChatMessage(
            id = UUID.randomUUID().toString(),
            role = ChatMessage.ROLE_USER,
            content = promptText,
            createdAt = now,
            attachments = attachments,
        )
        val existing = current.activeConversation
        val conversation = if (existing == null) {
            Conversation(
                id = UUID.randomUUID().toString(),
                title = deriveTitle(promptText),
                createdAt = now,
                updatedAt = now,
                messages = listOf(userMessage),
            )
        } else {
            existing.copy(
                title = if (existing.messages.isEmpty()) deriveTitle(promptText) else existing.title,
                updatedAt = now,
                messages = existing.messages + userMessage,
            )
        }
        _state.update {
            it.copy(
                conversations = upsert(it.conversations, conversation),
                activeConversationId = conversation.id,
                pendingAttachments = emptyList(),
            )
        }
        startAssistantReply(conversation.id, provider, model)
        return true
    }

    fun retryLast(): Boolean {
        val current = _state.value
        if (current.isStreaming) return false
        val provider = current.activeProvider
        if (provider == null) {
            notify("请先在设置中添加一个厂商")
            return false
        }
        val model = current.currentModel
        if (model.isNullOrBlank()) {
            notify("请先在设置中为该厂商填写模型 ID")
            return false
        }
        if (provider.id !in current.keysConfigured) {
            notify("请先在设置中填写 ${provider.name} 的 API Key")
            return false
        }
        val conversation = current.activeConversation ?: return false
        val last = conversation.messages.lastOrNull() ?: return false
        if (last.isUser) return false
        val updated = conversation.copy(
            messages = conversation.messages.dropLast(1),
            updatedAt = System.currentTimeMillis(),
        )
        _state.update { it.copy(conversations = upsert(it.conversations, updated)) }
        startAssistantReply(updated.id, provider, model)
        return true
    }

    fun stopStreaming() {
        streamJob?.cancel()
    }

    private fun startAssistantReply(conversationId: String, provider: ProviderConfig, model: String) {
        val current = _state.value
        if (current.isStreaming) return
        val conversation = current.conversations.firstOrNull { it.id == conversationId } ?: return
        val assistantId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val assistant = ChatMessage(
            id = assistantId,
            role = ChatMessage.ROLE_ASSISTANT,
            model = model,
            providerName = provider.name,
            createdAt = now,
        )
        val updated = conversation.copy(messages = conversation.messages + assistant, updatedAt = now)
        _state.update {
            it.copy(
                conversations = upsert(it.conversations, updated),
                streamingConversationId = conversationId,
                streamingMessageId = assistantId,
            )
        }
        val options = ChatOptions(
            thinkingEnabled = current.settings.thinkingEnabled,
            searchEnabled = current.settings.searchEnabled,
            reasoningEffort = current.settings.reasoningEffort,
        )

        streamJob = viewModelScope.launch {
            val preparedAt = SystemClock.elapsedRealtime()
            var handedOff = false
            try {
                val apiKey = runCatching { repository.getApiKey(provider.id) }.getOrNull()
                if (apiKey.isNullOrBlank()) {
                    updateAssistant(conversationId, assistantId) {
                        it.copy(error = "无法读取已保存的 API Key，请到设置中重新填写")
                    }
                    handedOff = true
                    finalizeAssistant(conversationId, assistantId, preparedAt, null, false)
                    return@launch
                }
                val history = buildHistory(updated.messages.dropLast(1))
                handedOff = true
                runGeneration(conversationId, assistantId, provider, model, apiKey, history, options)
            } catch (e: CancellationException) {
                if (!handedOff) {
                    withContext(NonCancellable) {
                        finalizeAssistant(conversationId, assistantId, preparedAt, null, true)
                    }
                }
            } catch (e: Exception) {
                if (!handedOff) {
                    updateAssistant(conversationId, assistantId) {
                        it.copy(error = "准备消息内容失败，请重试")
                    }
                    withContext(NonCancellable) {
                        finalizeAssistant(conversationId, assistantId, preparedAt, null, false)
                    }
                }
            }
        }
    }

    private suspend fun runGeneration(
        conversationId: String,
        assistantId: String,
        provider: ProviderConfig,
        model: String,
        apiKey: String,
        history: List<ChatTurn>,
        options: ChatOptions,
    ) {
        val startedAt = SystemClock.elapsedRealtime()
        var firstContentAt: Long? = null
        var cancelled = false
        try {
            chatApi.stream(provider, apiKey, model, history, options).collect { event ->
                when (event) {
                    is ChatStreamEvent.ReasoningDelta -> updateAssistant(conversationId, assistantId) {
                        it.copy(reasoning = it.reasoning + event.text)
                    }

                    is ChatStreamEvent.ContentDelta -> {
                        if (firstContentAt == null) firstContentAt = SystemClock.elapsedRealtime()
                        updateAssistant(conversationId, assistantId) {
                            it.copy(content = it.content + event.text)
                        }
                    }

                    is ChatStreamEvent.ToolProgress -> updateAssistant(conversationId, assistantId) {
                        it.copy(toolCalls = mergeTrace(it.toolCalls, event.trace))
                    }

                    is ChatStreamEvent.ToolsSnapshot -> updateAssistant(conversationId, assistantId) {
                        it.copy(
                            toolCalls = mergeAllTraces(it.toolCalls, event.traces),
                            serverToolCallsJson = event.rawJson,
                        )
                    }

                    is ChatStreamEvent.Citations -> updateAssistant(conversationId, assistantId) {
                        it.copy(citations = event.citations)
                    }

                    is ChatStreamEvent.UsageUpdate -> updateAssistant(conversationId, assistantId) {
                        it.copy(usage = event.usage)
                    }

                    is ChatStreamEvent.Finish -> updateAssistant(conversationId, assistantId) {
                        it.copy(finishReason = event.finishReason)
                    }

                    is ChatStreamEvent.Failed -> updateAssistant(conversationId, assistantId) {
                        it.copy(error = event.message)
                    }

                    is ChatStreamEvent.Done -> Unit
                }
            }
        } catch (e: CancellationException) {
            cancelled = true
        } catch (e: Exception) {
            updateAssistant(conversationId, assistantId) { it.copy(error = ApiErrors.forThrowable(e)) }
        } finally {
            withContext(NonCancellable) {
                finalizeAssistant(conversationId, assistantId, startedAt, firstContentAt, cancelled)
            }
        }
    }

    private suspend fun finalizeAssistant(
        conversationId: String,
        assistantId: String,
        startedAt: Long,
        firstContentAt: Long?,
        cancelled: Boolean,
    ) {
        val endedAt = SystemClock.elapsedRealtime()
        _state.update { state ->
            state.copy(
                conversations = state.conversations.map { conversation ->
                    if (conversation.id != conversationId) {
                        conversation
                    } else {
                        conversation.copy(
                            messages = conversation.messages.map { message ->
                                if (message.id != assistantId) {
                                    message
                                } else {
                                    val timed = message.copy(
                                        stopped = message.stopped || cancelled,
                                        durationMs = endedAt - startedAt,
                                        thinkingMs = if (message.reasoning.isNotEmpty()) {
                                            ((firstContentAt ?: endedAt) - startedAt).coerceAtLeast(0)
                                        } else {
                                            0L
                                        },
                                        error = if (cancelled) null else message.error,
                                    )
                                    normalizeFinished(timed, cancelled)
                                }
                            },
                        )
                    }
                },
                streamingConversationId = null,
                streamingMessageId = null,
            )
        }
        streamJob = null
        withContext(NonCancellable) {
            runCatching { repository.saveConversations(_state.value.conversations) }
        }
    }

    private fun normalizeFinished(message: ChatMessage, cancelled: Boolean): ChatMessage {
        if (cancelled) return message
        if (message.error != null) return message
        when (message.finishReason) {
            "content_filter" -> return message.copy(error = "内容被安全策略拦截，未生成回答")
            "insufficient_system_resource", "aborted" ->
                return message.copy(error = "生成被中断，请稍后重试")
            "tool_calls" -> return message.copy(error = "模型请求了本应用未启用的工具调用")
        }
        if (message.content.isBlank()) {
            return when {
                message.reasoning.isNotBlank() -> message.copy(error = "模型只返回了思考过程，没有生成最终回答，请重试")
                message.toolCalls.isNotEmpty() -> message.copy(error = "模型执行了联网工具，但未生成回答，请重试")
                else -> message.copy(error = "没有收到回复内容，请重试")
            }
        }
        return message
    }

    private fun updateAssistant(
        conversationId: String,
        assistantId: String,
        transform: (ChatMessage) -> ChatMessage,
    ) {
        _state.update { state ->
            state.copy(
                conversations = state.conversations.map { conversation ->
                    if (conversation.id != conversationId) {
                        conversation
                    } else {
                        conversation.copy(
                            updatedAt = System.currentTimeMillis(),
                            messages = conversation.messages.map { message ->
                                if (message.id == assistantId) transform(message) else message
                            },
                        )
                    }
                },
            )
        }
    }

    private suspend fun buildHistory(messages: List<ChatMessage>): List<ChatTurn> = withContext(Dispatchers.IO) {
        messages.mapNotNull { message ->
            if (message.isUser) {
                val outbound = message.attachments.map { attachment ->
                    when (attachment.kind) {
                        AttachmentKind.IMAGE -> ChatAttachmentPayload(
                            name = attachment.name,
                            kind = attachment.kind,
                            imageDataUrl = repository.attachments.imageDataUrl(attachment),
                        )

                        else -> ChatAttachmentPayload(
                            name = attachment.name,
                            kind = attachment.kind,
                            text = attachment.extractedText,
                            truncated = attachment.truncated,
                        )
                    }
                }
                if (message.content.isBlank() && outbound.isEmpty()) {
                    null
                } else {
                    ChatTurn(
                        role = ChatMessage.ROLE_USER,
                        content = message.content,
                        attachments = outbound,
                    )
                }
            } else {
                val hasContent = message.content.isNotBlank()
                val hasTools = !message.serverToolCallsJson.isNullOrBlank()
                if (!hasContent && !hasTools) {
                    null
                } else {
                    ChatTurn(
                        role = ChatMessage.ROLE_ASSISTANT,
                        content = message.content,
                        reasoning = message.reasoning,
                        serverToolCallsJson = message.serverToolCallsJson,
                    )
                }
            }
        }
    }

    private fun deriveTitle(text: String): String {
        val firstLine = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: "新对话"
        return if (firstLine.length > 24) firstLine.take(24).trimEnd() + "…" else firstLine
    }

    private fun upsert(conversations: List<Conversation>, conversation: Conversation): List<Conversation> {
        val replaced = conversations.any { it.id == conversation.id }
        return if (replaced) conversations.map { if (it.id == conversation.id) conversation else it }
        else listOf(conversation) + conversations
    }

    private fun mergeTrace(existing: List<ToolCallTrace>, incoming: ToolCallTrace): List<ToolCallTrace> {
        val index = existing.indexOfFirst { it.id == incoming.id }
        if (index < 0) return existing + incoming
        val old = existing[index]
        val merged = old.copy(
            type = incoming.type.ifBlank { old.type },
            kind = incoming.kind.ifBlank { old.kind },
            actionType = incoming.actionType.ifBlank { old.actionType },
            queries = incoming.queries.takeIf { it.isNotEmpty() } ?: old.queries,
            url = incoming.url ?: old.url,
            pattern = incoming.pattern ?: old.pattern,
            status = when {
                incoming.status == "running" && old.status != "running" -> old.status
                incoming.status.isNotBlank() -> incoming.status
                else -> old.status
            },
            sources = incoming.sources.takeIf { it.isNotEmpty() } ?: old.sources,
            page = incoming.page ?: old.page,
            error = incoming.error ?: old.error,
        )
        return existing.toMutableList().also { it[index] = merged }
    }

    private fun mergeAllTraces(existing: List<ToolCallTrace>, incoming: List<ToolCallTrace>): List<ToolCallTrace> {
        var result = existing
        for (trace in incoming) result = mergeTrace(result, trace)
        return result
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return QingwenViewModel(AppRepository(application), ChatApiClient()) as T
        }
    }
}
