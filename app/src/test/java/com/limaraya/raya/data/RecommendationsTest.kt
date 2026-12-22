package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationsTest {
    @Test
    fun `perangkat kecil cache kecil gif mati gerak berkurang`() {
        val rec = recommendedSettings(
            RayaSettings(),
            DeviceProfile(ramGb = 3.0, refreshHz = 60f, screenWidthDp = 360, freeStorageGb = 8.0),
        )
        assertEquals(128, rec.thumbCacheLimitMb)
        assertFalse(rec.gifAutoplay)
        assertEquals(MotionMode.Ringan, rec.motion)
        assertEquals(2, rec.albumColumns)
        assertEquals(1600, rec.amanPlusMaxSide)
    }

    @Test
    fun `perangkat besar cache besar gif hidup gerak penuh`() {
        val rec = recommendedSettings(
            RayaSettings(language = LanguageMode.Indonesia),
            DeviceProfile(ramGb = 12.0, refreshHz = 120f, screenWidthDp = 440, freeStorageGb = 100.0),
        )
        assertEquals(512, rec.thumbCacheLimitMb)
        assertTrue(rec.gifAutoplay)
        assertEquals(MotionMode.Penuh, rec.motion)
        assertEquals(3, rec.albumColumns)
        // Bahasa pengguna tidak ditimpa rekomendasi.
        assertEquals(LanguageMode.Indonesia, rec.language)
    }

    @Test
    fun `kelas menengah`() {
        val rec = recommendedSettings(
            RayaSettings(),
            DeviceProfile(ramGb = 8.0, refreshHz = 90f, screenWidthDp = 400, freeStorageGb = 40.0),
        )
        assertEquals(384, rec.thumbCacheLimitMb)
        assertTrue(rec.gifAutoplay)
    }
    @Test
    fun storageAndAccessibilityOverrideFastHardware() {
        val rec = recommendedSettings(
            RayaSettings(),
            DeviceProfile(12.0, 120f, 440, .5, reduceMotion = true, systemFontScale = 1.5f),
        )
        assertEquals(64, rec.thumbCacheLimitMb)
        assertEquals(MotionMode.Mati, rec.motion)
        assertEquals(2, rec.albumColumns)
        assertTrue(rec.largeTouchTargets)
        assertFalse(rec.gifAutoplay)
        assertFalse(rec.autoplayVideo)
    }

    @Test
    fun lowRamFlagAndWindowWidthWorkIndependently() {
        val rec = recommendedSettings(RayaSettings(), DeviceProfile(8.0, 90f, 800, 50.0, lowRamDevice = true))
        assertEquals(5, rec.albumColumns)
        assertEquals(128, rec.thumbCacheLimitMb)
        assertFalse(rec.showFilmstrip)
        assertEquals(4f, rec.maxZoom, 0f)
    }

    @Test
    fun recommendationsFavorQuickBrowsingAndRespectExistingAccessibility() {
        val large = DeviceProfile(12.0, 120f, 1200, 80.0)
        val current = RayaSettings(autoplayVideo = true, largeTouchTargets = true)
        val rec = recommendedSettings(current, large)
        assertFalse(rec.autoplayVideo)
        assertFalse(rec.gifGridAutoplay)
        assertTrue(rec.largeTouchTargets)
        assertFalse(rec.stackSimilarPhotos)
        assertEquals(2, recommendedMomentColumns(current, large))
        assertEquals(3, recommendedMomentColumns(RayaSettings(), large))
        assertEquals(2, recommendedMomentColumns(RayaSettings(), large.copy(screenWidthDp = 320)))
        assertEquals(2, recommendedMomentColumns(RayaSettings(), large.copy(touchExploration = true)))
    }

    @Test
    fun compressionAdviceUsesAvailableStorageWithoutPromisingOutputBytes() {
        assertEquals(null, suggestedCompression(200L * 1024, 10.0))
        assertEquals(null, suggestedCompression(null, .5))
        assertEquals(CompressionAdvice(1080, 82), suggestedCompression(25_000_000L, .5))
        assertEquals(CompressionAdvice(4096, 82), suggestedCompression(25_000_000L, 10.0))
        assertEquals(CompressionAdvice(2048, 82), suggestedCompression(5_000_000L, 10.0))
    }
}
