package com.limaraya.raya.feature.memories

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

    @Test fun fitPreservesPortraitAndLandscapeWithoutCropping() {
        assertEquals(720 to 405, memoryFilmFit(1920, 1080, MemoryFilmAspect.Portrait))
        assertEquals(405 to 720, memoryFilmFit(1080, 1920, MemoryFilmAspect.Landscape))
        assertEquals(720 to 720, memoryFilmFit(500, 500, MemoryFilmAspect.Square))
        assertNull(memoryFilmFit(0, 100, MemoryFilmAspect.Square))
    }
}
