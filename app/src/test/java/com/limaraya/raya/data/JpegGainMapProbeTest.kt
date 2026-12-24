package com.limaraya.raya.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JpegGainMapProbeTest {
    private fun segment(marker: Int, body: ByteArray): ByteArray =
        byteArrayOf(0xff.toByte(), marker.toByte(), ((body.size + 2) shr 8).toByte(), (body.size + 2).toByte()) + body

    private val soi = byteArrayOf(0xff.toByte(), 0xd8.toByte())
    private val frame = segment(0xc0, ByteArray(9))
    private val scan = segment(0xda, ByteArray(6))
    private fun jpeg(vararg app: ByteArray) = soi + app.fold(ByteArray(0)) { a, b -> a + b } + frame + scan
    private fun probe(bytes: ByteArray, budget: Int = 512 * 1024) =
        jpegMayContainGainMap(bytes.inputStream(), budget)

    @Test fun ordinaryJpegAvoidsSecondDecode() {
        assertFalse(probe(jpeg(segment(0xe0, "JFIF\u0000".encodeToByteArray()),
            segment(0xe1, "Exif\u0000\u0000".encodeToByteArray()),
            segment(0xe2, "ICC_PROFILE\u0000".encodeToByteArray()))))
    }
    @Test fun potentialGainMapsAndUnknownMarkersStillReachDecoder() {
        assertTrue(probe(jpeg(segment(0xe2, "MPF\u0000".encodeToByteArray()))))
        assertTrue(probe(jpeg(segment(0xe1, "http://ns.adobe.com/xap/1.0/\u0000".encodeToByteArray()))))
        assertTrue(probe(jpeg(segment(0xeb, ByteArray(12)))))
    }
    @Test fun incompleteAndOverBudgetAlwaysFallBack() {
        val ordinary = jpeg()
        assertTrue(probe(ordinary.copyOf(ordinary.size - 1)))
        assertTrue(probe(ordinary, 8))
        assertTrue(probe(soi + scan))
    }
}
