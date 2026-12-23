package com.limaraya.raya.ui.components

import org.junit.Assert.*
import org.junit.Test

class CollectionTrashReviewTest {
    private data class Row(val key: String, val revision: Int)
    private val rows = listOf(Row("one", 1), Row("two", 2))

    @Test fun reviewRequiresCurrentAccessAndExactRows() {
        assertTrue(trashReviewMatches(rows, rows.reversed(), true, key = Row::key))
        assertFalse(trashReviewMatches(rows, rows, false, key = Row::key))
        assertFalse(trashReviewMatches(rows, rows + Row("three", 1), true, key = Row::key))
        assertFalse(trashReviewMatches(rows, rows.dropLast(1), true, key = Row::key))
        assertFalse(trashReviewMatches(rows, listOf(Row("one", 9), rows[1]), true, key = Row::key))
    }

    @Test fun nextChunkMustStillBeAccessibleAndUnchanged() {
        assertTrue(trashReviewMatches(rows.takeLast(1), rows, true, exact = false, key = Row::key))
        assertFalse(trashReviewMatches(rows.takeLast(1), rows, false, exact = false, key = Row::key))
        assertFalse(trashReviewMatches(rows.takeLast(1), rows.take(1), true, exact = false, key = Row::key))
    }
}
