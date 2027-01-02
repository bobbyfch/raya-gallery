package com.limaraya.raya.data

import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Regression suite for the Info-sheet crash class (2 Jan 2027 audit):
 * opening Info runs metadata parsing over untrusted file bytes in a
 * LaunchedEffect. Every stage must degrade to "unknown", never throw,
 * and never hang on crafted headers.
 */
class InfoCrashRegressionTest {

    @Test fun parseStageIsolatesFailuresButNotCancellation() {
        assertEquals(3, parseStage { 3 })
        assertNull(parseStage<Int> { throw IllegalStateException("boom") })
        assertNull(parseStage<Int> { throw StackOverflowError() })
        try {
            parseStage<Int> { throw CancellationException() }
            fail("cancellation must propagate")
        } catch (_: CancellationException) {
            // expected
        }
    }

    @Test fun failedAiParseDoesNotBecomeNegativeBadge() {
        assertNull(infoBadgeObservation(parseStage<Result<AiDetection?>> { throw IllegalStateException("malformed") }, "IMG_123.jpg"))
        assertEquals(BadgeFlags(false), infoBadgeObservation(Result.success(null), "IMG_123.jpg"))
        assertEquals(BadgeFlags(true), infoBadgeObservation(Result.success(AiDetection(AiSource.Generic, "AI", "test")), "IMG_123.jpg"))
    }

    @Test fun partialObservationCannotErasePositiveEvidenceForSameRevision() {
        assertEquals(BadgeFlags(true), mergeBadgeObservation(BadgeFlags(true), BadgeFlags(false)))
        assertEquals(BadgeFlags(true), mergeBadgeObservation(BadgeFlags(false), BadgeFlags(true)))
        assertEquals(BadgeFlags(false), mergeBadgeObservation(null, BadgeFlags(false)))
    }

    @Test fun nonFiniteExifNumbersDropOnlyTheirField() {
        assertEquals("", formatShutter(Double.POSITIVE_INFINITY))
        assertEquals("", formatShutter(Double.NaN))
        assertEquals("", formatShutter(0.0))
        assertEquals("1/125 dtk", formatShutter(0.008))
        assertEquals("", trimNumber(Double.NaN))
        assertEquals("2", trimNumber(2.0))
        assertNull(parseRational("Infinity"))
        assertNull(parseRational("NaN"))
        assertNull(parseRational("1/0"))
        assertNull(parseRational("bukan angka"))
        assertEquals(50.0, parseRational("50/1")!!, 0.0)
    }

    @Test fun adversarialHeadersNeverThrowOrHang() {
        val fragments = listOf(
            "<x:Description ", "<a:b>", "\"aigc\":{", "claim_generator",
            "http://ns.adobe.com/xap/1.0/", "<x:xmpmeta", "gpslatitude",
            "c2pa.actions", "content credentials", "softwareAgent",
            "digitalSourceType", "trainedAlgorithmicMedia",
        )
        val corpus = mutableListOf<ByteArray>()
        // Repeated unclosed metadata openers: the regex-blowup shape.
        for (fragment in fragments) {
            corpus += fragment.repeat(4_000).encodeToByteArray()
            corpus += (fragment + "x".repeat(97)).repeat(2_000).encodeToByteArray()
        }
        // Seeded random binary with metadata fragments spliced in.
        val random = Random(20270102)
        repeat(64) {
            val bytes = ByteArray(128 * 1024) { random.nextInt(256).toByte() }
            repeat(24) {
                val fragment = fragments[random.nextInt(fragments.size)].encodeToByteArray()
                val at = random.nextInt(bytes.size - fragment.size)
                fragment.copyInto(bytes, at)
            }
            corpus += bytes
        }
        corpus += ByteArray(0)
        corpus += byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)

        val started = System.nanoTime()
        for (header in corpus) {
            // Exactly the stages readMediaInfo runs for the Info sheet.
            parseStage { detectAiSource(header) }
            parseStage { scanHeader(header) }
            parseStage { describeAiProvenance(listOf(header), null, null) }
            parseStage { mediaSoftwareAttribution(null, listOf(header), false) }
            parseStage { mediaSoftwareAttribution(null, listOf(header), true) }
        }
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertTrue("metadata parse corpus took ${elapsedMs}ms", elapsedMs < 30_000)
    }

    @Test fun photoVersionHistoryReadIsBoundedAndCorruptSafe() {
        assertTrue(PhotoVersions.read(null).isEmpty())
        assertTrue(PhotoVersions.read("bukan json").isEmpty())
        assertTrue(PhotoVersions.read("[]").isEmpty())
        assertTrue(PhotoVersions.read("[{\"rusak\":true}]").isEmpty())
        assertTrue(
            PhotoVersions.read("x".repeat(MAX_PHOTO_VERSION_JSON_CHARS + 1)).isEmpty(),
        )
        val edge = """{"source":{"volume":"external_primary","id":1,"added":10,"generation":0},""" +
            """"copy":{"volume":"external_primary","id":2,"added":11,"generation":0},""" +
            """"operation":"Edit","ratio":"","format":"jpg"}"""
        val many = "[" + List(MAX_PHOTO_VERSION_EDGES + 50) { edge }.joinToString(",") + "]"
        assertEquals(MAX_PHOTO_VERSION_EDGES, PhotoVersions.read(many).size)
    }
}
