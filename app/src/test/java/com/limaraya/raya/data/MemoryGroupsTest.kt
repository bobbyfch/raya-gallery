package com.limaraya.raya.data

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryGroupsTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private fun millis(date: String): Long = LocalDate.parse(date).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private fun captured(key: String, date: String) = MemoryInput(key, millis(date), 0)
    private fun added(key: String, date: String) = MemoryInput(key, 0, millis(date) / 1000)
    private fun groups(today: String, vararg items: MemoryInput) =
        buildMemoryGroups(items.toList(), LocalDate.parse(today), zone)

    @Test fun exactOneThreeMonthAndYearAllAppearWithRecentRecaps() {
        val result = groups("2026-12-23",
            captured("year", "2025-12-23"), captured("one", "2026-11-23"),
            captured("three", "2026-09-23"), captured("recent", "2026-12-10"))
        assertEquals(setOf(MemoryKind.YearAgo, MemoryKind.MonthAgo, MemoryKind.ThreeMonthsAgo,
            MemoryKind.ThisMonth, MemoryKind.LastMonth), result.map { it.kind }.toSet())
        assertEquals(listOf("year"), result.first { it.kind == MemoryKind.YearAgo }.members.map { it.key })
        assertEquals(MemoryMatch.Exact, result.first { it.kind == MemoryKind.MonthAgo }.match)
        assertEquals(setOf("year", "one", "three", "recent"), memoryPlaybackKeys(result).toSet())
        assertEquals(4, memoryPlaybackKeys(result).size)
    }

    @Test fun importedDatesNeverPretendToBeDatesTaken() {
        val result = groups("2026-12-23", added("past", "2025-12-23"), added("recent", "2026-12-22"))
        val past = result.first { it.kind == MemoryKind.YearAgo }
        assertEquals(0, past.capturedCount)
        assertEquals(1, past.addedCount)
        assertEquals(MemoryDateBasis.Added, past.members.single().basis)
    }

    @Test fun captureDateWinsEvenWhenImportDateIsMoreRecent() {
        val result = groups("2026-12-23", MemoryInput("old", millis("2025-12-23"), millis("2026-12-22")/1000))
        assertEquals(listOf(MemoryKind.YearAgo), result.map { it.kind })
    }

    @Test fun leapDayIsNeverAnExactMarchFirstMemory() {
        val result = groups("2025-03-01", captured("leap", "2024-02-29"))
        assertEquals(MemoryMatch.Nearby, result.first { it.kind == MemoryKind.YearAgo }.match)
        val nonLeap = groups("2024-02-29", captured("feb28", "2023-02-28"))
        assertEquals(MemoryMatch.Nearby, nonLeap.first { it.kind == MemoryKind.YearAgo }.match)
    }

    @Test fun newYearWindowUsesActualAdjacentDatesNotOppositeEndOfYear() {
        val result = groups("2026-01-01", captured("near", "2024-12-31"), captured("almostNow", "2025-12-31"))
        val oneYear = result.first { it.kind == MemoryKind.YearAgo && it.anchor.year == 2025 }
        assertEquals(listOf("near"), oneYear.members.map { it.key })
    }

    @Test fun hiddenGroupKeyStableIfNearbyBecomesExact() {
        val near = groups("2026-12-23", captured("near", "2025-12-22")).first()
        val exact = groups("2026-12-23", captured("exact", "2025-12-23")).first()
        assertEquals(near.visibilityKey, exact.visibilityKey)
        assertFalse(near.key == exact.key)
    }

    @Test fun missingInvalidFutureAndDuplicateDatesDoNotCreateFakeMemories() {
        val result = groups("2026-12-23", MemoryInput("bad", 0, Long.MAX_VALUE),
            captured("future", "2027-01-01"), captured("valid", "2026-12-01"),
            captured("valid", "2026-12-01"))
        assertEquals(listOf("valid"), memoryPlaybackKeys(result))
        assertTrue(groups("2026-12-23", MemoryInput("unknown", 0, 0)).isEmpty())
    }

    @Test fun namedPlacesRequireMatchingManualLabelsAndRealDateClusters() {
        val result = groups("2026-12-23",
            captured("a", "2026-12-01").copy(placeLabel = "Jogja"),
            captured("b", "2026-12-02").copy(placeLabel = " jogja "),
            captured("c", "2026-12-03").copy(placeLabel = "JOGJA"),
            captured("different", "2026-12-02").copy(placeLabel = "Jakarta"),
            captured("unknown", "2026-12-02"),
            captured("later", "2026-12-20").copy(placeLabel = "Jogja"))
        val place = result.single { it.kind == MemoryKind.Place }
        assertEquals("Jogja", place.placeLabel)
        assertEquals(listOf("a", "b", "c"), place.members.map { it.key })
        assertFalse(place.visibilityKey.contains("Jogja", true))
    }

    @Test fun separateVisitsToSameNamedPlaceStaySeparate() {
        val result = groups("2026-12-23",
            *listOf("01", "02", "03", "18", "19", "20").map { day ->
                captured(day, "2026-12-$day").copy(placeLabel = "Kota")
            }.toTypedArray())
        val groups = result.filter { it.kind == MemoryKind.Place }
        assertEquals(2, groups.size)
        assertEquals(2, groups.map { it.visibilityKey }.distinct().size)
        assertTrue(groups.all { it.members.size == 3 })
    }

    @Test fun addedDatesNeverBecomeCapturedDateStories() {
        val result = groups("2026-12-23",
            *listOf("10", "11", "12", "13").map { day ->
                added(day, "2026-12-$day").copy(placeLabel = "Kota")
            }.toTypedArray())
        assertFalse(result.any { it.kind == MemoryKind.DateStory })
        val place = result.single { it.kind == MemoryKind.Place }
        assertEquals(4, place.addedCount)
        assertEquals(0, place.capturedCount)
    }

    @Test fun recentDateStoryContainsCapturedDaysWithoutInferringPlace() {
        val result = groups("2026-12-23",
            captured("a", "2026-12-21"), captured("b", "2026-12-22"),
            captured("c", "2026-12-22"), captured("d", "2026-12-23"))
        val story = result.single { it.kind == MemoryKind.DateStory }
        assertEquals(4, story.members.size)
        assertEquals(null, story.placeLabel)
    }

    @Test fun privacyExclusionsRemoveMatchingMembersFromEveryGroupAndPlayback() {
        val inputs = listOf(
            captured("date", "2026-12-20"),
            captured("place", "2026-12-21").copy(placeLabel = "JOGJA"),
            captured("tag", "2026-12-22").copy(tags = setOf("Private")),
            captured("visible", "2026-12-23"),
        )
        val excluded = memoryExclusions(setOf(
            "date:2026-12-20/2026-12-20",
            "place:${memoryLabelKey("jogja")}",
            "tag:${memoryLabelKey("private")}",
            "date:invalid/range",
        ))
        val result = buildMemoryGroups(inputs, LocalDate.parse("2026-12-23"), zone, excluded)
        assertEquals(listOf("visible"), memoryPlaybackKeys(result))
    }
}
