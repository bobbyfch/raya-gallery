package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.NormalizedCrop
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal enum class EditorCropAspect(val width: Int, val height: Int) {
    Free(0, 0),
    Original(0, 0),
    Square(1, 1),
    Portrait(4, 5),
    Story(9, 16),
    Photo(3, 2),
    Widescreen(16, 9),
    ;

    val label: String get() = "$width:$height"
}

internal data class EditorPixelCrop(val left: Int, val top: Int, val right: Int, val bottom: Int)

/** Preserve the subject center and covered area; move only enough to stay on the photo. */
internal fun fitEditorCrop(
    crop: NormalizedCrop,
    aspect: EditorCropAspect,
    sourceAspect: Float,
    rotationQuarters: Int,
): NormalizedCrop {
    if (aspect == EditorCropAspect.Free || !sourceAspect.isFinite() || sourceAspect <= 0f) return crop
    if (!(crop.width > 0f && crop.height > 0f)) return crop
    val normalizedRatio = if (aspect == EditorCropAspect.Original) {
        1.0
    } else {
        val rawRatio = if (rotationQuarters % 2 == 0) aspect.width.toDouble() / aspect.height
        else aspect.height.toDouble() / aspect.width
        rawRatio / sourceAspect
    }
    val area = (crop.width.toDouble() * crop.height).coerceIn(0.0, 1.0)
    val height = min(sqrt(area / normalizedRatio), min(1.0, 1.0 / normalizedRatio))
    val width = min(1.0, height * normalizedRatio)
    val left = (((crop.left + crop.right) / 2.0) - width / 2.0).coerceIn(0.0, 1.0 - width)
    val top = (((crop.top + crop.bottom) / 2.0) - height / 2.0).coerceIn(0.0, 1.0 - height)
    return NormalizedCrop(left.toFloat(), top.toFloat(), (left + width).toFloat(), (top + height).toFloat())
}

/** Use integer multiples for known aspect ratios so the saved copy follows the preview. */
internal fun editorPixelCrop(
    sourceWidth: Int,
    sourceHeight: Int,
    crop: NormalizedCrop,
    aspect: EditorCropAspect,
    rotationQuarters: Int,
): EditorPixelCrop {
    require(sourceWidth > 0 && sourceHeight > 0)
    val fitted = fitEditorCrop(crop, aspect, sourceWidth.toFloat() / sourceHeight, rotationQuarters)
    val left = (fitted.left * sourceWidth).roundToInt().coerceIn(0, sourceWidth - 1)
    val top = (fitted.top * sourceHeight).roundToInt().coerceIn(0, sourceHeight - 1)
    val right = (fitted.right * sourceWidth).roundToInt().coerceIn(left + 1, sourceWidth)
    val bottom = (fitted.bottom * sourceHeight).roundToInt().coerceIn(top + 1, sourceHeight)
    if (aspect.width == 0 || aspect.height == 0) return EditorPixelCrop(left, top, right, bottom)

    val w = if (rotationQuarters % 2 == 0) aspect.width else aspect.height
    val h = if (rotationQuarters % 2 == 0) aspect.height else aspect.width
    val desired = min((fitted.width * sourceWidth / w).toDouble(), (fitted.height * sourceHeight / h).toDouble())
    // One source pixel of edge rounding is expected; don't lose a full ratio unit to float noise.
    val tolerance = min(1.0 / w, 1.0 / h)
    val scale = floor(desired + tolerance).toInt().coerceAtMost(min(sourceWidth / w, sourceHeight / h))
    if (scale <= 0) return EditorPixelCrop(left, top, right, bottom)
    val width = scale * w
    val height = scale * h
    val exactLeft = (((fitted.left + fitted.right) * sourceWidth - width) / 2f)
        .roundToInt().coerceIn(0, sourceWidth - width)
    val exactTop = (((fitted.top + fitted.bottom) * sourceHeight - height) / 2f)
        .roundToInt().coerceIn(0, sourceHeight - height)
    return EditorPixelCrop(exactLeft, exactTop, exactLeft + width, exactTop + height)
}

internal enum class EditorCropHandle {
    TopLeft, Top, TopRight, Right, BottomRight, Bottom, BottomLeft, Left,
}

/**
 * Handle di tepi pratinjau crop. Pratinjau menampilkan wilayah crop memenuhi
 * kotak, jadi tepi kotak adalah tepi crop. Zona sentuh diberikan pemanggil
 * sebagai fraksi kotak (target minimal 44dp).
 */
internal fun editorCropHandleAt(
    xFraction: Float,
    yFraction: Float,
    edgeXFraction: Float,
    edgeYFraction: Float,
): EditorCropHandle? {
    if (!xFraction.isFinite() || !yFraction.isFinite()) return null
    val left = xFraction <= edgeXFraction
    val right = xFraction >= 1f - edgeXFraction
    val top = yFraction <= edgeYFraction
    val bottom = yFraction >= 1f - edgeYFraction
    return when {
        top && left -> EditorCropHandle.TopLeft
        top && right -> EditorCropHandle.TopRight
        bottom && left -> EditorCropHandle.BottomLeft
        bottom && right -> EditorCropHandle.BottomRight
        top -> EditorCropHandle.Top
        bottom -> EditorCropHandle.Bottom
        left -> EditorCropHandle.Left
        right -> EditorCropHandle.Right
        else -> null
    }
}

private fun sourceToDisplayPoint(x: Float, y: Float, rotationQuarters: Int, flipped: Boolean): Pair<Float, Float> {
    val fx = if (flipped) 1f - x else x
    return when (rotationQuarters and 3) {
        1 -> (1f - y) to fx
        2 -> (1f - fx) to (1f - y)
        3 -> y to (1f - fx)
        else -> fx to y
    }
}

