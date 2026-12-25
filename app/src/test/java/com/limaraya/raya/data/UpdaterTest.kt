package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test fun channelFollowsInstalledBuildNotAUserSetting() {
        assertEquals(UpdateChannel.Nightly,
            updateChannelForVersion("0.5.0-nightly.20261225+9fccacf"))
        assertEquals(UpdateChannel.ReleaseCandidate,
            updateChannelForVersion("0.5.0-rc.2"))
        assertEquals(UpdateChannel.Release, updateChannelForVersion("0.5.0"))
        assertEquals(UpdateChannel.Release, updateChannelForVersion("unknown"))
        assertEquals(UpdateChannel.Release, updateChannelForVersion(""))
    }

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

    private fun rcJson(number: Int, base: String = "0.5.0", draft: Boolean = false): String {
        val tag = "v$base-rc.$number"
        val name = "raya-gallery-$base-rc.$number.apk"
        return """{"tag_name":"$tag","prerelease":true,"draft":$draft,"name":"RC $number","assets":[
          {"name":"$name","size":5500000,"created_at":"2026-12-22T11:00:00Z",
          "browser_download_url":"https://github.com/bobbyfch/raya-gallery/releases/download/$tag/$name"}]}"""
    }

    @Test fun `RC channel chooses newest numbered candidate and ignores drafts and nightly`() {
        val releases = "[${rcJson(2)},${rcJson(10)},${rcJson(11, draft = true)},$nightlyJson]"
        val result = resolveUpdate("0.5.0-rc.2", UpdateChannel.ReleaseCandidate, 200, releases)
        assertEquals("v0.5.0-rc.10", (result as UpdateCheck.Available).release.tag)
        assertEquals(UpdateCheck.UpToDate, resolveUpdate("0.5.0-rc.10", UpdateChannel.ReleaseCandidate, 200, releases))
        assertNull(parseReleaseJson(rcJson(1), UpdateChannel.Release))
        assertNull(parseReleaseJson(rcJson(1), UpdateChannel.Nightly))
        assertNull(parseReleaseJson(rcJson(1).replace("true", "false"), UpdateChannel.ReleaseCandidate))
    }

    @Test fun `RC to stable and installed stable not offered older RC`() {
        val rc = parseReleaseJson(rcJson(1), UpdateChannel.ReleaseCandidate)!!
        assertTrue(isUpdateNewer("0.5.0-nightly.20261222+abc1234", rc))
        assertFalse(isUpdateNewer("0.5.0", rc))
        val stableJson = rcJson(1).replace("-rc.1", "").replace("\"prerelease\":true", "\"prerelease\":false")
        val result = resolveUpdate("0.5.0-rc.1", UpdateChannel.ReleaseCandidate, 200, "[$stableJson,${rcJson(2)}]")
        assertEquals("v0.5.0", (result as UpdateCheck.Available).release.tag)
        assertEquals(UpdateCheck.UpToDate, resolveUpdate("0.5.0-nightly.20261222+abc1234",
            UpdateChannel.ReleaseCandidate, 200, "[${rcJson(1)}]", installedAtMs = 1797939000000))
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
    @Test fun requiredRetryReplacesHiddenCandidateAndClearsAuthoritativeAbsence() {
        val old = parseReleaseJson(nightlyJson)!!
        val next = parseReleaseJson(nightlyJson.replace("abc1234", "def5678"))!!
        assertEquals(next, requiredReleaseAfterCheck(old, UpdateCheck.Available(next), true))
        assertNull(requiredReleaseAfterCheck(old, UpdateCheck.Available(next), false))
        assertNull(requiredReleaseAfterCheck(old, UpdateCheck.NoRelease, false))
        assertNull(requiredReleaseAfterCheck(old, UpdateCheck.NoApk, false))
        assertNull(requiredReleaseAfterCheck(old, UpdateCheck.UpToDate, false))
        assertEquals(old, requiredReleaseAfterCheck(old, UpdateCheck.Unreachable, false))
        assertEquals(old, requiredReleaseAfterCheck(old, UpdateCheck.RateLimited, false))
    }
    @Test fun rejectsOversizeRemoteUpdateAcrossChannels() {
        assertNull(parseReleaseJson(nightlyJson.replace("5500000", "67108865"), UpdateChannel.Nightly))
        assertNull(parseReleaseJson(rcJson(2).replace("5500000", "67108865"), UpdateChannel.ReleaseCandidate))
        assertTrue(parseReleaseJson(nightlyJson.replace("5500000", "67108864"), UpdateChannel.Nightly) != null)
    }

}
