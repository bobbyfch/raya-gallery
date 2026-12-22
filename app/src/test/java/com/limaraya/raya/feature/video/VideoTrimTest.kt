package com.limaraya.raya.feature.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoTrimTest {
    @Test fun rejectsUnknownAndEmptyDuration() {
        assertNull(boundedVideoTrim(0, 0, 0, true))
        assertNull(boundedVideoTrim(Long.MIN_VALUE, 0, 0, true))
    }

    @Test fun clampsStartAndEndInsideActualDuration() {
        assertEquals(VideoTrim(0, 2_000), boundedVideoTrim(2_000, -100, 4_000, true))
    }

    @Test fun movingEitherEdgeKeepsTheOtherEdgeAndMinimumLength() {
        assertEquals(VideoTrim(1_250, 1_500), boundedVideoTrim(2_000, 1_600, 1_500, true))
        assertEquals(VideoTrim(1_600, 1_850), boundedVideoTrim(2_000, 1_600, 1_500, false))
    }

    @Test fun videoExportRequiresAVideoTrackAndHonorsMute() {
        assertTrue(validVideoEditTracks(listOf("video/avc", "audio/mp4a-latm"), false))
        assertTrue(validVideoEditTracks(listOf("video/hevc"), true))
        assertFalse(validVideoEditTracks(listOf("audio/mp4a-latm"), false))
        assertFalse(validVideoEditTracks(listOf("video/avc", "audio/mp4a-latm"), true))
        assertFalse(validVideoEditTracks(emptyList(), false))
    }

    @Test fun clipsShorterThanMinimumRemainValidWithoutTrimming() {
        assertEquals(VideoTrim(0, 120), boundedVideoTrim(120, 80, 100, true))
    }
}
