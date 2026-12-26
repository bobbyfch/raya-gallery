package com.limaraya.raya.data

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineGroupingTest {
    @Test fun bucketsUseLocalCalendarAcrossMidnightAndNewYear() {
        val zone = ZoneId.of("Asia/Jakarta")
        val a = Instant.parse("2026-12-31T16:59:00Z").toEpochMilli()
        val b = Instant.parse("2026-12-31T17:00:00Z").toEpochMilli()
        val c = Instant.parse("2027-01-02T00:00:00Z").toEpochMilli()
        for (group in listOf(TimelineGrouping.Day, TimelineGrouping.Month, TimelineGrouping.Year)) {
            assertNotEquals(group.bucket(a, zone), group.bucket(b, zone))
        }
        assertEquals(TimelineGrouping.Month.bucket(b, zone), TimelineGrouping.Month.bucket(c, zone))
        assertEquals(TimelineGrouping.None.bucket(a, zone), TimelineGrouping.None.bucket(c, zone))
    }

    @Test fun densityScalesAcrossCompactAndExpandedWindows() {
        assertEquals(3, adaptiveGridColumns(3, 320))
        assertEquals(5, adaptiveGridColumns(6, 320))
        assertEquals(6, adaptiveGridColumns(6, 390))
        assertEquals(5, adaptiveGridColumns(3, 600))
        assertEquals(6, adaptiveGridColumns(3, 840))
        assertEquals(16, adaptiveGridColumns(6, 1200))
    }

    @Test fun tileSizeHasNoBreakpointCliff() {
        // Target-tile columns: monotonic, pref-3 tile stays in a narrow band,
        // and no single dp of extra width shrinks the tile by more than 26%.
        var previousColumns = 0
        var previousTile = 0f
        for (width in 320..1600) {
            val columns = adaptiveGridColumns(3, width)
            assertTrue("columns shrink at $width", columns >= previousColumns)
            val tile = (width - (columns - 1) * 2f) / columns
            assertTrue("tile $tile out of band at $width", tile in 100f..160f)
            if (previousTile > 0f) {
                assertTrue("tile cliff at $width", tile >= previousTile * 0.74f)
            }
            previousColumns = columns
            previousTile = tile
        }
        // Medium window uses the rail; short split panes keep the bottom bar.
        assertTrue(usesGalleryRail(600, 800))
        assertTrue(usesGalleryRail(839, 480))
        assertFalse(usesGalleryRail(599, 800))
        assertFalse(usesGalleryRail(700, 479))
        assertTrue(usesGalleryRail(840, 400))
        assertEquals(528, galleryContentWidthDp(600, 800))
    }

    @Test fun albumListDetailPaneGeometry() {
        assertEquals(300 to 455, albumPaneWidthsDp(756))
        assertEquals(338 to 601, albumPaneWidthsDp(940))
        assertEquals(380 to 735, albumPaneWidthsDp(1116))
        for (width in 840..1600) {
            val (list, detail) = albumPaneWidthsDp(width)
            assertTrue(list in 300..380)
            assertTrue("detail $detail at $width", detail >= 440)
        }
    }
}
