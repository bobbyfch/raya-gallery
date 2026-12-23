package com.limaraya.raya.feature.memories

import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.SlideshowStyle
import kotlin.math.abs

internal const val SLIDESHOW_DISSOLVE_MS = 320
internal const val SLIDESHOW_DISSOLVE_WAIT_MS = 450L
internal const val SLIDESHOW_PAN_SCALE = 1.06f

/** Motion preference wins, including system reduced animation represented by Off. */
internal fun effectiveSlideshowStyle(style: SlideshowStyle, motion: MotionMode): SlideshowStyle =
    if (motion == MotionMode.Penuh) style else SlideshowStyle.Slide

internal fun slideshowCanDissolve(
    style: SlideshowStyle,
    motion: MotionMode,
    fromStill: Boolean,
    toStill: Boolean,
    adjacent: Boolean,
): Boolean = effectiveSlideshowStyle(style, motion) == SlideshowStyle.Dissolve &&
    fromStill && toStill && adjacent

internal data class PhotoPrintPose(val scale: Float, val rotation: Float, val dropFraction: Float, val alpha: Float)

/** Bounded transform only; no layout resize, shadow animation or randomized motion. */
internal fun photoPrintPose(offset: Float, rtl: Boolean): PhotoPrintPose {
    val bounded = offset.takeIf(Float::isFinite)?.coerceIn(-1f, 1f) ?: 0f
    val distance = abs(bounded)
    if (distance == 0f) return PhotoPrintPose(1f, 0f, 0f, 1f)
    return PhotoPrintPose(
        scale = 1f - .08f * distance,
        rotation = bounded * (if (rtl) -6f else 6f),
        dropFraction = .07f * distance,
        alpha = 1f - .28f * distance,
    )
}
