package com.limaraya.raya.ui.components

/** Shared visual tokens for every passive media badge. */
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

/**
 * Both thumbnail edges are packed together. The measured lower rail uses the
 * space left by actual top rows, rather than suppressing format/quality solely
 * because the grid is dense. Time/GIF owns the trailing lower corner; favorite
 * owns the trailing upper corner. If even a compact rail cannot physically
 * fit, the caller still exposes every badge through its accessible label.
 */
internal fun thumbnailBadgeRailPositions(
    width: Int,
    height: Int,
    topWidths: List<Int>,
    bottomWidths: List<Int>,
    rowHeight: Int,
    gap: Int,
    topTrailing: Boolean,
    bottomTrailing: Boolean,
    reservedTopHeight: Int = 0,
): List<ThumbnailBadgePosition?> {
    if (width <= 0 || height < rowHeight || rowHeight <= 0 || gap < 0) {
        return List(topWidths.size + bottomWidths.size) { null }
    }
    val stride = rowHeight + gap
    val availableRows = 1 + (height - rowHeight) / stride
    if (reservedTopHeight > 0) {
        // The marking control owns this vertical region. A very short tile
        // may have zero safe rows; never force duration under the control.
        val lowerHeight = (height - reservedTopHeight).coerceAtLeast(0)
        val lowerRows = if (lowerHeight < rowHeight) 0 else 1 + (lowerHeight - rowHeight) / stride
        return List<ThumbnailBadgePosition?>(topWidths.size) { null } +
            packBadgeRows(width, bottomWidths, lowerRows, stride, gap, bottomTrailing)
                .map { it?.copy(y = height - rowHeight - it.y) }
    }
    if (topWidths.isEmpty()) {
        return packBadgeRows(width, bottomWidths, availableRows, stride, gap, bottomTrailing)
            .map { it?.copy(y = height - rowHeight - it.y) }
    }
    if (bottomWidths.isEmpty()) return packBadgeRows(width, topWidths, minOf(2, availableRows), stride, gap, topTrailing)

    // Try a second upper row only when some upper labels do not fit. Keep
    // the geometry that shows more actual badges, without sacrificing time.
    fun candidate(upperBudget: Int): List<ThumbnailBadgePosition?> {
        val upper = packBadgeRows(width, topWidths, upperBudget, stride, gap, topTrailing)
        val occupiedTopRows = upper.filterNotNull().maxOfOrNull { it.y / stride + 1 } ?: 0
        val lower = packBadgeRows(width, bottomWidths,
            availableRows - occupiedTopRows, stride, gap, bottomTrailing)
        return upper + lower.map { it?.copy(y = height - rowHeight - it.y) }
    }
    val first = candidate(minOf(1, availableRows - 1))
    if (availableRows < 3 || first.take(topWidths.size).all { it != null }) return first
    val second = candidate(2)
    return if (second.count { it != null } > first.count { it != null }) second else first
}

/** Greedy packing in logical start/end order, reserving the trailing chip first
 * so a long duration cannot receive only the remaining fraction of a tile. */
private fun packBadgeRows(
    width: Int,
    widths: List<Int>,
    maxRows: Int,
    stride: Int,
    gap: Int,
    trailing: Boolean,
): List<ThumbnailBadgePosition?> {
    if (widths.isEmpty() || maxRows <= 0) return List(widths.size) { null }
    // At most one row per chip; large media cards never allocate unbounded arrays.
    val rows = minOf(maxRows, widths.size)
    val occupied = IntArray(rows)
    val limits = IntArray(rows) { width }
    val positions = MutableList<ThumbnailBadgePosition?>(widths.size) { null }
    if (trailing && widths.last() in 1..width) {
        val x = width - widths.last()
        positions[widths.lastIndex] = ThumbnailBadgePosition(x, 0)
        limits[0] = (x - gap).coerceAtLeast(0)
    }
    for ((index, badgeWidth) in widths.withIndex()) {
        if (positions[index] != null || badgeWidth !in 1..width) continue
        for (row in occupied.indices) {
            val x = occupied[row] + if (occupied[row] > 0) gap else 0
            if (x + badgeWidth > limits[row]) continue
            positions[index] = ThumbnailBadgePosition(x, row * stride)
            occupied[row] = x + badgeWidth
            break
        }
    }
    return positions
}
