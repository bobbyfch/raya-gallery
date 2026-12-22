package com.limaraya.raya.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

internal const val MAX_BATCH_FILE_ITEMS = 100
internal const val MAX_BATCH_COPY_BYTES = 4L * 1024 * 1024 * 1024

internal fun numberedCopyName(prefix: String, original: String, ordinal: Int): String? {
    val stem = prefix.trim()
    if (stem.isEmpty() || stem.length > 64 || stem.startsWith('.') || ordinal !in 1..MAX_BATCH_FILE_ITEMS ||
        stem.any { it.isISOControl() || it in "/\\:\"*?<>|" }) return null
    val ext = original.substringAfterLast('.', "")
    if (!Regex("[A-Za-z0-9]{1,12}").matches(ext) || !original.contains('.')) return null
    return "$stem-${String.format(Locale.ROOT, "%03d", ordinal)}.$ext"
}

internal fun batchDateValue(input: String, zone: ZoneId = ZoneId.systemDefault()): Long? =
    runCatching {
        if (!Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}").matches(input.trim())) return null
        val date = LocalDate.parse(input.trim())
        if (date.year !in 1970..2099) return null
        // A date-only operation is explicit: local noon, never silently preserve ambiguous times.
        date.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
    }.getOrNull()

internal fun batchFileConflictKey(volume: String, path: String, name: String): String =
    listOf(volume, path.trimEnd('/'), name).joinToString("\u0000") { it.lowercase(Locale.ROOT) }
