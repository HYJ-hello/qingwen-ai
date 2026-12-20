package com.qingwen.ai.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {
    @Test
    fun parsesHeadingsParagraphsListsQuotesCodeAndDivider() {
        val blocks = MarkdownParser.parse(
            """
            # 标题

            一段 **正文**

            - 第一项
            * 第二项
            1. 第一步
            2) 第二步

            > 一句引用
            > 第二行

            ```kotlin
            val answer = 42
            ```

            ---
            """.trimIndent(),
        )
        assertEquals(
            listOf(
                MarkdownBlock.Heading(1, "标题"),
                MarkdownBlock.Paragraph("一段 **正文**"),
                MarkdownBlock.BulletItem("第一项"),
                MarkdownBlock.BulletItem("第二项"),
                MarkdownBlock.NumberedItem("1", "第一步"),
                MarkdownBlock.NumberedItem("2", "第二步"),
                MarkdownBlock.Quote("一句引用\n第二行"),
                MarkdownBlock.CodeBlock("kotlin", "val answer = 42", true),
                MarkdownBlock.Divider,
            ),
            blocks,
        )
    }

    @Test
    fun unclosedCodeFenceStaysCodeWhileStreaming() {
        val blocks = MarkdownParser.parse("前言\n```python\nprint('hi')\n")
        assertEquals(MarkdownBlock.Paragraph("前言"), blocks[0])
        val code = blocks[1] as MarkdownBlock.CodeBlock
        assertEquals("python", code.language)
        assertEquals("print('hi')", code.code)
        assertFalse(code.closed)
    }

    @Test
    fun handlesWindowsLineEndingsAndEmptyInput() {
        assertTrue(MarkdownParser.parse("").isEmpty())
        val blocks = MarkdownParser.parse("## 小标题\r\n正文\r\n\r\n```\r\nx\r\n```")
        assertEquals(MarkdownBlock.Heading(2, "小标题"), blocks[0])
        assertEquals(MarkdownBlock.Paragraph("正文"), blocks[1])
        assertEquals(MarkdownBlock.CodeBlock("", "x", true), blocks[2])
    }

    @Test
    fun keepsMultiLineParagraphTextTogether() {
        val blocks = MarkdownParser.parse("第一行\n第二行\n\n新段落")
        assertEquals(MarkdownBlock.Paragraph("第一行\n第二行"), blocks[0])
        assertEquals(MarkdownBlock.Paragraph("新段落"), blocks[1])
    }
}