private fun displayToSourcePoint(x: Float, y: Float, rotationQuarters: Int, flipped: Boolean): Pair<Float, Float> {
    val (ux, uy) = when (rotationQuarters and 3) {
        1 -> y to (1f - x)
        2 -> (1f - x) to (1f - y)
        3 -> (1f - y) to x
        else -> x to y
    }
    return (if (flipped) 1f - ux else ux) to uy
}

private fun transformCrop(
    crop: NormalizedCrop,
    transform: (Float, Float) -> Pair<Float, Float>,
): NormalizedCrop {
    val corners = listOf(
        transform(crop.left, crop.top),
        transform(crop.right, crop.top),
        transform(crop.left, crop.bottom),
        transform(crop.right, crop.bottom),
    )
    return NormalizedCrop(
        corners.minOf { it.first }, corners.minOf { it.second },
        corners.maxOf { it.first }, corners.maxOf { it.second },
    )
}

/**
 * Tarik handle crop. [dxBox]/[dyBox] adalah delta gerak sebagai fraksi kotak
 * pratinjau (kotak = wilayah crop saat ini). Rasio terkunci mempertahankan
 * rasio tampil saat tarikan dimulai; bebas mengubah tiap sisi sendiri.
 * Hasil selalu di dalam foto dengan ukuran minimum [minSize].
 */
internal fun dragEditorCrop(
    crop: NormalizedCrop,
    handle: EditorCropHandle,
    dxBox: Float,
    dyBox: Float,
    rotationQuarters: Int,
    flipped: Boolean,
    lockAspect: Boolean,
    minSize: Float = 0.04f,
): NormalizedCrop {
    if (!dxBox.isFinite() || !dyBox.isFinite()) return crop
    val display = transformCrop(crop) { x, y -> sourceToDisplayPoint(x, y, rotationQuarters, flipped) }
    if (display.width <= 0f || display.height <= 0f) return crop
    val dx = dxBox * display.width
    val dy = dyBox * display.height
    val min = minSize.coerceIn(0.01f, 1f)
    var left = display.left
    var top = display.top
    var right = display.right
    var bottom = display.bottom
    val movesLeft = handle == EditorCropHandle.TopLeft || handle == EditorCropHandle.Left ||
        handle == EditorCropHandle.BottomLeft
    val movesRight = handle == EditorCropHandle.TopRight || handle == EditorCropHandle.Right ||
        handle == EditorCropHandle.BottomRight
    val movesTop = handle == EditorCropHandle.TopLeft || handle == EditorCropHandle.Top ||
        handle == EditorCropHandle.TopRight
    val movesBottom = handle == EditorCropHandle.BottomLeft || handle == EditorCropHandle.Bottom ||
        handle == EditorCropHandle.BottomRight
    // Crop sah bisa lebih tipis dari min (panorama aspek 1:1/9:16 di tepi):
    // batas coerce tidak boleh membentuk rentang kosong yang melempar
    // IllegalArgumentException. Dimensi tipis dipertahankan apa adanya.
    if (movesLeft) left = (left + dx).coerceIn(0f, maxOf(0f, right - min))
    if (movesRight) right = (right + dx).coerceIn(minOf(1f, left + min), 1f)
    if (movesTop) top = (top + dy).coerceIn(0f, maxOf(0f, bottom - min))
    if (movesBottom) bottom = (bottom + dy).coerceIn(minOf(1f, top + min), 1f)
    if (lockAspect) {
        val ratio = display.width / display.height
        val corner = (movesLeft || movesRight) && (movesTop || movesBottom)
        if (corner) {
            // Skala dari sudut berlawanan yang diam, ikuti sumbu dominan.
            val anchorX = if (movesLeft) display.right else display.left
            val anchorY = if (movesTop) display.bottom else display.top
            var w = right - left
            var h = bottom - top
            if (w / ratio > h) h = w / ratio else w = h * ratio
            val maxW = if (movesLeft) anchorX else 1f - anchorX
            val maxH = if (movesTop) anchorY else 1f - anchorY
            val fit = min(1f, min(maxW / w, maxH / h))
            w = (w * fit).coerceAtLeast(minOf(min, display.width))
            h = w / ratio
            left = if (movesLeft) anchorX - w else anchorX
            right = left + w
            top = if (movesTop) anchorY - h else anchorY
            bottom = top + h
        } else if (movesLeft || movesRight) {
            val h = ((right - left) / ratio).coerceIn(minOf(min, display.height), 1f)
            val cy = (display.top + display.bottom) / 2f
            top = (cy - h / 2f).coerceIn(0f, 1f - h)
            bottom = top + h
        } else if (movesTop || movesBottom) {
            val w = ((bottom - top) * ratio).coerceIn(minOf(min, display.width), 1f)
            val cx = (display.left + display.right) / 2f
            left = (cx - w / 2f).coerceIn(0f, 1f - w)
            right = left + w
        }
    }
    // Jangan paksa minimum di sini: crop panorama yang sah bisa lebih
    // tipis dari min dan memperluasnya merusak rasio terkunci.
    val dragged = NormalizedCrop(
        left.coerceIn(0f, 1f), top.coerceIn(0f, 1f),
        right.coerceIn(0f, 1f), bottom.coerceIn(0f, 1f),
    )
    if (dragged.width <= 0f || dragged.height <= 0f) return crop
    return transformCrop(dragged) { x, y -> displayToSourcePoint(x, y, rotationQuarters, flipped) }
}
