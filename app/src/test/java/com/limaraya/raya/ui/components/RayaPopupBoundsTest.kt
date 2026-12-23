package com.limaraya.raya.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RayaPopupBoundsTest {
    @Test fun compactPhoneAllowsLabelsToWrapWithinScreenMargins() {
        assertEquals(RayaMenuBounds(184, 288, 360), rayaMenuBounds(320, 568))
    }

    @Test fun shortLandscapeKeepsMenuScrollableWithoutTakingWholeViewport() {
        assertEquals(RayaMenuBounds(184, 320, 248), rayaMenuBounds(640, 320))
    }

    @Test fun wideTabletPreservesReadableMenuDensity() {
        assertEquals(RayaMenuBounds(184, 320, 360), rayaMenuBounds(1024, 768))
    }

    @Test fun tightMultiWindowNeverProducesInvertedBounds() {
        val bounds = rayaMenuBounds(144, 160)
        assertTrue(bounds.minWidth <= bounds.maxWidth)
        assertTrue(bounds.maxWidth > 0 && bounds.maxHeight > 0)
    }
}
