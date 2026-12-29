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
    @Test fun terminalReadFailuresDoNotLoopButOldIncompleteRowsAreRetried() {
        val old = SmartInsight(unreadable = true)
        assertTrue(needsSmartScan(false, false, old))
        val tried = old.copy(visualAttempted = true, exactHashAttempted = true)
        assertFalse(needsSmartScan(false, true, tried))
        assertTrue(needsSmartScan(false, true, tried.copy(exactHashAttempted = false)))
        assertTrue(needsSmartScan(true, true, null))
        assertFalse(needsSmartScan(true, false, SmartInsight()))
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { SmartInsightsCache.write(it, mapOf("a".repeat(64) to tried)) }
        val decoded = DataInputStream(ByteArrayInputStream(bytes.toByteArray())).use(SmartInsightsCache::read)
        assertEquals(tried, decoded["a".repeat(64)])
    }

    @Test fun smartCacheRetainsMoreThanOldThirtyThousandLimit() {
        val row = SmartInsight(dHash = 5, visualAttempted = true)
        val rows = (0..30_000).associate { it.toString(16).padStart(64, '0') to row }
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { SmartInsightsCache.write(it, rows) }
        val restored = DataInputStream(ByteArrayInputStream(bytes.toByteArray())).use(SmartInsightsCache::read)
        assertEquals(rows.size, restored.size)
        assertEquals(row, restored["0".repeat(64)])
    }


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

    @Test fun similarGroupsUseAnchorsRatherThanTransitiveEdges() {
        // A~B, B~C, but A and C are not similar.
        val a = 0x100L
        val b = a xor 0b11L
        val c = b xor 0b1100L
        assertEquals(listOf(listOf("a", "b")), anchoredHashGroups(
            listOf("a" to a, "b" to b, "c" to c), 2,
        ))
    }

    @Test fun matchingHasNoArbitraryGroupCapAndChecksCancellation() {
        // All 300 distinct fingerprints have exactly two rows.
        val rows = (1..300).flatMap { listOf("a$it" to it.toLong(), "b$it" to it.toLong()) }
        val groups = anchoredHashGroups(rows, 0)
        assertEquals(300, groups.size)
        assertTrue(groups.all { it.size == 2 })
        var checks = 0
        try {
            anchoredHashGroups(rows, 6) {
                if (++checks > 20) throw java.util.concurrent.CancellationException()
            }
            org.junit.Assert.fail("Expected cancellation")
        } catch (_: java.util.concurrent.CancellationException) {
            assertTrue(checks > 20)
        }
    }

    @Test fun indexedAnchorSearchMatchesBruteForceReference() {
        val random = java.util.Random(123)
        val rows = (0 until 500).map { i ->
            // Interleave random hashes and small variations.
            i to (if (i % 3 == 0) random.nextLong() else (i / 3).toLong() shl 32 xor (i % 3).toLong())
        }
        for (radius in listOf(0, 2, 6, 8)) {
            val expected = mutableListOf<Pair<Long, MutableList<Int>>>()
            rows.forEach { (id, hash) ->
                val match = expected.withIndex().map { (idx, entry) ->
                    idx to java.lang.Long.bitCount(entry.first xor hash)
                }.filter { it.second <= radius }.minWithOrNull(
                    compareBy<Pair<Int, Int>> { it.second }.thenBy { it.first },
                )
                if (match == null) expected += hash to mutableListOf(id)
                else expected[match.first].second.add(id)
            }
            assertEquals(expected.map { it.second }.filter { it.size > 1 },
                anchoredHashGroups(rows, radius))
        }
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
        assertEquals("pixel", parsed.camera)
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
