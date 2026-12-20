package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartLookTest {
    private fun rgb(r: Int, g: Int, b: Int) = r.shl(16) or g.shl(8) or b
    private fun solid(r: Int, g: Int, b: Int) = IntArray(48) { rgb(r, g, b) }
    private fun offset(id: String, r: Float, g: Float, b: Float, family: String = id) =
        SmartLookCandidate(id, family, floatArrayOf(
            1f, 0f, 0f, 0f, r,
            0f, 1f, 0f, 0f, g,
            0f, 0f, 1f, 0f, b,
            0f, 0f, 0f, 1f, 0f,
        ))

    @Test fun darkSamplePrefersAVisibleLiftInsteadOfCrushingShadows() {
        val sample = IntArray(60) { rgb(20 + it, 20 + it, 20 + it) }
        val result = recommendSmartLooks(sample, listOf(
            offset("darken", -14f, -14f, -14f),
            offset("neutral", 0f, 0f, 0f),
            offset("lift", 18f, 18f, 18f),
        ))
        assertEquals("lift", result.first().filterId)
        assertEquals(SmartLookReason.OpenShadows, result.first().reason)
    }

    @Test fun penalizesNewChannelClippingAndPrefersLittleCastOnGray() {
        val result = recommendSmartLooks(solid(132, 132, 132), listOf(
            offset("green-clips", 0f, 150f, 0f),
            offset("green-cast", 0f, 32f, 0f),
            offset("soft", 14f, 14f, 14f),
        ))
        assertEquals("soft", result.first().filterId)
        assertFalse(result.any { it.filterId == "green-clips" })
    }

    @Test fun suggestsMeasuredWarmthCorrectionWithoutClassifyingSubject() {
        val result = recommendSmartLooks(solid(148, 105, 70), listOf(
            offset("cool-neutral", -18f, 0f, 20f),
            offset("extra-warm", 10f, 0f, -12f),
        ))
        assertEquals("cool-neutral", result.first().filterId)
        assertEquals(SmartLookReason.BalanceWarmth, result.first().reason)
    }

    @Test fun diversifiesNearlyIdenticalCandidatesAndHandlesMalformedInput() {
        val candidates = listOf(
            offset("soft-one", 13f, 13f, 13f, family = "Neutral"),
            offset("soft-two", 14f, 14f, 14f, family = "Neutral"),
            offset("cool-look", -10f, 9f, 21f, family = "Color"),
            SmartLookCandidate("malformed", "Bad", FloatArray(20) { Float.NaN }),
        )
        val sample = IntArray(4_000) { rgb(145, 115, 111) }
        val first = recommendSmartLooks(sample, candidates, limit = 2)
        val repeated = recommendSmartLooks(sample, candidates.asReversed(), limit = 2)
        assertEquals(first, repeated)
        assertEquals(2, first.size)
        assertTrue(first.any { it.filterId == "cool-look" })
        assertTrue(recommendSmartLooks(intArrayOf(), candidates).isEmpty())
        assertTrue(recommendSmartLooks(sample, candidates, limit = 0).isEmpty())
    }

    @Test fun catalogCandidatesUseOnlyTheCurrentCatalogAndOriginals() {
        val candidates = smartLookCandidates()
        assertEquals(RayaCameraCatalog.editorIds, candidates.map { it.filterId })
        assertEquals(133, candidates.map { it.filterId }.distinct().size)
        assertTrue(candidates.all { it.grade != null || FilmStockLuts.has(it.filterId) })
        val sample = IntArray(128) { i -> rgb(75 + i, 64 + i, 42 + i) }
        val suggestions = recommendSmartLooks(sample)
        assertEquals(3, suggestions.size)
        assertTrue(suggestions.all { FilmFilters.byId(it.filterId) != null && it.strength in 0f..1f })
    }
    @Test fun colorImagesKeepAColorOptionFirstAndAtMostOneMonochrome() {
        val sample = IntArray(128) { i -> rgb(98 + i, 60 + i, 40 + i) }
        val matrix = colorMatrixFor(EditAdjustments())
        val candidates = listOf(
            SmartLookCandidate("a-mono", "Mono", matrix, monochrome = true),
            SmartLookCandidate("b-mono", "Mono", matrix, monochrome = true),
            SmartLookCandidate("c-mono", "Mono", matrix, monochrome = true),
            SmartLookCandidate("d-color", "Color 1", matrix),
            SmartLookCandidate("e-color", "Color 2", matrix, stock = identityFilmStockTestLut(), naturalOriginal = true),
        )
        val chosen = recommendSmartLooks(sample, candidates)
        assertEquals(3, chosen.size)
        assertEquals("e-color", chosen.first().filterId)
        assertEquals(1, chosen.count { it.filterId.endsWith("-mono") })
    }

}
