package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test

class GalleryPerformanceTest {
    @Test fun thermalAndLowBatteryReduceOptionalGridWork() {
        assertFalse(galleryShouldConserve(false, 60, 100, false, 0))
        assertFalse(galleryShouldConserve(false, -1, 0, false, -1))
        assertTrue(galleryShouldConserve(false, 15, 100, false, 0))
        assertFalse(galleryShouldConserve(false, 15, 100, true, 0))
        assertFalse(galleryShouldConserve(false, 90, 100, true, 1))
        for (level in 2..6) assertTrue(galleryShouldConserve(false, 90, 100, true, level))
        assertTrue(galleryShouldConserve(true, 90, 100, true, 0))
    }
    @Test fun adaptiveQualityUsesOneStableDecodeTierPerTile() {
        val auto = GalleryPreviewPolicy.resolve(GalleryPerformanceMode.Automatic, false, 512)
        assertEquals(512, auto.movingSize)
        assertEquals(512, auto.settledSize)
        assertTrue(auto.prefetch)
        assertEquals(768, GalleryPreviewPolicy.resolve(GalleryPerformanceMode.Automatic, false, 1024).settledSize)
        val conserving = GalleryPreviewPolicy.resolve(GalleryPerformanceMode.Automatic, true, 512)
        assertEquals(384, conserving.movingSize)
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
                assertEquals(p.settledSize, p.movingSize)
                assertTrue(p.settledSize in 128..1024)
            }
        }
        // Performance mode is a design decision now, not a user setting:
        // stored values normalize to Automatic.
        val high = RayaSettings(galleryPerformance = GalleryPerformanceMode.HighQuality)
        assertEquals(GalleryPerformanceMode.Automatic,
            RayaSettings.deserialize(high.serialize()).galleryPerformance)
        assertEquals(GalleryPerformanceMode.Automatic,
            RayaSettings.fromMap(mapOf("galleryPerformance" to "unknown")).galleryPerformance)
    }
    @Test fun startupLoadSkipsRedundantResumeScan() {
        // Cold start and every access change reload; limited scope reviews.
        assertEquals(StartupLoadAction.Reload, startupLoadAction(null, MediaAccess.Full, false))
        assertEquals(StartupLoadAction.Reload, startupLoadAction(MediaAccess.None, MediaAccess.Full, false))
        assertEquals(StartupLoadAction.Reload, startupLoadAction(MediaAccess.Limited, MediaAccess.Full, false))
        assertEquals(StartupLoadAction.ReviewScope, startupLoadAction(MediaAccess.Limited, MediaAccess.Limited, true))
        assertEquals(StartupLoadAction.ReviewScope, startupLoadAction(null, MediaAccess.Limited, true))
        // Hot resume, same full access: observer owns change detection.
        assertEquals(StartupLoadAction.Skip, startupLoadAction(MediaAccess.Full, MediaAccess.Full, false))
    }
}
