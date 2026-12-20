package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test

class CameraCatalogTest {
    @Test fun allNewLooksWriteVisibleControlsAndCanReturnToNeutral() {
        val colors = listOf(16f, 84f, 161f, 227f)
        for (look in RayaCameraCatalog.editorLooks) {
            val adj = lookPreviewAdjustments(look)
            assertTrue(look.id, !adj.colorGrade.isIdentity || FilmStockLuts.has(look.id))
            assertTrue(look.id, adj.contrast != 0f || adj.saturation != 0f || adj.exposure != 0f)
            assertTrue((adj.grainOverride ?: -1f) in 0f..1f)
            val neutral = lookPreviewAdjustments(look, 0f)
            assertTrue(neutral.colorGrade.isIdentity)
            assertEquals(0f, effectiveFilmGrain(neutral))
            val matrix = colorMatrixFor(neutral)
            for (x in colors) assertArrayEquals(floatArrayOf(x,x,x), applyColorMatrix(matrix,x,x,x), 0f)
        }
    }

    @Test fun strengthPreservesUserEdits() {
        val look = checkNotNull(RayaCameraCatalog.byId("camera100-cs-80"))
        val full = lookPreviewAdjustments(look)
        val custom = full.copy(brightness = .11f, warmth = full.warmth + .07f,
            grain = 0f, grainOverride = 0f, timestamp = true,
            colorGrade = full.colorGrade.copy(red = GradeCurve(listOf(CurvePoint(128, 140)))))
        val half = retuneLook(custom, .5f)
        val base = lookPreviewAdjustments(look, .5f)
        assertEquals(.11f, half.brightness)
        assertEquals(base.warmth + .07f, half.warmth, 0.0001f)
        assertEquals(.5f, half.filterIntensity)
        assertEquals(0f, effectiveFilmGrain(half))
        assertTrue(half.timestamp)
        assertEquals(custom.colorGrade.red, half.colorGrade.red)
        assertEquals(base.colorGrade.master, half.colorGrade.master)
    }
}
