package com.limaraya.raya.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Bounded, convex destination quad in Android setPolyToPoly order: TL, TR, BR, BL. */
internal fun editorPerspectiveQuad(
    width: Float,
    height: Float,
    horizontal: Float,
    vertical: Float,
): FloatArray {
    val halfW = halfExtent(width)
    val halfH = halfExtent(height)
    val pinX = boundedPerspective(horizontal)
    val pinY = boundedPerspective(vertical)

    fun x(sx: Float, sy: Float): Float = sx * halfW * (1f - max(0f, sy * pinY))
    fun y(sx: Float, sy: Float): Float = sy * halfH * (1f - max(0f, sx * pinX))

    return floatArrayOf(
        x(-1f, -1f), y(-1f, -1f),
        x(1f, -1f), y(1f, -1f),
        x(1f, 1f), y(1f, 1f),
        x(-1f, 1f), y(-1f, 1f),
    )
}

/**
 * Coordinates are centered: use width/height of the rotated output crop and
 * apply the same transform after orientation in preview/export. At ±100% only
 * one edge shrinks by 22%; adjacent edge shrink still leaves a convex quad.
 * Source points are [editorPerspectiveQuad] with both adjustments zero.
 */
internal fun hasEditorPerspective(horizontal: Float, vertical: Float): Boolean =
    boundedPerspective(horizontal) != 0f || boundedPerspective(vertical) != 0f

private fun boundedPerspective(value: Float): Float =
    if (value.isFinite()) {
        val normalized = value.coerceIn(-1f, 1f)
        normalized * (0.5f + 0.5f * abs(normalized)) * 0.22f
    } else 0f

private fun halfExtent(value: Float): Float =
    if (value.isFinite() && value > 0f) value.coerceIn(1f, 32_768f) * 0.5f else 0.5f

/** All fields use integer pixels in the oriented output coordinate space. */
internal data class EditorCanvasFit(
    val width: Int,
    val height: Int,
    val left: Int,
    val top: Int,
    val contentWidth: Int,
    val contentHeight: Int,
) {
    val right: Int get() = left + contentWidth
    val bottom: Int get() = top + contentHeight
    val padded: Boolean get() = contentWidth != width || contentHeight != height
}

internal const val EDITOR_CANVAS_NEUTRAL: Int = 0xFFF1F0ED.toInt()

/**
 * Fits all content without stretching; positive planar ratios are width/height.
 * A ratio of null preserves original framing. Use [rotationQuarters] only when
 * input dimensions are still in source orientation. Canvas can grow around the
 * margins, never enlarge the content; oversize requests shrink proportionally.
 */
internal fun editorCanvasFit(
    width: Int,
    height: Int,
    ratio: Float?,
    rotationQuarters: Int = 0,
    maxEdge: Int = 8192,
    maxPixels: Long = 24_000_000L,
): EditorCanvasFit {
    val rotated = rotationQuarters % 2 != 0
    val imageW = (if (rotated) height else width).coerceAtLeast(1).toDouble()
    val imageH = (if (rotated) width else height).coerceAtLeast(1).toDouble()
    val requestedRatio = ratio?.takeIf { it.isFinite() && it in 0.25f..4f }?.toDouble()
    val frameW = if (requestedRatio == null) imageW else max(imageW, imageH * requestedRatio)
    val frameH = if (requestedRatio == null) imageH else max(imageH, imageW / requestedRatio)
    val edge = maxEdge.coerceIn(1, 32_768)
    val budget = maxPixels.coerceIn(1L, edge.toLong() * edge)
    val scale = minOf(1.0, edge / max(frameW, frameH), sqrt(budget / (frameW * frameH)))
    // Rounding preserves ordinary target ratios; cap the second edge by the remaining
    // pixel budget in case a dimension rounded upward at the exact limit.
    val outW = (frameW * scale).roundToInt().coerceIn(1, minOf(edge.toLong(), budget).toInt())
    val outH = (frameH * scale).roundToInt().coerceIn(1, minOf(edge.toLong(), budget / outW).toInt())
    val contentScale = minOf(1.0, outW / imageW, outH / imageH)
    val fittedW = (imageW * contentScale).roundToInt().coerceIn(1, outW)
    val fittedH = (imageH * contentScale).roundToInt().coerceIn(1, outH)
    return EditorCanvasFit(outW, outH, (outW - fittedW) / 2, (outH - fittedH) / 2, fittedW, fittedH)
}
