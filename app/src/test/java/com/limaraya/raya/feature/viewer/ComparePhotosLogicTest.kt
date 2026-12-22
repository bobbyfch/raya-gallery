package com.limaraya.raya.feature.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComparePhotosLogicTest {
    private val first = ComparePhotoInput("content://media/external/images/media/42", "image/jpeg", "JPG")
    private val second = ComparePhotoInput("content://media/external_primary/images/media/43", "IMAGE/HEIC", "HEIC")

    @Test fun acceptsTwoToFourDistinctPhotosFromLocalGallery() {
        val third = first.copy(key = "content://media/external/images/media/44")
        val fourth = first.copy(key = "content://media/external/images/media/45")
        val fifth = first.copy(key = "content://media/external/images/media/46")
        assertTrue(canComparePhotoPair(listOf(first, second)))
        assertTrue(canComparePhotoPair(listOf(first, second, third)))
        assertTrue(canComparePhotoPair(listOf(first, second, third, fourth)))
        assertFalse(canComparePhotoPair(listOf(first, second, third, fourth, fifth)))
        assertFalse(canComparePhotoPair(listOf(first)))
        assertFalse(canComparePhotoPair(listOf(first, second, first)))
    }

    @Test fun fitAndPanStayBoundedAcrossDifferentPhotoAspects() {
        val wide = compareFitViewport(200f, 300f, 4000, 2000)
        val tall = compareFitViewport(200f, 300f, 2000, 4000)
        assertEquals(200f, wide.imageWidth, .001f)
        assertEquals(100f, wide.imageHeight, .001f)
        val zoom = compareTransform(CompareZoom(), wide, 150f, 150f, 0f, 0f, 4f)
        assertEquals(4f, zoom.scale, .001f)
        assertTrue(zoom.focusX > .5f)
        val shift = compareTranslation(zoom, tall)
        assertTrue(kotlin.math.abs(shift.x) <= (tall.imageWidth * zoom.scale - tall.width) / 2f)
        val reset = compareTransform(zoom, wide, 100f, 100f, 0f, 0f, .01f)
        assertEquals(CompareZoom(), reset)
        assertEquals(zoom, compareTransform(zoom, tall, Float.NaN, 0f, 0f, 0f, 2f))
    }

    @Test fun multiShotContactSheetKeepsEqualTwoColumnPanes() {
        assertEquals(1, compareColumns(2, 320f, 700f))
        assertEquals(2, compareColumns(2, 900f, 700f))
        assertEquals(2, compareColumns(3, 320f, 700f))
        assertEquals(2, compareColumns(4, 432f, 820f))
    }

    @Test fun rejectsNetworkMotionTrashAndUnsupportedItems() {
        val invalid = listOf(
            second.copy(key = "https://example.test/photo.jpg"),
            second.copy(key = "content://media/picker/0/media/43"),
            second.copy(key = "content://photos.example/external/images/media/43"),
            second.copy(mimeType = "video/mp4"),
            second.copy(video = true),
            second.copy(trashed = true),
            second.copy(animated = true),
            second.copy(externalDecoder = true),
            second.copy(mimeType = "image/avif-sequence"),
            second.copy(mimeType = "image/gif"),
            second.copy(fileExtension = "ApNg"),
        )
        invalid.forEach { assertFalse(canComparePhotoPair(listOf(first, it))) }
    }

    @Test fun keepsTallPhonesStackedAndLargerDisplaysSideBySide() {
        assertFalse(useCompareColumns(320f, 630f))
        assertFalse(useCompareColumns(432f, 820f))
        assertTrue(useCompareColumns(670f, 360f))
        assertTrue(useCompareColumns(760f, 950f))
    }

    @Test fun stillWebpDetectionDoesNotAcceptAnimationsOrInvalidHeaders() {
        fun header(kind: String, flags: Int) = "RIFF".encodeToByteArray() + byteArrayOf(22, 0, 0, 0) +
            "WEBP".encodeToByteArray() + kind.encodeToByteArray() + byteArrayOf(10, 0, 0, 0, flags.toByte())
        org.junit.Assert.assertTrue(isStaticWebpHeader(header("VP8X", 0x10)))
        org.junit.Assert.assertTrue(isStaticWebpHeader(header("VP8L", 8)))
        org.junit.Assert.assertFalse(isStaticWebpHeader(header("VP8X", 0x02)))
        org.junit.Assert.assertFalse(isStaticWebpHeader(header("ANIM", 0)))
        org.junit.Assert.assertFalse(isStaticWebpHeader(byteArrayOf()))
    }
}
