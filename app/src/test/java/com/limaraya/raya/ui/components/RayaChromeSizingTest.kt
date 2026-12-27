package com.limaraya.raya.ui.components

import androidx.compose.ui.unit.dp
import com.limaraya.raya.feature.viewer.ViewerChromeGeometry
import com.limaraya.raya.ui.theme.Bloom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class RayaChromeSizingTest {
    @Test fun iconOnlyBarDoesNotEnlargeForAccessibilityTextScale() {
        assertEquals(60.dp, bottomChromeHeight(false, false, 2.6f))
        assertEquals(68.dp, bottomChromeHeight(true, false, 2.6f))
    }

    @Test fun fullActiveLabelOnlyWhenPerTabLabelsCannotFit() {
        assertFalse(compactDockLabels(76f, 1f))
        assertTrue(compactDockLabels(76f, 2f))
        assertFalse(compactDockLabels(110f, 2f))
        assertEquals(92.dp, bottomChromeHeight(false, true, 2f))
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

    @Test fun menuActionIconStaysLeadingAndCheckStaysTrailing() {
        assertEquals(RayaMenuIconSlot.Leading, rayaMenuIconSlot(hasLeading = true, hasTrailing = false))
        assertEquals(RayaMenuIconSlot.Both, rayaMenuIconSlot(hasLeading = true, hasTrailing = true))
        assertEquals(RayaMenuIconSlot.Trailing, rayaMenuIconSlot(hasLeading = false, hasTrailing = true))
        assertEquals(RayaMenuIconSlot.None, rayaMenuIconSlot(hasLeading = false, hasTrailing = false))
    }

    @Test fun heroChromeFadeWaitsForMorphStart() {
        assertTrue(GalleryMotion.heroChromeDelayMillis in 60..80)
    }

    @Test fun labelBarAllowsCombinedSystemAndAppTextScaling() {
        assertEquals(60.dp, bottomChromeHeight(false, true, 1f))
        val large = bottomChromeHeight(false, true, 2f * 1.3f)
        assertTrue(large > BottomBarHeight)
        // Compact label line 16dp * 2.6 = 41.6dp (cap 42dp) sits on top
        // of the 60dp base so the touch row never drops below 48dp.
        assertEquals(101.6.dp, large)
    }

    @Test fun flatBarGeometryAt390dp() {
        // Bar rata tepi ala X: full-width, tanpa margin melayang,
        // sudut nol, garis rambut di atas. Bukan kapsul.
        assertEquals(0.dp, DockGeometry.outerHorizontal)
        assertEquals(0.dp, DockGeometry.outerTop)
        assertEquals(0.dp, DockGeometry.outerBottom)
        assertEquals(390.dp, DockGeometry.capsuleWidth(390.dp))
        assertEquals(60.dp, DockGeometry.capsuleHeight(BottomBarHeight))
        assertEquals(0.dp, DockGeometry.capsuleRadius(BottomBarHeight))
        assertEquals(68.dp, DockGeometry.capsuleHeight(BottomBarHeightLarge))
        assertEquals(0.dp, DockGeometry.capsuleRadius(BottomBarHeightLarge))
        // Four items: each 97.5dp wide, touch target is the full
        // item height (60dp, large 68dp), always >= 48dp.
        assertEquals(97.5.dp, DockGeometry.itemWidth(390.dp, 4))
        assertEquals(73.5.dp, DockGeometry.pillWidth(390.dp, 4))
        assertEquals(52.dp, DockGeometry.pillHeight(BottomBarHeight))
        assertEquals(60.dp, DockGeometry.pillHeight(BottomBarHeightLarge))
        assertEquals(60.dp, DockGeometry.touchHeight(BottomBarHeight))
        assertEquals(68.dp, DockGeometry.touchHeight(BottomBarHeightLarge))
        assertTrue(DockGeometry.touchHeight(BottomBarHeight) >= 48.dp)
        assertEquals(0.dp, DockGeometry.capsuleHorizontalPadding)
        assertEquals(0.dp, DockGeometry.capsuleVerticalPadding)
        // Icon 25 + gap 2 + label 10sp/12 line + gap 2 + dot 4 = 45dp
        // inside the 60dp bar.
        assertEquals(25.dp, DockGeometry.icon)
        assertEquals(10f, DockGeometry.labelFontSizeSp)
        assertEquals(45.dp, DockGeometry.icon + DockGeometry.iconLabelGap + 12.dp +
            DockGeometry.iconLabelGap + 4.dp)
        // Rail anatomy unchanged: 72dp rail, 56x32dp indicator behind
        // the icon only, label below.
        assertEquals(72, com.limaraya.raya.data.GALLERY_RAIL_WIDTH_DP)
        assertEquals(56.dp, DockGeometry.railIndicatorWidth)
        assertEquals(32.dp, DockGeometry.railIndicatorHeight)
        assertEquals(28.dp, DockGeometry.railCompactIndicatorHeight)
        assertEquals(52.dp, DockGeometry.railItemHeight)
        assertEquals(48.dp, DockGeometry.railCompactItemHeight)
        // Compact-label bar: label line added, touch row stays >=48dp.
        val compact = bottomChromeHeight(false, true, 2f)
        assertEquals(92.dp, DockGeometry.touchHeight(compact))
    }

    @Test fun sharedControlCapsulesUseHalfHeightRadiusAndTouchFloor() {
        assertEquals(48.dp, RayaControlGeometry.touchHeight)
        assertEquals(44.dp, RayaControlGeometry.segmentedTrackHeight)
        assertEquals(22.dp, RayaControlGeometry.segmentedTrackRadius)
        assertEquals(RayaControlGeometry.segmentedTrackHeight / 2, RayaControlGeometry.segmentedTrackRadius)
        assertEquals(36.dp, RayaControlGeometry.segmentedActiveHeight)
        assertEquals(18.dp, RayaControlGeometry.segmentedActiveRadius)
        assertEquals(RayaControlGeometry.segmentedActiveHeight / 2, RayaControlGeometry.segmentedActiveRadius)
        assertEquals(48.dp, RayaControlGeometry.primaryHeight)
        assertEquals(24.dp, RayaControlGeometry.primaryRadius)
        assertEquals(48.dp, RayaControlGeometry.searchHeight)
        assertEquals(24.dp, RayaControlGeometry.searchRadius)
        assertEquals(36.dp, RayaControlGeometry.choiceChipHeight)
        assertEquals(18.dp, RayaControlGeometry.choiceChipRadius)
        assertTrue(RayaControlGeometry.touchHeight >= 48.dp)
        assertTrue(RayaControlGeometry.primaryHeight >= 48.dp)
        assertTrue(RayaControlGeometry.searchHeight >= 48.dp)
    }

    @Test fun pickerAndWallpaperColumnsAreDeterministicAtPhoneAndTablet() {
        // Content width after 16dp gutters on both sides.
        assertEquals(4, RayaControlGeometry.pickerColumns(390f - 32f))
        assertEquals(3, RayaControlGeometry.pickerColumns(320f - 32f))
        assertEquals(8, RayaControlGeometry.pickerColumns(800f - 32f))
        assertEquals(3, RayaControlGeometry.wallpaperColumns(390f - 32f))
        assertEquals(3, RayaControlGeometry.wallpaperColumns(320f - 32f))
        assertEquals(6, RayaControlGeometry.wallpaperColumns(800f - 32f))
    }

    @Test fun compactCardAnatomyHeightsStayLocked() {
        assertEquals(47.dp, Bloom.captionHeight)
        assertEquals(56.dp, Bloom.compactTileHeight)
        assertEquals(64.dp, Bloom.utilityRowHeight)
        assertTrue(Bloom.compactTileHeight >= Bloom.target)
        assertTrue(Bloom.utilityRowHeight >= Bloom.target)
    }
}
