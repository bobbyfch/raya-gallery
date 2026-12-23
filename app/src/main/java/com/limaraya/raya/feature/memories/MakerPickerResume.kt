package com.limaraya.raya.feature.memories

/** Only ephemeral editing choices, never a rendered preview or an audio file. */
internal data class MakerDraft(val target: Int = 15, val fill: Boolean = true, val noteKey: String? = null)

/** Rehydrate only an exact visible, unmodified source group; no partial restore. */
internal fun <T> exactMakerSources(expected: List<T>, available: Sequence<T>, key: (T) -> String): List<T>? {
    if (expected.isEmpty() || expected.mapTo(hashSetOf(), key).size != expected.size) return null
    val keys = expected.mapTo(hashSetOf(), key)
    val byKey = HashMap<String, T>(keys.size)
    available.forEach { item ->
        val itemKey = key(item)
        if (itemKey in keys) {
            if (byKey.containsKey(itemKey)) return null
            byKey[itemKey] = item
        }
    }
    return expected.mapNotNull { row -> byKey[key(row)]?.takeIf { it == row } }
        .takeIf { it.size == expected.size }
}

/** A late callback/validation cannot restore an expired, cancelled or newer request. */
internal fun makerPickerCanRestore(request: Long, current: Long?, sameOrigin: Boolean, scopeReady: Boolean): Boolean =
    request == current && sameOrigin && scopeReady
