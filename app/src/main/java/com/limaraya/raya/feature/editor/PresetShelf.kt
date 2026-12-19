package com.limaraya.raya.feature.editor

internal const val RECENT_PRESET_LIMIT = 24

/** Uses stable preset IDs. Catalog codes and localized labels are only presentation. */
internal data class PresetShelf(
    val favorites: List<String> = emptyList(),
    val recent: List<String> = emptyList(),
) {
    fun toggleFavorite(id: String, known: (String) -> Boolean): PresetShelf {
        if (!known(id)) return this
        return copy(favorites = if (id in favorites) favorites - id else listOf(id) + favorites)
    }

    fun select(id: String?, known: (String) -> Boolean): PresetShelf {
        if (id == null || !known(id)) return this
        return copy(recent = (listOf(id) + (recent - id)).take(RECENT_PRESET_LIMIT))
    }

    fun normalize(known: (String) -> Boolean) = PresetShelf(
        favorites.filter(known).distinct(),
        recent.filter(known).distinct().take(RECENT_PRESET_LIMIT),
    )
}
