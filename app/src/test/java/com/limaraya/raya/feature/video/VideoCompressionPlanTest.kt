package com.limaraya.raya.feature.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoCompressionPlanTest {
    @Test fun portraitAndLandscapeShareTheSameShortSideAndEstimate() {
        val portrait = planVideoCompression(1080, 1920, 60_000, null, 720,
            VideoCompressionCodec.Avc, null, true, true)
        val landscape = planVideoCompression(1920, 1080, 60_000, null, 720,
            VideoCompressionCodec.Avc, null, true, true)
        assertNotNull(portrait)
        assertEquals(portrait, landscape)
        assertEquals(720, portrait?.shortSide)
    }

    @Test fun smallInputsAreNeverUpscaledAndPanoramaLongSideIsBounded() {
        val small = planVideoCompression(320, 240, 10_000, null, 1080,
            VideoCompressionCodec.Avc, null, false, false)
        assertEquals(240, small?.shortSide)
        val wide = planVideoCompression(7680, 1080, 10_000, null, 1080,
            VideoCompressionCodec.Avc, null, false, false)
        assertEquals(270, wide?.shortSide)
        assertTrue(wide!!.shortSide * 7680L / 1080 <= 1920L)
    }

    @Test fun realisticTargetReducesBitrateAndEstimateButDoesNotClaimExactSize() {
        val unrestricted = planVideoCompression(1920, 1080, 60_000, null, 720,
            VideoCompressionCodec.Avc, null, false, true)!!
        val target = 10L * 1024 * 1024
        val restricted = planVideoCompression(1920, 1080, 60_000, null, 720,
            VideoCompressionCodec.Avc, target, false, true)!!
        assertTrue(restricted.videoBitrate < unrestricted.videoBitrate)
        assertTrue(restricted.estimatedBytes <= target)
        val impossible = planVideoCompression(1920, 1080, 3_600_000, null, 480,
            VideoCompressionCodec.Avc, 500_000L, true, true)!!
        assertEquals(MIN_VIDEO_BITRATE, impossible.videoBitrate)
        assertTrue(impossible.estimatedBytes > 500_000L)
    }

    @Test fun compressionHonorsSourceBudgetButConversionMayBeLarger() {
        val compact = planVideoCompression(1920, 1080, 10_000, 1_000_000L, 1080,
            VideoCompressionCodec.Avc, null, true, true)!!
        val convert = planVideoCompression(1920, 1080, 10_000, 1_000_000L, 1080,
            VideoCompressionCodec.Avc, null, false, true)!!
        assertTrue(compact.estimatedBytes < 1_000_000)
        assertTrue(convert.estimatedBytes > compact.estimatedBytes)
    }

    @Test fun invalidMetadataDoesNotCreatePlan() {
        assertNull(planVideoCompression(0, 1080, 60_000, null, 720,
            VideoCompressionCodec.Avc, null, true, true))
        assertNull(planVideoCompression(1920, 1080, 0, null, 720,
            VideoCompressionCodec.Avc, null, true, true))
        assertNull(planVideoCompression(1920, 1080, 60_000, null, 999,
            VideoCompressionCodec.Avc, null, true, true))
    }
}
