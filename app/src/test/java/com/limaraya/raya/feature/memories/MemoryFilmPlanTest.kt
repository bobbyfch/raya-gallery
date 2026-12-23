package com.limaraya.raya.feature.memories

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryFilmPlanTest {
    private fun photo(key: String) = MemoryFilmCandidate(key, "image/jpeg", true, false, false, false)

    @Test fun selectionIsBoundedEvenlyAcrossMemoryAndPreservesOrder() {
        val all = (0..1000).map { photo(it.toString()) }
        val selected = memoryFilmSelection(all)
        assertEquals(12, selected.size)
        assertEquals("0", selected.first())
        assertEquals("1000", selected.last())
        assertTrue(selected.zipWithNext().all { (a, b) -> a.toInt() < b.toInt() })
    }

    @Test fun onlyVisibleStillCandidatesAndUniqueKeysAreEligible() {
        val base = photo("a")
        val rows = listOf(base, base, photo("b"), photo("video").copy(video = true),
            photo("trash").copy(trashed = true), photo("uri").copy(contentUri = false),
            photo("gif").copy(nonStill = true), photo("raw").copy(mimeType = "image/x-adobe-dng"),
            photo("svg").copy(mimeType = "image/svg+xml"))
        assertEquals(listOf("a", "b"), memoryFilmSelection(rows))
    }

    @Test fun durationsAndBoundsAreExplicit() {
        assertEquals(6_000L, memoryFilmDurationMs(2, 3))
        assertEquals(48_000L, memoryFilmDurationMs(12, 4))
        assertNull(memoryFilmDurationMs(1, 3))
        assertNull(memoryFilmDurationMs(13, 3))
        assertNull(memoryFilmDurationMs(12, 60))
    }

    @Test fun dailyUsesCaptureDatesAndKeepsOnePerDayInLocalZone() {
        fun captured(key: String, iso: String) = photo(key).copy(capturedMs = Instant.parse(iso).toEpochMilli())
        val rows = listOf(captured("late", "2026-12-01T19:30:00Z"),
            captured("first", "2026-12-01T17:05:00Z"), captured("previous", "2026-12-01T16:55:00Z"),
            photo("undated"), captured("video", "2026-12-03T01:00:00Z").copy(video = true))
        assertEquals(listOf("previous", "first"), memoryDailyFilmSelection(rows, ZoneId.of("Asia/Jakarta")))
    }

    @Test fun dailyKeepsLatest31DistinctDaysAndOnlyOneSecondPerFrame() {
        val rows = (1..100).map { day -> photo(day.toString()).copy(capturedMs = day * 86_400_000L) }.reversed()
        val keys = memoryDailyFilmSelection(rows, ZoneId.of("UTC"))
        assertEquals(31, keys.size)
        assertEquals("70", keys.first())
        assertEquals("100", keys.last())
        assertEquals(31_000L, memoryFilmDurationMs(31, 1, daily = true))
        assertNull(memoryFilmDurationMs(32, 1, daily = true))
        assertNull(memoryFilmDurationMs(15, 2, daily = true))
        assertNull(memoryFilmDurationMs(12, 1))
    }

    @Test fun fitPreservesPortraitAndLandscapeWithoutCropping() {
        assertEquals(720 to 405, memoryFilmFit(1920, 1080, MemoryFilmAspect.Portrait))
        assertEquals(405 to 720, memoryFilmFit(1080, 1920, MemoryFilmAspect.Landscape))
        assertEquals(720 to 720, memoryFilmFit(500, 500, MemoryFilmAspect.Square))
        assertNull(memoryFilmFit(0, 100, MemoryFilmAspect.Square))
    }
}
