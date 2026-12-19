package com.limaraya.raya.feature.viewer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComparePhotosLogicTest {
    private val first = ComparePhotoInput("content://media/external/images/media/42", "image/jpeg", "JPG")
    private val second = ComparePhotoInput("content://media/external_primary/images/media/43", "IMAGE/HEIC", "HEIC")

    @Test fun acceptsExactlyTwoDistinctPhotosFromLocalGallery() {
        assertTrue(canComparePhotoPair(listOf(first, second)))
        assertFalse(canComparePhotoPair(listOf(first)))
        assertFalse(canComparePhotoPair(listOf(first, first)))
        assertFalse(canComparePhotoPair(listOf(first, second, first.copy(key = "content://media/external/images/media/44"))))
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
