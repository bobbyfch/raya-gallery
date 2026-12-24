package com.limaraya.raya.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderScrollStateTest {
    private fun measured() = HeaderScrollState().also {
        it.setMeasuredHeight(120)
        it.setLeadingContentDepth(Float.POSITIVE_INFINITY)
    }

    private fun drag(header: HeaderScrollState, consumed: Float, available: Float = 0f) {
        val source = NestedScrollSource.UserInput
        assertEquals(Offset.Zero, header.onPreScroll(Offset(0f, consumed + available), source))
        assertEquals(Offset.Zero, header.onPostScroll(Offset(0f, consumed), Offset(0f, available), source))
    }

    @Test fun gridMovesFreelyAndHeaderTracksActualConsumedDistance() {
        val header = measured()
        drag(header, -24f)
        assertEquals(24f, header.collapsedPx, .001f)
        drag(header, -150f)
        assertEquals(120f, header.collapsedPx, .001f)
        drag(header, 15f)
        assertEquals(105f, header.collapsedPx, .001f)
        // Reverse even slightly: settle fully visible instead of snapping closed.
        assertEquals(0f, header.settleTarget(), .001f)
        drag(header, 200f)
        assertEquals(0f, header.collapsedPx, .001f)
    }

    @Test fun horizontalAndUnrelatedProgrammaticScrollDontMoveHeader() {
        val header = measured()
        assertEquals(Offset.Zero, header.onPreScroll(Offset(40f,-3f), NestedScrollSource.UserInput))
        assertEquals(Offset.Zero, header.onPostScroll(Offset(40f,-3f), Offset.Zero, NestedScrollSource.UserInput))
        assertEquals(Offset.Zero, header.onPostScroll(Offset(0f,-50f), Offset.Zero, NestedScrollSource.SideEffect))
        assertEquals(0f, header.collapsedPx, .001f)
    }

    @Test fun partialDragCannotExposeUnscrolledTopPadding() {
        val header = measured()
        header.setLeadingContentDepth(40f)
        drag(header, -85f)
        assertEquals(40f, header.visibleCollapsePx, .001f)
        // There is still leading padding: snap the bar open, not hidden.
        assertEquals(0f, header.settleTarget(), .001f)
        header.setLeadingContentDepth(120f)
        assertEquals(120f, header.settleTarget(), .001f)
        assertEquals(85f, header.visibleCollapsePx, .001f)
        // A programmatic jump must not reveal a stale empty space.
        header.setLeadingContentDepth(0f)
        assertEquals(0f, header.visibleCollapsePx, .001f)
    }

    @Test fun connectedChromeAndControlsUseTheSameRoundedOffset() {
        val header = measured()
        drag(header, -39.6f)
        assertEquals(40, header.placementOffsetPx(120, false))
        header.setLeadingContentDepth(12f)
        assertEquals(12, header.placementOffsetPx(120, false))
        assertEquals(0, header.placementOffsetPx(120, true))
        header.setLeadingContentDepth(Float.POSITIVE_INFINITY)
        drag(header, -150f)
        assertEquals(120, header.placementOffsetPx(120, false))
        drag(header, 15f)
        assertEquals(105, header.placementOffsetPx(120, false))
    }

    @Test fun noContentMovementAtBottomDoesNotHideChrome() {
        val header = measured()
        drag(header, 0f, -100f)
        assertEquals(0f, header.collapsedPx, .001f)
    }

    @Test fun pullAtStartCanRevealChrome() {
        val header = measured()
        drag(header, -150f)
        drag(header, 0f, 20f)
        assertEquals(100f, header.collapsedPx, .001f)
        assertEquals(0f, header.settleTarget(), .001f)
    }

    @Test fun explicitJumpToTopRestoresHeaderAndIgnoresOldFling() {
        val header = measured()
        drag(header, -150f)
        assertEquals(120f, header.collapsedPx, .001f)
        header.reveal()
        assertEquals(0f, header.collapsedPx, .001f)
        assertEquals(Offset.Zero, header.onPostScroll(Offset(0f,-30f), Offset.Zero, NestedScrollSource.SideEffect))
        assertEquals(0f, header.collapsedPx, .001f)
        drag(header, -30f)
        assertEquals(30f, header.collapsedPx, .001f)
    }

    @Test fun partialHeaderSettlesAndPreservesFractionOnResize() {
        val header = measured()
        drag(header, -30f)
        assertEquals(0f, header.settleTarget(), .001f)
        drag(header, -35f)
        assertEquals(120f, header.settleTarget(), .001f)
        header.setMeasuredHeight(240)
        assertEquals(130f, header.collapsedPx, .001f)
        header.configure(forceVisible = true, durationMillis = 0)
        assertEquals(0f, header.collapsedPx, .001f)
        drag(header, -100f)
        assertEquals(0f, header.collapsedPx, .001f)
    }
}
