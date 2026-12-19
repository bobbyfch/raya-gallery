package com.limaraya.raya.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EditorGeometryTest {
    @Test fun neutralPerspectiveKeepsOriginalQuad() {
        assertArrayEquals(
            floatArrayOf(-500f, -300f, 500f, -300f, 500f, 300f, -500f, 300f),
            editorPerspectiveQuad(1000f, 600f, 0f, 0f),
            0f,
        )
        assertFalse(hasEditorPerspective(Float.NaN, 0f))
        assertTrue(hasEditorPerspective(-0.01f, 0f))
    }

    @Test fun perspectiveCannotInvertOrCollapseEvenAtBothLimits() {
        for (w in listOf(1f, 760f, 8000f)) for (h in listOf(1f, 600f, 8192f)) {
            for (horizontal in listOf(-4f, -1f, 0f, 1f, 4f, Float.NaN)) {
                for (vertical in listOf(-4f, -1f, 0f, 1f, 4f, Float.POSITIVE_INFINITY)) {
                    val q = editorPerspectiveQuad(w, h, horizontal, vertical)
                    for (i in 0..3) {
                        val a = 2 * i
                        val b = (a + 2) % 8
                        val c = (a + 4) % 8
                        assertTrue(abs(q[a]) <= w / 2f && abs(q[a + 1]) <= h / 2f)
                        val cross = (q[b] - q[a]) * (q[c + 1] - q[b + 1]) -
                            (q[b + 1] - q[a + 1]) * (q[c] - q[b])
                        assertTrue("quad winding/area", cross > w * h * 0.50f)
                    }
                }
            }
        }
    }

    @Test fun canvasFitCentersWithoutCroppingOrUpscaling() {
        assertEquals(EditorCanvasFit(1600, 1600, 0, 200, 1600, 1200), editorCanvasFit(1600, 1200, 1f))
        assertEquals(EditorCanvasFit(1200, 1600, 0, 0, 1200, 1600), editorCanvasFit(1600, 1200, null, -1))
        assertEquals(EditorCanvasFit(1599, 1000, 299, 0, 1000, 1000), editorCanvasFit(1000, 1000, 1.599f))
        assertFalse(editorCanvasFit(640, 480, Float.NaN).padded)
    }

    @Test fun canvasFitNeverAllocatesBeyondBudget() {
        for (dims in listOf(12000 to 6000, Int.MAX_VALUE to Int.MAX_VALUE, 1 to Int.MAX_VALUE, 0 to -1)) {
            for (budget in listOf(1L, 97L, 24_000_000L)) {
                val fit = editorCanvasFit(dims.first, dims.second, 9f / 16f, maxPixels = budget)
                assertTrue(fit.width in 1..8192 && fit.height in 1..8192)
                assertTrue(fit.width.toLong() * fit.height <= budget)
                assertTrue(fit.left >= 0 && fit.top >= 0 && fit.right <= fit.width && fit.bottom <= fit.height)
            }
        }
    }
}
