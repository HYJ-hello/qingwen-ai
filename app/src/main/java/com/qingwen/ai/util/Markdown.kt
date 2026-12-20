package com.qingwen.ai.util

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class BulletItem(val text: String) : MarkdownBlock
    data class NumberedItem(val number: String, val text: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String, val closed: Boolean) : MarkdownBlock
    data object Divider : MarkdownBlock
}

/**
 * A small, dependency-free Markdown block parser tuned for chat answers.
 * Unclosed code fences are rendered as code while an answer is still streaming.
 */
object MarkdownParser {
    private val headingRegex = Regex("^(#{1,6})\\s+(.+)$")
    private val bulletRegex = Regex("^\\s*[-*+]\\s+(.+)$")
    private val numberedRegex = Regex("^\\s*(\\d+)[.)]\\s+(.+)$")
    private val fenceRegex = Regex("^\\s*```\\s*([^\\s`]*)\\s*$")
    private val quoteRegex = Regex("^\\s*>\\s?(.*)$")

    fun parse(markdown: String): List<MarkdownBlock> {
        val normalized = markdown.replace("\r\n", "\n").replace('\r', '\n')
        val lines = normalized.split('\n')
        val blocks = mutableListOf<MarkdownBlock>()
        val paragraph = StringBuilder()
        val quote = StringBuilder()
        val code = StringBuilder()
        var inCode = false
        var language = ""

        fun flushParagraph() {
            if (paragraph.isNotBlank()) {
                blocks += MarkdownBlock.Paragraph(paragraph.toString().trim())
                paragraph.clear()
            }
        }

        fun flushQuote() {
            if (quote.isNotBlank()) {
                blocks += MarkdownBlock.Quote(quote.toString().trim())
                quote.clear()
            }
        }

        for (line in lines) {
            if (inCode) {
                val trimmed = line.trim()
                if (trimmed.startsWith("```") && trimmed.removePrefix("```").isBlank()) {
                    blocks += MarkdownBlock.CodeBlock(language, code.toString().trimEnd('\n'), true)
                    code.clear()
                    language = ""
                    inCode = false
                } else {
                    code.append(line).append('\n')
                }
                continue
            }

            val fence = fenceRegex.matchEntire(line)
            if (fence != null) {
                flushParagraph()
                flushQuote()
                inCode = true
                language = fence.groupValues[1]
                code.clear()
                continue
            }

            if (line.isBlank()) {
                flushParagraph()
                flushQuote()
                continue
            }

            val trimmed = line.trim()
            if (isDivider(trimmed)) {
                flushParagraph()
                flushQuote()
                blocks += MarkdownBlock.Divider
                continue
            }

            val heading = headingRegex.matchEntire(trimmed)
            if (heading != null) {
                flushParagraph()
                flushQuote()
                blocks += MarkdownBlock.Heading(heading.groupValues[1].length, heading.groupValues[2].trim())
                continue
            }

            val quoteMatch = quoteRegex.matchEntire(line)
            if (quoteMatch != null) {
                flushParagraph()
                quote.append(quoteMatch.groupValues[1]).append('\n')
                continue
            } else {
                flushQuote()
            }

            val bullet = bulletRegex.matchEntire(line)
            if (bullet != null) {
                flushParagraph()
                blocks += MarkdownBlock.BulletItem(bullet.groupValues[1].trim())
                continue
            }

            val numbered = numberedRegex.matchEntire(trimmed)
            if (numbered != null) {
                flushParagraph()
                blocks += MarkdownBlock.NumberedItem(numbered.groupValues[1], numbered.groupValues[2].trim())
                continue
            }

            paragraph.append(line).append('\n')
        }

        flushParagraph()
        flushQuote()
        if (inCode) {
            blocks += MarkdownBlock.CodeBlock(language, code.toString().trimEnd('\n'), false)
        }
        return blocks
    }

    private fun isDivider(trimmed: String): Boolean {
        if (trimmed.length < 3) return false
        val compact = trimmed.replace(" ", "")
        return compact.all { it == '-' } || compact.all { it == '*' } || compact.all { it == '_' }
    }
}
