package com.limaraya.raya.feature.cleanup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CleanupTrashBatchTest {
    @Test
    fun reviewedBatchCannotIncludeProtectedOrUnmarkedItems() {
        assertEquals(
            listOf("c", "b"),
            cleanupTrashBatch(
                orderedKeys = listOf("a", "c", "d", "b", "c"),
                marked = setOf("a", "b", "c"),
                protected = setOf("a"),
            ),
        )
    }

    @Test
    fun preservesReviewOrderAndDoesNotSendOverAndroidRequestLimit() {
        val ordered = (0..2500).map { "photo-$it" }
        val batch = cleanupTrashBatch(ordered, ordered.toSet(), setOf(ordered.first()), maxSize = 9_000)
        assertEquals(2_000, batch.size)
        assertEquals("photo-1", batch.first())
        assertEquals("photo-2000", batch.last())
        assertFalse("photo-2001" in batch)
    }

    @Test
    fun emptyAndZeroBatchesNeverScheduleTrash() {
        assertEquals(emptyList<String>(), cleanupTrashBatch(listOf("a"), emptySet(), emptySet()))
        assertEquals(emptyList<String>(), cleanupTrashBatch(listOf("a"), setOf("a"), emptySet(), maxSize = 0))
    }
}
