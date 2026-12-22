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
    val defaults = RayaSettings(language = current.language)
    val constrained = device.lowRamDevice || !device.ramGb.isFinite() || device.ramGb < 4.0
    val cacheByMemory = when {
        constrained -> 128
        device.ramGb < 6.0 -> 256
        device.ramGb < 10.0 -> 384
        else -> 512
    }
    val cacheByStorage = when {
        !device.freeStorageGb.isFinite() || device.freeStorageGb < 1.0 -> 64
        device.freeStorageGb < 4.0 -> 128
        device.freeStorageGb < 10.0 -> 256
        else -> 512
    }
    val largeUi = device.systemFontScale >= 1.25f || device.touchExploration ||
        current.fontScale >= 1.25f || current.largeTouchTargets
    val columnWidth = if (largeUi) 152 else 116
    val columns = ((device.screenWidthDp.coerceAtLeast(0) - 16) / (columnWidth + 16)).coerceIn(1, 5)
    val avoidAnimation = device.reduceMotion || device.touchExploration
    return defaults.copy(
        albumColumns = columns,
        gifAutoplay = !constrained && !avoidAnimation,
        gifGridAutoplay = false,
        autoplayVideo = false, // Explicit Play avoids decoder work and unexpected audio while browsing.
        showFilmstrip = !constrained,
        badgeGps = false,
        muteVideoStart = true,
        autoPip = false,
        gestureVolume = false,
        gestureBrightness = false,
        saveSearchHistory = false,
        motion = when {
            device.reduceMotion -> MotionMode.Mati
            constrained || device.touchExploration || !device.refreshHz.isFinite() ||
                device.refreshHz <= 70f -> MotionMode.Ringan
            else -> MotionMode.Penuh
        },
        largeTouchTargets = current.largeTouchTargets || device.systemFontScale >= 1.25f || device.touchExploration,
        thumbCacheLimitMb = minOf(cacheByMemory, cacheByStorage),
        amanPlusMaxSide = if (constrained) 1600 else 2048,
        amanPlusQuality = 85,
        maxZoom = if (constrained) 4f else 6f,
        smartEditorSuggestions = !constrained,
        stackBursts = false,
        stackSimilarPhotos = false,
    )
}

/** The stored preference is a base density, not the extra columns added on tablets. */
internal fun recommendedMomentColumns(current: RayaSettings, device: DeviceProfile): Int =
    if (device.screenWidthDp < 340 || device.systemFontScale >= 1.25f ||
        device.touchExploration || current.fontScale >= 1.25f || current.largeTouchTargets) 2 else 3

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
        "Disk cache limit uses available storage and RAM." to "Batas cache disk mengikuti RAM dan ruang penyimpanan aplikasi.",
        "Album columns use window width and text or tap size." to "Kolom album mengikuti lebar jendela, ukuran teks, dan area sentuh.",
        "Motion and autoplay respect accessibility and device capability." to
            "Gerak dan putar otomatis mengikuti aksesibilitas serta kemampuan perangkat.",
    )
