package com.limaraya.raya.data

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val REDACT_MAX_BOXES = 40
internal const val REDACT_MAX_PIXELS = 8_000_000
internal const val REDACT_MAX_EDGE = 8192

/** All stored rectangles are in oriented image coordinates, independent of zoom/device. */
internal data class RedactPoint(val x: Float, val y: Float)

internal data class RedactBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    init {
        require(left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite())
        require(left >= 0f && top >= 0f && right <= 1f && bottom <= 1f)
        require(left < right && top < bottom)
    }

    fun contains(point: RedactPoint): Boolean = point.x in left..right && point.y in top..bottom

    fun move(dx: Float, dy: Float): RedactBox {
        val x = dx.coerceIn(-left, 1f - right)
        val y = dy.coerceIn(-top, 1f - bottom)
        return from(RedactPoint(left + x, top + y), RedactPoint(right + x, bottom + y)) ?: this
    }

    /** Resize a single edge/corner, maintaining a visible minimum in normalized space. */
    fun resizeTo(handle: RedactHandle, point: RedactPoint): RedactBox {
        val minWidth = min(.008f, right - left)
        val minHeight = min(.008f, bottom - top)
        return RedactBox(
            if (handle.left) point.x.coerceIn(0f, right - minWidth) else left,
            if (handle.top) point.y.coerceIn(0f, bottom - minHeight) else top,
            if (handle.right) point.x.coerceIn(left + minWidth, 1f) else right,
            if (handle.bottom) point.y.coerceIn(top + minHeight, 1f) else bottom,
        )
    }

    /** Non-touch controls can enlarge/shrink about the center. */
    fun scale(factor: Float): RedactBox {
        val cx = (left + right) / 2
        val cy = (top + bottom) / 2
        val w = ((right - left) * factor / 2).coerceAtLeast(min(.004f, (right - left) / 2))
        val h = ((bottom - top) * factor / 2).coerceAtLeast(min(.004f, (bottom - top) / 2))
        return from(RedactPoint(cx - w, cy - h), RedactPoint(cx + w, cy + h)) ?: this
    }

    companion object {
        fun from(a: RedactPoint, b: RedactPoint): RedactBox? {
            if (!a.x.isFinite() || !a.y.isFinite() || !b.x.isFinite() || !b.y.isFinite()) return null
            val l = minOf(a.x, b.x).coerceIn(0f, 1f)
            val t = minOf(a.y, b.y).coerceIn(0f, 1f)
            val r = maxOf(a.x, b.x).coerceIn(0f, 1f)
            val bot = maxOf(a.y, b.y).coerceIn(0f, 1f)
            return if (r > l && bot > t) RedactBox(l, t, r, bot) else null
        }
    }
}

internal enum class RedactHandle(
    val left: Boolean, val top: Boolean, val right: Boolean, val bottom: Boolean,
) {
    TopLeft(true, true, false, false),
    TopRight(false, true, true, false),
    BottomLeft(true, false, false, true),
    BottomRight(false, false, true, true),
}

internal data class RedactPixelBox(val left: Int, val top: Int, val right: Int, val bottom: Int)

/** Round outwards, then add one safety pixel at every edge, never antialias. */
internal fun RedactBox.pixelBounds(width: Int, height: Int): RedactPixelBox {
    require(width > 0 && height > 0)
    return RedactPixelBox(
        (floor(left.toDouble() * width).toInt() - 1).coerceIn(0, width - 1),
        (floor(top.toDouble() * height).toInt() - 1).coerceIn(0, height - 1),
        (ceil(right.toDouble() * width).toInt() + 1).coerceIn(1, width),
        (ceil(bottom.toDouble() * height).toInt() + 1).coerceIn(1, height),
    )
}

/** Exact shared raster-to-preview transform: image fit, optional zoom, bounded pan. */
internal data class RedactViewport(
    val left: Int, val top: Int, val width: Int, val height: Int,
    val viewWidth: Int, val viewHeight: Int,
) {
    fun normalize(x: Float, y: Float, clamp: Boolean = false): RedactPoint? {
        val point = RedactPoint((x - left) / width, (y - top) / height)
        if (!point.x.isFinite() || !point.y.isFinite()) return null
        return if (clamp) RedactPoint(point.x.coerceIn(0f, 1f), point.y.coerceIn(0f, 1f))
        else point.takeIf { it.x in 0f..1f && it.y in 0f..1f }
    }

    fun screen(point: RedactPoint) = RedactPoint(left + point.x * width, top + point.y * height)

    fun panBy(pan: RedactPoint, dx: Float, dy: Float): RedactPoint {
        val overflowX = (width - viewWidth) / 2f
        val overflowY = (height - viewHeight) / 2f
        return RedactPoint(
            if (overflowX <= 0) 0f else (pan.x + dx / overflowX).coerceIn(-1f, 1f),
            if (overflowY <= 0) 0f else (pan.y + dy / overflowY).coerceIn(-1f, 1f),
        )
    }

    fun handleAt(box: RedactBox, x: Float, y: Float, radiusPx: Float): RedactHandle? =
        RedactHandle.entries.map { handle ->
            val point = screen(RedactPoint(if (handle.left) box.left else box.right,
                if (handle.top) box.top else box.bottom))
            val dx = point.x - x
            val dy = point.y - y
            handle to (dx * dx + dy * dy)
        }.filter { it.second <= radiusPx * radiusPx }.minByOrNull { it.second }?.first
}

internal fun redactViewport(
    viewWidth: Int, viewHeight: Int, imageWidth: Int, imageHeight: Int,
    zoom: Float = 1f, pan: RedactPoint = RedactPoint(0f, 0f),
): RedactViewport? {
    if (minOf(viewWidth, viewHeight, imageWidth, imageHeight) <= 0) return null
    val scale = min(viewWidth.toFloat() / imageWidth, viewHeight.toFloat() / imageHeight) *
        zoom.coerceIn(1f, 4f)
    val width = (scale * imageWidth).roundToInt().coerceAtLeast(1)
    val height = (scale * imageHeight).roundToInt().coerceAtLeast(1)
    val x = ((viewWidth - width) / 2f +
        (width - viewWidth).coerceAtLeast(0) / 2f * pan.x.coerceIn(-1f, 1f)).roundToInt()
    val y = ((viewHeight - height) / 2f +
        (height - viewHeight).coerceAtLeast(0) / 2f * pan.y.coerceIn(-1f, 1f)).roundToInt()
    return RedactViewport(x, y, width, height, viewWidth, viewHeight)
}

internal fun redactDecodeSize(width: Int, height: Int): Pair<Int, Int> {
    require(width > 0 && height > 0)
    val scale = minOf(1.0, REDACT_MAX_EDGE.toDouble() / maxOf(width, height),
        sqrt(REDACT_MAX_PIXELS.toDouble() / (width.toDouble() * height)))
    return (width * scale).toInt().coerceAtLeast(1) to (height * scale).toInt().coerceAtLeast(1)
}
