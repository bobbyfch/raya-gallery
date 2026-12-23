package com.limaraya.raya.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoResumeStoreTest {
    @Test fun shortAndCompletedVideosDoNotKeepPositions() {
        assertEquals(ResumeDecision.Ignore, videoResumeDecision(15_000, 0))
        assertEquals(ResumeDecision.Clear, videoResumeDecision(9_999, 100_000))
        assertEquals(ResumeDecision.Save, videoResumeDecision(10_000, 100_000))
        assertEquals(ResumeDecision.Clear, videoResumeDecision(95_000, 100_000))
        assertEquals(ResumeDecision.Clear, videoResumeDecision(10_000, 0, completed = true))
        assertEquals(ResumeDecision.Clear, videoResumeDecision(10_000, 12_000))
        assertEquals(ResumeDecision.Save, videoResumeDecision(100_000, 1_000_000))
        assertEquals(ResumeDecision.Clear, videoResumeDecision(985_000, 1_000_000))
    }

    @Test fun providerRevisionAndVolumeVersionAreRequiredForMatchingIdentity() {
        val source = VideoResumeSource("content://media/external_primary/video/media/10",
            "external_primary", 10, 50, 500_000, 100_000, 53, 500)
        val first = source.revision("volume-1")
        assertEquals(first, source.copy().revision("volume-1"))
        assertNotEquals(first, source.revision("volume-2"))
        assertNotEquals(first, source.copy(dateAddedSec = 51).revision("volume-1"))
        assertNotEquals(first, source.copy(sizeBytes = 600_000).revision("volume-1"))
        assertNotEquals(first, source.copy(generationModified = 501).revision("volume-1"))
        assertNotEquals(first, source.copy(volume = "sd").revision("volume-1"))
        assertFalse(first.contains(source.uriKey))
    }

    @Test fun checkpointReplacesLatestEntryAndCompletionClearsOnlyThatVideo() {
        val a = "a".repeat(64)
        val b = "b".repeat(64)
        val first = updateVideoResumeRecords(emptyList(), a, 20_000, 100_000)
        val second = updateVideoResumeRecords(first, b, 30_000, 100_000)
        val newer = updateVideoResumeRecords(second, a, 40_000, 100_000)
        assertEquals(listOf(b, a), newer.map { it.revision })
        assertEquals(40_000L, newer.last().positionMs)
        assertEquals(newer, updateVideoResumeRecords(newer, a, 0, 0))
        assertEquals(listOf(b), updateVideoResumeRecords(newer, a, 0, 0, true).map { it.revision })
    }

    @Test fun boundedRecordsAndCodecRoundTripWithoutRawUris() {
        var records = emptyList<VideoResumeRecord>()
        (1..150).forEach { index ->
            records = updateVideoResumeRecords(records, index.toString(16).padStart(64, '0'), 20_000, 100_000)
        }
        assertEquals(100, records.size)
        assertEquals(51.toString(16).padStart(64, '0'), records.first().revision)
        val bytes = ByteArrayOutputStream().also { sink ->
            DataOutputStream(sink).use { VideoResumeCodec.write(it, records) }
        }.toByteArray()
        assertTrue(bytes.size < 10_000)
        assertEquals(records, VideoResumeCodec.read(DataInputStream(ByteArrayInputStream(bytes))))
        assertFalse(bytes.decodeToString().contains("content://"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun corruptRecordCountCannotAllocateUnboundedRows() {
        val bytes = ByteArrayOutputStream().also { sink ->
            DataOutputStream(sink).use { it.writeInt(1); it.writeInt(Int.MAX_VALUE) }
        }.toByteArray()
        VideoResumeCodec.read(DataInputStream(ByteArrayInputStream(bytes)))
    }
}
