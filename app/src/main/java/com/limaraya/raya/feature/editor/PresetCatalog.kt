package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.FilmFilter
import com.limaraya.raya.data.FilmFilters
import com.limaraya.raya.data.CameraShelf
import com.limaraya.raya.data.RayaCameraCatalog
import com.limaraya.raya.data.ImportedLuts
import com.limaraya.raya.data.StudioCinemaLooks
import com.limaraya.raya.data.StudioPresetSeries
import com.limaraya.raya.data.t

internal const val PRESET_ALL = "all"
internal const val PRESET_SUGGESTED = "for-photo"
internal const val PRESET_FAVORITES = "favorites"
internal const val PRESET_RECENT = "recent"
internal const val PRESET_IMPORTED = "imported-luts"
internal const val PRESET_CITIES = "studio-cities"
internal const val PRESET_CINEMA = "studio-cinema"
internal const val PRESET_STUDIO = "raya-studio"
internal const val PRESET_FILM = "raya-film"
internal const val PRESET_CAMERAS = "raya-cameras"
private const val LEGACY_STUDIO_SHELF = "shelf:Studio"

private val featuredCatalog get() = RayaCameraCatalog.editorLooks

internal val presetCategories = (listOf(CameraShelf.Originals) + CameraShelf.entries.filterNot { it == CameraShelf.Originals }).map { "shelf:" + it.name }
private fun catalogCategory(id: String): String? = RayaCameraCatalog.shelf(id)?.let { "shelf:" + it.name }

/** Display groups partition the active gallery; the raw catalog remains unchanged. */
internal val presetBrowserCategories = listOf(PRESET_FILM, PRESET_CAMERAS, PRESET_CITIES, PRESET_CINEMA, PRESET_STUDIO)
internal val presetBrowserGroups = listOf(PRESET_ALL) + presetBrowserCategories + PRESET_IMPORTED

internal fun presetCategoryForSelection(id: String): String = when (StudioCinemaLooks.info(id)?.series) {
    StudioPresetSeries.Cities -> PRESET_CITIES
    StudioPresetSeries.Cinema -> PRESET_CINEMA
    null -> when {
        ImportedLuts.byId(id) != null -> PRESET_IMPORTED
        FilmFilters.displayCode(id) == "FL-06" -> PRESET_STUDIO
        else -> when (RayaCameraCatalog.shelf(id)) {
            CameraShelf.Film, CameraShelf.Originals -> PRESET_FILM
            CameraShelf.RetroDigital, CameraShelf.Flagship -> PRESET_CAMERAS
            CameraShelf.Studio -> PRESET_STUDIO
            null -> PRESET_ALL
        }
    }
}

/** Map saved choices made before the display categories were flattened. */
internal fun migratePresetBrowserGroup(id: String): String = when (id) {
    "shelf:Originals", "shelf:Film" -> PRESET_FILM
    "shelf:RetroDigital", "shelf:Flagship" -> PRESET_CAMERAS
    LEGACY_STUDIO_SHELF, "Studio" -> PRESET_STUDIO
    else -> normalizedPresetFamily(id)
}

private fun studioAliases(code: String): String? = when (code) {
    "HKG-01" -> "Hong Kong Wong Kar Wai Wong Kar-wai Wongkai In the Mood for Love"
    "HKG-02" -> "Hong Kong Wong Kar Wai Wong Kar-wai Wongkai Fallen Angels"
    "TPE-01" -> "Taiwan Taipei Millennium Mambo"
    "TPE-02" -> "Taiwan Taipei Left-Handed Girl Left Handed Girl"
    "JKT-01" -> "Indonesia Jakarta Maghrib"
    "JOG-01" -> "Indonesia Yogyakarta Jogja Siti"
    "SGN-01" -> "Vietnam Saigon Ho Chi Minh Cyclo"
    "HAN-01" -> "Vietnam Hanoi The Vertical Ray of the Sun"
    "C08" -> "Shunji Iwai Otaru Love Letter"
    "C09" -> "Usmar Ismail Indonesia Tiga Dara"
    else -> null
}

private val stockReferences = mapOf(
    "FL-01" to "Kodak Portra 400",
    "FL-02" to "Fujifilm Superia 400",
    "FL-03" to "Fujifilm Velvia 50",
    "FL-04" to "Polaroid PX-70",
    "FL-05" to "Fujifilm Superia X-Tra 800",
)

/**
 * Nama preset yang dilihat pengguna. Kode internal (FL-01, ST-03, LU-01)
 * tetap identitas stabil untuk pencarian/favorit/draf, tapi tidak pernah
 * jadi label: stok film memakai nama stoknya, sisanya nama look-nya.
 */
internal fun presetDisplayName(filter: FilmFilter): String {
    val code = FilmFilters.displayCode(filter.id)
    stockReferences[code]?.let { return it }
    if (code == "FL-06") return "Film Lab"
    if (ImportedLuts.byId(filter.id) != null) {
        val ordinal = filter.name.substringAfter('-', "").toIntOrNull()
        return if (ordinal != null) t("My LUT $ordinal", "LUT Saya $ordinal")
        else t("My LUT", "LUT Saya")
    }
    if (filter.name == code) {
        // Look tanpa nama publik (mis. ST-03): keluarga + nomor urutnya.
        val ordinal = code.substringAfter('-', "").toIntOrNull()
        return if (ordinal != null) "${canonicalPresetFamily(filter.family)} $ordinal"
        else canonicalPresetFamily(filter.family)
    }
    return filter.name
}

