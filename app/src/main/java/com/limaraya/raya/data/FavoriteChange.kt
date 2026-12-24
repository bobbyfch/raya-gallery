package com.limaraya.raya.data

/** A reversible app-local membership edit. No media files are modified. */
internal data class FavoriteChange(val added: Set<String>, val removed: Set<String>) {
    val count: Int get() = added.size + removed.size
    fun undo(current: Set<String>): Set<String> =
        if (!current.containsAll(added) || removed.any(current::contains)) current
        else (current - added) + removed

    companion object {
        fun between(before: Set<String>, after: Set<String>, keys: Set<String>): FavoriteChange =
            FavoriteChange(keys.filterTo(HashSet()) { it !in before && it in after },
                keys.filterTo(HashSet()) { it in before && it !in after })
    }
}
