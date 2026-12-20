package com.qingwen.ai.util

import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.StringReader
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Extracts paragraph text from word/document.xml in a .docx archive without
 * Android dependencies. XML parser features block DOCTYPE/external entities;
 * the entry size and output length are bounded against zip bombs and huge docs.
 */
object DocxTextExtractor {
    data class Result(val text: String, val truncated: Boolean)

    private const val MAX_XML_BYTES = 8 * 1024 * 1024

    fun extract(file: File, maxChars: Int): Result {
        val xml = readDocumentXml(file) ?: throw IllegalArgumentException("DOCX 缺少正文内容")
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        runCatching { factory.isExpandEntityReferences = false }
        runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching { factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        runCatching { factory.isXIncludeAware = false }
        val builder = factory.newDocumentBuilder()
        builder.setEntityResolver { _, _ -> InputSource(StringReader("")) }
        val document = builder.parse(ByteArrayInputStream(xml))
        val result = StringBuilder()
        var truncated = false

        fun appendLimited(part: String) {
            if (truncated) return
            val remaining = maxChars - result.length
            if (remaining <= 0) {
                if (part.isNotEmpty()) truncated = true
                return
            }
            if (part.length <= remaining) {
                result.append(part)
            } else {
                result.append(part.substring(0, remaining))
                truncated = true
            }
        }

        fun walk(node: Node) {
            if (truncated) return
            if (node.nodeType == Node.ELEMENT_NODE) {
                val name = node.localName ?: node.nodeName.substringAfter(':')
                when (name) {
                    "t" -> {
                        appendLimited(node.textContent ?: "")
                        return
                    }

                    "tab" -> {
                        appendLimited("\t")
                        return
                    }

                    "br", "cr" -> {
                        appendLimited("\n")
                        return
                    }
                }
                var child = node.firstChild
                while (child != null) {
                    walk(child)
                    if (truncated) return
                    child = child.nextSibling
                }
                if (name == "p" || name == "tr") appendLimited("\n")
            }
        }

        document.documentElement?.let { walk(it) }
        return Result(result.toString().trim(), truncated)
    }

    private fun readDocumentXml(file: File): ByteArray? {
        ZipInputStream(FileInputStream(file).buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "word/document.xml") {
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_XML_BYTES) {
                            throw IllegalArgumentException("DOCX 正文过大，暂不支持解析")
                        }
                        out.write(buffer, 0, read)
                    }
                    return out.toByteArray()
                }
            }
        }
        return null
    }
}
