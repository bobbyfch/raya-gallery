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

    @Test fun `manifest tetap per kanal tanpa API`() {
        assertEquals(
            "https://github.com/bobbyfch/raya-gallery/releases/download/nightly/update.json",
            updateManifestUrl(UpdateChannel.Nightly))
        assertEquals(
            "https://github.com/bobbyfch/raya-gallery/releases/download/rc/update.json",
            updateManifestUrl(UpdateChannel.ReleaseCandidate))
        assertEquals(
            "https://github.com/bobbyfch/raya-gallery/releases/latest/download/update.json",
            updateManifestUrl(UpdateChannel.Release))
    }

    private val uploaded = 1_700_000_000_000L
    private val now = uploaded + 100_000_000L

    private fun manifest(
        channel: String,
        tag: String,
        apkName: String,
        size: Long = 5_500_000L,
        sha256: String = "a".repeat(64),
        uploadedAtMs: Long = uploaded,
        title: String = "Raya $tag",
        notes: String = "notes",
    ) = """{"tag":"$tag","title":"$title","notes":"$notes","apkName":"$apkName",
        "apkUrl":"https://github.com/bobbyfch/raya-gallery/releases/download/$tag/$apkName",
        "apkSize":$size,"sha256":"$sha256","uploadedAtMs":$uploadedAtMs,
        "channel":"$channel"}"""

    private val nightlyJson = manifest(
        "nightly", "nightly", "raya-gallery-nightly-20261220-abc1234.apk",
        title = "Nightly abc1234")

    private fun rcJson(number: Int, base: String = "0.5.0") = manifest(
        "rc", "v$base-rc.$number", "raya-gallery-$base-rc.$number.apk",
        title = "Raya Gallery $base RC $number")

    private val stableJson = manifest(
        "release", "v0.5.0", "raya-gallery-0.5.0.apk", title = "Raya Gallery 0.5.0")

    @Test
    fun `parse manifest nightly`() {
        val info = parseUpdateManifest(nightlyJson, UpdateChannel.Nightly, now)!!
        assertEquals("nightly", info.tag)
        assertEquals("Nightly abc1234", info.title)
        assertEquals(5_500_000L, info.apkSize)
        assertEquals("a".repeat(64), info.digestSha256)
        assertEquals(uploaded, info.uploadedAtMs)
        assertTrue(isTrustedApkUrl(info.apkUrl))
    }

    @Test
    fun `url repo lain dan pola jahat ditolak`() {
        assertFalse(isTrustedApkUrl("https://github.com/evil/raya/releases/download/x.apk"))
        assertFalse(isTrustedApkUrl("http://github.com/bobbyfch/raya-gallery/releases/download/x.apk"))
        assertFalse(isTrustedApkUrl("https://github.com/bobbyfch/raya-gallery/releases/download/nightly/../raya.apk"))
        assertFalse(isTrustedApkUrl("https://github.com/bobbyfch/raya-gallery/releases/download/nightly/a%2fb.apk"))
        assertFalse(isTrustedApkUrl("https://github.com/bobbyfch/raya-gallery/releases/download/nightly/a.apk?extra=.apk"))
        assertNull(parseUpdateManifest(
            nightlyJson.replace("bobbyfch", "evil"), UpdateChannel.Nightly, now))
        // URL harus persis di bawah tag manifest, bukan tag lain.
        assertNull(parseUpdateManifest(
            nightlyJson.replace("/download/nightly/", "/download/rc/"),
            UpdateChannel.Nightly, now))
    }

    @Test
    fun `manifest rusak atau longgar ditolak`() {
        fun parse(json: String) = parseUpdateManifest(json, UpdateChannel.Nightly, now)
        assertNull(parse("bukan json"))
        assertNull(parse("{}"))
        assertNull(parse(nightlyJson.replace("\"apkSize\":5500000", "\"apkSize\":0")))
        assertNull(parse(nightlyJson.replace("\"apkSize\":5500000", "\"apkSize\":\"5500000\"")))
        assertNull(parse(nightlyJson.replace("\"apkSize\":5500000", "\"apkSize\":5500000.5")))
        assertNull(parse(nightlyJson.replace("a".repeat(64), "abc")))
        assertNull(parse(nightlyJson.replace(
            "\"sha256\":\"${"a".repeat(64)}\"", "\"sha256\":\"sha256:${"a".repeat(64)}\"")))
        assertNull(parse(nightlyJson.replace(
            "\"uploadedAtMs\":$uploaded", "\"uploadedAtMs\":0")))
        assertNull(parse(nightlyJson.replace(
            "\"uploadedAtMs\":$uploaded", "\"uploadedAtMs\":${now + 25 * 3600_000L}")))
        assertNull(parse(nightlyJson.replace(
            "\"channel\":\"nightly\"", "\"channel\":\"beta\"")))
        assertNull(parse(nightlyJson.replace(
            "raya-gallery-nightly-20261220-abc1234.apk", "helper.apk")))
        // Catatan panjang diringkas, bukan ditolak.
        val longNotes = manifest("nightly", "nightly",
            "raya-gallery-nightly-20261220-abc1234.apk", notes = "x".repeat(2000))
        assertEquals(1200, parse(longNotes)!!.notes.length)
    }

    @Test
    fun `status manifest tidak dikira versi terbaru`() {
        fun status(code: Int, body: String = "") = resolveUpdate(
            "0.5.0-nightly.20261220+abc1234", UpdateChannel.Nightly, code, body,
            nowMs = now)
        assertEquals(UpdateCheck.UpToDate, status(200, nightlyJson))
        assertEquals(UpdateCheck.InvalidManifest, status(200, """{"assets":[]}"""))
        // Rilis lama belum punya update.json: belum tersedia, bukan API.
        assertEquals(UpdateCheck.ManifestUnavailable, status(404))
        assertEquals(UpdateCheck.ServerError(429), status(429))
        assertEquals(UpdateCheck.ServerError(403), status(403))
        assertEquals(UpdateCheck.ServerError(500), status(500))
        assertTrue(status(200, nightlyJson.replace("abc1234", "def5678"))
            is UpdateCheck.Available)
        assertEquals(
            UpdateCheck.InvalidManifest,
            resolveUpdate("0.4.0", UpdateChannel.Release, 200, nightlyJson, nowMs = now),
        )
    }

    @Test
    fun `nightly lebih baru berdasarkan tanggal dan sha`() {
        val info = parseUpdateManifest(nightlyJson, UpdateChannel.Nightly, now)!!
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

    @Test fun `RC menerima RC bernomor dan Stable, kanal lain menolaknya`() {
        val result = resolveUpdate(
            "0.5.0-rc.2", UpdateChannel.ReleaseCandidate, 200, rcJson(10), nowMs = now)
        assertEquals("v0.5.0-rc.10", (result as UpdateCheck.Available).release.tag)
        assertEquals(UpdateCheck.UpToDate, resolveUpdate(
            "0.5.0-rc.10", UpdateChannel.ReleaseCandidate, 200, rcJson(10), nowMs = now))
        // Penunjuk rc diarahkan ke Stable sesudah Release terbit.
        val stable = resolveUpdate(
            "0.5.0-rc.1", UpdateChannel.ReleaseCandidate, 200, stableJson, nowMs = now)
        assertEquals("v0.5.0", (stable as UpdateCheck.Available).release.tag)
        assertNull(parseUpdateManifest(rcJson(1), UpdateChannel.Release, now))
        assertNull(parseUpdateManifest(rcJson(1), UpdateChannel.Nightly, now))
        assertNull(parseUpdateManifest(stableJson, UpdateChannel.Nightly, now))
        assertNull(parseUpdateManifest(nightlyJson, UpdateChannel.ReleaseCandidate, now))
        // Nama APK harus persis mengikuti tag RC.
        assertNull(parseUpdateManifest(
            rcJson(1).replace("raya-gallery-0.5.0-rc.1.apk", "raya-gallery-0.5.0-rc.2.apk"),
            UpdateChannel.ReleaseCandidate, now))
    }

    @Test fun `RC lama tidak ditawarkan ke build lintas kanal yang lebih baru terpasang`() {
        val rc = parseUpdateManifest(rcJson(1), UpdateChannel.ReleaseCandidate, now)!!
        assertTrue(isUpdateNewer("0.5.0-nightly.20261222+abc1234", rc))
        assertFalse(isUpdateNewer("0.5.0", rc))
        assertEquals(UpdateCheck.UpToDate, resolveUpdate(
            "0.5.0-nightly.20261222+abc1234", UpdateChannel.ReleaseCandidate, 200,
            rcJson(1), installedAtMs = uploaded + 1, nowMs = now))
    }

    @Test
    fun `popup sekali per versi per hari`() {
        val moment = 1_000_000_000_000L
        assertTrue(shouldShowUpdatePopup("v2", "v1", moment, moment))
        assertFalse(shouldShowUpdatePopup("v2", "v2", moment - 1000, moment))
        assertTrue(shouldShowUpdatePopup("v2", "v2", moment - 25 * 3600_000L, moment))
        assertFalse(shouldAutoCheck(moment - 1000, moment))
        assertTrue(shouldAutoCheck(moment - 25 * 3600_000L, moment))
    }

    @Test fun requiredRetryReplacesHiddenCandidateAndKeepsGateOnMissingManifest() {
        val old = parseUpdateManifest(nightlyJson, UpdateChannel.Nightly, now)!!
        val next = parseUpdateManifest(
            nightlyJson.replace("abc1234", "def5678"), UpdateChannel.Nightly, now)!!
        assertEquals(next, requiredReleaseAfterCheck(old, UpdateCheck.Available(next), true))
        assertNull(requiredReleaseAfterCheck(old, UpdateCheck.Available(next), false))
        assertNull(requiredReleaseAfterCheck(old, UpdateCheck.UpToDate, false))
        // Manifest hilang/rusak bukan bukti pembaruan dicabut.
        assertEquals(old, requiredReleaseAfterCheck(
            old, UpdateCheck.ManifestUnavailable, false))
        assertEquals(old, requiredReleaseAfterCheck(
            old, UpdateCheck.InvalidManifest, false))
        assertEquals(old, requiredReleaseAfterCheck(old, UpdateCheck.Unreachable, false))
        assertEquals(old, requiredReleaseAfterCheck(
            old, UpdateCheck.ServerError(500), false))
    }

    @Test fun rejectsOversizeRemoteUpdateAcrossChannels() {
        assertNull(parseUpdateManifest(
            nightlyJson.replace("5500000", "67108865"), UpdateChannel.Nightly, now))
        assertNull(parseUpdateManifest(
            rcJson(2).replace("5500000", "67108865"),
            UpdateChannel.ReleaseCandidate, now))
        assertTrue(parseUpdateManifest(
            nightlyJson.replace("5500000", "67108864"), UpdateChannel.Nightly, now) != null)
    }
}
