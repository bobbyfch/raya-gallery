package com.limaraya.raya.feature.timeline

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class MomentDateIndexTest {
    private fun time(s: String) = Instant.parse(s).toEpochMilli()

    @Test fun localDaysCaptureFallbackAndFirstAnchor() {
        val times = listOf(time("2026-12-22T18:00:00Z"), time("2026-12-22T17:01:00Z"),
            time("2026-12-22T16:59:00Z"), 0L, Long.MAX_VALUE)
        val index = MomentDateIndex.build(times.size, ZoneId.of("Asia/Jakarta"), { times[it] },
            { it != 1 }, { "k$it" })
        assertEquals(MomentDay(2, 1, "k0", 0), index[LocalDate.of(2026, 12, 23)])
        assertEquals(MomentDay(1, 0, "k2", 2), index[LocalDate.of(2026, 12, 22)])
        assertEquals(2, index.undatedCount)
        assertEquals(listOf(YearMonth.of(2026, 12)), index.months)
    }

    @Test fun daylightSavingsAndLeapMonth() {
        val times = listOf(time("2024-03-10T04:59:00Z"), time("2024-03-10T05:00:00Z"))
        val index = MomentDateIndex.build(times.size, ZoneId.of("America/New_York"), { times[it] }, { true }, { "k$it" })
        assertEquals("k0", index[LocalDate.of(2024, 3, 9)]?.key)
        assertEquals("k1", index[LocalDate.of(2024, 3, 10)]?.key)
        val grid = monthCalendarDays(YearMonth.of(2024, 2), 1)
        assertEquals(29, grid.flatten().filterNotNull().size)
        assertNull(grid[0][0])
        assertEquals(LocalDate.of(2024, 2, 1), grid[0][3])
        assertEquals(LocalDate.of(2024, 2, 29), grid.last().filterNotNull().last())
        assertEquals(LocalDate.of(2024, 2, 1), monthCalendarDays(YearMonth.of(2024, 2), 7)[0][4])
    }

    @Test fun sparseMonthsAnd100kItems() {
        var cancellationChecks = 0
        val count = 100_000
        val index = MomentDateIndex.build(count, ZoneId.of("UTC"),
            { if (it < 50_000) time("2026-12-01T12:00:00Z") else time("2020-01-01T12:00:00Z") },
            { true }, { "k$it" }, { cancellationChecks++ })
        assertEquals(listOf(YearMonth.of(2026,12), YearMonth.of(2020,1)), index.months)
        assertEquals(MomentDay(50_000,0,"k0",0), index[LocalDate.of(2026,12,1)])
        assertEquals(MomentDay(50_000,0,"k50000",50000), index[LocalDate.of(2020,1,1)])
        assertEquals(391, cancellationChecks)
    }

    @Test fun compactLayoutKeepsTouchTargetsAndFontScale() {
        assertFalse(useMomentCalendarGrid(288f, 1f))
        assertFalse(useMomentCalendarGrid(327f, 1f))
        assertTrue(useMomentCalendarGrid(336f, 1f))
        assertTrue(useMomentCalendarGrid(448f, 1.3f))
        assertFalse(useMomentCalendarGrid(448f, 1.5f))
        assertFalse(useMomentCalendarGrid(448f, 1f, 320f))
        assertTrue(useMomentCalendarGrid(448f, 1f, 640f))
    }

    @Test fun yearRowsAreBoundedAndChronological() {
        val times = listOf(time("2024-12-31T12:00:00Z"),time("2024-02-29T12:00:00Z"),
            time("2024-02-29T13:00:00Z"),time("2023-12-31T12:00:00Z"))
        val index = MomentDateIndex.build(times.size, ZoneId.of("UTC"), { times[it] },
            { it != 2 }, { "k$it" })
        val compact = momentYearRows(index, 2024, 1, false)
        assertEquals(listOf(
            MomentYearRow.Month(YearMonth.of(2024,2),2,1),
            MomentYearRow.Day(LocalDate.of(2024,2,29)),
            MomentYearRow.Month(YearMonth.of(2024,12),1,0),
            MomentYearRow.Day(LocalDate.of(2024,12,31)),
        ), compact)
        assertEquals(1, index[LocalDate.of(2024,2,29)]?.coverIndex)
        val wide = momentYearRows(index, 2024, 1, true)
        assertTrue(wide.size <= 14)
        assertTrue(wide.filterIsInstance<MomentYearRow.Week>().all { it.days.size == 7 })
        assertFalse(wide.filterIsInstance<MomentYearRow.Month>().any { it.month.year != 2024 })
    }

    @Test fun highlightsPreferCleanPhotosButPreserveFirstAnchorAndDateScope() {
        val times = listOf(time("2026-12-01T12:00:00Z"),time("2026-12-01T13:00:00Z"),
            time("2026-12-15T12:00:00Z"),time("2026-12-31T12:00:00Z"),time("2026-02-01T12:00:00Z"),0L)
        val scores = listOf(0,4,2,3,4,8)
        val index = MomentDateIndex.build(times.size, ZoneId.of("UTC"), { times[it] }, { true }, { "k$it" },
            previewScoreAt = { scores[it] })
        assertEquals("k0", index[LocalDate.of(2026,12,1)]?.key)
        assertEquals(0, index[LocalDate.of(2026,12,1)]?.coverIndex)
        assertEquals(1, index[LocalDate.of(2026,12,1)]?.previewIndex)
        assertEquals(listOf(1,2,3), index.highlights(2026,YearMonth.of(2026,12)))
        assertEquals(3, index.highlights(2026).size)
        assertTrue(index.highlights(2026).contains(4))
        assertTrue(index.highlights(2025).isEmpty())
        assertFalse(index.highlights(2026).contains(5))
    }

    @Test fun noDatesProducesNoMonths() {
        val empty = MomentDateIndex.build(0, ZoneId.of("UTC"), { error("unused") }, { false }, { error("unused") })
        assertTrue(empty.months.isEmpty())
        assertEquals(0, empty.undatedCount)
    }
}
