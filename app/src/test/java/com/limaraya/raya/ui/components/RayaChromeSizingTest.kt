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
        // Compact label line 16dp * 2.6 = 41.6dp (cap 42dp) sits on top
        // of the 62dp base so the pill row never drops below 48dp.
        assertEquals(103.6.dp, large)
    }

    @Test fun dockPillGeometryAt390dp() {
        // 390dp phone: capsule 366dp, four items, pill = clickable bounds.
        assertEquals(89.5.dp, DockGeometry.itemWidth(390.dp, 4))
        assertEquals(81.5.dp, DockGeometry.pillWidth(390.dp, 4))
        assertEquals(48.dp, DockGeometry.pillHeight(BottomBarHeight))
        assertEquals(56.dp, DockGeometry.pillHeight(BottomBarHeightLarge))
        // Gap between pills equals pill-to-capsule-edge distance.
        val edge = DockGeometry.capsuleHorizontalPadding + DockGeometry.pillInsetHorizontal
        assertEquals(8.dp, edge)
        assertEquals(edge, DockGeometry.pillInsetHorizontal * 2)
        // Compact-label dock: label line added, pill row stays 48dp.
        val compact = bottomChromeHeight(false, true, 2f)
        assertEquals(48.dp + 32.dp, DockGeometry.pillHeight(compact))
    }
}
