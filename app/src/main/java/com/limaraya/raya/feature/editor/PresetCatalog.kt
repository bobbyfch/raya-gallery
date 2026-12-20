package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.FilmFilter
import com.limaraya.raya.data.FilmFilters
import com.limaraya.raya.data.CameraShelf
import com.limaraya.raya.data.RayaCameraCatalog

internal const val PRESET_ALL = "all"
internal const val PRESET_SUGGESTED = "for-photo"
internal const val PRESET_FAVORITES = "favorites"
internal const val PRESET_RECENT = "recent"

private val featuredCatalog get() = RayaCameraCatalog.editorLooks

internal val presetCategories = (listOf(CameraShelf.Originals) + CameraShelf.entries.filterNot { it == CameraShelf.Originals }).map { "shelf:" + it.name }
private fun catalogCategory(id: String): String? = RayaCameraCatalog.shelf(id)?.let { "shelf:" + it.name }

// These are display shelves only. Source families and preset codes keep their stable identity.
private val familyAliases = mapOf(
    "Fujiyama" to "Fujifilm", "Fuji-inspired" to "Fujifilm",
    "Kodok" to "Kodak", "Kodak-inspired" to "Kodak",
    "iPhone-inspired" to "iPhone", "Leika" to "Leica", "Leica reference" to "Leica",
    "Ricoh GR reference" to "Ricoh GR", "Limaraya Editions" to "Studio",
    "Canon-inspired" to "Canon", "Nikon-inspired" to "Nikon", "Sony-inspired" to "Sony",
    "Panasonic-inspired" to "Lumix", "OM-inspired" to "Olympus",
    "Pentax-inspired" to "Pentax", "Sigma-inspired" to "Sigma",
    "Agpa" to "Agfa", "Ilpord" to "Ilford", "Sinestill" to "CineStill", "Polaris" to "Polaroid",
)

internal fun canonicalPresetFamily(family: String): String = familyAliases[family] ?: family

internal val presetBrowseFamilies = featuredCatalog.map { canonicalPresetFamily(it.family) }.distinct().filterNot { it == "Film Lab" }

internal fun normalizedPresetFamily(id: String): String = when (id) {
    PRESET_ALL, PRESET_SUGGESTED, PRESET_FAVORITES, PRESET_RECENT -> id
    else -> canonicalPresetFamily(id).takeIf { it in presetBrowseFamilies || it in presetCategories } ?: PRESET_ALL
}

internal fun filtersForShelf(
    family: String,
    shelf: PresetShelf,
    suggestedIds: List<String>,
): List<FilmFilter> = when (val current = normalizedPresetFamily(family)) {
    PRESET_ALL -> featuredCatalog
    PRESET_SUGGESTED -> suggestedIds.distinct().filter { it in FilmFilters.activeAnalogIds }.mapNotNull(FilmFilters::byId)
    PRESET_FAVORITES -> shelf.favorites.mapNotNull(FilmFilters::byId)
    PRESET_RECENT -> shelf.recent.mapNotNull(FilmFilters::byId)
    else -> featuredCatalog.filter { it.family == current || catalogCategory(it.id) == current }
}

internal fun searchPresetCatalog(query: String, familyLabel: (String) -> String): List<FilmFilter> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()
    fun compact(text: String) = text.filter(Char::isLetterOrDigit)
    val codeNeedle = compact(needle)
    // Exact historical codes still reopen older favorites/drafts, but never flood general search.
    if (codeNeedle.isNotEmpty()) {
        FilmFilters.all.firstOrNull {
            compact(FilmFilters.displayCode(it.id)).equals(codeNeedle, ignoreCase = true)
        }?.let { return listOf(it) }
    }
    return featuredCatalog.mapNotNull { filter ->
        val code = FilmFilters.displayCode(filter.id)
        val rank = when {
            codeNeedle.isNotEmpty() && compact(code).equals(codeNeedle, ignoreCase = true) -> 0
            filter.name.startsWith(needle, ignoreCase = true) -> 1
            code.contains(needle, ignoreCase = true) || filter.name.contains(needle, ignoreCase = true) -> 2
            filter.family.contains(needle, ignoreCase = true) ||
                familyLabel(canonicalPresetFamily(filter.family)).contains(needle, ignoreCase = true) ||
                catalogCategory(filter.id)?.let { familyLabel(it).contains(needle, ignoreCase = true) } == true -> 3
            else -> return@mapNotNull null
        }
        rank to filter
    }.sortedBy { it.first }.map { it.second }
}
