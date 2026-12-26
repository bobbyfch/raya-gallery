package com.limaraya.raya.ui.components

import androidx.compose.ui.unit.dp
import com.limaraya.raya.feature.viewer.ViewerChromeGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class RayaChromeSizingTest {
    @Test fun iconOnlyDockDoesNotEnlargeForAccessibilityTextScale() {
        assertEquals(76.dp, bottomChromeHeight(false, false, 2.6f))
        assertEquals(84.dp, bottomChromeHeight(true, false, 2.6f))
    }

    @Test fun fullActiveLabelOnlyWhenPerTabLabelsCannotFit() {
        assertFalse(compactDockLabels(76f, 1f))
        assertTrue(compactDockLabels(76f, 2f))
        assertFalse(compactDockLabels(110f, 2f))
        assertEquals(108.dp, bottomChromeHeight(false, true, 2f))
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
        assertEquals(76.dp, bottomChromeHeight(false, true, 1f))
        val large = bottomChromeHeight(false, true, 2f * 1.3f)
        assertTrue(large > BottomBarHeight)
        // Compact label line 16dp * 2.6 = 41.6dp (cap 42dp) sits on top
        // of the 76dp base so the pill row never drops below 48dp.
        assertEquals(117.6.dp, large)
    }

    @Test fun dockPillGeometryAt390dp() {
        // Telegram-style floating capsule on the 4/8/12/16 scale at
        // 390dp: side margin 16, top 8, bottom 12, capsule 358x56 with
        // radius exactly half its height, capsule padding 8x4.
        assertEquals(16.dp, DockGeometry.outerHorizontal)
        assertEquals(8.dp, DockGeometry.outerTop)
        assertEquals(12.dp, DockGeometry.outerBottom)
        assertEquals(358.dp, DockGeometry.capsuleWidth(390.dp))
        assertEquals(56.dp, DockGeometry.capsuleHeight(BottomBarHeight))
        assertEquals(28.dp, DockGeometry.capsuleRadius(BottomBarHeight))
        assertEquals(64.dp, DockGeometry.capsuleHeight(BottomBarHeightLarge))
        assertEquals(32.dp, DockGeometry.capsuleRadius(BottomBarHeightLarge))
        assertEquals(DockGeometry.capsuleHeight(BottomBarHeight) / 2,
            DockGeometry.capsuleRadius(BottomBarHeight))
        // Four items, pill = clickable/ripple bounds, touch >= 48dp.
        assertEquals(85.5.dp, DockGeometry.itemWidth(390.dp, 4))
        assertEquals(77.5.dp, DockGeometry.pillWidth(390.dp, 4))
        assertEquals(48.dp, DockGeometry.pillHeight(BottomBarHeight))
        assertEquals(56.dp, DockGeometry.pillHeight(BottomBarHeightLarge))
        assertTrue(DockGeometry.pillWidth(390.dp, 4) >= 48.dp)
        assertTrue(DockGeometry.pillHeight(BottomBarHeight) >= 48.dp)
        // Pill sits 12dp from the capsule edge, 8dp from its neighbour,
        // 4dp from the capsule top/bottom.
        val edge = DockGeometry.capsuleHorizontalPadding + DockGeometry.pillInsetHorizontal
        assertEquals(12.dp, edge)
        assertEquals(8.dp, DockGeometry.pillInsetHorizontal * 2)
        assertEquals(4.dp, DockGeometry.capsuleVerticalPadding)
        // Icon 24 + gap 4 + label 10sp/12 line = 40dp inside the 48dp pill.
        assertEquals(24.dp, DockGeometry.icon)
        assertEquals(10f, DockGeometry.labelFontSizeSp)
        assertEquals(40.dp, DockGeometry.icon + DockGeometry.iconLabelGap + 12.dp)
        // Rail family: 68dp pill in the 84dp rail, same heights as dock.
        assertEquals(68.dp, 84.dp - DockGeometry.railHorizontalPadding * 2)
        assertEquals(56.dp, DockGeometry.railPillHeight)
        assertEquals(48.dp, DockGeometry.railCompactPillHeight)
        // Compact-label dock: label line added, pill row stays 48dp.
        val compact = bottomChromeHeight(false, true, 2f)
        assertEquals(48.dp + 32.dp, DockGeometry.pillHeight(compact))
    }
}
