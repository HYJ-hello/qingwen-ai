package com.qingwen.ai.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.qingwen.ai.util.DocxTextExtractor
import com.qingwen.ai.util.TextDecoding
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Copies a user-selected document into the app sandbox, extracts preview text
 * or validates an image, and deletes the private copy if anything fails.
 * Only the app-generated storedName is ever used for local file paths.
 */
class AttachmentStore(context: Context) {
    private val appContext = context.applicationContext
    private val dir = File(File(appContext.filesDir, "qingwen"), "attachments").apply { mkdirs() }
    private val safeName = Regex("^[A-Za-z0-9._-]+$")
    private val controlChars = Regex("[\\p{Cntrl}]")

    @Volatile
    private var pdfReady = false
    private val pdfLock = Any()

    suspend fun import(uri: Uri): Attachment = withContext(Dispatchers.IO) { importInternal(uri) }

    private data class PickedFile(val name: String, val size: Long, val mimeType: String?)

    private fun importInternal(uri: Uri): Attachment {
        val meta = queryMetadata(uri)
        val kind = AttachmentClassifier.classify(meta.name, meta.mimeType)
            ?: throw AttachmentException("暂不支持此文件类型。目前支持图片、文本/代码、PDF 和 DOCX。")
        if (meta.size > AttachmentLimits.MAX_FILE_BYTES) throw AttachmentException("单个附件不能超过 20 MB")

        val extension = AttachmentClassifier.storageExtension(kind, meta.name, meta.mimeType)
        val storedName = "${UUID.randomUUID()}.$extension"
        val target = File(dir, storedName)
        var total = 0L
        try {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw AttachmentException("无法读取所选文件")
            input.use { source ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = source.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > AttachmentLimits.MAX_FILE_BYTES) {
                            throw AttachmentException("单个附件不能超过 ${AttachmentLimits.MAX_FILE_BYTES / 1024 / 1024} MB")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (total <= 0L) throw AttachmentException("文件内容为空")
            val mime = AttachmentClassifier.normalizeMime(kind, meta.name, meta.mimeType)
            return when (kind) {
                AttachmentKind.IMAGE -> importImage(target, storedName, meta.name, mime, total)
                AttachmentKind.TEXT -> importText(target, storedName, meta.name, mime, total)
                AttachmentKind.PDF -> importPdf(target, storedName, meta.name, mime, total)
                AttachmentKind.DOCX -> importDocx(target, storedName, meta.name, mime, total)
            }
        } catch (e: AttachmentException) {
            target.delete()
            throw e
        } catch (e: CancellationException) {
            target.delete()
            throw e
        } catch (e: Exception) {
            target.delete()
            throw AttachmentException("读取附件失败，请重试")
        }
    }

    private fun queryMetadata(uri: Uri): PickedFile {
        var rawName: String? = null
        var size = -1L
        runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0 && !cursor.isNull(nameIndex)) rawName = cursor.getString(nameIndex)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                }
            }
        }
        val mime = runCatching { appContext.contentResolver.getType(uri) }.getOrNull()
        val fallback = uri.lastPathSegment?.substringAfterLast('/') ?: "附件"
        return PickedFile(cleanName(rawName ?: fallback), size, mime)
    }

    private fun cleanName(raw: String): String {
        val stripped = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace(controlChars, "")
            .trim()
        val base = stripped.ifBlank { "附件" }
        if (base.length <= 160) return base
        val extension = base.substringAfterLast('.', "").take(12)
        return if (extension.isEmpty()) base.take(160)
        else base.take(160 - extension.length - 1) + "." + extension
    }

    private fun importText(
        target: File,
        storedName: String,
        name: String,
        mime: String,
        size: Long,
    ): Attachment {
        val (bytes, fileTooLarge) = readPrefix(target, AttachmentLimits.MAX_TEXT_READ_BYTES)
        // Drop up to four trailing bytes when the prefix was cut, so a split
        // multi-byte UTF-8 character does not trip strict encoding detection.
        val stableBytes = if (fileTooLarge) {
            bytes.copyOf((bytes.size - 4).coerceAtLeast(0))
        } else {
            bytes
        }
        val decoded = TextDecoding.decode(stableBytes)
        if (decoded.indexOf('\u0000') >= 0) {
            throw AttachmentException("文件包含二进制内容，无法作为文本附件")
        }
        val text = decoded.take(AttachmentLimits.MAX_TEXT_CHARS).trim()
        if (text.isBlank()) throw AttachmentException("文本文件为空或无法识别编码")
        val truncated = fileTooLarge || decoded.length > text.length
        return Attachment(
            id = UUID.randomUUID().toString(),
            name = name,
            mimeType = mime,
            sizeBytes = size,
            kind = AttachmentKind.TEXT,
            storedName = storedName,
            extractedText = text,
            truncated = truncated,
        )
    }

    private fun importImage(
        target: File,
        storedName: String,
        name: String,
        mime: String,
        size: Long,
    ): Attachment {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(target.absolutePath, options) }
        val width = options.outWidth
        val height = options.outHeight
        if (width <= 0 || height <= 0) {
            throw AttachmentException("无法读取该图片，请使用 JPEG、PNG、GIF 或 WebP")
        }
        if (width > 8192 || height > 8192) {
            throw AttachmentException("图片单边不能超过 8192 像素，请先压缩或裁剪")
        }
        return Attachment(
            id = UUID.randomUUID().toString(),
            name = name,
            mimeType = mime,
            sizeBytes = size,
            kind = AttachmentKind.IMAGE,
            storedName = storedName,
            imageWidth = width,
            imageHeight = height,
        )
    }

    private fun importPdf(
        target: File,
        storedName: String,
        name: String,
        mime: String,
        size: Long,
    ): Attachment {
        ensurePdfInitialized()
        val document: PDDocument = try {
            PDDocument.load(target)
        } catch (e: InvalidPasswordException) {
            throw AttachmentException("PDF 已加密，暂不支持解析")
        } catch (e: Exception) {
            throw AttachmentException("PDF 解析失败，请确认文件完整且未加密")
        }
        try {
            val pages = document.numberOfPages
            if (pages <= 0) throw AttachmentException("PDF 没有可读取的页面")
            val lastPage = minOf(pages, AttachmentLimits.MAX_PDF_PAGES)
            val extracted = try {
                PDFTextStripper().apply {
                    sortByPosition = true
                    startPage = 1
                    endPage = lastPage
                }.getText(document).trim()
            } catch (e: Exception) {
                throw AttachmentException("PDF 解析失败，请确认文件完整")
            }
            if (extracted.isBlank()) {
                throw AttachmentException("未能从 PDF 中提取到文字（可能是扫描件），可以截图后作为图片发送")
            }
            val text = extracted.take(AttachmentLimits.MAX_TEXT_CHARS)
            return Attachment(
                id = UUID.randomUUID().toString(),
                name = name,
                mimeType = mime,
                sizeBytes = size,
                kind = AttachmentKind.PDF,
                storedName = storedName,
                extractedText = text,
                truncated = extracted.length > text.length || pages > lastPage,
                pageCount = pages,
            )
        } finally {
            runCatching { document.close() }
        }
    }

    private fun importDocx(
        target: File,
        storedName: String,
        name: String,
        mime: String,
        size: Long,
    ): Attachment {
        val result = try {
            DocxTextExtractor.extract(target, AttachmentLimits.MAX_TEXT_CHARS)
        } catch (e: IllegalArgumentException) {
            throw AttachmentException(e.message ?: "DOCX 解析失败")
        } catch (e: Exception) {
            throw AttachmentException("DOCX 解析失败，请确认文件完整")
        }
        val text = result.text.trim()
        if (text.isBlank()) throw AttachmentException("未能从 DOCX 中提取到文字")
        return Attachment(
            id = UUID.randomUUID().toString(),
            name = name,
            mimeType = mime,
            sizeBytes = size,
            kind = AttachmentKind.DOCX,
            storedName = storedName,
            extractedText = text,
            truncated = result.truncated,
        )
    }

    private fun ensurePdfInitialized() {
        synchronized(pdfLock) {
            if (!pdfReady) {
                try {
                    PDFBoxResourceLoader.init(appContext)
                    pdfReady = true
                } catch (e: Exception) {
                    throw AttachmentException("PDF 解析组件初始化失败")
                }
            }
        }
    }

    private fun readPrefix(file: File, limit: Int): Pair<ByteArray, Boolean> {
        file.inputStream().use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (total < limit) {
                val read = input.read(buffer, 0, minOf(buffer.size, limit - total))
                if (read < 0) break
                out.write(buffer, 0, read)
                total += read
            }
            val tooLarge = input.read() != -1
            return out.toByteArray() to tooLarge
        }
    }

    fun loadPreviewBitmap(attachment: Attachment, maxDimension: Int = 1600): Bitmap? {
        if (attachment.kind != AttachmentKind.IMAGE) return null
        val file = fileFor(attachment) ?: return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDimension) sample *= 2
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (t: Throwable) {
            null
        }
    }

    fun imageDataUrl(attachment: Attachment): String? {
        if (attachment.kind != AttachmentKind.IMAGE) return null
        val file = fileFor(attachment) ?: return null
        return try {
            val bytes = file.readBytes()
            if (bytes.isEmpty() || bytes.size > AttachmentLimits.MAX_FILE_BYTES) return null
            val mime = AttachmentClassifier.normalizeMime(AttachmentKind.IMAGE, attachment.name, attachment.mimeType)
            "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            null
        }
    }

    fun deleteStored(storedName: String) {
        safeFile(storedName)?.delete()
    }

    fun deleteAttachments(attachments: List<Attachment>) {
        attachments.forEach { deleteStored(it.storedName) }
    }

    fun clearAll() {
        dir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
        dir.mkdirs()
    }

    /** Removes files left behind by an interrupted import or removed draft. */
    fun cleanupOrphans(referencedNames: Set<String>) {
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in referencedNames) file.delete()
        }
    }

    private fun fileFor(attachment: Attachment): File? = safeFile(attachment.storedName)?.takeIf { it.isFile }

    private fun safeFile(name: String): File? {
        if (!safeName.matches(name)) return null
        val base = dir.canonicalFile
        val candidate = File(base, name).canonicalFile
        return if (candidate.parentFile == base) candidate else null
    }
}
