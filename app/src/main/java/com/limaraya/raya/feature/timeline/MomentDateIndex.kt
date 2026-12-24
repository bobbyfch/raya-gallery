package com.limaraya.raya.feature.timeline

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.TimeZone

/** One record per distinct calendar day, not per media item. */
internal data class MomentDay(
    val count: Int,
    val approximateCount: Int,
    val key: String,
    val coverIndex: Int,
    val previewIndex: Int = coverIndex,
    val previewScore: Int = 0,
)

internal class MomentDateIndex private constructor(
    private val days: Map<Long, MomentDay>,
    val months: List<YearMonth>,
    val undatedCount: Int,
) {
    operator fun get(day: LocalDate): MomentDay? = days[day.toEpochDay()]

    /** Up to three real previews on distinct days, spread over the period. */
    fun highlights(year: Int, month: YearMonth? = null): List<Int> {
        val start = (month?.atDay(1) ?: LocalDate.of(year, 1, 1)).toEpochDay()
        val end = (month?.atEndOfMonth() ?: LocalDate.of(year, 12, 31)).toEpochDay()
        val candidates = days.entries.filter { it.key in start..end }.sortedBy { it.key }
        if (candidates.isEmpty()) return emptyList()
        val primary = candidates.maxBy { it.value.previewScore }
        val remaining = candidates.filterNot { it.key == primary.key }
        val picks = arrayListOf(primary.value.previewIndex)
        val split = (start + end) / 2
        val early = remaining.filter { it.key <= split }.maxByOrNull { it.value.previewScore }
        val late = remaining.filter { it.key > split }.maxByOrNull { it.value.previewScore }
        listOfNotNull(early, late).forEach { picks.add(it.value.previewIndex) }
        if (picks.size < 3) remaining.sortedByDescending { it.value.previewScore }.forEach {
            if (picks.size < 3 && it.value.previewIndex !in picks) picks.add(it.value.previewIndex)
        }
        return picks
    }

    companion object {
        /**
         * Inputs must use Moments' authoritative visible-scope order. The first
         * item per day is the scroll anchor. Metadata-derived fallback dates
         * are counted separately; zero/invalid dates are not silently Jan 1970.
         */
        fun build(
            count: Int,
            zone: ZoneId,
            timestampAt: (Int) -> Long,
            hasCaptureDateAt: (Int) -> Boolean,
            keyAt: (Int) -> String,
            checkCancelled: () -> Unit = {},
            previewScoreAt: (Int) -> Int = { 0 },
        ): MomentDateIndex {
            require(count >= 0)
            val tz = TimeZone.getTimeZone(zone)
            val mutableDays = HashMap<Long, MutableDay>()
            var undated = 0
            for (i in 0 until count) {
                if (i % 256 == 0) checkCancelled()
                val millis = timestampAt(i)
                // Use a bounded, practical calendar range; do not overflow the sum
                // with corrupt MediaStore data. Existing sort semantics use >0.
                if (millis <= 0 || millis > MAX_TIMESTAMP) {
                    undated++
                    continue
                }
                val day = Math.floorDiv(millis + tz.getOffset(millis), MILLIS_PER_DAY)
                if (day > MAX_EPOCH_DAY) {
                    undated++
                    continue
                }
                val score = previewScoreAt(i)
                val bucket = mutableDays.getOrPut(day) { MutableDay(keyAt(i), i, previewScore = score) }
                if (score > bucket.previewScore) { bucket.previewIndex = i; bucket.previewScore = score }
                bucket.count++
                if (!hasCaptureDateAt(i)) bucket.approximate++
            }
            val months = mutableDays.keys.asSequence().map { YearMonth.from(LocalDate.ofEpochDay(it)) }
                .distinct().sortedDescending().toList()
            return MomentDateIndex(
                mutableDays.mapValues { (_, day) -> MomentDay(day.count, day.approximate, day.key, day.coverIndex, day.previewIndex, day.previewScore) },
                months,
                undated,
            )
        }

        private class MutableDay(val key: String, val coverIndex: Int, var count: Int = 0, var approximate: Int = 0,
            var previewIndex: Int = coverIndex, var previewScore: Int = 0)
        private const val MILLIS_PER_DAY = 86_400_000L
        private val MAX_EPOCH_DAY = LocalDate.of(9999, 12, 31).toEpochDay()
        private val MAX_TIMESTAMP = (MAX_EPOCH_DAY + 2) * MILLIS_PER_DAY
    }
}

/** A month layout starts on the locale's preferred weekday. No fake dates. */
internal fun monthCalendarDays(month: YearMonth, firstDayOfWeek: Int): List<List<LocalDate?>> {
    require(firstDayOfWeek in 1..7)
    val offset = Math.floorMod(month.atDay(1).dayOfWeek.value - firstDayOfWeek, 7)
    val cells = offset + month.lengthOfMonth()
    return List((cells + 6) / 7) { week ->
        List(7) { position ->
            val day = week * 7 + position - offset + 1
            if (day in 1..month.lengthOfMonth()) month.atDay(day) else null
        }
    }
}

internal fun useMomentCalendarGrid(widthDp: Float, fontScale: Float, availableHeightDp: Float = Float.POSITIVE_INFINITY): Boolean =
    widthDp >= 336f && fontScale <= 1.3f && availableHeightDp >= 440f


/** One lazy item per header, week, or occupied compact day (not one giant month). */
internal sealed interface MomentYearRow {
    data class Month(val month: YearMonth, val count: Int, val approximateCount: Int) : MomentYearRow
    data class Week(val month: YearMonth, val days: List<LocalDate?>) : MomentYearRow
    data class Day(val date: LocalDate) : MomentYearRow
}

/** Bounded to 12 months and 366 days of the requested year. No media decoding. */
internal fun momentYearRows(
    index: MomentDateIndex,
    year: Int,
    firstDayOfWeek: Int,
    calendar: Boolean,
): List<MomentYearRow> = buildList {
    for (monthNumber in 1..12) {
        val month = YearMonth.of(year, monthNumber)
        val occupied = (1..month.lengthOfMonth()).map { month.atDay(it) }.filter { index[it] != null }
        if (occupied.isEmpty()) continue
        add(MomentYearRow.Month(month, occupied.sumOf { index[it]?.count ?: 0 },
            occupied.sumOf { index[it]?.approximateCount ?: 0 }))
        if (calendar) {
            monthCalendarDays(month, firstDayOfWeek).forEach { week -> add(MomentYearRow.Week(month, week)) }
        } else {
            occupied.forEach { add(MomentYearRow.Day(it)) }
        }
    }
}
