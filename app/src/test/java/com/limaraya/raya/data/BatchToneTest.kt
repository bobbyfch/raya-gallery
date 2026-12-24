package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BatchToneTest {
    @Test
    fun clipboardRetainsAllToneSettings() {
        val recipe = EditAdjustments(
            brightness = 0.1f, contrast = 0.2f, saturation = 0.3f, warmth = 0.4f,
            tint = 0.5f, highlights = 0.6f, shadows = 0.7f, sharpness = 0.8f,
            vignette = 0.9f, grain = 0.3f, fade = 0.5f, filterId = "example",
            filterIntensity = 0.6f,
        )
        BatchToneClipboard.copy(recipe)
        assertEquals(recipe, BatchToneClipboard.tone.value)
    }

}
