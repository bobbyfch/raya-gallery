package com.limaraya.raya.ui.components

import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.data.galleryTileWidthDp
import com.limaraya.raya.data.compactGridBadges
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class ThumbnailBadgeLayoutTest {
    @Test fun durationUsesFullWidthAndSecondaryBadgeYields() {
        assertEquals(ThumbnailBadgePlacement.Inline, thumbnailBadgePlacement(94, 94, 28, 14, 55, 14, 3))
        assertEquals(ThumbnailBadgePlacement.Stack, thumbnailBadgePlacement(83, 83, 28, 14, 55, 14, 3))
        assertEquals(ThumbnailBadgePlacement.EndOnly, thumbnailBadgePlacement(56, 25, 28, 14, 55, 14, 3))
    }
    @Test fun allIndicatorKindsUseTheSameAdaptiveHeightAndFitWithoutOverlap() {
        assertEquals(18, thumbnailBadgeScale(false).heightDp)
        assertEquals(14, thumbnailBadgeScale(true).heightDp)
        assertEquals(listOf(ThumbnailBadgePosition(0,0), ThumbnailBadgePosition(16,0), ThumbnailBadgePosition(32,0)),
            thumbnailTopBadgePositions(46, 24, listOf(14,14,14), 14, 2, true))
        assertEquals(listOf(ThumbnailBadgePosition(0,0), ThumbnailBadgePosition(16,0), ThumbnailBadgePosition(20,16)),
            thumbnailTopBadgePositions(34, 32, listOf(14,14,14), 14, 2, true))
        assertEquals(listOf(ThumbnailBadgePosition(0,0), ThumbnailBadgePosition(16,0), null),
            thumbnailTopBadgePositions(34, 14, listOf(14,14,14), 14, 2, true))
        assertEquals(listOf(ThumbnailBadgePosition(76,0)),
            thumbnailTopBadgePositions(94, 45, listOf(18), 18, 3, true))
    }
    @Test fun badgePackingAcrossPhoneTabletAndAllGridColumns() {
        for (screen in listOf(320, 360, 390, 600, 840, 1200)) {
            for (columns in 2..6) for (fontScale in listOf(1f, 1.5f, 2f)) {
                val tile = galleryTileWidthDp(screen.toFloat(), 6f, 3, columns)
                val scale = thumbnailBadgeScale(compactGridBadges(tile, fontScale))
                val width = (tile.toInt() - scale.insetDp * 2).coerceAtLeast(1)
                val h = maxOf(scale.heightDp, width / 2)
                val sizes = List(3) { scale.heightDp }
                val placements = thumbnailTopBadgePositions(width, h, sizes, scale.heightDp, scale.gapDp, true)
                assertTrue(placements[0] != null)
                for ((i, place) in placements.withIndex()) if (place != null) {
                    assertTrue(place.x >= 0 && place.x + sizes[i] <= width)
                    assertTrue(place.y >= 0 && place.y + scale.heightDp <= h)
                    for (j in 0 until i) {
                        val other = placements[j] ?: continue
                        if (other.y == place.y)
                            assertTrue(other.x + sizes[j] <= place.x || place.x + sizes[i] <= other.x)
                    }
                }
            }
        }
    }
    @Test fun hoursAreNeverConvertedToEllipsisOrCappedAtAnHour() {
        assertEquals("0:05", formatDuration(5_000))
        assertEquals("59:59", formatDuration(3_599_000))
        assertEquals("1:00:00", formatDuration(3_600_000))
        assertEquals("23:59:59", formatDuration(86_399_000))
        assertEquals("24:00:00", formatDuration(86_400_000))
        assertEquals("25:00:00", formatDuration(90_000_000))
    }
}
