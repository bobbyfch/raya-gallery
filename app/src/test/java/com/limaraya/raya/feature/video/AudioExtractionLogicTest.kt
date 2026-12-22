package com.limaraya.raya.feature.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioExtractionLogicTest {
    @Test fun checksActualTracksRatherThanName() {
        assertEquals(AudioInputKind.VideoWithAudio, audioInputKind(listOf("video/avc", "audio/mp4a-latm")))
        assertEquals(AudioInputKind.VideoWithoutAudio, audioInputKind(listOf("video/hevc")))
        assertEquals(AudioInputKind.Unsupported, audioInputKind(listOf("audio/mpeg")))
        assertEquals(AudioInputKind.Unsupported, audioInputKind(emptyList()))
    }

    @Test fun onlyPublishesNonemptySingleAacAudioTrack() {
        assertTrue(isValidExtractedAudio(listOf(EXTRACTED_AUDIO_CODEC), 1))
        assertFalse(isValidExtractedAudio(listOf(EXTRACTED_AUDIO_CODEC), 0))
        assertFalse(isValidExtractedAudio(listOf("video/avc", EXTRACTED_AUDIO_CODEC), 20))
        assertFalse(isValidExtractedAudio(listOf("audio/mpeg"), 20))
        assertFalse(isValidExtractedAudio(listOf(EXTRACTED_AUDIO_CODEC, EXTRACTED_AUDIO_CODEC), 20))
    }

    @Test fun safeFileNameNeverPretendsMp3OrKeepsDirectorySlashes() {
        assertEquals("Holiday-audio-aabbccdd.m4a", audioCopyName("Holiday.mp4", "aabbccdd"))
        assertEquals("_bad_name-audio-aabbccdd.m4a", audioCopyName("/bad/name.mp4", "aabbccdd"))
        assertEquals("audio-audio-aabbccdd.m4a", audioCopyName(".mp4", "aabbccdd"))
        assertTrue(audioCopyName("x".repeat(200) + ".mp4", "aabbccdd").length < 70)
    }
}
