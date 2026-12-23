package com.limaraya.raya.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoCompressionTest {
    @Test fun compressRequiresPositiveOriginalSizeButConvertDoesNot() {
        for (unknown in listOf<Long?>(null, 0L, -1L)) {
            assertFalse(canVerifySmallerCopy(unknown, requireSmaller = true))
            assertTrue(canVerifySmallerCopy(unknown, requireSmaller = false))
        }
        assertTrue(canVerifySmallerCopy(1L, requireSmaller = true))
        assertTrue(canVerifySmallerCopy(Long.MAX_VALUE, requireSmaller = true))
    }

    @Test fun webpAndJpegCopiesUseCoherentFileTypes() {
        assertEquals("webp", PhotoCompressionFormat.Webp.extension)
        assertEquals("image/webp", PhotoCompressionFormat.Webp.mimeType)
        assertEquals("jpg", PhotoCompressionFormat.Jpeg.extension)
        assertEquals("image/jpeg", PhotoCompressionFormat.Jpeg.mimeType)
    }

    @Test fun pngHasCoherentFileTypeAndDoesNotChangeQuality() {
        assertEquals("png", PhotoCompressionFormat.Png.extension)
        assertEquals("image/png", PhotoCompressionFormat.Png.mimeType)
        assertEquals(listOf(82), photoQualityAttempts(82, PhotoCompressionFormat.Png, 500_000))
    }

    @Test fun optionalPhotoTargetUsesBoundedQualityRetries() {
        assertEquals(listOf(82, 67, 52, 37, 30),
            photoQualityAttempts(82, PhotoCompressionFormat.Webp, 500_000))
        assertEquals(listOf(65), photoQualityAttempts(65, PhotoCompressionFormat.Jpeg, null))
        assertEquals(listOf(20), photoQualityAttempts(20, PhotoCompressionFormat.Jpeg, 500_000))
    }

    @Test fun smallImagesNeverUpscale() {
        assertEquals(CompressionDimensions(640, 480), compressionDimensions(640, 480, 1080))
    }

    @Test fun portraitAndLandscapeRespectLongestEdge() {
        assertEquals(CompressionDimensions(1080, 810), compressionDimensions(4000, 3000, 1080))
        assertEquals(CompressionDimensions(810, 1080), compressionDimensions(3000, 4000, 1080))
    }

    @Test fun pixelCeilingAppliesBeforeDecode() {
        val dimensions = compressionDimensions(100_000, 100_000, 4096)
        assertTrue(dimensions.width.toLong() * dimensions.height <= 8_000_000)
        assertEquals(dimensions.width, dimensions.height)
        assertTrue(dimensions.width in 2800..2900)
    }

    @Test fun lowerRamDevicesReduceDecodeBudgetBeforeAllocation() {
        assertEquals(4_194_304L, compressionPixelBudget(64L * 1024 * 1024))
        assertEquals(8_000_000L, compressionPixelBudget(256L * 1024 * 1024))
        assertEquals(1L, compressionPixelBudget(0L))
        val budget = compressionPixelBudget(64L * 1024 * 1024)
        val dimensions = compressionDimensions(8192, 8192, 4096, budget)
        assertEquals(CompressionDimensions(2048, 2048), dimensions)
        assertTrue(dimensions.width.toLong() * dimensions.height <= budget)
    }

    @Test fun extremePanoramaRemainsNonzeroAndBounded() {
        assertEquals(CompressionDimensions(10, 1), compressionDimensions(Int.MAX_VALUE, 1, 4096, 10))
        assertEquals(CompressionDimensions(1, 10), compressionDimensions(1, Int.MAX_VALUE, 4096, 10))
    }
}
