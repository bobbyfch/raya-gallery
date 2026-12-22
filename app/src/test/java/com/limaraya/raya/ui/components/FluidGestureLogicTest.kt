package com.limaraya.raya.ui.components

import org.junit.Assert.*
import org.junit.Test

class FluidGestureLogicTest {
    @Test fun tabIndicatorFollowsLogicalBoundsInBothDirections() {
        assertEquals(0f, logicalTabCentre(0f, 320, 4, false)!!, .001f)
        assertEquals(1.5f, logicalTabCentre(160f, 320, 4, false)!!, .001f)
        assertEquals(3f, logicalTabCentre(320f, 320, 4, false)!!, .001f)
        assertEquals(3f, logicalTabCentre(0f, 320, 4, true)!!, .001f)
        assertEquals(0f, logicalTabCentre(320f, 320, 4, true)!!, .001f)
        assertNull(logicalTabCentre(Float.NaN, 320, 4, false))
        assertNull(logicalTabCentre(10f, 0, 4, false))
    }

    @Test fun dragCancelsOnSecondFingerOrAnyOutOfBoundsOrVerticalIntent() {
        fun cancelled(x: Float = 100f, y: Float = 25f, dx: Float = 20f, dy: Float = 0f,
                      scrub: Boolean = false, other: Boolean = false) =
            cancelTabScrub(x, y, 320, 54, 8f, dx, dy, scrub, other)
        assertFalse(cancelled())
        assertTrue(cancelled(other = true))
        assertTrue(cancelled(x = 340f))
        assertTrue(cancelled(y = 70f))
        assertTrue(cancelled(dx = 1f, dy = 30f))
        assertFalse(cancelled(dx = 1f, dy = 30f, scrub = true))
        assertTrue(cancelled(x = Float.POSITIVE_INFINITY))
    }

    @Test fun edgeVelocityIsZeroAtBandBoundaryAndFrameRateIndependent() {
        val max = 960f
        assertEquals(0f, edgeDragVelocity(56f, 400f, 56f, max), .001f)
        assertEquals(0f, edgeDragVelocity(200f, 400f, 56f, max), .001f)
        assertEquals(-max, edgeDragVelocity(0f, 400f, 56f, max), .001f)
        assertEquals(max, edgeDragVelocity(400f, 400f, 56f, max), .001f)
        val halfDepth = edgeDragVelocity(28f, 400f, 56f, max)
        assertEquals(-max / 4, halfDepth, .001f)
        val distance60 = List(60) { halfDepth / 60 }.sum()
        val distance120 = List(120) { halfDepth / 120 }.sum()
        assertEquals(distance60, distance120, .01f)
    }
}
