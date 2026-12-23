package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test

class GroupedGridIndexTest {
    @Test fun headerAndCellRowsAreReversible() {
        val index = GroupedGridIndex(6, intArrayOf(0, 3, 4))
        assertEquals(listOf(-1, 0, 1, 2, -4, 3, -5, 4, 5), (0 until index.size).map(index::flatIndexAt))
        for (flat in 0 until 6) assertEquals(flat, index.flatIndexAt(index.rowOfFlatIndex(flat)))
    }
    @Test fun hundredThousandItemsStayAddressable() {
        val count = 100_000
        val index = GroupedGridIndex(count, (0 until count step 31).toList().toIntArray())
        for (flat in 0 until count) assertEquals(flat, index.flatIndexAt(index.rowOfFlatIndex(flat)))
        assertEquals(count - 1, index.flatIndexAt(index.size - 1))
    }
    @Test fun emptyAndSingle() {
        assertEquals(0, GroupedGridIndex(0, intArrayOf()).size)
        val single = GroupedGridIndex(1, intArrayOf(0))
        assertEquals(-1, single.flatIndexAt(0))
        assertEquals(1, single.rowOfFlatIndex(0))
    }
}
