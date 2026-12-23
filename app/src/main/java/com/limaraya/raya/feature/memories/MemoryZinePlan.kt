package com.limaraya.raya.feature.memories

internal const val MEMORY_ZINE_MAX_PAGES = 8
internal val MEMORY_ZINE_DENSITIES = listOf(1, 2, 4)

/** Explicitly sample only when the selected capacity is smaller than the source group.
 * Keep the supplied order, including both endpoints, and never repeat an image. */
internal fun <T> memoryZinePages(rows: List<T>, density: Int, maxPages: Int): List<List<T>> {
    if (density !in MEMORY_ZINE_DENSITIES || maxPages !in 2..MEMORY_ZINE_MAX_PAGES || rows.size <= density) {
        return emptyList()
    }
    val capacity = density * maxPages
    val sampled = if (rows.size <= capacity) rows else List(capacity) { index ->
        rows[(index.toLong() * (rows.size - 1) / (capacity - 1)).toInt()]
    }
    return sampled.chunked(density)
}
