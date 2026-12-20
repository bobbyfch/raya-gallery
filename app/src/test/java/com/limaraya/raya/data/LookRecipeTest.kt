package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LookRecipeTest {
    @Test
    fun everyLookShipsARecipe() {
        assertTrue(FilmFilters.all.all { it.recipe != null })
        assertEquals(45, AtelierLooks.ids.size)
        assertEquals(6, LegendPhoneLooks.ids.size)
        assertEquals(16, HypeLooks.ids.size)
        assertTrue(AtelierLooks.ids.all { FilmFilters.byId(it) != null && it !in FilmFilters.activeAnalogIds })
        assertTrue(LegendPhoneLooks.ids.all { FilmFilters.byId(it) != null && it !in FilmFilters.activeAnalogIds })
    }

    @Test
    fun selectingCameraLabLookWritesRecipeIntoTools() {
        val filter = FilmFilters.byId("so-fl")!!
        val adj = applyLook(EditAdjustments(border = 0.5f, timestamp = true), filter, 1f)
        assertEquals("so-fl", adj.filterId)
        assertTrue(adj.contrast != 0f)
        assertTrue(adj.saturation < 0f)
        assertFalse(adj.colorGrade.isIdentity)
        assertTrue(adj.colorGrade.bands.isNotEmpty())
        assertTrue(adj.grain > 0f)
        assertEquals(adj.grain, adj.grainOverride)
        // Decoration the look does not own survives.
        assertEquals(0.5f, adj.border)
        assertTrue(adj.timestamp)
    }

    @Test
    fun intensityScalesRecipeAndClearingResetsTools() {
        val filter = FilmFilters.byId("ca-g7x-flash")!!
        val full = applyLook(EditAdjustments(), filter, 1f)
        val half = applyLook(EditAdjustments(), filter, 0.5f)
        assertEquals(full.contrast / 2f, half.contrast, 0.001f)
        assertEquals(full.grain / 2f, half.grain, 0.001f)
        val cleared = applyLook(full, null, 1f)
        assertNull(cleared.filterId)
        assertEquals(0f, cleared.contrast)
        assertEquals(0f, cleared.grain)
        assertTrue(cleared.colorGrade.isIdentity)
    }

    @Test
    fun everyCameraLabLookHasAuthoredRecipe() {
        val lab = FilmFilters.cameraFamilies
            .filter { it in setOf("Canon-inspired", "Nikon-inspired", "Sony-inspired", "Panasonic-inspired", "OM-inspired", "Pentax-inspired", "Sigma-inspired", "App Camera") }
            .flatMap(FilmFilters::byFamily)
        assertEquals(62, lab.size)
        assertTrue(lab.all { it.recipe != null })
        assertTrue(lab.all { it.fade == 0f })
    }
}
