package com.limaraya.raya.data

import kotlinx.coroutines.runBlocking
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

    @Test
    fun partialFailureDoesNotStopTheBatch() = runBlocking {
        val inputs = listOf("a", "b", "a", "c", "d")
        val stages = mutableListOf<Int>()
        val attempted = mutableListOf<String>()
        val summary = runToneBatch(inputs, { false }, { stages += it.processed }) {
            attempted += it
            when (it) {
                "b" -> ToneFailure.Unavailable
                "d" -> ToneFailure.Save
                else -> null
            }
        }
        assertEquals(listOf("a", "b", "c", "d"), attempted)
        assertEquals(listOf(0, 1, 2, 3, 4), stages)
        assertEquals(2, summary.saved)
        assertEquals(mapOf(ToneFailure.Unavailable to 1, ToneFailure.Save to 1), summary.failed)
        assertEquals(0, summary.remaining)
    }

    @Test
    fun stopSkipsUnstartedPhotosAndKeepsCompletedCopies() = runBlocking {
        var stop = false
        val summary = runToneBatch((1..50).toList(), { stop }, { stop = it.processed >= 3 }) {
            null
        }
        assertEquals(TONE_BATCH_LIMIT, summary.total)
        assertEquals(3, summary.saved)
        assertEquals(TONE_BATCH_LIMIT - 3, summary.remaining)
    }
}
