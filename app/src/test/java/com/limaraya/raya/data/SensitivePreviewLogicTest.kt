package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SensitivePreviewLogicTest {
    private fun blank() = Array(SensitivePreviewLogic.outputs) { FloatArray(SensitivePreviewLogic.anchors) }

    @Test fun exposedClassesAreRecognized() {
        for (label in listOf(3, 4, 5, 6, 14)) {
            val rows = blank()
            rows[2][12] = 25f
            rows[3][12] = 20f
            rows[label + 4][12] = 0.91f
            assertEquals(true, SensitivePreviewLogic.detect(rows))
        }
    }

    @Test fun ignoresCoveredAndNonWinningClassScores() {
        val rows = blank()
        rows[2][3] = 40f
        rows[3][3] = 40f
        rows[4][3] = 0.8f
        rows[7][3] = 0.59f
        assertEquals(false, SensitivePreviewLogic.detect(rows))
    }

    @Test fun ignoresInvalidTinyAnchorAndRejectsMalformedTensor() {
        val rows = blank()
        rows[7][2] = 0.9f
        rows[2][2] = 1f
        rows[3][2] = 1f
        assertEquals(false, SensitivePreviewLogic.detect(rows))
        rows[7][2] = Float.NaN
        assertNull(SensitivePreviewLogic.detect(rows))
        assertNull(SensitivePreviewLogic.detect(arrayOf(floatArrayOf(1f))))
    }

    @Test fun acceptsModelSymbolicDimensionsButRejectsMismatchedFixedChannels() {
        assertEquals(true, SensitivePreviewLogic.acceptsShape(longArrayOf(-1, 3, -1, -1), longArrayOf(1, 3, 320, 320)))
        assertEquals(true, SensitivePreviewLogic.acceptsShape(longArrayOf(-1, 22, -1), longArrayOf(1, 22, 2100)))
        assertEquals(false, SensitivePreviewLogic.acceptsShape(longArrayOf(-1, 18, -1), longArrayOf(1, 22, 2100)))
    }

    @Test fun boundedVideoSamplesStayInsideDurationAndNeverDuplicate() {
        assertEquals(emptyList<Long>(), SensitivePreviewLogic.videoSampleUs(0))
        assertEquals(3, SensitivePreviewLogic.videoSampleUs(1000).size)
        assertEquals(5, SensitivePreviewLogic.videoSampleUs(5000).size)
        val times = SensitivePreviewLogic.videoSampleUs(2_000_000)
        assertEquals(7, times.size)
        assertEquals(times, times.distinct().sorted())
        assertEquals(true, times.all { it in 0L until 2_000_000_000L })
        assertEquals(true, SensitivePreviewLogic.videoSampleUs(Long.MAX_VALUE).all { it >= 0 })
    }
}
