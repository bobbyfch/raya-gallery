package com.limaraya.raya.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionPackageTest {
    @Test fun neutralEntryNamesCannotEscapeArchivePath() {
        assertEquals("media/0001.jpg", collectionPackageEntry(1, "JPG"))
        assertEquals("media/0002.bin", collectionPackageEntry(2, "../secret"))
        assertEquals("media/0003.bin", collectionPackageEntry(3, "/sdcard/family.jpg"))
        assertEquals("media/2000.mp4", collectionPackageEntry(2_000, "MP4"))
        assertTrue(runCatching { collectionPackageEntry(0, "jpg") }.isFailure)
        assertTrue(runCatching { collectionPackageEntry(MAX_KEEPSAKE_ITEMS + 1, "jpg") }.isFailure)
    }

    @Test fun originalSizeEstimateCannotOverflow() {
        assertEquals(100L, packageOriginalBytes(listOf(40, -1, 60).map(Int::toLong)))
        assertEquals(Long.MAX_VALUE, packageOriginalBytes(listOf(Long.MAX_VALUE, 1)))
    }

    @Test fun minimalManifestHasNoSourceIdentifiersOrStoryByDefault() {
        val entry = CollectionPackageEntry("media/0001.jpg", 42L, "a".repeat(64), false)
        val manifest = JSONObject(collectionPackageManifest(CollectionPackageMode.VoidStills,
            listOf(entry), 2, entry.name, null, null).toString(Charsets.UTF_8))
        assertTrue(manifest.getBoolean("complete"))
        assertEquals("void-stills", manifest.getString("mode"))
        assertEquals(1, manifest.getInt("written"))
        assertEquals(2, manifest.getInt("skipped"))
        assertEquals("media/0001.jpg", manifest.getString("cover"))
        assertFalse(manifest.has("title"))
        assertFalse(manifest.has("story"))
        val media = manifest.getJSONArray("media").getJSONObject(0)
        assertEquals("a".repeat(64), media.getString("sha256"))
        assertFalse(media.has("caption"))
        assertFalse(media.has("uri"))
        assertFalse(media.has("folder"))
    }

    @Test fun originalModeAndOptionalCaptionsAreExplicit() {
        val entry = CollectionPackageEntry("media/0001.mp4", 42L, "a".repeat(64), true, "Family lunch")
        val manifest = JSONObject(collectionPackageManifest(CollectionPackageMode.Originals,
            listOf(entry), 0, null, "My trip", "A story").toString(Charsets.UTF_8))
        assertEquals("original-media", manifest.getString("mode"))
        assertEquals("My trip", manifest.getString("title"))
        assertEquals("A story", manifest.getString("story"))
        assertFalse(manifest.has("cover"))
        assertEquals("Family lunch", manifest.getJSONArray("media").getJSONObject(0).getString("caption"))
        assertTrue(runCatching { collectionPackageManifest(CollectionPackageMode.Originals, emptyList(), 0, null, null, null) }.isFailure)
    }
}
