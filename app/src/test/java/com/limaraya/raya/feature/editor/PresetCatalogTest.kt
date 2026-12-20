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
        assertTrue(actual.size in 155..185)
        assertEquals(actual.size, actual.toSet().size)
        assertTrue("Everyday" in presetBrowseFamilies)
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
        assertTrue(searchPresetCatalog("Available Light") { it }.isEmpty())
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
        assertEquals(listOf("LC-CH", "LC-CL", "LC-CO", "LC-SE"), leica.map { FilmFilters.displayCode(it.id) })
        assertEquals("LK-LC", FilmFilters.displayCode("leika-cinema"))
        assertEquals(listOf("GR-PO", "GR-NE"),
            filtersForShelf("Ricoh GR reference", shelf, emptyList()).map { FilmFilters.displayCode(it.id) })
    }

    @Test
    fun cameraLabBrandShelvesArePureAndNotTwins() {
        val expected = mapOf(
            "Canon-inspired" to 8, "Nikon-inspired" to 8, "Sony-inspired" to 8,
            "Panasonic-inspired" to 8, "OM-inspired" to 8, "Pentax-inspired" to 6,
            "Sigma-inspired" to 6, "App Camera" to 10,
        )
        val wave = mutableListOf<com.limaraya.raya.data.FilmFilter>()
        expected.forEach { (family, count) ->
            val presets = filtersForShelf(family, PresetShelf(), emptyList())
            assertEquals(family, count, presets.size)
            assertTrue(presets.all { it.family == family })
            wave += presets
        }
        assertEquals(62, wave.size)
        // Fingerprint gate: no two wave looks may be near-twins across matrix,
        // grain, vignette and fade.
        for (i in wave.indices) for (j in i + 1 until wave.size) {
            val a = wave[i]; val b = wave[j]
            var distance = 0.0
            for (k in a.matrix.indices) {
                val d = (a.matrix[k] - b.matrix[k]).toDouble()
                distance += d * d
            }
            distance += (a.grain - b.grain).toDouble().let { it * it }
            distance += (a.vignette - b.vignette).toDouble().let { it * it }
            distance += (a.fade - b.fade).toDouble().let { it * it }
            assertTrue("${a.id} vs ${b.id} distance=$distance", distance > 0.004)
        }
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
