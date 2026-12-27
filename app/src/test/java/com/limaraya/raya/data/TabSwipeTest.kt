package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test

class TabSwipeTest {
    private val order = listOf(RayaTab.Timeline, RayaTab.Collections, RayaTab.Search, RayaTab.Album, RayaTab.Tools)

    @Test fun respectCustomOrderRtlAndEnds() {
        assertEquals(RayaTab.Collections, tabSwipeDestination(RayaTab.Timeline, order, -120f, 10f, 64f, false))
        assertEquals(RayaTab.Timeline, tabSwipeDestination(RayaTab.Collections, order, 120f, 5f, 64f, false))
        assertEquals(RayaTab.Collections, tabSwipeDestination(RayaTab.Timeline, order, 120f, 10f, 64f, true))
        assertNull(tabSwipeDestination(RayaTab.Timeline, order, 120f, 10f, 64f, false))
        assertNull(tabSwipeDestination(RayaTab.Tools, order, -120f, 10f, 64f, false))
    }

    @Test fun noDiagonalOrShortFling() {
        assertNull(tabSwipeDestination(RayaTab.Timeline, order, -60f, 0f, 64f, false))
        assertNull(tabSwipeDestination(RayaTab.Timeline, order, -100f, 90f, 64f, false))
        assertFalse(tabSwipeOwnsAxis(10f, 40f, 8f))
        assertFalse(tabSwipeOwnsAxis(Float.NaN, 0f, 8f))
    }

    @Test fun reserveSystemAndScrubberEdges() {
        assertFalse(tabSwipeStartsInside(10f, 360f, 36f))
        assertFalse(tabSwipeStartsInside(350f, 360f, 36f))
        assertTrue(tabSwipeStartsInside(180f, 360f, 36f))
        assertFalse(tabSwipeStartsInside(25f, 50f, 36f))
    }
}
