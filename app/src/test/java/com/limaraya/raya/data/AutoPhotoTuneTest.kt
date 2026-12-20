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
        val initial = EditAdjustments(exposure = -.12f, grain = .2f, timestamp = true)
        val pixels = IntArray(512) { val y = 90 + it % 45; rgb(y + 10, y, y - 8) }
        val adjusted = autoPhotoTune(pixels, initial)
        assertTrue(adjusted.warmth in -.12f..-.01f)
        assertEquals(initial, adjusted.copy(warmth = 0f, contrast = 0f))
    }

    @Test fun blueHourKeepsExposureAndWhiteBalanceButProtectsLights() {
        val pixels = IntArray(1000) { i ->
            val y = when (i % 100) {
                in 0..8 -> 14
                in 9..61 -> 62
                in 62..91 -> 190
                else -> 249
            }
            rgb(y, y, y)
        }
        val adjusted = autoPhotoTune(pixels, EditAdjustments())
        assertEquals(0f, adjusted.exposure, .0001f)
        assertEquals(0f, adjusted.warmth, .0001f)
        assertTrue(adjusted.highlights < 0f)
        assertTrue(adjusted.shadows in 0f..0.046f)
    }

    @Test fun gradedPhotosDoNotHaveTheirWhiteBalanceNeutralized() {
        val initial = EditAdjustments(filterId = "test", warmth = .025f, grain = .13f)
        val pixels = IntArray(512) { val y = 80 + it % 72; rgb(y + 12, y, y - 9) }
        val adjusted = autoPhotoTune(pixels, initial)
        assertEquals(initial.warmth, adjusted.warmth, .0001f)
        assertEquals(initial.tint, adjusted.tint, .0001f)
        assertEquals(initial.filterId, adjusted.filterId)
        assertEquals(initial.grain, adjusted.grain, .0001f)
    }

    @Test fun strengthInterpolatesWithoutApplyingOtherEditsOrStacking() {
        val before = EditAdjustments(exposure = .12f, grain = .5f, timestamp = true)
        val target = before.copy(shadows = .08f, highlights = -.12f, grain = .25f)
        assertEquals(before, blendAutoPhotoTune(before, target, 0f))
        assertEquals(before.copy(shadows = .04f, highlights = -.06f), blendAutoPhotoTune(before, target, .5f))
        assertEquals(target.copy(grain = before.grain), blendAutoPhotoTune(before, target, 1f))
    }
}
