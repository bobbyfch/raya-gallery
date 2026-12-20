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
        assertTrue(actual.size in 25..55)
        assertEquals(actual.size, actual.toSet().size)
        assertFalse("Everyday" in presetBrowseFamilies)
        assertFalse("Available Light" in presetBrowseFamilies)
        assertTrue(actual.size < FilmFilters.all.size)
        assertEquals(actual, smartLookCandidates().map { it.filterId })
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
        assertTrue(searchPresetCatalog("Everyday") { it }.isEmpty())
        assertEquals(PRESET_ALL, normalizedPresetFamily("archive"))
    }

    @Test
    fun canonicalBrandShelvesKeepCodesAndExistingPinKeys() {
        val shelf = PresetShelf()
        val fujifilm = filtersForShelf("Fuji-inspired", shelf, emptyList())
        assertEquals(fujifilm, filtersForShelf("Fujiyama", shelf, emptyList()))
        assertEquals(fujifilm.size, fujifilm.distinctBy { it.id }.size)
        assertTrue(fujifilm.any { FilmFilters.displayCode(it.id).startsWith("FC") })
        assertTrue(fujifilm.any { FilmFilters.displayCode(it.id).startsWith("FJ") })
        assertFalse("Kodok" in presetBrowseFamilies)
        assertFalse("Limaraya" in presetBrowseFamilies)
        assertEquals("Leika", normalizedPresetFamily("Leica reference"))
        val leica = filtersForShelf("Leika", shelf, emptyList())
        assertEquals(listOf("LC01", "LC02", "LC03", "LC04"), leica.map { FilmFilters.displayCode(it.id) })
        assertEquals("LK01", FilmFilters.displayCode("leika-cinema"))
        assertEquals(listOf("GR01", "GR02"),
            filtersForShelf("Ricoh GR reference", shelf, emptyList()).map { FilmFilters.displayCode(it.id) })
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
            if (it == "Leika") "Localized Brand" else it
        }.any { it.id == "lc-chrome" })
        assertTrue(searchPresetCatalog("###") { it }.isEmpty())
    }
}
