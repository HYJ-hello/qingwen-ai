package com.qingwen.ai.network

import com.qingwen.ai.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Parsed metadata of a release, independent from where it was fetched. */
data class UpdateInfo(
    val versionName: String,
    val versionCode: Int? = null,
    val publishedAt: String = "",
    val changelog: List<String> = emptyList(),
    val downloadUrl: String? = null,
    val releaseNotesUrl: String? = null,
    val minimumSupportedVersionCode: Int? = null,
)

data class UpdateCheckResult(
    val info: UpdateInfo,
    val hasUpdate: Boolean,
    val source: String,
    val checkedAt: Long = System.currentTimeMillis(),
)

class UpdateCheckException(message: String) : Exception(message)

object UpdateConfig {
    const val GITHUB_REPO = "HYJ-hello/qingwen-ai"
    const val GITHUB_PAGES_MANIFEST = "https://hyj-hello.github.io/qingwen-ai/update.json"
    const val GITHUB_RAW_MANIFEST =
        "https://raw.githubusercontent.com/HYJ-hello/qingwen-ai/main/docs/update.json"
    const val GITHUB_RELEASE_API =
        "https://api.github.com/repos/HYJ-hello/qingwen-ai/releases/latest"
    const val UPDATE_SITE = "https://hyj-hello.github.io/qingwen-ai/"
}

enum class UpdateSourceKind { MANIFEST, GITHUB_RELEASE }

data class UpdateSource(val label: String, val url: String, val kind: UpdateSourceKind)

/**
 * Parsing and version-comparison helpers are pure so they can be verified with
 * JVM unit tests against the real update.json and GitHub release payload shape.
 */
object UpdateParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val versionCodeMarker = Regex("""qingwen:versionCode\s*=\s*(\d+)""", RegexOption.IGNORE_CASE)
    private val markdownPrefix = Regex("""^\s*(?:[-*+]\s+|#{1,6}\s+)""")

    fun parseManifest(body: String): UpdateInfo? {
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        val versionName = root.text("versionName")?.trim()?.removePrefix("v")?.takeIf { it.isNotBlank() }
            ?: return null
        val versionCode = root.int("versionCode")?.takeIf { it > 0 } ?: return null
        val downloadUrl = secureUrl(root.text("downloadUrl"))
        val releaseNotesUrl = secureUrl(root.text("releaseNotesUrl"))
        if (downloadUrl == null && releaseNotesUrl == null) return null
        val changelog = (root["changelog"] as? JsonArray).orEmpty().mapNotNull { element ->
            (element as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        }
        val minVersion = root.int("minimumSupportedVersionCode")?.takeIf { it > 0 }
        return UpdateInfo(
            versionName = versionName,
            versionCode = versionCode,
            publishedAt = root.text("publishedAt")?.trim().orEmpty(),
            changelog = changelog,
            downloadUrl = downloadUrl,
            releaseNotesUrl = releaseNotesUrl,
            minimumSupportedVersionCode = minVersion,
        )
    }

    fun parseGitHubRelease(body: String): UpdateInfo? {
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        val tag = root.text("tag_name")?.trim()?.removePrefix("v")?.takeIf { it.isNotBlank() } ?: return null
        val htmlUrl = secureUrl(root.text("html_url"))
        val assetUrl = (root["assets"] as? JsonArray).orEmpty().asSequence()
            .mapNotNull { it as? JsonObject }
            .filter { it.text("name")?.endsWith(".apk", ignoreCase = true) == true }
            .firstOrNull { it.text("name")?.contains("debug", ignoreCase = true) != true }
            ?.let { secureUrl(it.text("browser_download_url")) }
        val downloadUrl = assetUrl ?: htmlUrl
        val releaseNotesUrl = htmlUrl
        if (downloadUrl == null && releaseNotesUrl == null) return null
        val rawBody = root.text("body").orEmpty()
        val versionCode = versionCodeMarker.find(rawBody)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val changelog = rawBody.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("<!--") && !it.startsWith("versionCode", ignoreCase = true) }
            .map { markdownPrefix.replace(it, "").trim() }
            .filter { it.isNotEmpty() && it.length <= 220 && !it.startsWith("轻问 AI") }
            .take(10)
            .toList()
        return UpdateInfo(
            versionName = tag,
            versionCode = versionCode,
            publishedAt = root.text("published_at")?.take(10).orEmpty(),
            changelog = changelog,
            downloadUrl = downloadUrl,
            releaseNotesUrl = releaseNotesUrl,
            minimumSupportedVersionCode = null,
        )
    }

    fun isNewer(info: UpdateInfo, currentVersionCode: Int, currentVersionName: String): Boolean {
        val remoteCode = info.versionCode
        if (remoteCode != null) return remoteCode > currentVersionCode
        return compareVersionNames(info.versionName, currentVersionName) > 0
    }

    fun compareVersionNames(left: String, right: String): Int {
        fun parts(value: String): List<Int> = value.trim()
            .removePrefix("v").removePrefix("V")
            .substringBefore('-').substringBefore('+')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
        val a = parts(left)
        val b = parts(right)
        for (index in 0 until maxOf(a.size, b.size)) {
            val diff = a.getOrElse(index) { 0 }.compareTo(b.getOrElse(index) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }

    /** Only absolute HTTPS URLs without embedded credentials are accepted. */
    fun isSecureUpdateUrl(value: String?): Boolean {
        val raw = value?.trim()?.takeIf { it.isNotEmpty() && it.length <= 2048 } ?: return false
        val parsed = raw.toHttpUrlOrNull() ?: return false
        return parsed.scheme == "https" && parsed.username.isEmpty() && parsed.password.isEmpty()
    }

    internal fun secureUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (isSecureUpdateUrl(trimmed)) trimmed else null
    }

    private fun JsonObject.text(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it !is kotlinx.serialization.json.JsonNull }?.contentOrNull

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.takeIf { it !is kotlinx.serialization.json.JsonNull }?.intOrNull
}

