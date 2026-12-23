package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test

class GalleryPerformanceTest {
    @Test fun adaptiveQualityOnlyReducesMovingOrConstrainedPreviews() {
        val auto = GalleryPreviewPolicy.resolve(GalleryPerformanceMode.Automatic, false, 512)
        assertEquals(320, auto.movingSize)
        assertEquals(512, auto.settledSize)
        assertTrue(auto.prefetch)
        val conserving = GalleryPreviewPolicy.resolve(GalleryPerformanceMode.Automatic, true, 512)
        assertEquals(256, conserving.movingSize)
        assertEquals(384, conserving.settledSize)
        assertFalse(conserving.prefetch)
        assertEquals(conserving, GalleryPreviewPolicy.resolve(GalleryPerformanceMode.BatterySaver, false, 512))
        val high = GalleryPreviewPolicy.resolve(GalleryPerformanceMode.HighQuality, true, 512)
        assertEquals(512, high.movingSize)
        assertEquals(512, high.settledSize)
        assertFalse(high.prefetch)
    }
    @Test fun boundsAndBackup() {
        for (n in listOf(-1, 0, 128, 192, 1024, 5000)) {
            for (mode in GalleryPerformanceMode.entries) {
                val p = GalleryPreviewPolicy.resolve(mode, true, n)
                assertTrue(p.movingSize in 128..p.settledSize)
                assertTrue(p.settledSize in 128..1024)
            }
        }
        val high = RayaSettings(galleryPerformance = GalleryPerformanceMode.HighQuality)
        assertEquals(high, RayaSettings.deserialize(high.serialize()))
        assertEquals(high, RayaSettings.fromJson(high.toJson()))
        assertEquals(GalleryPerformanceMode.Automatic, RayaSettings.fromMap(mapOf("galleryPerformance" to "unknown")).galleryPerformance)
        assertEquals(GalleryPerformanceMode.Automatic, high.resetSection(SettingsSection.Penyimpanan).galleryPerformance)
    }
}
