package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.FilmFilters
import com.limaraya.raya.data.smartLookCandidates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetCatalogTest {
    @Test
    fun browseAndSuggestionsUseTheSameCuratedAnalogSet() {
        val actual = filtersForShelf(PRESET_ALL, PresetShelf(), emptyList()).map { it.id }
        assertEquals(FilmFilters.activeAnalogIds, actual)
        assertEquals(135, actual.size)
        assertEquals(actual.size, actual.toSet().size)
        assertTrue("Fujifilm" in presetBrowseFamilies)
        assertFalse("Available Light" in presetBrowseFamilies)
        assertTrue(actual.size < FilmFilters.all.size)
        assertEquals(actual, smartLookCandidates().map { it.filterId })
    }

    @Test
    fun libraryCreditIsNotUsedAsAPresetName() {
        val fl06 = checkNotNull(FilmFilters.byId("camera100-fl-06"))
        assertEquals(null, presetReferenceLabel(fl06))
        assertEquals(listOf(fl06), searchPresetCatalog("FL-06") { it })
        assertTrue(searchPresetCatalog("RawTherapee") { it }.isEmpty())
        val velvia = checkNotNull(FilmFilters.byId("camera100-fl-03"))
        // Nama stok jadi nama utama; baris referensi tidak mengulangnya.
        assertEquals("Fujifilm Velvia 50", presetDisplayName(velvia))
        assertEquals(null, presetReferenceLabel(velvia))
        assertTrue(velvia in searchPresetCatalog("fuji velvia 50") { it })
    }

    @Test
    fun displayNamesNeverExposeInternalCodes() {
        // FL-01 sejenis: kode identitas internal, label pengguna nama stok/look.
        val portra = checkNotNull(FilmFilters.byId("camera100-fl-01"))
        assertEquals("Kodak Portra 400", presetDisplayName(portra))
        assertEquals(null, presetReferenceLabel(portra))
        val fl06 = checkNotNull(FilmFilters.byId("camera100-fl-06"))
        assertEquals("Film Lab", presetDisplayName(fl06))
        val studio = searchPresetCatalog("ST-03") { it }.single()
        assertEquals("Studio 3", presetDisplayName(studio))
        // Every visible preset shows a name, never its bare code.
        for (filter in filtersForShelf(PRESET_ALL, PresetShelf(), emptyList()) +
            filtersForShelf(PRESET_CITIES, PresetShelf(), emptyList()) +
            filtersForShelf(PRESET_CINEMA, PresetShelf(), emptyList())) {
            assertFalse(presetDisplayName(filter) == FilmFilters.displayCode(filter.id))
            assertFalse(presetReferenceLabel(filter) == presetDisplayName(filter))
        }
        // Code search still works for older favorites/drafts.
        assertEquals(listOf(portra), searchPresetCatalog("FL-01") { it })
    }

    @Test
    fun studioSeriesAreDirectlyReachableAndWongKarWaiIsSearchable() {
        val shelf = PresetShelf()
        val cities = filtersForShelf(PRESET_CITIES, shelf, emptyList())
        val cinema = filtersForShelf(PRESET_CINEMA, shelf, emptyList())
        assertEquals(17, cities.size)
        assertEquals(10, cinema.size)
        assertTrue(cities.none { it in cinema })
        assertEquals(listOf(PRESET_FILM, PRESET_CAMERAS, PRESET_CITIES, PRESET_CINEMA, PRESET_STUDIO), presetBrowserCategories)
        val hk = searchPresetCatalog("Wong Kar Wai") { it }.map { FilmFilters.displayCode(it.id) }
        assertEquals(setOf("HKG-01", "HKG-02"), hk.toSet())
        assertEquals(listOf("HKG-02"), searchPresetCatalog("Fallen Angels") { it }.map { FilmFilters.displayCode(it.id) })
        assertEquals(PRESET_CITIES, presetCategoryForSelection(cities.first().id))
        assertEquals(PRESET_CINEMA, presetCategoryForSelection(cinema.first().id))
    }

    @Test
    fun visibleCategoriesPartitionTheCatalogAndKeepSavedRoutes() {
        val shelf = PresetShelf()
        val grouped = presetBrowserCategories.associateWith { filtersForShelf(it, shelf, emptyList()) }
        assertEquals(listOf(41, 56, 17, 10, 11), grouped.values.map { it.size })
        val all = grouped.values.flatten()
        assertEquals(FilmFilters.activeAnalogIds.size, all.size)
        assertEquals(FilmFilters.activeAnalogIds.toSet(), all.map { it.id }.toSet())
        assertEquals(listOf(PRESET_ALL) + presetBrowserCategories + PRESET_IMPORTED, presetBrowserGroups)
        assertEquals(PRESET_FILM, migratePresetBrowserGroup("shelf:Originals"))
        assertEquals(PRESET_CAMERAS, migratePresetBrowserGroup("shelf:RetroDigital"))
        assertEquals(PRESET_CAMERAS, migratePresetBrowserGroup("shelf:Flagship"))
        assertEquals(PRESET_STUDIO, migratePresetBrowserGroup("shelf:Studio"))
        assertEquals(PRESET_STUDIO, presetCategoryForSelection("camera100-fl-06"))
        assertEquals(PRESET_FILM, presetCategoryForSelection("camera100-fl-01"))
        assertTrue(searchPresetCatalog("Fujifilm") { it }.isNotEmpty())
        assertEquals(all.size, all.map { FilmFilters.displayCode(it.id) }.toSet().size)
    }

    @Test
    fun originalColorCollectionUsesTheExistingStudioRoute() {
        val studio = filtersForShelf(PRESET_STUDIO, PresetShelf(), emptyList())
        for (code in listOf("ST-03", "ST-04")) {
            val filter = searchPresetCatalog(code) { it }.single()
            assertTrue(filter in studio)
            assertEquals(PRESET_STUDIO, presetCategoryForSelection(filter.id))
            assertEquals(null, presetReferenceLabel(filter))
        }
    }

    @Test
    fun olderFavoritesAndRecentRemainAvailableButAreNotSuggested() {
        val archived = "siang-jujur"
        val active = FilmFilters.activeAnalogIds.first()
        val shelf = PresetShelf(favorites = listOf(archived), recent = listOf(archived, active))
        assertEquals(listOf(archived), filtersForShelf(PRESET_FAVORITES, shelf, emptyList()).map { it.id })
        assertEquals(listOf(archived, active), filtersForShelf(PRESET_RECENT, shelf, emptyList()).map { it.id })
        assertEquals(listOf(active),
            filtersForShelf(PRESET_SUGGESTED, shelf, listOf(archived, active, active)).map { it.id })
        val exactCode = FilmFilters.displayCode(archived)
        assertEquals(listOf(archived), searchPresetCatalog(exactCode) { it }.map { it.id })
        assertTrue(searchPresetCatalog("Available Light") { it }.isEmpty())
        assertEquals(PRESET_ALL, normalizedPresetFamily("archive"))
    }

    @Test
    fun canonicalBrandShelvesKeepCodesAndExistingPinKeys() {
        val shelf = PresetShelf()
        val fujifilm = filtersForShelf("Fuji-inspired", shelf, emptyList())
        assertEquals(fujifilm, filtersForShelf("Fujiyama", shelf, emptyList()))
        assertEquals(fujifilm.size, fujifilm.distinctBy { it.id }.size)
        assertTrue(fujifilm.any { FilmFilters.displayCode(it.id).startsWith("JF") })
        assertTrue(fujifilm.any { FilmFilters.displayCode(it.id).startsWith("FJ") })
        assertFalse("Kodok" in presetBrowseFamilies)
        assertEquals("Leica", normalizedPresetFamily("Leica reference"))
        assertEquals(listOf("JL-M9"), filtersForShelf("Leica", shelf, emptyList()).map { FilmFilters.displayCode(it.id) })
        assertEquals("LK-LC", FilmFilters.displayCode("leika-cinema"))
        assertEquals(4, filtersForShelf("Ricoh GR reference", shelf, emptyList()).size)
    }

    @Test
    fun categoriesPartitionTheNewCatalogWithoutDuplicates() {
        val shelves = presetCategories.map { filtersForShelf(it, PresetShelf(), emptyList()) }
        assertEquals(listOf(6, 36, 42, 14, 37), shelves.map { it.size })
        assertEquals(135, shelves.flatten().distinctBy { it.id }.size)
        assertEquals(135, shelves.flatten().map { it.recipe }.toSet().size)
    }

    @Test
    fun eachVisibleBrandHasAUsefulShelfAndSearchPrefersExactCode() {
        presetBrowseFamilies.forEach { family ->
            val presets = filtersForShelf(family, PresetShelf(), emptyList())
            assertTrue(presets.isNotEmpty())
            val first = presets.first()
            val code = FilmFilters.displayCode(first.id)
            assertEquals(listOf(first.id), searchPresetCatalog(code.lowercase()) { it }.map { it.id })
        }
        assertTrue(searchPresetCatalog("localized brand") {
            if (it == "Leica") "Localized Brand" else it
        }.any { it.id == "camera100-jl-m9" })
        assertTrue(searchPresetCatalog("###") { it }.isEmpty())
    }
}
