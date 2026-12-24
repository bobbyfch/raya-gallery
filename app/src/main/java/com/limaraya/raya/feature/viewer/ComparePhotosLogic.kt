package com.limaraya.raya.feature.viewer

internal data class ComparePhotoInput(
    val key: String,
    val mimeType: String,
    val fileExtension: String,
    val video: Boolean = false,
    val trashed: Boolean = false,
    val animated: Boolean = false,
    val externalDecoder: Boolean = false,
)

internal fun canComparePhotoPair(items: List<ComparePhotoInput>): Boolean {
    if (items.size !in 2..4 || items.map { it.key }.toSet().size != items.size) return false
    return items.all {
        // This dialog is for the device MediaStore gallery, not photo-picker
        // cloud URIs or media URLs. Don't hand rejected models to Coil.
        LOCAL_PHOTO_URI.matches(it.key) &&
            it.mimeType.startsWith("image/", ignoreCase = true) &&
            !it.video && !it.trashed && !it.animated && !it.externalDecoder &&
            !it.mimeType.endsWith("-sequence", ignoreCase = true) &&
            !it.mimeType.equals("image/apng", ignoreCase = true) &&
            !it.mimeType.equals("image/gif", ignoreCase = true) &&
            !it.fileExtension.equals("apng", ignoreCase = true) &&
            !it.fileExtension.equals("gif", ignoreCase = true)
    }
}

private val LOCAL_PHOTO_URI = Regex("""content://media/[^/?#]+/images/media/[0-9]+""")

internal fun useCompareColumns(widthDp: Float, heightDp: Float): Boolean =
    widthDp >= 600f || (widthDp >= 480f && widthDp > heightDp)

internal const val COMPARE_PREVIEW_MAX_EDGE = 1536

/** RIFF WebP header only; extended animated flag is in the VP8X feature byte. */
internal fun isStaticWebpHeader(data: ByteArray): Boolean {
    if (data.size < 21) return false
    fun at(i: Int, token: String) = token.indices.all { data[i + it].toInt() and 255 == token[it].code }
    if (!at(0, "RIFF") || !at(8, "WEBP")) return false
    return when {
        at(12, "VP8 ") || at(12, "VP8L") -> true
        at(12, "VP8X") -> data[16] == 10.toByte() && data[17] == 0.toByte() &&
            data[18] == 0.toByte() && data[19] == 0.toByte() && (data[20].toInt() and 0x02) == 0
        else -> false
    }
}

/** 3–4 shots always remain a 2-column contact sheet, avoiding 3+ tiny columns. */
internal fun compareColumns(count: Int, widthDp: Float, heightDp: Float): Int =
    if (count > 2 || useCompareColumns(widthDp, heightDp)) 2 else 1

internal const val COMPARE_MAX_ZOOM = 4f

/** The focus is a normalized point in the photograph, not a device-pixel translation. */
internal data class CompareZoom(val scale: Float = 1f, val focusX: Float = .5f, val focusY: Float = .5f)
internal data class CompareViewport(val width: Float, val height: Float, val imageWidth: Float, val imageHeight: Float)
internal data class CompareTranslation(val x: Float, val y: Float)

internal fun compareFitViewport(width: Float, height: Float, imageWidth: Int, imageHeight: Int): CompareViewport {
    if (width <= 0f || height <= 0f) return CompareViewport(0f, 0f, 0f, 0f)
    val ratio = if (imageWidth > 0 && imageHeight > 0) imageWidth.toFloat() / imageHeight else width / height
    val fitWidth = minOf(width, height * ratio)
    val fitHeight = minOf(height, width / ratio)
    return CompareViewport(width, height, fitWidth, fitHeight)
}

/** Clamp per pane; a wide and tall image may have different available pan room. */
internal fun compareTranslation(zoom: CompareZoom, view: CompareViewport): CompareTranslation {
    fun axis(focus: Float, image: Float, viewport: Float): Float {
        val edge = ((image * zoom.scale - viewport) / 2f).coerceAtLeast(0f)
        return ((.5f - focus) * image * zoom.scale).coerceIn(-edge, edge)
    }
    return CompareTranslation(axis(zoom.focusX, view.imageWidth, view.width), axis(zoom.focusY, view.imageHeight, view.height))
}

/** Preserve the photo point under the pinch centroid, then pan all photos in normalized coordinates. */
internal fun compareTransform(
    previous: CompareZoom, view: CompareViewport,
    centroidX: Float, centroidY: Float, panX: Float, panY: Float, gestureScale: Float,
): CompareZoom {
    if (view.imageWidth <= 0f || view.imageHeight <= 0f ||
        !centroidX.isFinite() || !centroidY.isFinite() || !panX.isFinite() || !panY.isFinite() ||
        !gestureScale.isFinite() || gestureScale <= 0f) return previous
    val scale = (previous.scale * gestureScale).coerceIn(1f, COMPARE_MAX_ZOOM)
    if (scale <= 1.001f) return CompareZoom()
    val old = compareTranslation(previous, view)
    fun focus(centroid: Float, pan: Float, viewport: Float, image: Float, offset: Float, prior: Float): Float {
        val anchor = (centroid - viewport / 2f - offset) / (image * previous.scale) + .5f
        val nextOffset = centroid + pan - viewport / 2f - (anchor - .5f) * image * scale
        val edge = ((image * scale - viewport) / 2f).coerceAtLeast(0f)
        if (edge <= 0f) return prior
        return (.5f - nextOffset.coerceIn(-edge, edge) / (image * scale)).coerceIn(0f, 1f)
    }
    return CompareZoom(scale,
        focus(centroidX, panX, view.width, view.imageWidth, old.x, previous.focusX),
        focus(centroidY, panY, view.height, view.imageHeight, old.y, previous.focusY))
}
