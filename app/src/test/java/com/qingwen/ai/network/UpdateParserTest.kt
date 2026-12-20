package com.qingwen.ai.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateParserTest {
    private val manifest = """
        {
          "versionName": "1.2.0",
          "versionCode": 3,
          "publishedAt": "2026-12-20",
          "changelog": ["新增在线检查更新", "新增软件内更新日志"],
          "downloadUrl": "https://github.com/HYJ-hello/qingwen-ai/releases/download/v1.2.0/qingwen-ai-1.2.0.apk",
          "releaseNotesUrl": "https://hyj-hello.github.io/qingwen-ai/#changelog",
          "minimumSupportedVersionCode": 1
        }
    """.trimIndent()

    @Test
    fun parsesStaticUpdateManifest() {
        val info = UpdateParser.parseManifest(manifest)
        assertNotNull(info)
        assertEquals("1.2.0", info?.versionName)
        assertEquals(3, info?.versionCode)
        assertEquals("2026-12-20", info?.publishedAt)
        assertEquals(listOf("新增在线检查更新", "新增软件内更新日志"), info?.changelog)
        assertEquals(1, info?.minimumSupportedVersionCode)
        assertTrue(info!!.downloadUrl!!.startsWith("https://github.com/"))
        assertTrue(UpdateParser.isNewer(info, currentVersionCode = 2, currentVersionName = "1.1.0"))
        assertFalse(UpdateParser.isNewer(info, currentVersionCode = 3, currentVersionName = "1.2.0"))
    }

    @Test
    fun rejectsManifestWithUnsafeOrMissingMetadata() {
        assertNull(UpdateParser.parseManifest("not json"))
        assertNull(
            UpdateParser.parseManifest(
                """{"versionName":"9.9.9","versionCode":99,"downloadUrl":"http://example.com/a.apk","releaseNotesUrl":"http://example.com/notes"}""",
            ),
        )
        assertNull(
            UpdateParser.parseManifest(
                """{"versionName":"9.9.9","versionCode":99,"downloadUrl":"https://user:pass@example.com/a.apk"}""",
            ),
        )
        assertNull(UpdateParser.parseManifest("""{"versionName":"9.9.9"}"""))
        assertNull(UpdateParser.parseManifest("""{"versionName":"9.9.9","versionCode":0,"downloadUrl":"https://example.com/a.apk"}"""))
    }

    @Test
    fun parsesGitHubReleaseApiPayloadAndPicksReleaseApk() {
        val body = """
            {
              "tag_name": "v1.2.0",
              "html_url": "https://github.com/HYJ-hello/qingwen-ai/releases/tag/v1.2.0",
              "published_at": "2026-12-20T12:00:00Z",
              "body": "<!-- qingwen:versionCode=3 -->\n- 新增在线检查更新\n- 新增软件内更新日志\n- 新增项目介绍网站",
              "assets": [
                {"name":"qingwen-ai-1.2.0-debug.apk","browser_download_url":"https://github.com/HYJ-hello/qingwen-ai/releases/download/v1.2.0/qingwen-ai-1.2.0-debug.apk"},
                {"name":"qingwen-ai-1.2.0.apk","browser_download_url":"https://github.com/HYJ-hello/qingwen-ai/releases/download/v1.2.0/qingwen-ai-1.2.0.apk"}
              ]
            }
        """.trimIndent()
        val info = UpdateParser.parseGitHubRelease(body)
        assertNotNull(info)
        assertEquals("1.2.0", info?.versionName)
        assertEquals(3, info?.versionCode)
        assertEquals("2026-12-20", info?.publishedAt)
        assertEquals(3, info?.changelog?.size)
        assertEquals(
            "https://github.com/HYJ-hello/qingwen-ai/releases/download/v1.2.0/qingwen-ai-1.2.0.apk",
            info?.downloadUrl,
        )
        assertEquals("https://github.com/HYJ-hello/qingwen-ai/releases/tag/v1.2.0", info?.releaseNotesUrl)
    }

    @Test
    fun comparesSemanticVersionsWhenReleaseHasNoVersionCodeMarker() {
        val body = """
            {
              "tag_name": "v1.10.0",
              "html_url": "https://github.com/HYJ-hello/qingwen-ai/releases/tag/v1.10.0",
              "body": "- 更新",
              "assets": []
            }
        """.trimIndent()
        val info = UpdateParser.parseGitHubRelease(body)
        assertNotNull(info)
        assertNull(info?.versionCode)
        assertTrue(UpdateParser.isNewer(info!!, currentVersionCode = 3, currentVersionName = "1.2.0-debug"))
        assertTrue(UpdateParser.compareVersionNames("1.10.0", "1.9.9") > 0)
        assertTrue(UpdateParser.compareVersionNames("v1.2.0-debug", "1.2.0") == 0)
        assertTrue(UpdateParser.compareVersionNames("1.2.1", "1.2.0") > 0)
    }

    @Test
    fun validatesHttpsUpdateUrls() {
        assertTrue(UpdateParser.isSecureUpdateUrl("https://hyj-hello.github.io/qingwen-ai/update.json"))
        assertTrue(UpdateParser.isSecureUpdateUrl("https://qingwen-update.example.workers.dev/update.json"))
        assertFalse(UpdateParser.isSecureUpdateUrl("http://example.com/update.json"))
        assertFalse(UpdateParser.isSecureUpdateUrl("https://user:pass@example.com/update.json"))
        assertFalse(UpdateParser.isSecureUpdateUrl("not a url"))
        assertFalse(UpdateParser.isSecureUpdateUrl(""))
        assertFalse(UpdateParser.isSecureUpdateUrl(null))
    }
}
