package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.FilmFilter
import com.limaraya.raya.data.FilmFilters

internal const val PRESET_ALL = "all"
internal const val PRESET_SUGGESTED = "for-photo"
internal const val PRESET_FAVORITES = "favorites"
internal const val PRESET_RECENT = "recent"

private val featuredCatalog by lazy {
    // Lead with a varied shelf, but keep every preset accessible in a single scroll.
    (FilmFilters.curatedIds.mapNotNull(FilmFilters::byId) + FilmFilters.all).distinctBy { it.id }
}

// These are display shelves only. Source families and preset codes keep their stable identity.
private val familyAliases = mapOf(
    "Fujiyama" to "Fuji-inspired",
    "Kodok" to "Kodak-inspired",
    "Limaraya" to "Limaraya Editions",
)

internal fun canonicalPresetFamily(family: String): String = familyAliases[family] ?: family

internal val presetBrowseFamilies = FilmFilters.families.map(::canonicalPresetFamily).distinct()

internal val presetDeviceFamilies = FilmFilters.cameraFamilies + listOf(
    "Leika", "Agpa", "Ilpord", "Sinestill", "Polaris",
)

internal fun normalizedPresetFamily(id: String): String = when (id) {
    PRESET_ALL, PRESET_SUGGESTED, PRESET_FAVORITES, PRESET_RECENT -> id
    else -> canonicalPresetFamily(id).takeIf { it in presetBrowseFamilies } ?: PRESET_ALL
}

internal fun filtersForShelf(
    family: String,
    shelf: PresetShelf,
    suggestedIds: List<String>,
): List<FilmFilter> = when (val current = normalizedPresetFamily(family)) {
    PRESET_ALL -> featuredCatalog
    PRESET_SUGGESTED -> suggestedIds.distinct().mapNotNull(FilmFilters::byId)
    PRESET_FAVORITES -> shelf.favorites.mapNotNull(FilmFilters::byId)
    PRESET_RECENT -> shelf.recent.mapNotNull(FilmFilters::byId)
    else -> buildList {
        addAll(FilmFilters.byFamily(current))
        familyAliases.entries.filter { it.value == current }.forEach { addAll(FilmFilters.byFamily(it.key)) }
    }.distinctBy { it.id }
}

internal fun searchPresetCatalog(query: String, familyLabel: (String) -> String): List<FilmFilter> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()
    fun compact(text: String) = text.filter(Char::isLetterOrDigit)
    val codeNeedle = compact(needle)
    return FilmFilters.all.mapNotNull { filter ->
        val code = FilmFilters.displayCode(filter.id)
        val rank = when {
            codeNeedle.isNotEmpty() && compact(code).equals(codeNeedle, ignoreCase = true) -> 0
            filter.name.startsWith(needle, ignoreCase = true) -> 1
            code.contains(needle, ignoreCase = true) || filter.name.contains(needle, ignoreCase = true) -> 2
            filter.family.contains(needle, ignoreCase = true) ||
                familyLabel(canonicalPresetFamily(filter.family)).contains(needle, ignoreCase = true) -> 3
            else -> return@mapNotNull null
        }
        rank to filter
    }.sortedBy { it.first }.map { it.second }
}
