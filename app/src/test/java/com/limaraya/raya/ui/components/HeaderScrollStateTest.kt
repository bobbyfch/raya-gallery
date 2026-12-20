package com.limaraya.raya.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeaderScrollStateTest {
    @Test fun reversesWithoutConsumingTheGridGesture() {
        val header = HeaderScrollState(12f)
        assertTrue(header.shown)
        assertEquals(Offset.Zero, header.onPostScroll(Offset(0f, -13f), Offset.Zero, NestedScrollSource.UserInput))
        assertFalse(header.shown)
        header.onPostScroll(Offset(0f, 6f), Offset.Zero, NestedScrollSource.UserInput)
        assertFalse(header.shown)
        header.onPostScroll(Offset(0f, 7f), Offset.Zero, NestedScrollSource.UserInput)
        assertTrue(header.shown)
    }

    @Test fun horizontalMotionAndFlingDoNotToggleHeader() {
        val header = HeaderScrollState(12f)
        header.onPostScroll(Offset(40f, 0f), Offset.Zero, NestedScrollSource.UserInput)
        header.onPostScroll(Offset(0f, -50f), Offset.Zero, NestedScrollSource.SideEffect)
        assertTrue(header.shown)
    }

    @Test fun reachingTopRevealsBeforeThreshold() {
        val header = HeaderScrollState(12f)
        header.onPostScroll(Offset(0f, -20f), Offset.Zero, NestedScrollSource.UserInput)
        header.onPostScroll(Offset(0f, 2f), Offset(0f, 1f), NestedScrollSource.UserInput)
        assertTrue(header.shown)
    }
}
