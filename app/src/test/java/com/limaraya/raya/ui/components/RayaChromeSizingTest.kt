package com.limaraya.raya.ui.components

import androidx.compose.ui.unit.dp
import com.limaraya.raya.feature.viewer.ViewerChromeGeometry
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

    @Test fun chromeCircleVisualSitsInsideTouchTarget() {
        assertEquals(48.dp, ChromeCircle.target)
        assertEquals(40.dp, ChromeCircle.visual)
    }

    @Test fun viewerChromeInsetsMatchPreCapsuleBars() {
        // Old top: 6 + 48 target + 8. Old bottom: 52 filmstrip + 1 divider
        // + 51 labelled row, or 52 without filmstrip. Photo fit must not move.
        assertEquals(62.dp, ViewerChromeGeometry.topTotal)
        assertEquals(104.dp, ViewerChromeGeometry.bottomTotalWithFilmstrip)
        assertEquals(52.dp, ViewerChromeGeometry.bottomTotalWithoutFilmstrip)
        assertEquals(36.dp, ViewerChromeGeometry.filmstripThumbWidth)
        assertEquals(44.dp, ViewerChromeGeometry.filmstripThumbHeight)
    }

    @Test fun menuActionIconMovesTrailingUnlessCheckmarkPair() {
        assertEquals(RayaMenuIconSlot.Trailing, rayaMenuIconSlot(hasLeading = true, hasTrailing = false))
        assertEquals(RayaMenuIconSlot.Both, rayaMenuIconSlot(hasLeading = true, hasTrailing = true))
        assertEquals(RayaMenuIconSlot.Trailing, rayaMenuIconSlot(hasLeading = false, hasTrailing = true))
        assertEquals(RayaMenuIconSlot.None, rayaMenuIconSlot(hasLeading = false, hasTrailing = false))
    }

    @Test fun heroChromeFadeWaitsForMorphStart() {
        assertTrue(GalleryMotion.heroChromeDelayMillis in 60..80)
    }

    @Test fun labelDockAllowsCombinedSystemAndAppTextScaling() {
        assertEquals(62.dp, bottomChromeHeight(false, true, 1f))
        val large = bottomChromeHeight(false, true, 2f * 1.3f)
        assertTrue(large > BottomBarHeight)
        assertTrue(large <= 98.dp)
    }
}
