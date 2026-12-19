package com.limaraya.raya.data

internal enum class MediaAccess { None, Limited, Full }

internal fun resolveMediaAccess(
    apiLevel: Int,
    legacyStorage: Boolean = false,
    photos: Boolean = false,
    videos: Boolean = false,
    selected: Boolean = false,
): MediaAccess = when {
    apiLevel < 33 -> if (legacyStorage) MediaAccess.Full else MediaAccess.None
    photos && videos -> MediaAccess.Full
    photos || videos || (apiLevel >= 34 && selected) -> MediaAccess.Limited
    else -> MediaAccess.None
}
