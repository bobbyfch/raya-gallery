package com.limaraya.raya.feature.memories

import org.junit.Assert.*
import org.junit.Test

class MemoryZinePlanTest {
    @Test fun retainsOrderAndPartialFinalPage() {
        assertEquals(listOf(listOf(1, 2), listOf(3, 4), listOf(5)), memoryZinePages((1..5).toList(), 2, 8))
    }

    @Test fun samplesLargeGroupsWithoutDuplicatesOrMissingEndpoints() {
        val pages = memoryZinePages((1..100_000).toList(), 4, 8)
        assertEquals(8, pages.size)
        val photos = pages.flatten()
        assertEquals(32, photos.distinct().size)
        assertEquals(1, photos.first())
        assertEquals(100_000, photos.last())
        assertEquals(photos.sorted(), photos)
    }

    @Test fun rejectsInvalidAndSinglePageCases() {
        assertTrue(memoryZinePages(listOf(1), 1, 8).isEmpty())
        assertTrue(memoryZinePages(listOf(1, 2), 2, 8).isEmpty())
        assertTrue(memoryZinePages((1..10).toList(), 3, 8).isEmpty())
        assertTrue(memoryZinePages((1..10).toList(), 1, 9).isEmpty())
    }
}
