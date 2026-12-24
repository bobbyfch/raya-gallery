package com.limaraya.raya.ui.components

import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.data.galleryTileWidthDp
import com.limaraya.raya.data.compactGridBadges
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class ThumbnailBadgeLayoutTest {
    @Test fun denseVideoKeepsAllLabelsWhenTwoRowsFit() {
        // Measured widths: AI, GPS, favorite; quality, format, time.
        val positions = thumbnailBadgeRailPositions(58, 58, listOf(18, 14, 14), listOf(18, 22, 40),
            14, 2, topTrailing = true, bottomTrailing = true)
        assertTrue(positions.all { it != null })
        assertEquals(ThumbnailBadgePosition(44, 0), positions[2])
        assertEquals(ThumbnailBadgePosition(18, 44), positions.last())
    }

    @Test fun stackCountDoesNotDisplaceFormatAndQuality() {
        val positions = thumbnailBadgeRailPositions(76, 72, emptyList(), listOf(22, 18, 25, 50),
            14, 2, topTrailing = false, bottomTrailing = true)
        assertTrue(positions.all { it != null })
        assertEquals(ThumbnailBadgePosition(26, 58), positions.last())
    }

    @Test fun longDurationOwnsItsFullWidthWhenSpaceIsTight() {
        val positions = thumbnailBadgeRailPositions(56, 14, listOf(14), listOf(20, 25, 55),
            14, 2, topTrailing = false, bottomTrailing = true)
        assertEquals(listOf(null, null, null, ThumbnailBadgePosition(1, 0)), positions)
    }

    @Test fun selectionMarkerKeepsTheUpperEdgeClear() {
        val positions = thumbnailBadgeRailPositions(50, 50, emptyList(), listOf(20, 25, 45),
            14, 2, topTrailing = false, bottomTrailing = true, reservedTopHeight = 29)
        assertTrue(positions.filterNotNull().all { it.y >= 29 })
        assertEquals(ThumbnailBadgePosition(5, 36), positions.last())
    }

    @Test fun shortSelectionTilesNeverForceBadgesUnderTheMarker() {
        for (height in 1..80) {
            val positions = thumbnailBadgeRailPositions(50, height, listOf(14), listOf(20, 25, 45),
                14, 2, topTrailing = true, bottomTrailing = true, reservedTopHeight = 29)
            // Identity chips are suppressed while the upper edge is reserved.
            assertEquals(null, positions.first())
            if (height < 43) {
                assertTrue(positions.all { it == null })
            } else {
                assertEquals(ThumbnailBadgePosition(5, height - 14), positions.last())
                assertTrue(positions.filterNotNull().all { it.y >= 29 && it.y + 14 <= height })
            }
        }
    }

    @Test fun allIndicatorsShareTokensAndNeverOverlapAcrossGridSizes() {
        assertEquals(18, thumbnailBadgeScale(false).heightDp)
        assertEquals(14, thumbnailBadgeScale(true).heightDp)
        for (screen in listOf(320, 360, 390, 600, 840, 1200)) {
            for (columns in 2..10) for (fontScale in listOf(1f, 1.5f, 2f)) {
                val tile = galleryTileWidthDp(screen.toFloat(), 6f, 3, columns)
                val scale = thumbnailBadgeScale(compactGridBadges(tile, fontScale))
                val width = (tile.toInt() - scale.insetDp * 2).coerceAtLeast(1)
                val h = maxOf(scale.heightDp, width)
                val top = listOf(18, scale.heightDp, scale.heightDp).map { it.coerceAtMost(width) }
                val bottom = listOf(22, 18, 25, 40).map { it.coerceAtMost(width) }
                val sizes = top + bottom
                val placements = thumbnailBadgeRailPositions(width, h, top, bottom, scale.heightDp,
                    scale.gapDp, topTrailing = true, bottomTrailing = true)
                assertTrue(placements.last() != null)
                for ((i, place) in placements.withIndex()) if (place != null) {
                    assertTrue(place.x >= 0 && place.x + sizes[i] <= width)
                    assertTrue(place.y >= 0 && place.y + scale.heightDp <= h)
                    for (j in 0 until i) {
                        val other = placements[j] ?: continue
                        assertTrue(other.y + scale.heightDp <= place.y || place.y + scale.heightDp <= other.y ||
                            other.x + sizes[j] <= place.x || place.x + sizes[i] <= other.x)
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
