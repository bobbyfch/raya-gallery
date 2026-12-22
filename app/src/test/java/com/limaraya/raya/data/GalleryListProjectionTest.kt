package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class GalleryListProjectionTest {
    @Test
    fun allAcceptedRowsRetainExactSource() {
        val source = (0 until 100_000).toList()
        assertSame(source, filterRetainingSource(source) { true })
        val (primary, secondary) = partitionRetainingSource(source) { GalleryRowGroup.Primary }
        assertSame(source, primary)
        assertEquals(emptyList<Int>(), secondary)
    }

    @Test
    fun mixedProjectionPreservesOrderAndExcludesHiddenRows() {
        val source = listOf(1, 2, 3, 4, 5, 6)
        val kept = filterRetainingSource(source) { it % 2 != 0 }
        assertEquals(listOf(1, 3, 5), kept)
        val (primary, secondary) = partitionRetainingSource(source) {
            when {
                it == 4 -> GalleryRowGroup.Excluded
                it == 2 || it == 5 -> GalleryRowGroup.Secondary
                else -> GalleryRowGroup.Primary
            }
        }
        assertEquals(listOf(1, 3, 6), primary)
        assertEquals(listOf(2, 5), secondary)
    }

    @Test
    fun emptyAndFullyExcludedRemainEmpty() {
        val source = emptyList<Int>()
        assertSame(source, filterRetainingSource(source) { false })
        assertEquals(emptyList<Int>(), filterRetainingSource(listOf(1, 2)) { false })
        val (primary, secondary) = partitionRetainingSource(listOf(1,2)) { GalleryRowGroup.Secondary }
        assertEquals(emptyList<Int>(), primary)
        assertEquals(listOf(1,2), secondary)
    }
}
