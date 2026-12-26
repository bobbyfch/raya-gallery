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

/** Editorial rhythm phrases. A mosaic that always enlarges the first tile of
 * every two-row block reads as a machine, not a magazine: the hero must move,
 * change size with the photo's own aspect, and occasionally rest so the eye
 * gets a quiet row between statements. The phrase cycle is seeded by the
 * group's start index, so different days open on different phrases while any
 * given list always plans identically (stable across scroll/recomposition). */
private enum class MosaicPhrase { Lead, Trail, Quiet, Grand, Offset, Rest, TrailGrand }

private val MOSAIC_CYCLE = listOf(
    MosaicPhrase.Lead, MosaicPhrase.Trail, MosaicPhrase.Quiet,
    MosaicPhrase.Grand, MosaicPhrase.Offset, MosaicPhrase.Rest,
    MosaicPhrase.TrailGrand,
)

private fun MosaicShape.nominalAspect(): Double = when (this) {
    MosaicShape.Wide -> 1.7
    MosaicShape.Tall -> 0.6
    MosaicShape.Standard -> 1.0
    MosaicShape.Ordinary -> 1.0
}

/** Hero spans that respect the photo's aspect instead of forcing every
 * eligible photo into the same 2x2 crop. */
private fun heroSpans(shape: MosaicShape, aspect: Double, tracks: Int, rows: Int): List<Pair<Int, Int>> {
    val spans = ArrayList<Pair<Int, Int>>()
    fun add(w: Int, h: Int) { if ((w in 2..tracks && h in 1..rows) || (w == 1 && h in 2..rows)) spans += w to h }
    when (shape) {
        MosaicShape.Wide -> {
            add(3, 2)
            // A 2x1 strip is only a hero for truly panoramic photos;
            // otherwise 3x2 carries more visual mass with less crop.
            if (aspect >= 2.1) add(2, 1)
            if (aspect >= 2.3) add(3, 1)
            if (tracks >= 8) add(4, 2)
        }
        MosaicShape.Tall -> {
            add(1, 2); add(2, 3)
            if (aspect >= 0.65) add(2, 2)
        }
        MosaicShape.Standard -> {
            add(2, 2)
            if (aspect >= 1.18) add(3, 2)
            if (aspect <= 0.85) add(2, 3)
            if (tracks >= 8) add(3, 3)
        }
        MosaicShape.Ordinary -> Unit
    }
    return spans.distinct()
}

private data class HeroChoice(
    val offset: Int, val x: Int, val y: Int, val w: Int, val h: Int,
    val tracks: Int, val rows: Int, val count: Int, val score: Double,
)

/** Group boundary is never crossed; short tails use normal tiles rather than
 * stretching one lonely screenshot/thumbnail into a full-width hero. Reading
 * order is never changed: tiles are emitted in chronological offset order and
 * placed first-fit, so a hero later in the block simply follows the small
 * tiles that precede it. Planning is O(n) with a bounded look-ahead window. */
