package com.qingwen.ai.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.charset.Charset

class TextDecodingTest {
    @Test
    fun decodesUtf8AndBomVariants() {
        assertEquals("你好，轻问", TextDecoding.decode("你好，轻问".toByteArray(Charsets.UTF_8)))
        val withBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "BOM 文本".toByteArray(Charsets.UTF_8)
        assertEquals("BOM 文本", TextDecoding.decode(withBom))
        val utf16le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "小端".toByteArray(Charsets.UTF_16LE)
        assertEquals("小端", TextDecoding.decode(utf16le))
        val utf16be = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + "大端".toByteArray(Charsets.UTF_16BE)
        assertEquals("大端", TextDecoding.decode(utf16be))
    }

    @Test
    fun fallsBackToGb18030ForLegacyChineseText() {
        val gbk = "简体中文 GBK 编码测试".toByteArray(Charset.forName("GB18030"))
        assertEquals("简体中文 GBK 编码测试", TextDecoding.decode(gbk))
    }
}
