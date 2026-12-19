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
