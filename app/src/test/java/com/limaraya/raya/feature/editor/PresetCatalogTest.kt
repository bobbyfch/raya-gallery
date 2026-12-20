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
        assertEquals(106, actual.size)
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
        assertEquals("Fujifilm Velvia 50", presetReferenceLabel(velvia))
        assertTrue(velvia in searchPresetCatalog("fuji velvia 50") { it })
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
        assertEquals(listOf(6, 36, 42, 14, 8), shelves.map { it.size })
        assertEquals(106, shelves.flatten().distinctBy { it.id }.size)
        assertEquals(106, shelves.flatten().map { it.recipe }.toSet().size)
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
