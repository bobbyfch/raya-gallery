package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoundedCacheRowsTest {
    @Test
    fun updateMovesKeyToTailAndEvictsOnlyEldest() {
        val result = mergeBoundedCacheRows(
            linkedMapOf("a" to 1, "b" to 2, "c" to 3),
            linkedMapOf("a" to 4, "d" to 5),
            3,
        )
        assertEquals(listOf("c", "a", "d"), result.keys.toList())
        assertEquals(4, result["a"])
        assertFalse("b" in result)
    }

    @Test
    fun oneHundredThousandRowsKeepOnlyLatestThirtyThousand() {
        val previous = (0 until 30_000).associateWith { it }
        val updates = (30_000 until 100_000).associateWith { it }
        val result = mergeBoundedCacheRows(previous, updates, 30_000)
        assertEquals(30_000, result.size)
        assertEquals(70_000, result.keys.first())
        assertEquals(99_999, result.keys.last())
        assertTrue((70_000 until 100_000).all { result[it] == it })
    }
}
