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
            DeviceProfile(ramGb = 3.0, refreshHz = 60f, densityDpi = 320, freeStorageGb = 8.0),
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
            DeviceProfile(ramGb = 12.0, refreshHz = 120f, densityDpi = 480, freeStorageGb = 100.0),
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
            DeviceProfile(ramGb = 8.0, refreshHz = 90f, densityDpi = 420, freeStorageGb = 40.0),
        )
        assertEquals(384, rec.thumbCacheLimitMb)
        assertTrue(rec.gifAutoplay)
    }
}
