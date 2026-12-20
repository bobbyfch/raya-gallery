package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test

internal fun identityFilmStockTestLut(): FilmStockLut = FilmStockLut(ByteArray(17 * 17 * 17 * 3) { i ->
    val k = i / 3
    val component = when (i % 3) { 0 -> k % 17; 1 -> k / 17 % 17; else -> k / (17 * 17) }
    ((component * 255 + 8) / 16).toByte()
})

class FilmStockLutTest {
    @Test fun cubeOrderingIntensityAndAlpha() {
        val identity = identityFilmStockTestLut()
        val p = 0x7f4a9fd1
        val same = identity.applyArgb(p, 1f)
        for (s in listOf(0, 8, 16)) {
            val expected = p ushr s and 255
            assertTrue(kotlin.math.abs((same ushr s and 255) - expected) <= 1)
        }
        assertEquals(p ushr 24, same ushr 24)
        assertEquals(p, identity.applyArgb(p, 0f))
        assertEquals(0x00123456, identity.applyArgb(0x00123456, 1f))
        val output = FilmStockLut(ByteArray(17 * 17 * 17 * 3) { if (it % 3 == 0) 255.toByte() else 0 })
        assertEquals(0x7fff0000, output.applyArgb(p, 1f))
        assertEquals(p, output.applyArgb(p, Float.NaN))
        val pixels = intArrayOf(p, p)
        output.applyRow(pixels, 1, 1f)
        assertArrayEquals(intArrayOf(0x7fff0000, p), pixels)
    }

    @Test fun sixStableCodesAndLegacyOriginalsAreSeparate() {
        assertEquals((1..6).map { "FL-0$it" }, RayaCameraCatalog.originalLooks.map { FilmFilters.displayCode(it.id) })
        assertTrue(RayaCameraCatalog.originalLooks.all { FilmStockLuts.has(it.id) })
        assertNotNull(FilmFilters.byId("camera100-ry-jb"))
        assertFalse("camera100-ry-jb" in FilmFilters.activeAnalogIds)
        assertThrows(IllegalArgumentException::class.java) { FilmStockLut(ByteArray(4)) }
    }
    @Test fun shippedTablesAreDistinctAndNonlinear() {
        val dir = sequenceOf(java.io.File("src/main/assets/film-stock"), java.io.File("app/src/main/assets/film-stock"))
            .first { it.isDirectory }
        val pixels = listOf(0xff283842.toInt(), 0xffbe886a.toInt(), 0xff446b31.toInt(), 0xff9abed5.toInt())
        val hashes = (1..6).map { n ->
            val lut = FilmStockLut(dir.resolve("fl-0$n.rgb").readBytes())
            val graded = pixels.map { lut.applyArgb(it, 1f) }
            assertNotEquals(pixels, graded)
            graded
        }
        assertEquals(6, hashes.distinct().size)
    }

}
