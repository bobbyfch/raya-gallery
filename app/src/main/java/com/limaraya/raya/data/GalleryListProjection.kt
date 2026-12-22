package com.limaraya.raya.data

/**
 * Keep the authoritative immutable snapshot when every row qualifies. The
 * ordinary unfiltered timeline should not allocate a second list of N rows.
 */
internal inline fun <T> filterRetainingSource(source: List<T>, keep: (T) -> Boolean): List<T> {
    var result: ArrayList<T>? = null
    var index = 0
    for (row in source) {
        if (keep(row)) {
            result?.add(row)
        } else if (result == null) {
            result = ArrayList<T>(index.coerceAtLeast(16)).apply { addAll(source.subList(0, index)) }
        }
        index++
    }
    return result ?: source
}

internal enum class GalleryRowGroup { Primary, Secondary, Excluded }

/** Ordered partition, with no primary-list copy when every row is primary. */
internal inline fun <T> partitionRetainingSource(
    source: List<T>,
    classify: (T) -> GalleryRowGroup,
): Pair<List<T>, List<T>> {
    var primary: ArrayList<T>? = null
    var secondary: ArrayList<T>? = null
    var index = 0
    for (row in source) {
        val group = classify(row)
        if (group == GalleryRowGroup.Primary) {
            primary?.add(row)
        } else {
            if (primary == null) {
                primary = ArrayList<T>(index.coerceAtLeast(16)).apply { addAll(source.subList(0, index)) }
            }
            if (group == GalleryRowGroup.Secondary) {
                val target = secondary ?: ArrayList<T>().also { secondary = it }
                target.add(row)
            }
        }
        index++
    }
    return (primary ?: source) to (secondary ?: emptyList())
}
