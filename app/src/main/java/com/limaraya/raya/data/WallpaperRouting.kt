package com.limaraya.raya.data

/**
 * Jalur resmi menjadikan wallpaper. Intent generik ACTION_ATTACH_DATA tidak
 * pernah dipakai: itu intent "lampirkan ke..." yang didaftarkan aplikasi
 * chat untuk foto profil/kontak, jadi pemilihnya salah routing.
 * Sumber: Android Developers, WallpaperManager.getCropAndSetWallpaperIntent.
 */
internal enum class WallpaperRoute { CropIntent, DirectSet, Unavailable }

internal fun wallpaperRoute(cropIntentLaunched: Boolean, directSetAllowed: Boolean): WallpaperRoute = when {
    cropIntentLaunched -> WallpaperRoute.CropIntent
    directSetAllowed -> WallpaperRoute.DirectSet
    else -> WallpaperRoute.Unavailable
}

internal enum class WallpaperDestination { Home, Lock, Both }

/** Nilai sama dengan WallpaperManager.FLAG_SYSTEM / FLAG_LOCK (API 24+). */
internal fun wallpaperDestinationFlags(destination: WallpaperDestination): Int = when (destination) {
    WallpaperDestination.Home -> 1
    WallpaperDestination.Lock -> 2
    WallpaperDestination.Both -> 1 or 2
}
