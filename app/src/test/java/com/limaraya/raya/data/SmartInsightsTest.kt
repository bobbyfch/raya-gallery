package com.limaraya.raya.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartInsightsTest {

    @Test fun dHashAndSharpness() {
        val flat = IntArray(72) { 128 }
        assertEquals(0L, differenceHash(flat))
        val gradient = IntArray(72) { 255 - (it % 9) * 20 }
        assertEquals(-1L, differenceHash(gradient))
        val sharp = IntArray(32 * 32) { if ((it % 32 + it / 32) % 2 == 0) 0 else 255 }
        val soft = IntArray(32 * 32) { 128 }
        assertTrue(laplacianVariance(sharp, 32, 32) > laplacianVariance(soft, 32, 32))
        assertEquals(0f, laplacianVariance(soft, 32, 32), 0.01f)
    }

    @Test fun paletteClassifiesDominantColors() {
        assertEquals(PhotoColor.Blue, classifyColor(0xFF2040C8.toInt()))
        assertEquals(PhotoColor.Red, classifyColor(0xFFC82020.toInt()))
        assertEquals(PhotoColor.White, classifyColor(0xFFF8F8F8.toInt()))
        assertEquals(PhotoColor.Black, classifyColor(0xFF050505.toInt()))
        val pixels = IntArray(100) { if (it < 70) 0xFF2040C8.toInt() else 0xFFF8F8F8.toInt() }
        val mask = dominantColorMask(pixels)
        assertTrue(mask and (1 shl PhotoColor.Blue.ordinal) != 0)
        assertTrue(mask and (1 shl PhotoColor.White.ordinal) != 0)
    }

    @Test fun cacheRoundTrip() {
        val rows = mapOf("a".repeat(64) to SmartInsight(
            dHash = 42L, sharpness = 12.5f, colorMask = 3,
            exactHash = "b".repeat(64), camera = "Pixel 9", hasLocation = true, hdr = false,
        ))
        val bytes = ByteArrayOutputStream().also { out ->
            DataOutputStream(out).use { SmartInsightsCache.write(it, rows) }
        }.toByteArray()
        val decoded = SmartInsightsCache.read(DataInputStream(ByteArrayInputStream(bytes)))
        assertEquals(rows, decoded)
    }

    @Test fun smartQueryTokens() {
        val parsed = parseQuery("color:biru camera:Pixel location:yes time:night hdr:yes quality:buram orientation:square ratio:square")
        assertTrue(parsed.valid)
        // 1700000000000 = 2023-11-14 22:13 UTC; night depends on zone, so only
        // assert the non-time facets here and night separately via hour helper.
        assertEquals(setOf(PhotoColor.Blue), parsed.colors)
        assertEquals("Pixel", parsed.camera)
        assertEquals(true, parsed.hasLocation)
        assertEquals(true, parsed.hdr)
        assertTrue(parsed.blurry)
        assertFalse(parseQuery("color:chartreuse").valid)
        assertFalse(parseQuery("location:maybe").valid)
        assertTrue(isNightHour(23)); assertTrue(isNightHour(3)); assertFalse(isNightHour(12))
        assertEquals("pano", aspectKind(3000, 1000))
        assertEquals("portrait", aspectKind(1000, 1500))
        assertTrue(parseQuery("duration:long").longVideo)
        assertFalse(parseQuery("duration:short").valid)
    }
}
