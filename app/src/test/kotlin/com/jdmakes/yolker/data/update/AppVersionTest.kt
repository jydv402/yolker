package com.jdmakes.yolker.data.update

import com.jdmakes.yolker.data.PrefsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {
    @Test
    fun `parses valid SemVer tags and rejects malformed or prerelease strings`() {
        assertEquals(SemVer(1, 0, 0), AppVersion.parseSemVer("1.0.0"))
        assertEquals(SemVer(1, 2, 3), AppVersion.parseSemVer("v1.2.3"))
        assertEquals(SemVer(2, 10, 0), AppVersion.parseSemVer("V2.10"))
        assertEquals(SemVer(1, 4, 2), AppVersion.parseSemVer("  v1.4.2+build9  "))

        assertNull(AppVersion.parseSemVer("v1.2.0-beta.1"))
        assertNull(AppVersion.parseSemVer("latest"))
        assertNull(AppVersion.parseSemVer(null))
    }

    @Test
    fun `compares remote version against current app version accurately`() {
        assertTrue(AppVersion.isNewerVersion("1.0.0", "v1.0.1"))
        assertTrue(AppVersion.isNewerVersion("1.2.9", "v1.10.0"))
        assertTrue(AppVersion.isNewerVersion("1.9.9", "2.0.0"))

        assertFalse(AppVersion.isNewerVersion("1.2.0", "v1.2.0"))
        assertFalse(AppVersion.isNewerVersion("2.0.0", "v1.9.9"))
        assertFalse(AppVersion.isNewerVersion("1.0.0", "v1.1.0-alpha01"))
    }

    @Test
    fun `selects primary ABI APK asset before falling back to universal APK`() {
        val arm64 = ReleaseApkAsset("app-arm64-v8a-release.apk", "https://example.com/arm64.apk", 3_100_000L)
        val armeabi = ReleaseApkAsset("app-armeabi-v7a-release.apk", "https://example.com/v7a.apk", 3_000_000L)
        val universal = ReleaseApkAsset("app-universal-release.apk", "https://example.com/uni.apk", 3_500_000L)
        val checksums = ReleaseApkAsset("checksums.txt", "https://example.com/sum.txt", 128L)
        val assets = listOf(checksums, armeabi, arm64, universal)

        assertEquals(arm64, ReleaseAssetMatcher.selectBestApkAsset(assets, listOf("arm64-v8a", "armeabi-v7a")))
        assertEquals(armeabi, ReleaseAssetMatcher.selectBestApkAsset(assets, listOf("armeabi-v7a")))
        assertEquals(universal, ReleaseAssetMatcher.selectBestApkAsset(assets, listOf("riscv64")))
        assertNull(ReleaseAssetMatcher.selectBestApkAsset(listOf(checksums), listOf("arm64-v8a")))
    }

    @Test
    fun `parses GitHub release JSON and ignores drafts and prereleases`() {
        val stableJson = """
            {
              "tag_name": "v1.1.0",
              "name": "Yolker 1.1.0",
              "body": "- Pixel onboarding\n- Auto-update checker",
              "draft": false,
              "prerelease": false,
              "published_at": "2026-11-29T00:00:00Z",
              "html_url": "https://github.com/jydv402/yolker/releases/tag/v1.1.0",
              "assets": [
                {
                  "name": "app-arm64-v8a-release.apk",
                  "browser_download_url": "https://github.com/jydv402/yolker/releases/download/v1.1.0/app-arm64-v8a-release.apk",
                  "size": 3120000
                },
                {
                  "name": "app-universal-release.apk",
                  "browser_download_url": "https://github.com/jydv402/yolker/releases/download/v1.1.0/app-universal-release.apk",
                  "size": 3500000
                }
              ]
            }
        """.trimIndent()

        val result = AppUpdateRepository.parseReleaseJson(
            jsonBody = stableJson,
            currentVersion = "1.0.0",
            supportedAbis = listOf("arm64-v8a"),
        )
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val available = (result as UpdateCheckResult.UpdateAvailable).update
        assertEquals("1.1.0", available.versionName)
        assertEquals("Yolker 1.1.0", available.title)
        assertNotNull(available.apkAsset)
        assertEquals("app-arm64-v8a-release.apk", available.apkAsset?.name)

        val prereleaseJson = stableJson.replace("\"prerelease\": false", "\"prerelease\": true")
        assertEquals(
            UpdateCheckResult.UpToDate,
            AppUpdateRepository.parseReleaseJson(prereleaseJson, "1.0.0", listOf("arm64-v8a")),
        )
    }

    @Test
    fun `enforces 12 hour auto-check cooldown boundary`() {
        val twelveHours = PrefsStore.UPDATE_CHECK_COOLDOWN_MS
        assertTrue(PrefsStore.shouldAutoCheckForUpdate(lastCheckedMs = 0L, nowMs = 1_000L))
        assertFalse(PrefsStore.shouldAutoCheckForUpdate(lastCheckedMs = 1_000L, nowMs = twelveHours))
        assertTrue(PrefsStore.shouldAutoCheckForUpdate(lastCheckedMs = 1_000L, nowMs = 1_000L + twelveHours))
    }
}
