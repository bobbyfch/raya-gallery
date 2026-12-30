package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test

class WallpaperSuggestionsTest {
    @Test fun cropIsBoundedAndMovesOnCorrectAxis() {
        assertEquals(WallpaperCrop(0, 0, 500, 1000), wallpaperCrop(2000, 1000, .5f, 0f))
        assertEquals(WallpaperCrop(750, 0, 500, 1000), wallpaperCrop(2000, 1000, .5f, .5f))
        assertEquals(WallpaperCrop(1500, 0, 500, 1000), wallpaperCrop(2000, 1000, .5f, 1f))
        assertEquals(WallpaperCrop(0, 1000, 1000, 2000), wallpaperCrop(1000, 3000, .5f, 1f))
        assertNull(wallpaperCrop(0, 1000, .5f))
        assertNull(wallpaperCrop(1000, 1000, Float.NaN))
        assertNull(wallpaperCrop(1000, 1000, .5f, Float.NaN))
        assertEquals(.45f, wallpaperAspect(1080, 2400), .001f)
    }

    @Test fun decodeIsBoundedAndFitRejectsTinyPhotos() {
        val (w, h) = wallpaperDecodeSize(20_000, 10_000, .5f, WALLPAPER_EXPORT_EDGE)!!
        assertTrue(w <= 4096 && h <= 4096 && w.toLong() * h <= 6_000_000)
        assertEquals(500 to 800, wallpaperDecodeSize(500, 800, .5f, 2560))
        assertEquals(-1f, wallpaperFitScore(300, 800, .5f, false), 0f)
        assertTrue(wallpaperFitScore(1080, 2160, .5f, true) > wallpaperFitScore(2160, 1080, .5f, true))
    }

    @Test fun calmZoneIsActuallyMeasuredFromPixels() {
        val width = 100; val height = 100
        val flat = IntArray(width * height) { 0xffffffff.toInt() }
        val checker = IntArray(width * height) { if ((it / width + it % width) % 2 == 0) 0xffffffff.toInt() else 0xff000000.toInt() }
        val crop = wallpaperCrop(width, height, 1f)!!
        val white = wallpaperZone(flat, width, height, crop, WallpaperTarget.Lock)!!
        val texture = wallpaperZone(checker, width, height, crop, WallpaperTarget.Lock)!!
        // At 100px the 2px stride aliases this 1px pattern; test a 1px stride portrait as well.
        val n = 40
        val varied = IntArray(n * n) { if ((it / n + it % n) % 2 == 0) 0xffffffff.toInt() else 0xff000000.toInt() }
        val noisy = wallpaperZone(varied, n, n, wallpaperCrop(n, n, 1f)!!, WallpaperTarget.Lock)!!
        assertEquals(0f, white.texture, .0001f)
        assertTrue(noisy.texture > white.texture)
        assertTrue(texture.luminance in 0f..1f)
        assertNull(wallpaperZone(flat, width, height, WallpaperCrop(99, 1, 10, 10), WallpaperTarget.Home))
    }

    @Test fun privateOrUnsupportedSourcesNeverEnterSuggestions() {
        fun eligible(key: String = "content://media/external/images/media/1", video: Boolean = false,
                     trashed: Boolean = false, animated: Boolean = false, screenshot: Boolean = false,
                     raw: Boolean = false, external: Boolean = false) =
            wallpaperSourceEligible(1, key, 10, "image/jpeg", trashed, video, animated, raw, external, screenshot)
        assertTrue(eligible())
        assertFalse(eligible(key = "content://example/vault/1"))
        assertFalse(eligible(video = true)); assertFalse(eligible(trashed = true))
        assertFalse(eligible(animated = true)); assertFalse(eligible(screenshot = true))
        assertFalse(eligible(raw = true)); assertFalse(eligible(external = true))
    }
    @Test fun bothScreenChoiceAccountsForTheBusierScreen() {
        val size = 64
        val pixels = IntArray(size * size) { i ->
            val y = i / size
            if (y < size / 3 || (i + y) % 2 == 0) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        }
        val crop = wallpaperCrop(size, size, 1f)!!
        val lock = wallpaperZone(pixels, size, size, crop, WallpaperTarget.Lock)!!
        val home = wallpaperZone(pixels, size, size, crop, WallpaperTarget.Home)!!
        val both = wallpaperZone(pixels, size, size, crop, WallpaperTarget.Both)!!
        assertEquals(maxOf(lock.texture, home.texture), both.texture, .001f)
        assertEquals((lock.luminance + home.luminance) / 2f, both.luminance, .001f)
    }
}
