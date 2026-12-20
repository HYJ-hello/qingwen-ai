package com.qingwen.ai

import com.qingwen.ai.data.Changelog
import com.qingwen.ai.network.UpdateParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UpdateConsistencyTest {
    @Test
    fun changelogAndBuildConfigShareTheSameVersion() {
        val latest = Changelog.releases.first()
        assertEquals(BuildConfig.VERSION_CODE, latest.versionCode)
        assertTrue(BuildConfig.VERSION_NAME.startsWith(latest.versionName))
        val codes = Changelog.releases.map { it.versionCode }
        assertEquals(codes.sortedDescending(), codes)
    }

    @Test
    fun docsManifestMatchesLatestChangelogRelease() {
        val candidates = listOf(File("../docs/update.json"), File("docs/update.json"))
        val file = candidates.firstOrNull { it.isFile }
        assertNotNull("docs/update.json should exist", file)
        val info = UpdateParser.parseManifest(file!!.readText(Charsets.UTF_8))
        assertNotNull(info)
        val latest = Changelog.releases.first()
        assertEquals(latest.versionName, info!!.versionName)
        assertEquals(latest.versionCode, info.versionCode)
        assertTrue(info.downloadUrl!!.contains("/v${latest.versionName}/"))
        assertTrue(info.changelog.isNotEmpty())
    }
}