internal fun planEditorialMosaic(
    start: Int, end: Int, preferredColumns: Int,
    shapeAt: (Int) -> MosaicShape,
    check: (() -> Unit)? = null,
    aspectAt: ((Int) -> Float)? = null,
): List<EditorialBlock> {
    if (start >= end) return emptyList()
    val columns = preferredColumns.coerceIn(2, 12)
    val total = end - start
    // Small groups are not forced into a hero composition; a handful of
    // photos reads better as plain rows. Two-column previews/highlights keep
    // their compact hero because there the block is the whole composition.
    val plainOnly = total <= 4 && columns >= 3
    // Seed from the group start so consecutive days/groups do not all open
    // with the same phrase. start == 0 stays on Lead for previews.
    val seed = ((start.toLong() * 2654435761L) ushr 24).toInt()
    val blocks = ArrayList<EditorialBlock>()
    var cursor = start
    var ordinal = 0
    var prevQuiet = false
    var prevHeroX: IntRange? = null

    fun quietRow(): EditorialBlock {
        val remaining = end - cursor
        var take = minOf(columns, remaining)
        // Never strand one or two lonely tiles on the final row.
        if (remaining - take in 1..2 && remaining > take) take = (remaining + 1) / 2
        return EditorialBlock(cursor, columns, 1, List(take) { MosaicTile(it, it, 0) })
    }

    fun findHero(phrase: MosaicPhrase): HeroChoice? {
        val remaining = end - cursor
        val tracks = if (phrase == MosaicPhrase.Offset) columns else columns + 1
        val rows = when (phrase) {
            MosaicPhrase.Grand, MosaicPhrase.TrailGrand -> 3
            else -> 2
        }
        val preferredArea = when {
            tracks >= 8 -> 9
            phrase == MosaicPhrase.Grand || phrase == MosaicPhrase.TrailGrand -> 6
            else -> 4
        }
        var best: HeroChoice? = null
        val window = minOf(remaining, tracks * 2)
        for (offset in 0 until window) {
            val shape = shapeAt(cursor + offset)
            if (shape == MosaicShape.Ordinary) continue
            val aspect = aspectAt?.invoke(cursor + offset)
                ?.takeIf { it.isFinite() && it > 0f }?.toDouble()
                ?: shape.nominalAspect()
            for ((w, h) in heroSpans(shape, aspect, tracks, rows)) {
                val x = offset % tracks
                val y = offset / tracks
                if (x + w > tracks || y + h > rows) continue
                val count = tracks * rows - (w * h - 1)
                if (count > remaining || offset >= count) continue
                val targetX = when (phrase) {
                    MosaicPhrase.Trail, MosaicPhrase.TrailGrand -> tracks - w
                    MosaicPhrase.Offset -> 1
                    MosaicPhrase.Grand -> if (ordinal % 2 == 0) 0 else 1
                    else -> 0
                }
                // Do not stack a hero directly under the previous block's
                // hero in the same columns; that column of big tiles is
                // exactly the monotonous look being removed.
                val prev = prevHeroX
                if (!prevQuiet && y == 0 && prev != null &&
                    x <= prev.last && prev.first <= x + w - 1
                ) continue
                val cropCost = kotlin.math.abs(kotlin.math.ln((w.toDouble() / h) / aspect)) * 2.2
                var score = cropCost +
                    kotlin.math.abs(x - targetX) * 0.45 +
                    offset * 0.12 +
                    kotlin.math.abs(w * h - preferredArea) * 0.22
                // A distinctly wide or tall photo earns the hero slot over a
                // merely square one; that contrast is the editorial point.
                if (shape != MosaicShape.Standard) score -= 0.3
                val leftover = remaining - count
                if (leftover == 0) score -= 0.5
                if (leftover in 1..2) score += 1.2
                if (best == null || score < best.score) {
                    best = HeroChoice(offset, x, y, w, h, tracks, rows, count, score)
                }
            }
        }
        return best
    }

    while (cursor < end) {
        if (blocks.size % 64 == 0) check?.invoke()
        val remaining = end - cursor
        var phrase = MOSAIC_CYCLE[Math.floorMod(seed + ordinal, MOSAIC_CYCLE.size)]
        if (phrase == MosaicPhrase.Quiet || phrase == MosaicPhrase.Rest) {
            if (prevQuiet) phrase = MosaicPhrase.Lead
        }
        val hero = when {
            plainOnly || remaining <= 4 && columns >= 3 -> null
            phrase == MosaicPhrase.Quiet || phrase == MosaicPhrase.Rest -> null
            else -> findHero(phrase)
                // A tail that cannot fill the phrase's block may still fill a
                // smaller one exactly; prefer that over a ragged quiet row.
                ?: findHero(MosaicPhrase.Offset)
                ?: findHero(MosaicPhrase.Lead)
        }
        if (hero == null) {
            val block = quietRow()
            blocks += block
            cursor += block.count
            prevQuiet = true
            prevHeroX = null
        } else {
            val used = BooleanArray(hero.tracks * hero.rows)
            val tiles = ArrayList<MosaicTile>(hero.count)
            for (offset in 0 until hero.count) {
                val cell = used.indexOfFirst { !it }
                val x = cell % hero.tracks
                val y = cell / hero.tracks
                val w = if (offset == hero.offset) hero.w else 1
                val h = if (offset == hero.offset) hero.h else 1
                for (row in y until y + h) for (col in x until x + w) {
                    used[row * hero.tracks + col] = true
                }
                tiles += MosaicTile(offset, x, y, w, h)
            }
            blocks += EditorialBlock(cursor, hero.tracks, hero.rows, tiles)
            cursor += hero.count
            prevQuiet = false
            prevHeroX = if (hero.y + hero.h == hero.rows) {
                hero.x until hero.x + hero.w
            } else null
        }
        ordinal++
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
