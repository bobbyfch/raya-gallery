package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteChangeTest {
    @Test fun batchUndoOnlyRestoresChangedMembership() {
        val change = FavoriteChange.between(setOf("a"), setOf("a", "b"), setOf("a", "b"))
        assertEquals(1, change.count)
        assertEquals(setOf("a", "c"), change.undo(setOf("a", "b", "c")))
        val removal = FavoriteChange.between(setOf("a", "b"), setOf("b"), setOf("a", "c"))
        assertEquals(setOf("a", "b", "d"), removal.undo(setOf("b", "d")))
    }

    @Test fun staleUndoDoesNotOverrideSubsequentMembership() {
        val change = FavoriteChange(setOf("a"), setOf("b"))
        assertEquals(setOf("a", "b"), change.undo(setOf("a", "b")))
        assertEquals(emptySet<String>(), change.undo(emptySet()))
    }
}
