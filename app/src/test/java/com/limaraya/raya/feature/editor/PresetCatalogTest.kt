package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.FilmFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetCatalogTest {
    @Test
    fun catalogIncludesEveryPresetExactlyOnceWithoutRecommendations() {
        val actual = filtersForShelf(PRESET_ALL, PresetShelf(), emptyList()).map { it.id }
        assertFalse(actual.isEmpty())
        assertEquals(FilmFilters.all.map { it.id }.toSet(), actual.toSet())
        assertEquals(actual.size, actual.toSet().size)
        assertEquals(FilmFilters.curatedIds.first { FilmFilters.byId(it) != null }, actual.first())
    }

    @Test
    fun shelvesStayIndependentAndOldUnknownSelectionReturnsToCatalog() {
        val ids = FilmFilters.all.take(3).map { it.id }
        val shelf = PresetShelf(favorites = listOf(ids[0]), recent = listOf(ids[1]))
        assertEquals(listOf(ids[0]), filtersForShelf(PRESET_FAVORITES, shelf, ids).map { it.id })
        assertEquals(listOf(ids[1]), filtersForShelf(PRESET_RECENT, shelf, ids).map { it.id })
        assertEquals(listOf(ids[2]),
            filtersForShelf(PRESET_SUGGESTED, shelf, listOf("not-in-catalog", ids[2], ids[2])).map { it.id })
        assertTrue(filtersForShelf(PRESET_SUGGESTED, shelf, emptyList()).isEmpty())
        assertEquals(PRESET_ALL, normalizedPresetFamily("archive"))
    }

    @Test
    fun aliasesMergeWithoutChangingPublicCodesOrSavedShelves() {
        val shelf = PresetShelf()
        val fujifilm = filtersForShelf("Fuji-inspired", shelf, emptyList())
        assertEquals(fujifilm, filtersForShelf("Fujiyama", shelf, emptyList()))
        assertEquals(fujifilm.size, fujifilm.distinctBy { it.id }.size)
        assertTrue(fujifilm.any { FilmFilters.displayCode(it.id).startsWith("FC") })
        assertTrue(fujifilm.any { FilmFilters.displayCode(it.id).startsWith("FJ") })
        assertFalse("Kodok" in presetBrowseFamilies)
        assertFalse("Limaraya" in presetBrowseFamilies)
    }

    @Test
    fun everyBrandOrStyleHasItsOwnShelfAndSearchPrefersExactCode() {
        presetBrowseFamilies.forEach { family ->
            val presets = filtersForShelf(family, PresetShelf(), emptyList())
            assertTrue(presets.containsAll(FilmFilters.byFamily(family)))
            assertTrue(presets.isNotEmpty())
            val first = presets.first()
            val code = FilmFilters.displayCode(first.id)
            val compactCode = code.filter(Char::isLetterOrDigit).lowercase()
            val found = searchPresetCatalog(compactCode) { it }
            assertTrue(found.isNotEmpty())
            assertEquals(compactCode, FilmFilters.displayCode(found.first().id).filter(Char::isLetterOrDigit).lowercase())
        }
        val first = FilmFilters.all.first()
        assertTrue(searchPresetCatalog("localized brand") {
            if (it == first.family) "Localized Brand" else it
        }.any { it.id == first.id })
        assertTrue(searchPresetCatalog("###") { it }.isEmpty())
    }
}
