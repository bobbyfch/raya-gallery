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

/** Cache ordered grouping for the current immutable source only. One collector
 * owns the cache; scope-only changes must not allocate a new list for every
 * album. Identity is intentional: an equal-but-new source may represent a
 * different provider/permission revision. Failed/cancelled builds never replace
 * the prior entry. */
internal class SourceGroupingCache<T, K>(private val keyOf: (T) -> K) {
    private var source: List<T>? = null
    private var groups: Map<K, List<T>> = emptyMap()

    fun groupsFor(items: List<T>, checkCancelled: () -> Unit = {}): Map<K, List<T>> {
        checkCancelled()
        if (source === items) return groups
        val next = LinkedHashMap<K, MutableList<T>>()
        var index = 0
        for (item in items) {
            if ((index++ and 255) == 0) checkCancelled()
            next.getOrPut(keyOf(item)) { ArrayList() }.add(item)
        }
        checkCancelled()
        source = items
        groups = next
        return groups
    }
}

/** Reuse unchanged row instances. In-place metadata changes keep the common
 * ordered fast path O(n) with no per-row hash map; a reorder builds the index
 * only when necessary. Cancellation never publishes a partially merged list. */
internal fun <T, K> mergeGalleryRows(
    old: List<T>,
    fresh: List<T>,
    keyOf: (T) -> K,
    checkCancelled: () -> Unit = {},
): List<T> {
    checkCancelled()
    if (old === fresh || old.isEmpty()) return fresh
    if (fresh.isEmpty()) return fresh
    if (old.size == fresh.size) {
        var updated: ArrayList<T>? = null
        var aligned = true
        for (index in fresh.indices) {
            if ((index and 255) == 0) checkCancelled()
            val before = old[index]
            val after = fresh[index]
            if (keyOf(before) != keyOf(after)) {
                aligned = false
                break
            }
            if (before != after) {
                val result = updated ?: ArrayList(old).also { updated = it }
                result[index] = after
            }
        }
        if (aligned) {
            checkCancelled()
            return updated ?: old
        }
    }
    val byKey = HashMap<K, T>(old.size)
    for ((index, row) in old.withIndex()) {
        if ((index and 255) == 0) checkCancelled()
        byKey[keyOf(row)] = row
    }
    val result = ArrayList<T>(fresh.size)
    for ((index, row) in fresh.withIndex()) {
        if ((index and 255) == 0) checkCancelled()
        val before = byKey[keyOf(row)]
        result.add(if (before != null && before == row) before else row)
    }
    checkCancelled()
    return result
}
