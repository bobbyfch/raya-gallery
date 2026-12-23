package com.limaraya.raya.feature.memories

internal const val MEMORY_FILM_MAX_PHOTOS = 12
internal const val MEMORY_FILM_MIN_PHOTOS = 2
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

internal fun memoryFilmDurationMs(photoCount: Int, secondsPerPhoto: Int): Long? =
    if (photoCount in MEMORY_FILM_MIN_PHOTOS..MEMORY_FILM_MAX_PHOTOS &&
        secondsPerPhoto in MEMORY_FILM_SECONDS) photoCount * secondsPerPhoto * 1000L else null

/** Dimensions of a photo fitted completely within a frame, not cropped. */
internal fun memoryFilmFit(width: Int, height: Int, aspect: MemoryFilmAspect): Pair<Int, Int>? {
    if (width <= 0 || height <= 0) return null
    val scale = minOf(aspect.width.toDouble() / width, aspect.height.toDouble() / height)
    return ((width * scale + .5).toInt().coerceIn(1, aspect.width)) to
        ((height * scale + .5).toInt().coerceIn(1, aspect.height))
}
