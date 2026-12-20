package com.qingwen.ai.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AttachmentClassifierTest {
    @Test
    fun classifiesByExtensionAndMimeType() {
        assertEquals(AttachmentKind.IMAGE, AttachmentClassifier.classify("photo.JPG", "application/octet-stream"))
        assertEquals(AttachmentKind.IMAGE, AttachmentClassifier.classify("diagram.webp", null))
        assertEquals(AttachmentKind.TEXT, AttachmentClassifier.classify("notes.md", "application/octet-stream"))
        assertEquals(AttachmentKind.TEXT, AttachmentClassifier.classify("Main.kt", "text/plain"))
        assertEquals(AttachmentKind.TEXT, AttachmentClassifier.classify("data.json", "application/json"))
        assertEquals(AttachmentKind.TEXT, AttachmentClassifier.classify("no_extension", "text/csv"))
        assertEquals(AttachmentKind.PDF, AttachmentClassifier.classify("report.PDF", "application/octet-stream"))
        assertEquals(AttachmentKind.DOCX, AttachmentClassifier.classify("essay.docx", "application/zip"))
        assertNull(AttachmentClassifier.classify("setup.exe", "application/vnd.microsoft.portable-executable"))
        assertNull(AttachmentClassifier.classify("archive.zip", "application/zip"))
        assertNull(AttachmentClassifier.classify("vector.svg", "image/svg+xml"))
    }

    @Test
    fun normalizesMimeAndStorageExtensions() {
        assertEquals("image/jpeg", AttachmentClassifier.normalizeMime(AttachmentKind.IMAGE, "a.jpeg", null))
        assertEquals("image/png", AttachmentClassifier.normalizeMime(AttachmentKind.IMAGE, "a.png", "image/png"))
        assertEquals("application/pdf", AttachmentClassifier.normalizeMime(AttachmentKind.PDF, "a.pdf", "x"))
        assertEquals(AttachmentLimits.DOCX_MIME, AttachmentClassifier.normalizeMime(AttachmentKind.DOCX, "a.docx", null))
        assertEquals("text/plain", AttachmentClassifier.normalizeMime(AttachmentKind.TEXT, "a.kt", "application/octet-stream"))
        assertEquals("jpg", AttachmentClassifier.storageExtension(AttachmentKind.IMAGE, "a.JPG", null))
        assertEquals("webp", AttachmentClassifier.storageExtension(AttachmentKind.IMAGE, "a.webp", null))
        assertEquals("pdf", AttachmentClassifier.storageExtension(AttachmentKind.PDF, "a.PDF", null))
        assertEquals("docx", AttachmentClassifier.storageExtension(AttachmentKind.DOCX, "a.docx", null))
        assertEquals("kt", AttachmentClassifier.storageExtension(AttachmentKind.TEXT, "Main.kt", null))
        assertEquals("txt", AttachmentClassifier.storageExtension(AttachmentKind.TEXT, "README", "text/plain"))
    }

    @Test
    fun limitsAreSensible() {
        assertEquals(5, AttachmentLimits.MAX_FILES)
        assertEquals(20L * 1024 * 1024, AttachmentLimits.MAX_FILE_BYTES)
        assertEquals(30_000, AttachmentLimits.MAX_TEXT_CHARS)
    }
}
