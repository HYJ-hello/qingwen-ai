package com.qingwen.ai.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocxTextExtractorTest {
    private fun makeDocx(xml: String?, entryName: String = "word/document.xml"): File {
        val file = File.createTempFile("qingwen-docx-", ".docx")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            if (xml != null) {
                zip.putNextEntry(ZipEntry(entryName))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            } else {
                zip.putNextEntry(ZipEntry("other.txt"))
                zip.write("nothing".toByteArray())
                zip.closeEntry()
            }
        }
        file.deleteOnExit()
        return file
    }

    @Test
    fun extractsParagraphsTabsAndLineBreaks() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>你好，</w:t></w:r><w:r><w:t>世界</w:t></w:r></w:p>
                <w:p><w:r><w:t>A</w:t><w:tab/><w:t>B</w:t><w:br/><w:t>C</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent()
        val result = DocxTextExtractor.extract(makeDocx(xml), 1000)
        assertEquals("你好，世界\nA\tB\nC", result.text)
        assertFalse(result.truncated)
    }

    @Test
    fun marksOutputTruncatedAtLimit() {
        val xml = """<w:document xmlns:w="w"><w:body><w:p><w:r><w:t>1234567890</w:t></w:r></w:p></w:body></w:document>"""
        val result = DocxTextExtractor.extract(makeDocx(xml), 4)
        assertEquals("1234", result.text)
        assertTrue(result.truncated)
    }

    @Test
    fun rejectsDocumentWithoutMainPart() {
        assertThrows(IllegalArgumentException::class.java) {
            DocxTextExtractor.extract(makeDocx(null), 1000)
        }
    }
}
