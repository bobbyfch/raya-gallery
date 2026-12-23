package com.limaraya.raya.feature.memories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryPostcardPlanTest {
    @Test fun selectionIsStableAndNeverExceedsRequestedCount() {
        val samples = (0..100).toList()
        assertEquals(listOf(0), postcardSamples(samples, 1))
        assertEquals(listOf(0, 50, 100), postcardSamples(samples, 3))
        assertEquals(listOf(1, 2), postcardSamples(listOf(1, 2), 4))
        assertEquals(emptyList<Int>(), postcardSamples(samples, 5))
    }

    @Test fun canvasBoundsLeaveASeparateMessageRegion() {
        for (ratio in MemoryPostcardRatio.entries) for (count in 1..4) {
            val g = postcardGeometry(ratio, count, 1800)!!
            assertEquals(count, g.cells.size)
            assertTrue(maxOf(g.width, g.height) <= 1800)
            assertTrue(g.photoBottom < g.height)
            for (cell in g.cells) {
                assertTrue(cell.left >= g.padding && cell.right <= g.width - g.padding)
                assertTrue(cell.top >= g.photoTop && cell.bottom <= g.photoBottom)
                assertTrue(cell.right > cell.left && cell.bottom > cell.top)
            }
            for ((i, a) in g.cells.withIndex()) for (b in g.cells.drop(i + 1)) {
                assertFalse(a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom)
            }
        }
        assertNull(postcardGeometry(MemoryPostcardRatio.Portrait, 0, 1800))
        assertNull(postcardGeometry(MemoryPostcardRatio.Portrait, 4, Int.MAX_VALUE))
    }

    @Test fun unicodeIsNotSplitAndControlsDoNotEnterTheCard() {
        assertEquals("🙂a", postcardInput("🙂abc", 2))
        assertEquals("one two", postcardInput("one\ntwo", 40))
        assertEquals("one\ntwo", postcardInput("one\ntwo", 40, multiline = true))
        assertEquals("ab", postcardInput("a\u0000b", 40))
        assertFalse(MemoryPostcardText(" ", "", "").hasText)
        assertTrue(MemoryPostcardText("", "", "July 2024").hasText)
    }
}
