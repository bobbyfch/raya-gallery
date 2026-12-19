package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoPhotoTuneTest {
    private fun rgb(r: Int, g: Int, b: Int) = 0xff000000.toInt() or (r shl 16) or (g shl 8) or b

    @Test fun darkLowContrastPhotoGetsBoundedLiftAndNoRepeatedStacking() {
        val pixels = IntArray(512) { val y = 45 + it % 40; rgb(y, y, y) }
        val adjusted = autoPhotoTune(pixels, EditAdjustments())
        assertTrue(adjusted.exposure in 0.01f..0.32f)
        assertTrue(adjusted.contrast in 0.01f..0.13f)
        assertEquals(adjusted, autoPhotoTune(pixels, adjusted))
    }

    @Test fun transparentAndFlatPreviewsDoNotChangeEdits() {
        val initial = EditAdjustments(grain = .2f, timestamp = true)
        assertEquals(initial, autoPhotoTune(IntArray(512), initial))
        assertEquals(initial, autoPhotoTune(IntArray(512) { rgb(96, 96, 96) }, initial))
    }

    @Test fun warmNeutralsGetMildCorrectionAndManualStateIsPreserved() {
        val initial = EditAdjustments(exposure = -.12f, grain = .2f, filterId = "test", timestamp = true)
        val pixels = IntArray(512) { val y = 90 + it % 45; rgb(y + 10, y, y - 8) }
        val adjusted = autoPhotoTune(pixels, initial)
        assertTrue(adjusted.warmth in -.12f..-.01f)
        assertEquals(initial, adjusted.copy(warmth = 0f, contrast = 0f))
    }
}