/** User-facing source label, not a decorative preset name. */
internal fun presetReferenceLabel(filter: FilmFilter): String? {
    val candidate = when {
        ImportedLuts.byId(filter.id) != null -> "3D LUT"
        else -> StudioCinemaLooks.info(filter.id)?.notes?.takeIf { it.isNotBlank() }
            ?: run {
                val code = FilmFilters.displayCode(filter.id)
                when {
                    code == "FL-06" -> null
                    stockReferences.containsKey(code) -> stockReferences[code]
                    RayaCameraCatalog.shelf(filter.id) == CameraShelf.Studio -> null
                    filter.id.startsWith("camera100-ry-") -> "Raya"
                    RayaCameraCatalog.shelf(filter.id) != null -> filter.name
                    else -> canonicalPresetFamily(filter.family)
                }
            }
    }
    // Baris kedua tidak mengulang nama utama.
    return candidate?.takeIf { it != presetDisplayName(filter) }
}

// These are display shelves only. Source families and preset codes keep their stable identity.
private val familyAliases = mapOf(
    "Fujiyama" to "Fujifilm", "Fuji-inspired" to "Fujifilm",
    "Kodok" to "Kodak", "Kodak-inspired" to "Kodak",
    "iPhone-inspired" to "iPhone", "Leika" to "Leica", "Leica reference" to "Leica",
    "Ricoh GR reference" to "Ricoh GR", "Studio Editions" to "Studio",
    "Canon-inspired" to "Canon", "Nikon-inspired" to "Nikon", "Sony-inspired" to "Sony",
    "Panasonic-inspired" to "Lumix", "OM-inspired" to "Olympus",
    "Pentax-inspired" to "Pentax", "Sigma-inspired" to "Sigma",
    "Agpa" to "Agfa", "Ilpord" to "Ilford", "Sinestill" to "CineStill", "Polaris" to "Polaroid",
)

internal fun canonicalPresetFamily(family: String): String = familyAliases[family] ?: family

internal val presetBrowseFamilies = featuredCatalog.map { canonicalPresetFamily(it.family) }.distinct().filterNot { it == "Film Lab" }

internal fun normalizedPresetFamily(id: String): String = when (id) {
    PRESET_ALL, PRESET_SUGGESTED, PRESET_FAVORITES, PRESET_RECENT, PRESET_IMPORTED, PRESET_CITIES, PRESET_CINEMA, PRESET_STUDIO, PRESET_FILM, PRESET_CAMERAS -> id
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
    PRESET_IMPORTED -> ImportedLuts.filters.value
    PRESET_CITIES -> StudioCinemaLooks.entries.filter { it.series == StudioPresetSeries.Cities }.map { it.filter }
    PRESET_CINEMA -> StudioCinemaLooks.entries.filter { it.series == StudioPresetSeries.Cinema }.map { it.filter }
    PRESET_FILM, PRESET_CAMERAS, PRESET_STUDIO -> featuredCatalog.filter { presetCategoryForSelection(it.id) == current }
    LEGACY_STUDIO_SHELF, "Studio" -> StudioCinemaLooks.entries.map { it.filter } +
        featuredCatalog.filter { catalogCategory(it.id) == LEGACY_STUDIO_SHELF && StudioCinemaLooks.info(it.id) == null }
    else -> featuredCatalog.filter { it.family == current || catalogCategory(it.id) == current }
}

internal fun searchPresetCatalog(query: String, familyLabel: (String) -> String): List<FilmFilter> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()
    fun compact(text: String) = text.filter(Char::isLetterOrDigit)
    val codeNeedle = compact(needle)
    val words = needle.split(Regex("\\s+")).filter { it.any(Char::isLetterOrDigit) }
    // Exact historical codes still reopen older favorites/drafts, but never flood general search.
    if (codeNeedle.isNotEmpty()) {
        (ImportedLuts.filters.value + FilmFilters.all).firstOrNull {
            compact(FilmFilters.displayCode(it.id)).equals(codeNeedle, ignoreCase = true)
        }?.let { return listOf(it) }
    }
    return (featuredCatalog + ImportedLuts.filters.value).mapNotNull { filter ->
        val code = FilmFilters.displayCode(filter.id)
        val category = catalogCategory(filter.id)?.let(familyLabel).orEmpty()
        val studio = StudioCinemaLooks.info(filter.id)
        val searchText = listOfNotNull(code, filter.name, presetDisplayName(filter), filter.family, studio?.notes, studioAliases(code),
            familyLabel(canonicalPresetFamily(filter.family)), presetReferenceLabel(filter), category,
            familyLabel(presetCategoryForSelection(filter.id))).joinToString(" ")
        val rank = when {
            codeNeedle.isNotEmpty() && compact(code).equals(codeNeedle, ignoreCase = true) -> 0
            filter.name.startsWith(needle, ignoreCase = true) -> 1
            code.contains(needle, ignoreCase = true) || filter.name.contains(needle, ignoreCase = true) -> 2
            words.isNotEmpty() && words.all { searchText.contains(it, ignoreCase = true) } -> 3
            else -> return@mapNotNull null
        }
        rank to filter
    }.sortedBy { it.first }.map { it.second }
}
