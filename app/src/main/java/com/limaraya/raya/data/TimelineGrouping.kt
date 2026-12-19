package com.limaraya.raya.data

import java.time.Instant
import java.time.ZoneId

enum class TimelineGrouping {
    Day, Month, Year, None;

    fun bucket(timeMs: Long, zone: ZoneId): Long {
        val date = Instant.ofEpochMilli(timeMs).atZone(zone).toLocalDate()
        return when (this) {
            Day -> date.toEpochDay()
            Month -> date.year.toLong() * 12 + date.monthValue
            Year -> date.year.toLong()
            None -> 0
        }
    }
}

/** Preserve density preference while using the wider window for more tiles. */
fun adaptiveGridColumns(preferred: Int, widthDp: Int): Int {
    val extra = when {
        widthDp >= 1200 -> 5
        widthDp >= 840 -> 4
        widthDp >= 600 -> 2
        else -> 0
    }
    val cap = if (widthDp in 1..359) 5 else 10
    return (preferred.coerceIn(2, 6) + extra).coerceAtMost(cap)
}
