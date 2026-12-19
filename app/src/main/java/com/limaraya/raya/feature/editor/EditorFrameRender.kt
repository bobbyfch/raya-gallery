package com.limaraya.raya.feature.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.limaraya.raya.data.EditorCanvasFit
import com.limaraya.raya.data.editorPerspectiveQuad
import com.limaraya.raya.data.hasEditorPerspective

/** Writes the same bounded framing transform into a preview or an export. */
internal fun drawEditorFramedBitmap(
    canvas: Canvas,
    source: Bitmap,
    crop: Rect,
    frame: EditorCanvasFit,
    rotationQuarters: Int,
    flipped: Boolean,
    straightenDegrees: Float,
    horizontal: Float,
    vertical: Float,
    paint: Paint,
) {
    val rotated = rotationQuarters % 2 != 0
    val orientedW = frame.contentWidth.toFloat()
    val orientedH = frame.contentHeight.toFloat()
    val srcW = if (rotated) orientedH else orientedW
    val srcH = if (rotated) orientedW else orientedH
    val saved = canvas.save()
    try {
        canvas.clipRect(frame.left, frame.top, frame.right, frame.bottom)
        canvas.concat(editorFrameTransform(crop, frame, rotationQuarters, flipped, straightenDegrees, horizontal, vertical))
        canvas.drawBitmap(source, crop, RectF(-srcW / 2f, -srcH / 2f, srcW / 2f, srcH / 2f), paint)
    } finally {
        canvas.restoreToCount(saved)
    }
}

private fun editorFrameTransform(
    crop: Rect, frame: EditorCanvasFit, rotationQuarters: Int, flipped: Boolean,
    straightenDegrees: Float, horizontal: Float, vertical: Float,
): Matrix = Matrix().apply {
    val w = frame.contentWidth.toFloat()
    val h = frame.contentHeight.toFloat()
    setTranslate(frame.left + w / 2f, frame.top + h / 2f)
    if (hasEditorPerspective(horizontal, vertical)) {
        val from = editorPerspectiveQuad(w, h, 0f, 0f)
        val to = editorPerspectiveQuad(w, h, horizontal, vertical)
        Matrix().also { projection ->
            if (projection.setPolyToPoly(from, 0, to, 0, 4)) preConcat(projection)
        }
    }
    val zoom = editorStraightenCover(crop.width().coerceAtLeast(1).toFloat(), crop.height().coerceAtLeast(1).toFloat(), straightenDegrees)
    preRotate(rotationQuarters * 90f + straightenDegrees)
    preScale((if (flipped) -1f else 1f) * zoom, zoom)
}

/** Map a tap through the exact frame transform; padding is deliberately not sampleable. */
internal fun sampleEditorFrame(
    source: Bitmap, crop: Rect, frame: EditorCanvasFit, rotationQuarters: Int, flipped: Boolean,
    straightenDegrees: Float, horizontal: Float, vertical: Float, normalizedX: Float, normalizedY: Float,
): IntArray {
    if (!normalizedX.isFinite() || !normalizedY.isFinite() || normalizedX !in 0f..1f || normalizedY !in 0f..1f) return intArrayOf()
    val frameX = normalizedX * frame.width
    val frameY = normalizedY * frame.height
    if (frameX < frame.left || frameX >= frame.right || frameY < frame.top || frameY >= frame.bottom) return intArrayOf()
    val inverse = Matrix()
    if (!editorFrameTransform(crop, frame, rotationQuarters, flipped, straightenDegrees, horizontal, vertical).invert(inverse))
        return intArrayOf()
    val p = floatArrayOf(frameX, frameY)
    inverse.mapPoints(p)
    val rotated = rotationQuarters % 2 != 0
    val w = if (rotated) frame.contentHeight.toFloat() else frame.contentWidth.toFloat()
    val h = if (rotated) frame.contentWidth.toFloat() else frame.contentHeight.toFloat()
    val x = p[0] / w + 0.5f
    val y = p[1] / h + 0.5f
    if (!x.isFinite() || !y.isFinite() || x !in 0f..<1f || y !in 0f..<1f) return intArrayOf()
    val sx = crop.left + (crop.width() * x).toInt().coerceAtMost(crop.width() - 1)
    val sy = crop.top + (crop.height() * y).toInt().coerceAtMost(crop.height() - 1)
    val loX = (sx - 2).coerceAtLeast(crop.left)
    val loY = (sy - 2).coerceAtLeast(crop.top)
    val sw = (sx + 3).coerceAtMost(crop.right) - loX
    val sh = (sy + 3).coerceAtMost(crop.bottom) - loY
    return IntArray(sw * sh).also { source.getPixels(it, 0, sw, loX, loY, sw, sh) }
}
