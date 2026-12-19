package com.limaraya.raya.feature.editor

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorWhiteBalanceTest {
    private val baseline = floatArrayOf(
        1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f,
    )
    private val warm = baseline.copyOf().apply { this[4] = 40f; this[14] = -40f }
    private val tint = baseline.copyOf().apply { this[9] = -40f }

    @Test fun invertsAsymmetricReferencePatch() {
        val sample = IntArray(9) { 0xff8c8278.toInt() }
        val result = editorWhiteBalance(sample, baseline, warm, tint)!!
        assertTrue(abs(result.warmth + .25f) < .0001f)
        assertTrue(abs(result.tint) < .0001f)
    }

    @Test fun neutralReferenceDoesNotInventATint() {
        assertEquals(EditorWhiteBalance(0f, 0f), editorWhiteBalance(IntArray(9) { 0xff777777.toInt() }, baseline, warm, tint))
    }

    @Test fun clippedTransparentAndSingularReferencesAreRejected() {
        listOf(0xff000000.toInt(), 0xffffffff.toInt(), 0x00777777).forEach {
            assertNull(editorWhiteBalance(IntArray(9) { _ -> it }, baseline, warm, tint))
        }
        assertNull(editorWhiteBalance(IntArray(9) { 0xff777777.toInt() }, baseline, warm, warm))
    }
}
