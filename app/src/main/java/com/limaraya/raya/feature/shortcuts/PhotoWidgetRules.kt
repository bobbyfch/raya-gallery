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

/** Stable names are used in the private widget-copy filenames. */
internal enum class PhotoWidgetStyle(val storageKey: String) {
    Rounded("rounded"), Bloom("bloom"), Circle("circle"), Print("print");
}

/** Five soft petals, no sharp corners. The peak at -90 degrees points up. */
internal fun bloomWidgetRadius(angle: Double): Double =
    0.79 + 0.21 * kotlin.math.cos(5.0 * (angle + kotlin.math.PI / 2.0))

/** The requested box may vary by orientation and launcher. Preserve intentional shapes. */
internal fun photoWidgetRenderSize(style: PhotoWidgetStyle, width: Int, height: Int): Pair<Int, Int> {
    val edge = PHOTO_WIDGET_MAX_EDGE
    return when (style) {
        PhotoWidgetStyle.Bloom, PhotoWidgetStyle.Circle -> edge to edge
        PhotoWidgetStyle.Print -> (edge * 0.8).toInt() to edge
        PhotoWidgetStyle.Rounded -> {
            val ratio = if (width > 0 && height > 0) (width.toDouble() / height).coerceIn(0.5, 2.0) else 1.0
            if (ratio >= 1.0) edge to (edge / ratio).toInt() else (edge * ratio).toInt() to edge
        }
    }
}

/** Callback never grants authorisation just because the launcher request was sent. */
internal fun acceptPhotoWidgetPin(expectedToken: String, receivedToken: String?, now: Long,
                                  expires: Long, widgetId: Int, isBoundProvider: Boolean): Boolean =
    expectedToken.isNotBlank() && expectedToken == receivedToken && now <= expires &&
        widgetId > 0 && isBoundProvider
