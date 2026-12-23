package com.limaraya.raya.feature.shortcuts

internal const val PHOTO_WIDGET_MAX_EDGE = 384
internal const val PHOTO_WIDGET_MAX_FILE_BYTES = 512 * 1024

/** Eligibility also requires the caller's current visible, unlocked gallery scope. */
internal fun canExportWidgetPhoto(
    id: Long, key: String, addedSec: Long, mimeType: String,
    trashed: Boolean, video: Boolean, animated: Boolean, externalDecoder: Boolean, raw: Boolean,
): Boolean = id >= 0 && addedSec > 0 && key.startsWith("content://media/") &&
    mimeType.startsWith("image/", ignoreCase = true) && !trashed && !video &&
    !animated && !externalDecoder && !raw

internal fun photoWidgetDecodeSize(width: Int, height: Int): Pair<Int, Int>? {
    if (width <= 0 || height <= 0) return null
    val edge = maxOf(width, height)
    if (edge <= PHOTO_WIDGET_MAX_EDGE) return width to height
    val scale = PHOTO_WIDGET_MAX_EDGE.toDouble() / edge
    return (width * scale).toInt().coerceAtLeast(1) to (height * scale).toInt().coerceAtLeast(1)
}
