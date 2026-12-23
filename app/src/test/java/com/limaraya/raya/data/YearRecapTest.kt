package com.limaraya.raya.data

import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YearRecapTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val today = LocalDate.parse("2026-12-23")
    private fun ms(date: String) = LocalDate.parse(date).atTime(12,0).atZone(zone).toInstant().toEpochMilli()
    private fun captured(key: String, date: String, video: Boolean = false) =
        MemoryInput(key, ms(date), 0, isVideo = video)

    @Test fun oneRealItemPerCapturedMonthWithFullYearAvailable() {
        val result = buildMemoryTimeline(listOf(
            captured("jan1", "2026-01-01"), captured("jan2", "2026-01-15"),
            captured("jan3", "2026-01-30"), captured("video", "2026-04-10", true),
            MemoryInput("import", 0, ms("2026-03-01")/1000),
        ), today, zone)
        val year = result.yearly.single()
        assertEquals(setOf(1, 4), year.monthPicks.keys)
        assertEquals("jan2", year.monthPicks.getValue(1).key)
        assertEquals("video", year.monthPicks.getValue(4).key)
        assertEquals(4, year.members.size)
        assertEquals(3, year.photoCount)
        assertEquals(1, year.videoCount)
        assertEquals(4, year.captureDays)
        assertFalse(year.members.any { it.key == "import" })
    }

    @Test fun recapsPreferStillPhotoButDoNotLoseVideos() {
        val result = buildMemoryTimeline(listOf(captured("v", "2026-01-01", true),
            captured("p", "2026-01-02")), today, zone)
        assertEquals("p", result.yearly.single().monthPicks.getValue(1).key)
        assertEquals(2, result.yearly.single().members.size)
    }

    @Test fun dateExclusionAppliesToRecapAndRecurringDayIndex() {
        val result = buildMemoryTimeline(listOf(captured("a", "2025-12-23"),
            captured("hidden", "2026-12-23"), MemoryInput("added", 0, ms("2026-12-23")/1000)),
            today, zone, memoryExclusions(setOf("date:2026-12-23/2026-12-23")))
        assertEquals(listOf(2025), result.yearly.map { it.year })
        assertEquals(listOf("a"), result.captureDays.getValue(MonthDay.of(12,23)).map { it.key })
    }

    @Test fun recurringLeapDayHasOnlyActualLeapDayCaptures() {
        val result = buildMemoryTimeline(listOf(captured("leap", "2024-02-29"),
            captured("march", "2025-03-01"), MemoryInput("import", 0, ms("2020-02-29")/1000)), today, zone)
        assertEquals(listOf("leap"), result.captureDays.getValue(MonthDay.of(2,29)).map { it.key })
    }

    @Test fun recurringDaysRoundtripAndRejectInvalidRecords() {
        val day = newRayaDay(" Anniversaire 🌿 ", MonthDay.of(2,29))!!
        assertEquals("Anniversaire 🌿", day.title)
        assertEquals(listOf(day), decodeRayaDays(setOf(encodeRayaDay(day))))
        assertNull(newRayaDay(" ", MonthDay.of(1,1)))
        assertNull(decodeRayaDays(setOf("broken")))
        assertNotNull(decodeRayaDays(emptySet()))
    }
}
