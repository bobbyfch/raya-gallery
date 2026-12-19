package com.limaraya.raya.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FilmGrainTest {
    @Test fun grainTileIsDeterministicAndMonochrome() {
        val tile = FilmGrain.tilePixels(2)
        assertEquals(FilmGrain.TILE_EDGE * FilmGrain.TILE_EDGE, tile.size)
        assertArrayEquals(tile, FilmGrain.tilePixels(2))
        assertTrue(tile.all {
            val rgb = it and 0x00FFFFFF
            (rgb == 0 || rgb == 0x00FFFFFF) && (it ushr 24) <= 86
        })
        val whiteShare = tile.count { (it and 0x00FFFFFF) == 0x00FFFFFF }.toFloat() / tile.size
        assertTrue(whiteShare in 0.49f..0.51f)
        assertTrue(FilmGrain.tilePixels(0).sumOf { it ushr 24 } < FilmGrain.tilePixels(4).sumOf { it ushr 24 })
    }

    @Test fun grainSizingMatchesPreviewAndExportCrop() {
        assertEquals(FilmGrain.cellSize(480f, 0.5f) * 4f, FilmGrain.cellSize(1920f, 0.5f), 0.0001f)
        assertTrue(FilmGrain.cellSize(480f, 1f) > FilmGrain.cellSize(480f, 0f))
        assertEquals(FilmGrain.cellSize(480f, 0.5f), FilmGrain.cellSize(480f, Float.NaN), 0f)
        assertEquals(0, FilmGrain.opacity(-1f))
        assertEquals(0, FilmGrain.opacity(Float.NaN))
        assertEquals(128, FilmGrain.opacity(0.5f))
        assertEquals(255, FilmGrain.opacity(2f))
        assertEquals(2, FilmGrain.roughnessTier(Float.NaN))
    }

    @Test fun highlightProxyBlursRealLightNotGlobalTint() {
        assertEquals(0, highlightMask(0xFFFFFFFF.toInt().ushr(8)))
        assertEquals(0, highlightMask(0xFFFF0000.toInt()))
        assertEquals(255, highlightMask(0xFFFFFFFF.toInt()))
        val source = IntArray(49).apply { this[24] = 255 }
        val result = IntArray(49)
        blurHighlightMask(source, IntArray(49), result, 7, 7, 1)
        assertEquals(0, result[0])
        assertEquals(result[17], result[31])
        assertEquals(result[23], result[25])
        assertTrue(result[24] in 25..32)
        assertEquals(9, result.count { it > 0 })
    }

    @Test fun overridesCanDisablePresetGrainAndDefaultsKeepPresetLook() {
        val preset = FilmFilters.all.first { it.grain > 0.1f }
        val adj = EditAdjustments(filterId = preset.id, filterIntensity = 0.5f)
        assertEquals(preset.grain * 0.5f, effectiveFilmGrain(adj), 0.0001f)
        assertEquals(0f, effectiveFilmGrain(adj.copy(grainOverride = 0f)), 0f)
        assertEquals(0.5f, effectiveFilmGrain(adj.copy(grainOverride = 0.5f)), 0f)
        assertEquals(1f, effectiveFilmGrain(adj.copy(grainOverride = 1f)), 0f)
        assertEquals(preset.grain * 0.5f, effectiveFilmGrain(adj.copy(grainOverride = Float.NaN)), 0.0001f)
    }

    @Test fun tonalEndpointsAndChannelGainsAreIndependent() {
        fun gray(a: EditAdjustments, value: Float) = applyColorMatrix(colorMatrixFor(a), value, value, value)
        assertEquals(0f, gray(EditAdjustments(whites = 1f), 0f).first(), 0.001f)
        assertEquals(255f, gray(EditAdjustments(blacks = 1f), 255f).first(), 0.001f)
        assertTrue(gray(EditAdjustments(whites = -1f), 220f).first() < 220f)
        assertTrue(gray(EditAdjustments(blacks = 1f), 20f).first() > 20f)
        assertEquals(0f, gray(EditAdjustments(exposure = 1f), 0f).first(), 0f)
        assertTrue(gray(EditAdjustments(brightness = 1f), 0f).first() > 0f)
        val small = gray(EditAdjustments(exposure = 0.05f), 90f).first()
        val mid = gray(EditAdjustments(exposure = 0.5f), 90f).first()
        val max = gray(EditAdjustments(exposure = 1f), 90f).first()
        assertTrue(small in 90.001f..92f)
        assertTrue(small < mid && mid < max && max < 255f)
        assertArrayEquals(floatArrayOf(125f, 100f, 75f), gray(EditAdjustments(redBalance = 1f, blueBalance = -1f), 100f), 0.001f)
        assertArrayEquals(colorMatrixFor(EditAdjustments()), colorMatrixFor(EditAdjustments(exposure = Float.NaN)), 0f)
    }
}
