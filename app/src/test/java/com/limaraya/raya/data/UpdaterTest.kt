package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    private val nightlyJson = """
        {"tag_name":"nightly","name":"Nightly abc1234","body":"notes",
         "assets":[{"name":"raya-gallery-nightly-20261220-abc1234.apk",
         "size":5500000,"digest":"sha256:${"a".repeat(64)}",
         "browser_download_url":"https://github.com/bobbyfch/raya-gallery/releases/download/nightly/raya-gallery-nightly-20261220-abc1234.apk"}]}
    """.trimIndent()

    @Test
    fun `parse release nightly`() {
        val info = parseReleaseJson(nightlyJson)!!
        assertEquals("nightly", info.tag)
        assertEquals(5500000L, info.apkSize)
        assertEquals("a".repeat(64), info.digestSha256)
        assertTrue(isTrustedApkUrl(info.apkUrl))
    }

    @Test
    fun `url repo lain ditolak`() {
        assertFalse(isTrustedApkUrl("https://github.com/evil/raya/releases/download/x.apk"))
        assertFalse(isTrustedApkUrl("http://github.com/bobbyfch/raya-gallery/releases/download/x.apk"))
        assertFalse(isTrustedApkUrl("https://github.com/bobbyfch/raya-gallery/releases/download/nightly/../raya.apk"))
        assertFalse(isTrustedApkUrl("https://github.com/bobbyfch/raya-gallery/releases/download/nightly/a%2fb.apk"))
        assertFalse(isTrustedApkUrl("https://github.com/bobbyfch/raya-gallery/releases/download/nightly/a.apk?extra=.apk"))
        assertNull(parseReleaseJson(nightlyJson.replace("bobbyfch", "evil")))
    }

    @Test
    fun `metadata berasal dari aset APK yang terpilih`() {
        val extra = """{"name":"helper.apk","size":12,"digest":"sha256:${"b".repeat(64)}",
            "browser_download_url":"https://github.com/bobbyfch/raya-gallery/releases/download/nightly/helper.apk"}"""
        val response = nightlyJson.replace("\"assets\":[", "\"assets\":[$extra,")
        val release = parseReleaseJson(response, UpdateChannel.Nightly)!!
        assertEquals("Nightly abc1234", release.title)
        assertEquals(5500000L, release.apkSize)
        assertEquals("a".repeat(64), release.digestSha256)
        assertNull(parseReleaseJson(response.replace("\"size\":5500000", "\"size\":0"), UpdateChannel.Nightly))
        assertNull(parseReleaseJson(response.replace("\"tag_name\"", "\"draft\":true,\"tag_name\"")))
    }

    @Test
    fun `status GitHub tidak dikira versi terbaru`() {
        fun status(code: Int, body: String = "", limited: Boolean = false) =
            resolveUpdate("0.5.0-nightly.20261220+abc1234", UpdateChannel.Nightly, code, body, limited)
        assertEquals(UpdateCheck.UpToDate, status(200, nightlyJson))
        assertEquals(UpdateCheck.NoApk, status(200, """{"assets":[]}"""))
        assertEquals(UpdateCheck.NoRelease, status(404))
        assertEquals(UpdateCheck.RateLimited, status(429))
        assertEquals(UpdateCheck.RateLimited, status(403, limited = true))
        assertEquals(UpdateCheck.ServerError(403), status(403))
        assertEquals(UpdateCheck.ServerError(500), status(500))
        assertTrue(status(200, nightlyJson.replace("abc1234", "def5678")) is UpdateCheck.Available)
        assertEquals(
            UpdateCheck.NoApk,
            resolveUpdate("0.4.0", UpdateChannel.Release, 200, nightlyJson),
        )
    }

    @Test
    fun `nightly lebih baru berdasarkan tanggal dan sha`() {
        val info = parseReleaseJson(nightlyJson)!!
        assertTrue(isUpdateNewer("0.5.0-nightly.20261219+def5678", info))
        assertTrue(isUpdateNewer("0.5.0-nightly.20261220+def5678", info))
        assertFalse(isUpdateNewer("0.5.0-nightly.20261220+abc1234", info))
        assertFalse(isUpdateNewer("0.5.0-nightly.20261221+abc1234", info))
    }

    @Test
    fun `release semver di atas nightly basis sama`() {
        val info = ReleaseInfo(
            tag = "v0.5.0", title = "v0.5.0", notes = "",
            apkUrl = "https://github.com/bobbyfch/raya-gallery/releases/download/v0.5.0/raya.apk",
            apkName = "raya.apk", apkSize = 1, digestSha256 = null,
        )
        assertTrue(isUpdateNewer("0.5.0-nightly.20261219+abc1234", info))
        assertFalse(isUpdateNewer("0.5.0", info))
        assertTrue(isUpdateNewer("0.4.0", info))
    }

    @Test
    fun `popup sekali per versi per hari`() {
        val now = 1_000_000_000_000L
        assertTrue(shouldShowUpdatePopup("v2", "v1", now, now))
        assertFalse(shouldShowUpdatePopup("v2", "v2", now - 1000, now))
        assertTrue(shouldShowUpdatePopup("v2", "v2", now - 25 * 3600_000L, now))
        assertFalse(shouldAutoCheck(now - 1000, now))
        assertTrue(shouldAutoCheck(now - 25 * 3600_000L, now))
    }
}
