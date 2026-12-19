package com.limaraya.raya.data

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
        assertEquals(7, adaptiveGridColumns(3, 840))
        assertEquals(10, adaptiveGridColumns(6, 1200))
    }
}
