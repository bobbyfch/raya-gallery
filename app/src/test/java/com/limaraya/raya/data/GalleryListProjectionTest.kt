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
    fun groupingReusesOrderedMembershipOnlyForTheSameSource() {
        var evaluations = 0
        val cache = SourceGroupingCache<Int, Int> { row -> evaluations++; row % 2 }
        val source = (0 until 100_000).toList()
        val grouped = cache.groupsFor(source)
        assertEquals(listOf(0, 1), grouped.keys.toList())
        assertEquals(listOf(1, 3, 5), grouped.getValue(1).take(3))
        assertSame(grouped, cache.groupsFor(source))
        assertSame(grouped.getValue(0), cache.groupsFor(source).getValue(0))
        assertEquals(source.size, evaluations)
        val replacement = source.toList()
        val rebuilt = cache.groupsFor(replacement)
        assertEquals(grouped, rebuilt)
        assertEquals(source.size * 2, evaluations)
        org.junit.Assert.assertNotSame(grouped, rebuilt)
    }

    @Test
    fun cancelledGroupingDoesNotPoisonCache() {
        val cache = SourceGroupingCache<Int, Int> { it % 2 }
        val old = listOf(1, 2, 3)
        val grouped = cache.groupsFor(old)
        var checks = 0
        val failure = runCatching {
            cache.groupsFor((0 until 1000).toList()) {
                if (++checks == 3) throw java.util.concurrent.CancellationException()
            }
        }.exceptionOrNull()
        org.junit.Assert.assertTrue(failure is java.util.concurrent.CancellationException)
        assertSame(grouped, cache.groupsFor(old))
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

    private data class Row(val key: Int, val value: String)

    @Test fun alignedRefreshReusesUnchangedRowsAndOriginalList() {
        val old = List(1000) { Row(it, "before") }
        val equal = old.map { it.copy() }
        assertSame(old, mergeGalleryRows(old, equal, Row::key))
        val changed = equal.toMutableList().apply { this[500] = Row(500, "after") }
        val merged = mergeGalleryRows(old, changed, Row::key)
        assertEquals(changed, merged)
        assertSame(old[499], merged[499])
        assertSame(changed[500], merged[500])
        assertSame(old[501], merged[501])
    }

    @Test fun reorderAndInsertStillReuseRowsWithoutResurrectingRemovedMedia() {
        val old = listOf(Row(1, "a"), Row(2, "b"), Row(3, "c"))
        val next = listOf(Row(3, "c"), Row(1, "a"), Row(4, "d"))
        val merged = mergeGalleryRows(old, next, Row::key)
        assertEquals(next, merged)
        assertSame(old[2], merged[0])
        assertSame(old[0], merged[1])
        assertSame(next[2], merged[2])
    }

    @Test fun mergeChecksCancellationEvenForAlignedRefresh() {
        val rows = List(1024) { Row(it, "a") }
        var checks = 0
        val error = runCatching {
            mergeGalleryRows(rows, rows.map { it.copy() }, Row::key) {
                if (++checks == 3) throw java.util.concurrent.CancellationException()
            }
        }.exceptionOrNull()
        org.junit.Assert.assertTrue(error is java.util.concurrent.CancellationException)
    }
}
