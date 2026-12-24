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

internal const val REDACT_MAX_PHOTOS = 6
internal const val REDACT_MAX_BRUSH_POINTS = 2048

internal enum class RedactShape { Rectangle, Oval, Brush }
internal enum class RedactEffect { Solid, Mosaic, Blur }

/** Brush points are relative to their bounding box, making resize/move lossless. */
internal data class RedactRegion(
    val box: RedactBox,
    val shape: RedactShape = RedactShape.Rectangle,
    val effect: RedactEffect = RedactEffect.Solid,
    val strength: Int = 70,
    val brushPoints: List<RedactPoint> = emptyList(),
    val brushRatio: Float = 0f,
) {
    init {
        require(strength in 1..100)
        if (shape == RedactShape.Brush) {
            require(brushPoints.size in 1..REDACT_MAX_BRUSH_POINTS)
            require(brushPoints.all { it.x in 0f..1f && it.y in 0f..1f })
            require(brushRatio.isFinite() && brushRatio > 0f && brushRatio <= 2f)
        } else require(brushPoints.isEmpty() && brushRatio == 0f)
    }

    fun brushPoint(point: RedactPoint) = RedactPoint(
        box.left + point.x * (box.right - box.left),
        box.top + point.y * (box.bottom - box.top),
    )
}

/** A brush has real width in both axes and is clipped only to the image's edges. */
internal fun redactBrush(
    path: List<RedactPoint>, imageWidth: Int, imageHeight: Int, diameterPx: Float,
    effect: RedactEffect, strength: Int,
): RedactRegion? {
    if (path.isEmpty() || path.size > REDACT_MAX_BRUSH_POINTS || imageWidth <= 0 || imageHeight <= 0 ||
        !diameterPx.isFinite() || diameterPx <= 0f || path.any { !it.x.isFinite() || !it.y.isFinite() }) return null
    val dx = diameterPx / (imageWidth * 2f)
    val dy = diameterPx / (imageHeight * 2f)
    val points = path.map { RedactPoint(it.x.coerceIn(0f, 1f), it.y.coerceIn(0f, 1f)) }
    val box = RedactBox.from(
        RedactPoint(points.minOf { it.x } - dx, points.minOf { it.y } - dy),
        RedactPoint(points.maxOf { it.x } + dx, points.maxOf { it.y } + dy),
    ) ?: return null
    val width = box.right - box.left
    val height = box.bottom - box.top
    val local = points.map { RedactPoint(
        ((it.x - box.left) / width).coerceIn(0f, 1f),
        ((it.y - box.top) / height).coerceIn(0f, 1f),
    ) }
    val ratio = (diameterPx / min(width * imageWidth, height * imageHeight)).coerceIn(.001f, 2f)
    return RedactRegion(box, RedactShape.Brush, effect, strength, local, ratio)
}

/** All cosmetic effects first, then opaque solid masks. Overlaps cannot uncover solid areas. */
internal fun redactRenderOrder(regions: List<RedactRegion>): List<RedactRegion> =
    regions.sortedBy { it.effect == RedactEffect.Solid }

/** Bounded edit history; redo discarded after a new edit, one gesture = one step. */
internal data class RedactEdits(
    val regions: List<RedactRegion> = emptyList(),
    val undo: List<List<RedactRegion>> = emptyList(),
    val redo: List<List<RedactRegion>> = emptyList(),
) {
    fun commit(next: List<RedactRegion>): RedactEdits =
        if (next == regions || next.size > REDACT_MAX_BOXES) this
        else RedactEdits(next.toList(), (undo + listOf(regions)).takeLast(32), emptyList())
    fun undoStep(): RedactEdits = undo.lastOrNull()?.let {
        RedactEdits(it, undo.dropLast(1), (redo + listOf(regions)).takeLast(32))
    } ?: this
    fun redoStep(): RedactEdits = redo.lastOrNull()?.let {
        RedactEdits(it, (undo + listOf(regions)).takeLast(32), redo.dropLast(1))
    } ?: this
}

internal data class RedactTransform(val zoom: Float = 1f, val pan: RedactPoint = RedactPoint(0f, 0f))

/** Pinch preserves the image point under the centroid and bounds each axis. */
internal fun redactPinch(
    viewWidth: Int, viewHeight: Int, imageWidth: Int, imageHeight: Int,
    current: RedactTransform, oldCenter: RedactPoint, nextCenter: RedactPoint, factor: Float,
): RedactTransform {
    if (!factor.isFinite() || factor <= 0f || !nextCenter.x.isFinite() || !nextCenter.y.isFinite()) return current
    val before = redactViewport(viewWidth, viewHeight, imageWidth, imageHeight, current.zoom, current.pan)
        ?: return current
    val anchor = before.normalize(oldCenter.x, oldCenter.y, clamp = true) ?: return current
    val nextZoom = (current.zoom * factor).coerceIn(1f, 4f)
    val centered = redactViewport(viewWidth, viewHeight, imageWidth, imageHeight, nextZoom) ?: return current
    fun axis(target: Float, norm: Float, image: Int, view: Int): Float {
        val overflow = (image - view) / 2f
        return if (overflow <= 0f) 0f else ((target - norm * image + overflow) / overflow).coerceIn(-1f, 1f)
    }
    return RedactTransform(nextZoom, RedactPoint(
        axis(nextCenter.x, anchor.x, centered.width, viewWidth),
        axis(nextCenter.y, anchor.y, centered.height, viewHeight),
    ))
}

/** Maximum width/height of sampled grids is bounded even on long canvas regions. */
internal fun redactEffectGrid(width: Int, height: Int, strength: Int): Pair<Int, Int> {
    require(width > 0 && height > 0)
    val fraction = strength.coerceIn(1, 100) / 100f
    val step = (2f + min(width, height) * (.015f + .36f * fraction * fraction)).coerceIn(2f, 320f)
    return (ceil(width / step).toInt().coerceIn(1, 512) to ceil(height / step).toInt().coerceIn(1, 512))
}