class UpdateChecker(
    private val client: OkHttpClient = defaultClient(),
    private val includeDefaultSources: Boolean = true,
) {
    suspend fun check(
        customManifestUrl: String?,
        currentVersionCode: Int,
        currentVersionName: String,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val sources = buildList {
            val custom = customManifestUrl?.trim().orEmpty()
            if (custom.isNotEmpty()) {
                if (UpdateParser.isSecureUpdateUrl(custom)) {
                    add(UpdateSource("自定义更新源", custom, UpdateSourceKind.MANIFEST))
                }
            }
            if (includeDefaultSources) {
                add(UpdateSource("GitHub Pages", UpdateConfig.GITHUB_PAGES_MANIFEST, UpdateSourceKind.MANIFEST))
                add(UpdateSource("GitHub Raw", UpdateConfig.GITHUB_RAW_MANIFEST, UpdateSourceKind.MANIFEST))
                add(UpdateSource("GitHub Releases", UpdateConfig.GITHUB_RELEASE_API, UpdateSourceKind.GITHUB_RELEASE))
            }
        }
        if (sources.isEmpty()) throw UpdateCheckException("没有可用的更新源，请检查更新源地址")
        var lastError: String? = null
        for (source in sources) {
            try {
                val info = fetch(source)
                if (info != null) {
                    return@withContext UpdateCheckResult(
                        info = info,
                        hasUpdate = UpdateParser.isNewer(info, currentVersionCode, currentVersionName),
                        source = source.label,
                    )
                }
                lastError = "${source.label} 返回了无法识别的更新信息"
            } catch (e: UpdateCheckException) {
                lastError = e.message
            } catch (e: Exception) {
                lastError = when (source.kind) {
                    UpdateSourceKind.GITHUB_RELEASE -> "无法连接 GitHub Releases，请检查网络后重试"
                    else -> "无法连接更新服务，请检查网络后重试"
                }
            }
        }
        throw UpdateCheckException(lastError ?: "检查更新失败，请稍后重试")
    }

    private fun fetch(source: UpdateSource): UpdateInfo? {
        if (!UpdateParser.isSecureUpdateUrl(source.url)) {
            throw UpdateCheckException("更新源必须使用 HTTPS")
        }
        val request = Request.Builder()
            .url(source.url)
            .header("Accept", if (source.kind == UpdateSourceKind.GITHUB_RELEASE) "application/vnd.github+json" else "application/json")
            .header("User-Agent", "QingwenAI/${BuildConfig.VERSION_NAME} (Android)")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw UpdateCheckException(
                    when (response.code) {
                        404 -> "尚未找到更新信息（HTTP 404）"
                        403, 429 -> "更新服务请求受限，请稍后再试（HTTP ${response.code}）"
                        else -> "检查更新失败（HTTP ${response.code}）"
                    },
                )
            }
            val body = response.body?.string() ?: return null
            return when (source.kind) {
                UpdateSourceKind.GITHUB_RELEASE -> UpdateParser.parseGitHubRelease(body)
                UpdateSourceKind.MANIFEST -> UpdateParser.parseManifest(body)
            }
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(35, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
