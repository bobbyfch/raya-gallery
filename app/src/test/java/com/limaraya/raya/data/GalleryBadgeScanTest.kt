package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class GalleryBadgeScanTest {
    @Test
    fun lightweightGpsMarkerMatchesFullHeaderScanner() {
        for (label in listOf("GPSLatitude", "gpsLONGITUDE", "GPSPosition", "exif and gps only", "plain text")) {
            val header = label.toByteArray()
            assertEquals(scanHeader(header).any { it.label == "Lokasi GPS" }, hasGpsHeaderMarker(header))
        }
        assertTrue(hasGpsHeaderMarker("abc GPSLatitude xyz".toByteArray()))
        assertFalse(hasGpsHeaderMarker("abc GPSLatitude xyz".toByteArray(), 3))
    }

    @Test
    fun gpsRemainsVisibleInPrivacyDetailsButDoesNotCreateAiBadge() {
        val header = "GPSLatitude GPSLongitude".toByteArray()
        assertTrue(scanHeader(header).any { it.label == "Lokasi GPS" })
        assertNull(thumbnailAiDetection(detectAiSource(header), "IMG_0123.jpg"))
    }

    @Test
    fun precomputedAiDetectionProducesSameFullReview() {
        val bytes = "CreatorTool=OpenAI; XMP <x:xmpmeta gpsLatitude>".toByteArray()
        assertEquals(scanHeader(bytes), scanHeader(bytes, aiDetection = detectAiSource(bytes)))
    }
}
