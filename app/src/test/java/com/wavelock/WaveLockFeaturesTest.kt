package com.wavelock

import com.wavelock.radio.SriLankaCarrierId
import com.wavelock.radio.VoLteHelper
import com.wavelock.ui.mapMbpsToGaugeFraction
import com.wavelock.update.WaveLockUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveLockFeaturesTest {

    @Test
    fun speedGaugeLogarithmicScaleMapsRealWorldMbpsSmoothly() {
        assertEquals(0f, mapMbpsToGaugeFraction(0.0), 0.001f)
        assertTrue(mapMbpsToGaugeFraction(5.0) in 0.35f..0.42f)
        assertTrue(mapMbpsToGaugeFraction(15.0) in 0.56f..0.63f)
        assertTrue(mapMbpsToGaugeFraction(50.0) in 0.82f..0.88f)
        assertEquals(1.0f, mapMbpsToGaugeFraction(150.0), 0.001f)
    }

    @Test
    fun semanticVersionComparisonHandlesMajorMinorPatchAndPrefixes() {
        assertTrue(WaveLockUpdateChecker.isVersionNewer("v1.3", "1.2"))
        assertTrue(WaveLockUpdateChecker.isVersionNewer("1.10", "1.2"))
        assertTrue(WaveLockUpdateChecker.isVersionNewer("v1.2.1", "1.2"))
        assertTrue(WaveLockUpdateChecker.isVersionNewer("2.0", "1.9.9"))
        assertFalse(WaveLockUpdateChecker.isVersionNewer("v1.2", "1.2"))
        assertFalse(WaveLockUpdateChecker.isVersionNewer("1.1", "1.2"))
    }

    @Test
    fun githubReleaseParserExtractsNewerApkAssetAndRejectsDraftOrInsecure() {
        val json = """
            {
              "html_url": "https://github.com/Noname24-bot/WaveLock/releases/tag/v1.3",
              "tag_name": "v1.3",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 128,
                  "browser_download_url": "https://github.com/Noname24-bot/WaveLock/releases/download/v1.3/checksums.txt"
                },
                {
                  "name": "WaveLock-v1.3.apk",
                  "size": 1184200,
                  "browser_download_url": "https://github.com/Noname24-bot/WaveLock/releases/download/v1.3/WaveLock-v1.3.apk"
                }
              ],
              "body": "## What's New\n- Faster 5G handoff\n- Smoother animations"
            }
        """.trimIndent()

        val newer = WaveLockUpdateChecker.parseGitHubReleaseJson(json, currentVersionName = "1.2")
        assertNotNull(newer)
        assertEquals("v1.3", newer!!.tagName)
        assertEquals("1.3", newer.versionName)
        assertEquals(1184200L, newer.apkSizeBytes)
        assertEquals(
            "https://github.com/Noname24-bot/WaveLock/releases/download/v1.3/WaveLock-v1.3.apk",
            newer.apkUrl
        )
        assertTrue(newer.notes.contains("Faster 5G handoff"))

        // Same or newer installed version returns null
        assertNull(WaveLockUpdateChecker.parseGitHubReleaseJson(json, currentVersionName = "1.3"))
        assertNull(WaveLockUpdateChecker.parseGitHubReleaseJson(json, currentVersionName = "1.4"))

        // Draft and prerelease must be ignored
        assertNull(
            WaveLockUpdateChecker.parseGitHubReleaseJson(
                json.replace("\"draft\": false", "\"draft\": true"),
                currentVersionName = "1.0"
            )
        )
        assertNull(
            WaveLockUpdateChecker.parseGitHubReleaseJson(
                json.replace("\"prerelease\": false", "\"prerelease\": true"),
                currentVersionName = "1.0"
            )
        )

        // Insecure http:// APK download URL must be rejected
        assertNull(
            WaveLockUpdateChecker.parseGitHubReleaseJson(
                json.replace("https://github.com/Noname24-bot/WaveLock/releases/download", "http://github.com/Noname24-bot/WaveLock/releases/download"),
                currentVersionName = "1.0"
            )
        )
    }

    @Test
    fun volteHelperProvidesGuidesForAllFourSriLankaCarriers() {
        val dialog = VoLteHelper.guideFor(SriLankaCarrierId.DIALOG)
        assertEquals("678", dialog.smsNumber)
        assertEquals("ACT VOLTE", dialog.smsBody)

        val mobitel = VoLteHelper.guideFor(SriLankaCarrierId.MOBITEL)
        assertEquals("#444#", mobitel.dialCode)

        val hutch = VoLteHelper.guideFor(SriLankaCarrierId.HUTCH)
        assertEquals("5555", hutch.smsNumber)

        val airtel = VoLteHelper.guideFor(SriLankaCarrierId.AIRTEL)
        assertEquals("121", airtel.dialCode)

        val generic = VoLteHelper.guideFor(SriLankaCarrierId.GENERIC)
        assertTrue(generic.stepsSummary.contains("VoLTE"))
    }
}
