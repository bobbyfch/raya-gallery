package com.limaraya.raya.ui.components

import com.limaraya.raya.data.RangeSelectionSession
import org.junit.Assert.*
import org.junit.Test

class GridHoldTest {
    @Test fun insertionDuringTimeoutCannotMarkReplacementAtSameIndex() {
        val hold = GridHold()
        hold.begin("photo-5")
        assertFalse(hold.validateAnchor("new-photo"))
        assertTrue(hold.invalidated)
        assertEquals(GridHoldResult.Blocked, hold.note(5, true))
        hold.end()
        hold.begin("new-photo")
        assertFalse(hold.invalidated)
        assertTrue(hold.validateAnchor("new-photo"))
        assertEquals(GridHoldResult.Armed, hold.note(5, true))
    }

    @Test fun unchangedAnchorSurvivesRefreshButRemovalStopsSweepAndEdgeScroll() {
        val hold = GridHold()
        hold.begin("photo-5")
        assertEquals(GridHoldResult.Armed, hold.note(5, true))
        hold.lastTarget = 11
        assertTrue(hold.validateAnchor("photo-5"))
        assertEquals(11, hold.lastTarget)
        assertFalse(hold.validateAnchor(null))
        assertNull(hold.anchor)
        assertNull(hold.lastTarget)
        assertFalse(hold.validateAnchor("photo-5"))
    }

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

    @Test fun detailHeroRowShiftsLayoutIndicesOutOfEntrySpace() {
        // No hero (Moments/search): layout index is the entry index.
        assertEquals(0, gridEntryIndexForLayoutIndex(0, 0))
        assertEquals(7, gridEntryIndexForLayoutIndex(7, 0))
        // Detail hero (album/collection/AI/smart): hero is layout 0 and maps
        // outside entry space; the first photo is layout 1, entry 0. Before
        // this shift, hit-testing resolved every touch to the next entry,
        // its key check rejected it, and hold-marking never armed.
        assertEquals(-1, gridEntryIndexForLayoutIndex(0, 1))
        assertEquals(0, gridEntryIndexForLayoutIndex(1, 1))
        assertEquals(7, gridEntryIndexForLayoutIndex(8, 1))
    }

    @Test fun holdThenSweepMarksRangeAndReversingRestoresBase() {
        // Fixture: detail grid with hero, 12 photos in entry space.
        val rows = (0 until 12).map { "photo-$it" }
        val headerOffset = 1
        fun flatAtLayout(layoutIndex: Int) =
            gridEntryIndexForLayoutIndex(layoutIndex, headerOffset)
        val hold = GridHold()
        val session = RangeSelectionSession()
        var selected = setOf("photo-0")
        // Finger lands on layout row 4 (entry 3), holds until marking arms.
        hold.begin()
        val anchor = flatAtLayout(4)
        assertEquals(GridHoldResult.Armed, hold.note(anchor, true))
        hold.lastTarget = anchor
        selected = session.select(rows, selected, anchor, anchor, true, true) { it }
        assertEquals(setOf("photo-0", "photo-3"), selected)
        // Sweep down to layout row 8 (entry 7): whole range joins, base kept.
        var target = flatAtLayout(8)
        selected = session.select(rows, selected, anchor, target, false, true) { it }
        hold.lastTarget = target
        assertEquals(
            setOf("photo-0", "photo-3", "photo-4", "photo-5", "photo-6", "photo-7"),
            selected,
        )
        // Sweep back up past the anchor: range shrinks, base survives.
        target = flatAtLayout(3)
        selected = session.select(rows, selected, anchor, target, false, true) { it }
        assertEquals(setOf("photo-0", "photo-2", "photo-3"), selected)
        hold.end()
        assertNull(hold.anchor)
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
