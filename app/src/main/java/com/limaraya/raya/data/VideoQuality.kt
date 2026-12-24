package com.limaraya.raya.data

/** Lower bound in both dimensions; rotation does not change resolution tier. */
internal enum class VideoQuality(val label: String) {
    HD("HD"), FHD("FHD"), FourK("4K"), EightK("8K");
    val is4kOrGreater: Boolean get() = this == FourK || this == EightK
}

internal fun videoQuality(isVideo: Boolean, width: Int, height: Int): VideoQuality? {
    if (!isVideo || width <= 0 || height <= 0) return null
    val long = maxOf(width, height)
    val short = minOf(width, height)
    return when {
        long >= 7680 && short >= 4320 -> VideoQuality.EightK
        long >= 3840 && short >= 2160 -> VideoQuality.FourK
        long >= 1920 && short >= 1080 -> VideoQuality.FHD
        long >= 1280 && short >= 720 -> VideoQuality.HD
        else -> null
    }
}

internal fun videoQualityBadge(isVideo: Boolean, width: Int, height: Int, enabled: Boolean, compact: Boolean): String? =
    if (enabled && !compact) videoQuality(isVideo, width, height)?.label else null
