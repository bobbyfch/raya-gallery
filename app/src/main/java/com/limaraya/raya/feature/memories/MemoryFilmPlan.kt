package com.limaraya.raya.feature.memories

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.TreeMap

internal const val MEMORY_FILM_MAX_PHOTOS = 12
internal const val MEMORY_FILM_MIN_PHOTOS = 2
internal const val MEMORY_FILM_MAX_DAYS = 31
internal const val MEMORY_FILM_DAY_SECONDS = 1
internal val MEMORY_FILM_SECONDS = listOf(2, 3, 4)

internal enum class MemoryFilmAspect(val width: Int, val height: Int, val label: String) {
    Portrait(720, 1280, "9:16"),
    Square(720, 720, "1:1"),
    Landscape(1280, 720, "16:9"),
}

internal data class MemoryFilmCandidate(
    val key: String,
    val mimeType: String,
    val contentUri: Boolean,
    val video: Boolean,
    val trashed: Boolean,
    val nonStill: Boolean,
    val capturedMs: Long = 0L,
) {
    val eligible: Boolean
        get() = key.isNotBlank() && contentUri && !video && !trashed && !nonStill &&
            mimeType.lowercase() in setOf("image/jpeg", "image/png", "image/heif", "image/heic")
}

/** A maximum of 12 unique, supported stills across the complete supplied order. */
internal fun memoryFilmSelection(candidates: List<MemoryFilmCandidate>): List<String> {
    val eligible = candidates.asSequence().filter { it.eligible }.map { it.key }.distinct().toList()
    if (eligible.size <= MEMORY_FILM_MAX_PHOTOS) return eligible
    return List(MEMORY_FILM_MAX_PHOTOS) { i ->
        // Include both ends, preserve sequence and avoid repeated elements.
        eligible[(i.toLong() * (eligible.size - 1) / (MEMORY_FILM_MAX_PHOTOS - 1)).toInt()]
    }
}

/** Latest 31 represented capture days, chronological output. Earliest captured
 * eligible photo per day, stable key tie-break. Undated/import time is not evidence.
 * Grouping uses the device's local calendar zone, not inferred GPS. */
internal fun memoryDailyFilmSelection(candidates: List<MemoryFilmCandidate>, zone: ZoneId): List<String> {
    val days = TreeMap<LocalDate, MemoryFilmCandidate>()
    candidates.asSequence().filter { it.eligible && it.capturedMs > 0L }.distinctBy { it.key }.forEach { candidate ->
        val day = Instant.ofEpochMilli(candidate.capturedMs).atZone(zone).toLocalDate()
        if (days.size == MEMORY_FILM_MAX_DAYS && day < days.firstKey()) return@forEach
        val previous = days[day]
        if (previous == null || candidate.capturedMs < previous.capturedMs ||
            (candidate.capturedMs == previous.capturedMs && candidate.key < previous.key)) {
            days[day] = candidate
        }
        if (days.size > MEMORY_FILM_MAX_DAYS) days.pollFirstEntry()
    }
    return days.values.map { it.key }
}

internal fun memoryFilmDurationMs(photoCount: Int, secondsPerPhoto: Int, daily: Boolean = false): Long? =
    if (daily) {
        if (photoCount in MEMORY_FILM_MIN_PHOTOS..MEMORY_FILM_MAX_DAYS &&
            secondsPerPhoto == MEMORY_FILM_DAY_SECONDS) photoCount * secondsPerPhoto * 1000L else null
    } else if (photoCount in MEMORY_FILM_MIN_PHOTOS..MEMORY_FILM_MAX_PHOTOS &&
        secondsPerPhoto in MEMORY_FILM_SECONDS) photoCount * secondsPerPhoto * 1000L else null

/** Dimensions of a photo fitted completely within a frame, not cropped. */
internal fun memoryFilmFit(width: Int, height: Int, aspect: MemoryFilmAspect): Pair<Int, Int>? {
    if (width <= 0 || height <= 0) return null
    val scale = minOf(aspect.width.toDouble() / width, aspect.height.toDouble() / height)
    return ((width * scale + .5).toInt().coerceIn(1, aspect.width)) to
        ((height * scale + .5).toInt().coerceIn(1, aspect.height))
}
