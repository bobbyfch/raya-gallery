package com.limaraya.raya.ui.components

/** Measured badge widths decide the placement; duration is never allocated a
 * fractional share of a cell. Secondary labels yield when height is too small. */
internal enum class ThumbnailBadgePlacement { Inline, Stack, EndOnly }

internal fun thumbnailBadgePlacement(
    width: Int, height: Int, startWidth: Int, startHeight: Int,
    endWidth: Int, endHeight: Int, gap: Int,
): ThumbnailBadgePlacement = when {
    startWidth + gap + endWidth <= width -> ThumbnailBadgePlacement.Inline
    startHeight + gap + endHeight <= height -> ThumbnailBadgePlacement.Stack
    else -> ThumbnailBadgePlacement.EndOnly
}
