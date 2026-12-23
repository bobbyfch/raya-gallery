package com.limaraya.raya.data

import java.time.MonthDay
import java.util.Base64
import java.util.UUID

internal const val MAX_RAYA_DAYS = 32

/** A personal recurring calendar date; no message lock, media copy, or reminder. */
internal data class RayaDay(val id: String, val title: String, val date: MonthDay) {
    fun isValid(): Boolean = runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false) &&
        title.isNotBlank() && title == title.trim() && title.length <= 64 && title.none(Char::isISOControl)
}

internal fun newRayaDay(title: String, date: MonthDay): RayaDay? =
    RayaDay(UUID.randomUUID().toString(), title.trim(), date).takeIf(RayaDay::isValid)

internal fun encodeRayaDay(day: RayaDay): String {
    require(day.isValid())
    return "${day.id}|${day.date}|${Base64.getUrlEncoder().withoutPadding().encodeToString(day.title.toByteArray(Charsets.UTF_8))}"
}

internal fun decodeRayaDays(values: Set<String>): List<RayaDay>? = runCatching {
    require(values.size <= MAX_RAYA_DAYS)
    values.map { raw ->
        val parts = raw.split('|')
        require(parts.size == 3 && raw.length <= 512)
        RayaDay(parts[0], Base64.getUrlDecoder().decode(parts[2]).toString(Charsets.UTF_8),
            MonthDay.parse(parts[1])).also { require(it.isValid()) }
    }.also { require(it.distinctBy(RayaDay::id).size == it.size) }
        .sortedWith(compareBy<RayaDay> { it.date }.thenBy { it.title }.thenBy { it.id })
}.getOrNull()
