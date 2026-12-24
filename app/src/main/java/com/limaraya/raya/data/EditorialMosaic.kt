package com.limaraya.raya.data

import kotlin.math.roundToInt

/** Deterministic, bounded two-row editorial blocks. No bitmap analysis, no
 * reordering, and no content-driven geometry changes while scrolling. */
internal enum class MosaicShape { Wide, Tall, Standard, Ordinary }

internal fun mosaicShape(width: Int, height: Int, screenshot: Boolean, unsupported: Boolean = false): MosaicShape {
    if (screenshot || unsupported || width <= 0 || height <= 0) return MosaicShape.Ordinary
    val ratio = width.toDouble() / height
    return when {
        ratio >= 1.46 -> MosaicShape.Wide
        ratio <= 0.74 -> MosaicShape.Tall
        else -> MosaicShape.Standard
    }
}

internal data class MosaicTile(val offset: Int, val column: Int, val row: Int, val columns: Int = 1, val rows: Int = 1)
internal data class EditorialBlock(
    val start: Int, val tracks: Int, val rows: Int, val tiles: List<MosaicTile>,
    val aspectRatios: List<Float>? = null,
) {
    val count: Int get() = tiles.size
}

private fun MosaicShape.span(): Pair<Int, Int> = when (this) {
    MosaicShape.Wide -> 2 to 1
    MosaicShape.Tall -> 1 to 2
    MosaicShape.Standard -> 2 to 2
    MosaicShape.Ordinary -> 1 to 1
}

/** Group boundary is never crossed; short tails use normal tiles rather than
 * stretching one lonely screenshot/thumbnail into a full-width hero. */
internal fun planEditorialMosaic(
    start: Int, end: Int, preferredColumns: Int,
    shapeAt: (Int) -> MosaicShape,
    check: (() -> Unit)? = null,
): List<EditorialBlock> {
    if (start >= end) return emptyList()
    val columns = preferredColumns.coerceIn(2, 12)
    val tracks = columns + 1
    val blocks = ArrayList<EditorialBlock>()
    var cursor = start
    while (cursor < end) {
        if (blocks.size % 64 == 0) check?.invoke()
        val remaining = end - cursor
        // One hero per block at most. Alternate the first two positions so
        // large cells can lead or follow a small photo; never reorder entries.
        val candidates = if (blocks.size % 2 == 0) listOf(0, 1) else listOf(1, 0)
        val hero = candidates.firstOrNull { offset ->
            if (offset >= remaining) false else {
                val (w, h) = shapeAt(cursor + offset).span()
                w * h > 1 && offset + w <= tracks && remaining >= tracks * 2 - (w * h - 1)
            }
        }
        if (hero == null) {
            val take = minOf(columns, remaining)
            blocks += EditorialBlock(cursor, columns, 1, List(take) { MosaicTile(it, it, 0) })
            cursor += take
            continue
        }
        val (heroW, heroH) = shapeAt(cursor + hero).span()
        val count = tracks * 2 - (heroW * heroH - 1)
        val used = BooleanArray(tracks * 2)
        val tiles = ArrayList<MosaicTile>(count)
        for (offset in 0 until count) {
            val cell = used.indexOfFirst { !it }
            val x = cell % tracks
            val y = cell / tracks
            val w = if (offset == hero) heroW else 1
            val h = if (offset == hero) heroH else 1
            for (row in y until y + h) for (col in x until x + w) used[row * tracks + col] = true
            tiles += MosaicTile(offset, x, y, w, h)
        }
        blocks += EditorialBlock(cursor, tracks, 2, tiles)
        cursor += count
    }
    return blocks
}

/** Justified rows keep chronological reading order and show the full actual
 * media aspect. Extremely wide/tall files use Fit in a bounded tile. */
internal fun planOriginalAspectRows(
    start: Int, end: Int, preferredColumns: Int,
    aspectAt: (Int) -> Float, check: (() -> Unit)? = null,
): List<EditorialBlock> {
    if (start >= end) return emptyList()
    val columns = preferredColumns.coerceIn(2, 12)
    val result = ArrayList<EditorialBlock>()
    var cursor = start
    while (cursor < end) {
        if (result.size % 64 == 0) check?.invoke()
        val ratios = ArrayList<Float>()
        var sum = 0f
        while (cursor + ratios.size < end && ratios.size < columns + 2) {
            val raw = aspectAt(cursor + ratios.size)
            val ratio = if (raw.isFinite() && raw > 0f) raw.coerceIn(0.5f, 2.5f) else 1f
            if (ratios.isNotEmpty() && kotlin.math.abs(sum - columns) < kotlin.math.abs(sum + ratio - columns)) break
            ratios += ratio
            sum += ratio
            if (sum >= columns) break
        }
        result += EditorialBlock(cursor, columns, 1, List(ratios.size) { MosaicTile(it, it, 0) }, ratios)
        cursor += ratios.size
    }
    return result
}

internal data class MosaicRect(val x: Int, val y: Int, val width: Int, val height: Int) {
    fun contains(px: Float, py: Float): Boolean =
        px >= x && px < x + width && py >= y && py < y + height
}
internal data class MosaicGeometry(val height: Int, val rects: List<MosaicRect>)

/** Integer tracks align exactly at both outer edges and share the same gutter.
 * The renderer and drag-hit detector use this same computation. */
internal fun mosaicGeometry(block: EditorialBlock, widthPx: Int, spacingPx: Int, rtl: Boolean = false): MosaicGeometry {
    val width = widthPx.coerceAtLeast(1)
    block.aspectRatios?.let { ratios ->
        val gap = spacingPx.coerceIn(0, (width - ratios.size).coerceAtLeast(0) / (ratios.size - 1).coerceAtLeast(1))
        val inner = (width - gap * (ratios.size - 1)).coerceAtLeast(1)
        val sum = ratios.sum()
        val naturalHeight = inner / sum
        // Last partial row stays near the selected grid density, not an
        // unexpectedly enormous single photo. Fit preserves media within it.
        val height = minOf(naturalHeight, width.toFloat() / block.tracks * 1.7f).roundToInt().coerceAtLeast(1)
        val filled = (height * sum).roundToInt().coerceIn(1, inner)
        var consumed = 0f
        val rects = ratios.mapIndexed { index, ratio ->
            val left = (filled * consumed / sum).roundToInt() + index * gap
            consumed += ratio
            val right = (filled * consumed / sum).roundToInt() + index * gap
            MosaicRect(if (rtl) width - right else left, 0, (right - left).coerceAtLeast(1), height)
        }
        return MosaicGeometry(height, rects)
    }
    val gap = spacingPx.coerceIn(0, (width - block.tracks).coerceAtLeast(0) / (block.tracks - 1).coerceAtLeast(1))
    val inner = (width - gap * (block.tracks - 1)).coerceAtLeast(1)
    val unitHeight = (inner.toDouble() / block.tracks).roundToInt().coerceAtLeast(1)
    fun edge(column: Int): Int = (inner.toLong() * column / block.tracks).toInt()
    val rects = block.tiles.map { tile ->
        val x = edge(tile.column) + gap * tile.column
        val right = edge(tile.column + tile.columns) + gap * (tile.column + tile.columns - 1)
        val w = (right - x).coerceAtLeast(1)
        val y = tile.row * (unitHeight + gap)
        val h = tile.rows * unitHeight + (tile.rows - 1) * gap
        MosaicRect(if (rtl) width - right else x, y, w, h)
    }
    return MosaicGeometry(block.rows * unitHeight + (block.rows - 1) * gap, rects)
}
