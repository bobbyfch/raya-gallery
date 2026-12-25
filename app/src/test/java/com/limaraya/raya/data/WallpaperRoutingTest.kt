package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperRoutingTest {
    @Test fun cropIntentWinsWhenItLaunches() {
        assertEquals(WallpaperRoute.CropIntent, wallpaperRoute(true, true))
        assertEquals(WallpaperRoute.CropIntent, wallpaperRoute(true, false))
    }

    @Test fun directSetIsTheOnlyFallback() {
        assertEquals(WallpaperRoute.DirectSet, wallpaperRoute(false, true))
    }

    @Test fun unavailableWhenNothingWorks() {
        assertEquals(WallpaperRoute.Unavailable, wallpaperRoute(false, false))
    }

    @Test fun destinationFlagsMatchWallpaperManager() {
        // WallpaperManager.FLAG_SYSTEM = 1, FLAG_LOCK = 2.
        assertEquals(1, wallpaperDestinationFlags(WallpaperDestination.Home))
        assertEquals(2, wallpaperDestinationFlags(WallpaperDestination.Lock))
        assertEquals(3, wallpaperDestinationFlags(WallpaperDestination.Both))
    }
}
