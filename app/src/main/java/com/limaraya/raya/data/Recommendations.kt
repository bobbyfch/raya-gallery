package com.limaraya.raya.data

/** Runtime signals only; no model-name guesses or pixel density heuristics. */
data class DeviceProfile(
    val ramGb: Double,
    val refreshHz: Float,
    val screenWidthDp: Int,
    val freeStorageGb: Double,
    val lowRamDevice: Boolean = false,
    val reduceMotion: Boolean = false,
    val systemFontScale: Float = 1f,
    val touchExploration: Boolean = false,
)

fun recommendedSettings(current: RayaSettings, device: DeviceProfile): RayaSettings {
    val constrained = device.lowRamDevice || !device.ramGb.isFinite() || device.ramGb < 4.0
    // Disk cache is not a RAM cache. Local media mainly uses memory, so
    // extra RAM alone is not a reason to increase persistent disk usage.
    val cacheLimit = when {
        !device.freeStorageGb.isFinite() || device.freeStorageGb < 1.0 -> 64
        constrained || device.freeStorageGb < 4.0 -> 128
        else -> 256
    }
    val largeUi = device.systemFontScale * current.fontScale >= 1.25f ||
        device.touchExploration || current.largeTouchTargets
    val avoidAnimation = device.reduceMotion || device.touchExploration
    // Base phone density. adaptiveAlbumColumns already adds covers on tablets.
    val albumColumns = if (!largeUi && device.screenWidthDp in 440..599) 3 else 2
    return current.copy(
        albumColumns = albumColumns,
        badgeVideoQuality = true,
        badgeAlbumApp = true,
        gifAutoplay = current.gifAutoplay && !constrained && !avoidAnimation,
        gifGridAutoplay = false,
        autoplayVideo = false,
        showFilmstrip = current.showFilmstrip && !constrained,
        motion = when {
            device.reduceMotion -> MotionMode.Mati
            (constrained || device.touchExploration || !device.refreshHz.isFinite() ||
                device.refreshHz <= 70f) && current.motion == MotionMode.Penuh -> MotionMode.Ringan
            else -> current.motion
        },
        galleryGlassMode = GalleryGlassMode.Solid,
        galleryPerformance = GalleryPerformanceMode.Automatic,
        largeTouchTargets = largeUi,
        thumbCacheLimitMb = cacheLimit,
        smartEditorSuggestions = current.smartEditorSuggestions && !constrained,
        stripGps = true,
        stripDeviceExif = true,
        stripFileName = true,
        warnShareOriginalGps = true,
        blockScreenshotVault = true,
        hideHiddenFromSearch = true,
        saveSearchHistory = false,
        confirmMoveToTrash = true,
        deleteBehavior = DeleteBehavior.AndroidTrash,
    )
}

/** The stored preference is a base density, not the extra columns added on tablets. */
internal fun recommendedMomentColumns(current: RayaSettings, device: DeviceProfile): Int =
    if (device.screenWidthDp < 340 || device.systemFontScale * current.fontScale >= 1.25f ||
        device.touchExploration || current.largeTouchTargets) 2 else 3

/** Advice for an export copy. Never modifies the original or starts an export. */
internal data class CompressionAdvice(val maxEdge: Int, val quality: Int)

internal fun suggestedCompression(sourceBytes: Long?, freeStorageGb: Double): CompressionAdvice? = when {
    sourceBytes == null || sourceBytes < 512L * 1024L -> null
    freeStorageGb.isFinite() && freeStorageGb in 0.0..<1.0 -> CompressionAdvice(1080, 82)
    sourceBytes >= 16L * 1024L * 1024L -> CompressionAdvice(4096, 82)
    else -> CompressionAdvice(2048, 82)
}

fun recommendationReasons(device: DeviceProfile): List<Pair<String, String>> =
    listOf(
        "Disk cache limit uses storage and device constraints." to "Batas cache mengikuti ruang dan batas perangkat.",
        "Album columns use window width and text or tap size." to "Kolom album mengikuti lebar jendela, ukuran teks, dan area sentuh.",
        "Motion and autoplay respect accessibility and device capability." to
            "Gerak dan putar otomatis mengikuti aksesibilitas serta kemampuan perangkat.",
    )
