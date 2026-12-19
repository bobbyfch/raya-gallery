package com.limaraya.raya.feature.editor

import android.content.Context
import com.limaraya.raya.data.FilmFilters

internal class PresetShelfStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "editor_preset_shelf",
        Context.MODE_PRIVATE,
    )

    fun load(): PresetShelf = PresetShelf(read("favorites"), read("recent")).normalize(::knowsPreset)

    fun toggleFavorite(id: String): PresetShelf {
        val shelf = load().toggleFavorite(id, ::knowsPreset)
        prefs.edit().putString("favorites", shelf.favorites.joinToString("\n")).apply()
        return shelf
    }

    fun select(id: String?): PresetShelf {
        val shelf = load()
        val updated = shelf.select(id, ::knowsPreset)
        if (shelf != updated) {
            prefs.edit().putString("recent", updated.recent.joinToString("\n")).apply()
        }
        return updated
    }

    private fun read(key: String): List<String> =
        runCatching { prefs.getString(key, null).orEmpty().lineSequence().filter(String::isNotBlank).toList() }
            .getOrDefault(emptyList())

    private fun knowsPreset(id: String): Boolean = FilmFilters.byId(id) != null
}
