package com.limaraya.raya.data

/**
 * Preserve insertion/LRU order of a private cache without ever growing the
 * merged working map beyond the persisted row limit. Updates move keys to tail.
 */
internal fun <K, V> mergeBoundedCacheRows(
    previous: Map<K, V>,
    updates: Map<K, V>,
    limit: Int,
): Map<K, V> {
    require(limit > 0)
    val merged = LinkedHashMap<K, V>(minOf(limit, maxOf(previous.size, updates.size)))
    fun insert(key: K, value: V) {
        merged.remove(key)
        if (merged.size >= limit) {
            val eldest = merged.keys.iterator()
            eldest.next()
            eldest.remove()
        }
        merged[key] = value
    }
    previous.forEach(::insert)
    updates.forEach(::insert)
    return merged
}
