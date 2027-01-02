package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class IncomingMediaPolicyTest {
    @Test fun knownSizeCopyRejectsExcessBeforeWriting() {
        assertFalse(incomingCopyFits(10L, 9L, 2))
        assertTrue(incomingCopyFits(10L, 8L, 2))
        assertTrue(incomingCopyFits(0L, 200L, 64))
        assertFalse(incomingCopyFits(Long.MAX_VALUE, Long.MAX_VALUE, 1))
    }

    private val local: (String) -> Boolean = { it.startsWith("content://") }

    @Test fun viewIsSinglePrimaryAndDoesNotTraverseClipData() {
        assertEquals(listOf("content://provider/1"), incomingTargets(true, "content://provider/1",
            sequenceOf("content://provider/2"), sequenceOf("content://provider/3"), local))
        assertEquals(emptyList<String>(), incomingTargets(true, "https://example.test/file",
            emptySequence(), sequenceOf("content://provider/valid"), local))
        assertEquals(listOf("content://provider/clip"), incomingTargets(true, null,
            emptySequence(), sequenceOf("content://provider/clip","content://provider/second"), local))
    }

    @Test fun shareDeduplicatesAndCapsGrantedTargetCandidates() {
        val first = "content://provider/1"
        assertEquals(listOf(first, "content://provider/2"), incomingTargets(false, null,
            sequenceOf(first, "file:///sdcard/photo.jpg"),
            sequenceOf(first, "content://provider/2"), local))
        assertEquals(MAX_INCOMING_MEDIA + 1, incomingTargets(false, null,
            (0..1000).asSequence().map { "content://provider/$it" }, emptySequence(), local).size)
    }

    @Test fun supportedAndGenericAliasesResolveWithoutGuessingAgainstProvider() {
        assertEquals("image/jpeg", incomingMediaMime("p.jpg", " IMAGE/JPEG; charset=binary", "image/jpeg", "video/mp4"))
        assertEquals("image/x-adobe-dng", incomingMediaMime("p.DNG", "application/octet-stream", null, "*/*"))
        assertEquals("video/x-matroska", incomingMediaMime("p.MKV", "application/x-matroska", null, "*/*"))
        assertEquals("video/mp4", incomingMediaMime("p.mp4", "application/mp4", null, null))
        assertEquals("image/heic", incomingMediaMime("p.heic", "*/*", null, "image/*"))
        assertEquals("image/x-adobe-dng", incomingMediaMime("unknown", "application/dng", null, null))
        assertNull(incomingMediaMime("p.jpg", "application/pdf", "image/jpeg", "image/jpeg"))
        assertNull(incomingMediaMime("p.pdf", "*/*", "application/pdf", "image/jpeg"))
        assertNull(incomingMediaMime("p.mka", "application/x-matroska", "audio/x-matroska", "*/*"))
    }

    @Test fun manifestsAndNetworkPlaylistMimeAreNeverOpened() {
        assertNull(incomingMediaMime("p.m3u8", "video/mp4", "video/mp4", "video/mp4"))
        assertNull(incomingMediaMime("p", "application/vnd.apple.mpegurl", null, "video/mp4"))
        assertNull(incomingMediaMime("p", "application/octet-stream", "application/dash+xml", "video/mp4"))
        assertNull(incomingMediaMime("p", null, null, "*/*"))
    }
}
