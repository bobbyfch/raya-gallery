package com.limaraya.raya.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.StringReader
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CubeLutTest {
    private val rows = "0 0 0\n1 0 0\n0 1 0\n1 1 0\n0 0 1\n1 0 1\n0 1 1\n1 1 1\n"

    @Test fun identityUsesRedFastestPreservesAlphaAndSupportsCrLfAndBom() {
        val input = "\uFEFF# Comment\r\nTITLE \"Identity #1\" # suffix\r\nLUT_3D_SIZE 2\r\n" +
            rows.replace("\n", "\r\n")
        val cube = CubeLut.read(ByteArrayInputStream(input.toByteArray()))
        assertEquals("Identity #1", cube.title)
        assertEquals(2, cube.size)
        for (argb in intArrayOf(0x55fe1000, 0x7f0000ff, 0x2200ff00, 0x3367cc10, 0xffabc121.toInt())) {
            assertEquals(argb, cube.transformArgb(argb))
        }
    }

    @Test fun strengthInterpolatesAndPreservesAlpha() {
        val cube = CubeLut.sample(2) { pixel -> pixel xor 0x00ffffff }
        assertEquals(0x33102030, cube.transformArgb(0x33102030, 0f))
        assertEquals(0x33808080, cube.transformArgb(0x33102030, 0.5f))
        assertEquals(0x33efdfcf, cube.transformArgb(0x33102030, 1f))
    }

    @Test fun clampsInputToDomainOnEachAxis() {
        val cube = CubeLut.read(StringReader(
            "DOMAIN_MIN .25 0 0\nLUT_3D_SIZE 2\nDOMAIN_MAX .75 1 1\n" + rows
        ))
        assertEquals(0x7a006040, cube.transformArgb(0x7a0a6040))
        assertEquals(0x7aff6040, cube.transformArgb(0x7afe6040))
        assertEquals(0x7a816040, cube.transformArgb(0x7a806040)) // (128/255 - .25) / .50 maps to 128.5.
    }

    @Test fun rejectsMalformedTruncatedOrUnsupportedFiles() {
        for (bad in listOf(
            "LUT_1D_SIZE 2\n",
            "LUT_3D_SIZE 2\nLUT_1D_SIZE 2\n" + rows,
            "LUT_3D_SIZE 66\n",
            "LUT_3D_SIZE 2\nLUT_3D_SIZE 2\n" + rows,
            "LUT_3D_SIZE 2\nDOMAIN_MIN 1 0 0\n" + rows,
            "LUT_3D_SIZE 2\n" + rows.replaceFirst("0 0 0", "NaN 0 0"),
            "LUT_3D_SIZE 2\n" + rows.replaceFirst("0 0 0", "1e300 0 0"),
            "LUT_3D_SIZE 2\n" + rows.replaceFirst("0 0 0", "0h 0 0"),
            "LUT_3D_SIZE 2\n" + rows.dropLast(8),
            "LUT_3D_SIZE 2\n" + rows + "0 0 0",
            "#" + "x".repeat(4096),
        )) {
            try {
                CubeLut.read(StringReader(bad))
                fail("accepted malformed LUT")
            } catch (_: InvalidCubeLutException) {
                // Expected.
            }
        }
    }

    @Test fun capsByteStreamEvenWhenFilledWithValidComments() {
        val source = object : InputStream() {
            private var offset = 0
            override fun read() = if (offset++ % 2 == 0) '#'.code else '\n'.code
        }
        try {
            CubeLut.read(source)
            fail("accepted unbounded stream")
        } catch (e: InvalidCubeLutException) {
            assertTrue(e.message.orEmpty().contains("exceeds"))
        }
    }

    @Test fun roundTripIsInteroperableAndLocaleIndependent() {
        val old = Locale.getDefault()
        try {
            Locale.setDefault(Locale.FRANCE)
            val cube = CubeLut.sample(2, "Red-blue") { i ->
                val r = i ushr 16 and 255
                val b = i and 255
                (i and 0xff00ff00.toInt()) or (b shl 16) or r
            }
            val bytes = ByteArrayOutputStream().also { cube.writeTo(it) }.toByteArray()
            val encoded = bytes.toString(Charsets.UTF_8)
            assertTrue(encoded.contains("TITLE \"Red-blue\"\nLUT_3D_SIZE 2\n"))
            assertTrue(encoded.contains("0.0 0.0 0.0\n0.0 0.0 1.0\n"))
            val rebuilt = CubeLut.read(bytes.inputStream())
            assertEquals(0x336b387a, rebuilt.transformArgb(0x337a386b))
        } finally {
            Locale.setDefault(old)
        }
    }
}
