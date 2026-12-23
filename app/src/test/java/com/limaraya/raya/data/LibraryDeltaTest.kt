package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryDeltaTest {
    private fun row(id: Long, generation: Long = 1, trashed: Boolean = false, volume: String = "external_primary",
                    key: String = "media/$id", modified: Long = 1) =
        LibraryRowStamp(id, key, volume, generation, modified, trashed)

    @Test fun inventoryDetectsInsertsUpdatesTrashAndDeletes() {
        val old = listOf(row(1), row(2), row(3), row(4))
        val now = listOf(row(1), row(2, generation = 2), row(3, trashed = true), row(5))
        val plan = planLibraryDelta(old, now, "external_primary")
        assertEquals(setOf(1L), plan?.retainedIds)
        assertEquals(setOf(2L, 3L, 5L), plan?.changedIds)
        // Deleted id 4 is in neither result.
    }

    @Test fun mediaTypeAndTimestampChangesAreNotReused() {
        val old = listOf(row(1), row(2))
        val now = listOf(row(1, key = "video/1"), row(2, modified = 2))
        assertEquals(setOf(1L, 2L), planLibraryDelta(old, now, "external_primary")?.changedIds)
    }

    @Test fun ambiguousInventoryRequiresFullQuery() {
        val valid = listOf(row(1))
        assertNull(planLibraryDelta(valid, listOf(row(1), row(1)), "external_primary"))
        assertNull(planLibraryDelta(valid, listOf(row(1, generation = 0)), "external_primary"))
        assertNull(planLibraryDelta(valid, listOf(row(1, volume = "sd")), "external_primary"))
        assertNull(planLibraryDelta(listOf(row(1, generation = 0)), valid, "external_primary"))
    }

    @Test fun emptyInventoryDeletesEveryKnownRow() {
        val plan = planLibraryDelta(listOf(row(1)), emptyList(), "external_primary")
        assertEquals(emptySet<Long>(), plan?.retainedIds)
        assertEquals(emptySet<Long>(), plan?.changedIds)
    }
}
