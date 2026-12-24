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

/** One set of visual tokens for every passive media badge. */
internal enum class ThumbnailBadgeScale(
    val heightDp: Int, val textSp: Int, val iconDp: Int, val paddingDp: Int,
    val insetDp: Int, val gapDp: Int, val radiusDp: Int,
) {
    Regular(18, 10, 11, 4, 4, 3, 5),
    Compact(14, 8, 9, 2, 2, 2, 4),
}

internal fun thumbnailBadgeScale(compact: Boolean) =
    if (compact) ThumbnailBadgeScale.Compact else ThumbnailBadgeScale.Regular

internal data class ThumbnailBadgePosition(val x: Int, val y: Int)

/** Packs leading AI/GPS chips and one trailing favorite. At most two rows,
 * without colliding with each other or consuming the entire thumbnail. */
internal fun thumbnailTopBadgePositions(
    width: Int, height: Int, widths: List<Int>, rowHeight: Int, gap: Int, trailing: Boolean,
): List<ThumbnailBadgePosition?> {
    val occupied = IntArray(2)
    val result = MutableList<ThumbnailBadgePosition?>(widths.size) { null }
    for ((index, badgeWidth) in widths.withIndex()) {
        for (row in occupied.indices) {
            val y = row * (rowHeight + gap)
            if (y + rowHeight > height || badgeWidth > width) continue
            val next = occupied[row] + if (occupied[row] > 0) gap else 0
            if (next + badgeWidth > width) continue
            val x = if (trailing && index == widths.lastIndex) width - badgeWidth else next
            result[index] = ThumbnailBadgePosition(x, y)
            occupied[row] = x + badgeWidth
            break
        }
    }
    return result
}
