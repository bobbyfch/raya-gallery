package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoFrameCaptureTest {
    @Test
    fun seeksNearPlaybackTimeAndStaysInsideKnownDuration() {
        assertEquals(0L, videoFrameTimeUs(-1, 3000))
        assertEquals(1_234_000L, videoFrameTimeUs(1234, 3000))
        assertEquals(2_999_000L, videoFrameTimeUs(3000, 3000))
        assertEquals(0L, videoFrameTimeUs(1, 1))
    }

    @Test
    fun handlesUnknownDurationAndCannotOverflowMicroseconds() {
        assertEquals(2_000_000L, videoFrameTimeUs(2000, 0))
        assertEquals(Long.MAX_VALUE / 1000L * 1000L, videoFrameTimeUs(Long.MAX_VALUE, 0))
        assertEquals(Long.MAX_VALUE / 1000L * 1000L, videoFrameTimeUs(Long.MAX_VALUE, Long.MAX_VALUE))
    }

    @Test
    fun acceptsLandscapeAndPortrait4kButBoundsNativeDecodeAndJpeg() {
        assertEquals(1920, videoFrameMaxEdge(1080, 1920))
        assertEquals(2560, videoFrameMaxEdge(3840, 2160))
        assertEquals(2560, videoFrameMaxEdge(2160, 3840))
        assertNull(videoFrameMaxEdge(7680, 4320))
        assertNull(videoFrameMaxEdge(0, 1080))
        assertNull(videoFrameMaxEdge(9000, 1))
        assertNull(videoFrameMaxEdge(Int.MAX_VALUE, Int.MAX_VALUE))
    }
}
