package com.personal.foldbento.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun semverComparisonHandlesVPrefixAndMultiDigitVersions() {
        assertTrue(GitHubReleaseParser.isNewerVersion("v3.4.0", "3.3.0"))
        assertTrue(GitHubReleaseParser.isNewerVersion("v3.10.0", "3.3.0"))
        assertTrue(GitHubReleaseParser.isNewerVersion("4.0.0", "v3.9.9"))
        assertFalse(GitHubReleaseParser.isNewerVersion("v3.3.0", "3.3.0"))
        assertFalse(GitHubReleaseParser.isNewerVersion("v3.2.9", "3.3.0"))
        assertEquals(listOf(3, 3, 0), GitHubReleaseParser.parseVersionParts("v3.3.0-beta1"))
    }

    @Test
    fun parsesGitHubLatestReleaseJsonWithApkAsset() {
        val sampleJson = """
            {
              "tag_name": "v3.4.0",
              "name": "Fold Bento v3.4.0",
              "body": "인앱 업데이트 테스트 릴리스",
              "html_url": "https://github.com/bauman79/fold-bento-launcher/releases/tag/v3.4.0",
              "assets": [
                {
                  "name": "notes.txt",
                  "size": 120,
                  "browser_download_url": "https://example.com/notes.txt"
                },
                {
                  "name": "FoldBentoLauncher-v3.4.0.apk",
                  "size": 9654321,
                  "browser_download_url": "https://github.com/bauman79/fold-bento-launcher/releases/download/v3.4.0/FoldBentoLauncher-v3.4.0.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubReleaseParser.parseLatestReleaseJson(sampleJson)
        assertNotNull(parsed)
        assertEquals("v3.4.0", parsed!!.tagName)
        assertEquals("FoldBentoLauncher-v3.4.0.apk", parsed.apkFileName)
        assertEquals(9654321L, parsed.apkSizeBytes)
        assertTrue(parsed.apkDownloadUrl.endsWith(".apk"))
    }

    @Test
    fun parsesApkUrlFallbackFromReleaseBody() {
        val bodyFallbackJson = """
            {
              "tag_name": "v3.4.0",
              "name": "Fold Bento v3.4.0",
              "body": "업데이트 노트\nAPK_URL: https://github.com/bauman79/fold-bento-launcher/raw/apk-releases/FoldBentoLauncher-v3.4.0.apk",
              "assets": []
            }
        """.trimIndent()
        val parsed = GitHubReleaseParser.parseLatestReleaseJson(bodyFallbackJson)
        assertNotNull(parsed)
        assertEquals("v3.4.0", parsed!!.tagName)
        assertEquals("FoldBentoLauncher-v3.4.0.apk", parsed.apkFileName)
        assertEquals(
            "https://github.com/bauman79/fold-bento-launcher/raw/apk-releases/FoldBentoLauncher-v3.4.0.apk",
            parsed.apkDownloadUrl
        )
    }

    @Test
    fun returnsNullWhenReleaseHasNoApkAsset() {
        val noApkJson = """
            {
              "tag_name": "v3.4.0",
              "name": "No APK",
              "assets": []
            }
        """.trimIndent()
        assertNull(GitHubReleaseParser.parseLatestReleaseJson(noApkJson))
    }
}
