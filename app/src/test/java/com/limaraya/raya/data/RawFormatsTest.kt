package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RawFormatsTest {
    @Test fun rawMimeAndCaseInsensitiveSuffixAreRecognized() {
        assertEquals("DNG", rawImageExtension("edited", "image/x-adobe-dng;version=1"))
        assertEquals("DNG", rawImageExtension("camera.DnG", "application/octet-stream"))
        assertEquals("RAF", rawImageExtension("unnamed", "image/x-fujifilm-raf"))
        assertEquals("CR3", rawImageExtension("IMG_4.cr3", null))
        assertNull(rawImageExtension("camera.dng.jpg", "image/jpeg"))
        assertNull(rawImageExtension("camera.tiff", "image/tiff"))
    }

    @Test fun embeddedPreviewRangeIsBoundedAndOverflowSafe() {
        assertTrue(isSafeRawPreviewRange(longArrayOf(20, 192_000)))
        assertFalse(isSafeRawPreviewRange(null))
        assertFalse(isSafeRawPreviewRange(longArrayOf(20)))
        assertFalse(isSafeRawPreviewRange(longArrayOf(-1, 192_000)))
        assertFalse(isSafeRawPreviewRange(longArrayOf(20, 0)))
        assertFalse(isSafeRawPreviewRange(longArrayOf(20, 9_000_000)))
        assertFalse(isSafeRawPreviewRange(longArrayOf(Long.MAX_VALUE - 2, 3)))
    }
}
