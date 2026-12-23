package com.limaraya.raya.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class RayaChromeSizingTest {
    @Test fun iconOnlyDockDoesNotEnlargeForAccessibilityTextScale() {
        assertEquals(62.dp, bottomChromeHeight(false, false, 2.6f))
        assertEquals(70.dp, bottomChromeHeight(true, false, 2.6f))
    }

    @Test fun fullActiveLabelOnlyWhenPerTabLabelsCannotFit() {
        assertFalse(compactDockLabels(76f, 1f))
        assertTrue(compactDockLabels(76f, 2f))
        assertFalse(compactDockLabels(110f, 2f))
        assertTrue(bottomChromeHeight(false, true, 2f) >= 84.dp)
    }

    @Test fun labelDockAllowsCombinedSystemAndAppTextScaling() {
        assertEquals(62.dp, bottomChromeHeight(false, true, 1f))
        val large = bottomChromeHeight(false, true, 2f * 1.3f)
        assertTrue(large > BottomBarHeight)
        assertTrue(large <= 98.dp)
    }
}
