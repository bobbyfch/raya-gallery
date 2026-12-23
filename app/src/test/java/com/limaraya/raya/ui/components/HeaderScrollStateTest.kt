package com.limaraya.raya.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderScrollStateTest {
    private fun measured() = HeaderScrollState().also { it.setMeasuredHeight(120) }

    @Test fun consumesOnlyTheMovedHeaderPixelsAndReversesContinuously() {
        val header = measured()
        assertEquals(Offset(0f, -24f), header.onPreScroll(Offset(0f, -24f), NestedScrollSource.UserInput))
        assertEquals(24f, header.collapsedPx, .001f)
        assertEquals(Offset(0f, -96f), header.onPreScroll(Offset(0f, -150f), NestedScrollSource.UserInput))
        assertEquals(120f, header.collapsedPx, .001f)
        assertEquals(Offset(0f, 15f), header.onPreScroll(Offset(0f, 15f), NestedScrollSource.UserInput))
        assertEquals(105f, header.collapsedPx, .001f)
        assertEquals(Offset(0f, 105f), header.onPreScroll(Offset(0f, 200f), NestedScrollSource.UserInput))
        assertEquals(0f, header.collapsedPx, .001f)
    }

    @Test fun horizontalAndUnrelatedProgrammaticScrollDontMoveHeader() {
        val header = measured()
        assertEquals(Offset.Zero, header.onPreScroll(Offset(40f,-3f), NestedScrollSource.UserInput))
        assertEquals(Offset.Zero, header.onPreScroll(Offset(0f,-50f), NestedScrollSource.SideEffect))
        assertEquals(0f, header.collapsedPx, .001f)
    }

    @Test fun explicitJumpToTopRestoresHeaderAndIgnoresOldFling() {
        val header = measured()
        header.onPreScroll(Offset(0f,-150f), NestedScrollSource.UserInput)
        assertEquals(120f, header.collapsedPx, .001f)
        header.reveal()
        assertEquals(0f, header.collapsedPx, .001f)
        assertEquals(Offset.Zero, header.onPreScroll(Offset(0f,-30f), NestedScrollSource.SideEffect))
        assertEquals(Offset(0f,-30f), header.onPreScroll(Offset(0f,-30f), NestedScrollSource.UserInput))
    }

    @Test fun partialHeaderSettlesAndPreservesFractionOnResize() {
        val header = measured()
        header.onPreScroll(Offset(0f,-30f), NestedScrollSource.UserInput)
        assertEquals(0f, header.settleTarget(), .001f)
        header.onPreScroll(Offset(0f,-35f), NestedScrollSource.UserInput)
        assertEquals(120f, header.settleTarget(), .001f)
        header.setMeasuredHeight(240)
        assertEquals(130f, header.collapsedPx, .001f)
        header.configure(forceVisible = true, durationMillis = 0)
        assertEquals(0f, header.collapsedPx, .001f)
        assertEquals(Offset.Zero, header.onPreScroll(Offset(0f,-100f), NestedScrollSource.UserInput))
    }
}
