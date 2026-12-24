package com.limaraya.raya.ui.components

import org.junit.Assert.*
import org.junit.Test

class GridHoldTest {
    @Test fun actualLongHeldCellArmsFirstSweepWithoutDependingOnDownHit() {
        val hold = GridHold()
        hold.begin()
        assertEquals(GridHoldResult.Armed, hold.note(5, true))
        assertEquals(5, hold.anchor)
        assertTrue(hold.forceAdd)
        assertNull(hold.lastTarget)
        // A late duplicate callback cannot re-anchor an in-flight sweep.
        assertEquals(GridHoldResult.Blocked, hold.note(6, false))
        assertEquals(5, hold.anchor)
        hold.lastTarget = 8
        hold.end()
        assertNull(hold.contact)
        assertNull(hold.anchor)
        assertNull(hold.lastTarget)
    }

    @Test fun scrollOrPinchRejectsLateHoldAndNewContactStartsIndependently() {
        val hold = GridHold()
        hold.begin()
        val first = hold.contact
        hold.reject()
        assertEquals(GridHoldResult.Blocked, hold.note(2, true))
        hold.end()
        hold.begin()
        assertNotSame(first, hold.contact)
        assertEquals(GridHoldResult.Armed, hold.note(7, false))
        assertFalse(hold.forceAdd)
        // A second pointer must stop edge autoscroll and invalidate the range.
        hold.reject()
        assertNull(hold.anchor)
        assertNull(hold.lastTarget)
        assertEquals(GridHoldResult.Blocked, hold.note(9, true))
    }

    @Test fun keyboardOrTalkBackLongClickDoesNotLeaveAnArmedPointer() {
        val hold = GridHold()
        assertEquals(GridHoldResult.NoPointer, hold.note(1, true))
        assertNull(hold.anchor)
        hold.begin()
        assertEquals(GridHoldResult.Blocked, hold.note(-1, true))
        hold.end()
        assertEquals(GridHoldResult.NoPointer, hold.note(1, true))
    }

    @Test fun physicalTouchAccountsForLazyGridVisualPaddingAndSpacing() {
        fun hit(x: Float, y: Float, cellX: Int = 0, cellY: Int = 40, left: Int = 3) =
            gridCellContainsTouch(x, y, left, -20, cellX, cellY, 100, 80)
        // Cell 0 is physically x=3..102 and y=60..139, not its raw item offset.
        assertTrue(hit(3f, 60f))
        assertTrue(hit(102f, 139f))
        assertFalse(hit(2f, 60f))
        assertFalse(hit(103f, 139f))
        assertFalse(hit(50f, 59f))
        assertFalse(hit(50f, 140f))
        // Adjacent cell starts at raw x=104; a 4px gap must not select it.
        assertFalse(hit(106f, 100f, cellX = 104))
        assertTrue(hit(107f, 100f, cellX = 104))
        // RTL uses the physical left padding and already mirrored grid offsets.
        assertTrue(hit(115f, 100f, cellX = 104, left = 11))
        assertFalse(hit(114f, 100f, cellX = 104, left = 11))
    }
}
