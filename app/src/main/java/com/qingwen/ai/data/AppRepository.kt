package com.qingwen.ai.data

import android.content.Context
import com.qingwen.ai.security.KeystoreSecretStore
import com.qingwen.ai.security.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream

data class LoadedData(
    val providers: List<ProviderConfig>,
    val settings: AppSettings,
    val conversations: List<Conversation>,
    val keysConfigured: Set<String>,
)

class AppRepository(
    context: Context,
    private val secretStore: SecretStore = KeystoreSecretStore(context),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }
    private val dir = File(context.applicationContext.filesDir, "qingwen").apply { mkdirs() }
    private val writeMutex = Mutex()
    val attachments: AttachmentStore = AttachmentStore(context.applicationContext)

    suspend fun load(): LoadedData = withContext(Dispatchers.IO) {
        val providers = readList(ProviderConfig.serializer(), PROVIDERS_FILE).orEmpty()
        val settings = readText(SETTINGS_FILE)?.let {
            runCatching { json.decodeFromString(AppSettings.serializer(), it) }.getOrNull()
        } ?: AppSettings()
        val conversations = readList(Conversation.serializer(), CONVERSATIONS_FILE)
            .orEmpty()
            .sortedByDescending { it.updatedAt }
        val keys = providers.filter { secretStore.contains(it.id) }.map { it.id }.toSet()
        LoadedData(providers, settings, conversations, keys)
    }

    suspend fun saveProviders(providers: List<ProviderConfig>) = io {
        writeAtomic(PROVIDERS_FILE, json.encodeToString(ListSerializer(ProviderConfig.serializer()), providers))
    }

    suspend fun saveSettings(settings: AppSettings) = io {
        writeAtomic(SETTINGS_FILE, json.encodeToString(AppSettings.serializer(), settings))
    }

    suspend fun saveConversations(conversations: List<Conversation>) = io {
        writeAtomic(
            CONVERSATIONS_FILE,
            json.encodeToString(ListSerializer(Conversation.serializer()), conversations),
        )
    }

    suspend fun putApiKey(providerId: String, apiKey: String) = withContext(Dispatchers.IO) {
        secretStore.save(providerId, apiKey)
    }

    suspend fun getApiKey(providerId: String): String? = withContext(Dispatchers.IO) {
        secretStore.read(providerId)?.trim()?.takeIf { it.isNotEmpty() }
    }

    suspend fun deleteApiKey(providerId: String) = withContext(Dispatchers.IO) {
        secretStore.delete(providerId)
    }

    private suspend fun io(block: () -> Unit) = withContext(Dispatchers.IO) {
        writeMutex.withLock { block() }
    }

    private fun <T> readList(serializer: kotlinx.serialization.KSerializer<T>, name: String): List<T>? {
        val text = readText(name) ?: return null
        return runCatching { json.decodeFromString(ListSerializer(serializer), text) }.getOrNull()
    }

    private fun readText(name: String): String? {
        val file = File(dir, name)
        if (!file.exists()) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    private fun writeAtomic(name: String, text: String) {
        val target = File(dir, name)
        val tmp = File(dir, "$name.tmp")
        FileOutputStream(tmp).use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    private companion object {
        const val PROVIDERS_FILE = "providers.json"
        const val SETTINGS_FILE = "settings.json"
        const val CONVERSATIONS_FILE = "conversations.json"
    }
}
