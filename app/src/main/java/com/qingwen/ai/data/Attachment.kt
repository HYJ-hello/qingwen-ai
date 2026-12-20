package com.qingwen.ai.data

import kotlinx.serialization.Serializable

@Serializable
enum class AttachmentKind {
    IMAGE,
    TEXT,
    PDF,
    DOCX,
}

@Serializable
data class Attachment(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val kind: AttachmentKind,
    /** Random file name inside the app-private attachments directory. */
    val storedName: String,
    /** Extracted text for TEXT / PDF / DOCX attachments; null for images. */
    val extractedText: String? = null,
    val truncated: Boolean = false,
    val pageCount: Int? = null,
    val imageWidth: Int? = null,
    val imageHeight: Int? = null,
)

class AttachmentException(message: String) : Exception(message)

object AttachmentLimits {
    const val MAX_FILES = 5
    const val MAX_FILE_BYTES = 20L * 1024 * 1024
    const val MAX_TOTAL_BYTES = 30L * 1024 * 1024
    const val MAX_TEXT_CHARS = 30_000
    const val MAX_TOTAL_TEXT_CHARS = 120_000
    const val MAX_TEXT_READ_BYTES = 2 * 1024 * 1024
    const val MAX_PDF_PAGES = 200
    const val DOCX_MIME = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
}

/** Pure classification/normalisation helpers shared by the picker and request layer. */
object AttachmentClassifier {
    private val imageExtensions = setOf("jpg", "jpeg", "png", "gif", "webp")
    private val supportedImageMimes = setOf("image/jpeg", "image/jpg", "image/png", "image/gif", "image/webp")
    private val textExtensions = setOf(
        "txt", "md", "markdown", "csv", "tsv", "json", "jsonl", "xml", "html", "htm",
        "css", "js", "mjs", "cjs", "ts", "tsx", "jsx", "kt", "kts", "java", "py", "rb",
        "go", "rs", "c", "h", "cc", "cpp", "hpp", "cs", "php", "swift", "sql", "sh",
        "bash", "zsh", "bat", "cmd", "ps1", "yaml", "yml", "toml", "ini", "cfg", "conf",
        "properties", "gradle", "log", "tex", "srt", "vtt",
    )
    private val textMimes = setOf(
        "application/json", "application/xml", "application/javascript", "application/x-javascript",
        "application/x-yaml", "application/yaml", "application/sql", "application/x-sh",
        "application/x-httpd-php", "application/x-ndjson", "application/toml", "application/graphql",
    )

    fun extensionOf(fileName: String): String {
        val base = fileName.substringAfterLast('/').substringAfterLast('\\')
        val dot = base.lastIndexOf('.')
        if (dot <= 0 || dot == base.lastIndex) return ""
        return base.substring(dot + 1).lowercase().filter { it.isLetterOrDigit() }.take(12)
    }

    fun classify(fileName: String, mimeType: String?): AttachmentKind? {
        val ext = extensionOf(fileName)
        val mime = mimeType?.lowercase()?.substringBefore(';')?.trim().orEmpty()
        return when {
            ext in imageExtensions -> AttachmentKind.IMAGE
            ext in textExtensions -> AttachmentKind.TEXT
            ext == "pdf" -> AttachmentKind.PDF
            ext == "docx" -> AttachmentKind.DOCX
            mime == "application/pdf" -> AttachmentKind.PDF
            mime == AttachmentLimits.DOCX_MIME -> AttachmentKind.DOCX
            mime in supportedImageMimes -> AttachmentKind.IMAGE
            mime.startsWith("text/") || mime in textMimes -> AttachmentKind.TEXT
            else -> null
        }
    }

    fun normalizeMime(kind: AttachmentKind, fileName: String, reportedMime: String?): String {
        val ext = extensionOf(fileName)
        val mime = reportedMime?.lowercase()?.substringBefore(';')?.trim()
        return when (kind) {
            AttachmentKind.IMAGE -> when (ext) {
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "gif" -> "image/gif"
                "webp" -> "image/webp"
                else -> mime?.takeIf { it in supportedImageMimes }?.let {
                    if (it == "image/jpg") "image/jpeg" else it
                } ?: "image/jpeg"
            }

            AttachmentKind.PDF -> "application/pdf"
            AttachmentKind.DOCX -> AttachmentLimits.DOCX_MIME
            AttachmentKind.TEXT -> {
                if (!mime.isNullOrBlank() && (mime.startsWith("text/") || mime in textMimes)) mime
                else "text/plain"
            }
        }
    }

    fun storageExtension(kind: AttachmentKind, fileName: String, mimeType: String?): String {
        return when (kind) {
            AttachmentKind.IMAGE -> when (normalizeMime(kind, fileName, mimeType)) {
                "image/png" -> "png"
                "image/gif" -> "gif"
                "image/webp" -> "webp"
                else -> "jpg"
            }

            AttachmentKind.PDF -> "pdf"
            AttachmentKind.DOCX -> "docx"
            AttachmentKind.TEXT -> extensionOf(fileName).ifBlank { "txt" }
        }
    }

    fun kindLabel(kind: AttachmentKind): String = when (kind) {
        AttachmentKind.IMAGE -> "图片"
        AttachmentKind.TEXT -> "文本"
        AttachmentKind.PDF -> "PDF"
        AttachmentKind.DOCX -> "DOCX"
    }

    fun supportedImageMimeSet(): Set<String> = supportedImageMimes
}
