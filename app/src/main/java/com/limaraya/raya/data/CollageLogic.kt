package com.limaraya.raya.data

import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class CollageRatio(val x: Int, val y: Int) {
    Square(1, 1), Portrait(4, 5), Story(9, 16), Landscape(4, 3), Wide(16, 9), Booth(1, 3);

    val aspect: Float get() = x.toFloat() / y
    fun outputSize(maxSide: Int = 2048): Pair<Int, Int> {
        val scale = (maxSide / maxOf(x, y)).coerceAtLeast(1)
        return x * scale to y * scale
    }
}

internal data class CollageCell(val left: Float, val top: Float, val right: Float, val bottom: Float)
internal data class CollagePixelCell(val left: Int, val top: Int, val right: Int, val bottom: Int)
internal data class CollageLayout(val id: String, val cells: List<CollageCell>)

/** A complete partition: every selected photo gets one slot, no empty cells. */
internal fun collageLayouts(count: Int, ratio: CollageRatio): List<CollageLayout> {
    if (count !in 2..9) return emptyList()
    val partitions = ArrayList<List<Int>>()
    fun split(remainder: Int, bands: List<Int>) {
        if (remainder == 0) {
            partitions += bands
        } else if (bands.size < 5) {
            for (part in 1..minOf(4, remainder)) split(remainder - part, bands + part)
        }
    }
    split(count, emptyList())

    val candidates = ArrayList<Pair<Float, CollageLayout>>()
    val seen = HashSet<List<Int>>()
    for (parts in partitions) for (vertical in listOf(false, true)) {
        // The default grid uses equal bands. The other styles emphasize one
        // edge or move emphasis through the frame; geometric duplicates fall out.
        for (style in 0..6) {
            fun emphasize(index: Int, size: Int, a: Int, b: Int): Float = when {
                size < 2 -> 1f
                style == a && index == 0 -> 1.66f
                style == b && index == size - 1 -> 1.66f
                else -> 1f
            }
            val outer = parts.indices.map { band ->
                if (style == 5 || style == 6) emphasize(band, parts.size, 5, 6)
                else emphasize(band, parts.size, 1, 2)
            }
            val outerTotal = outer.sum()
            var bandStart = 0f
            val cells = ArrayList<CollageCell>(count)
            parts.forEachIndexed { band, size ->
                val bandEnd = if (band == parts.lastIndex) 1f else bandStart + outer[band] / outerTotal
                val inner = List(size) { index ->
                    if (style == 5 || style == 6) emphasize(index, size, 5, 6)
                    else emphasize(index, size, 3, 4)
                }
                var slotStart = 0f
                val innerTotal = inner.sum()
                inner.forEachIndexed { slot, weight ->
                    val slotEnd = if (slot == inner.lastIndex) 1f else slotStart + weight / innerTotal
                    cells += if (vertical) CollageCell(bandStart, slotStart, bandEnd, slotEnd)
                    else CollageCell(slotStart, bandStart, slotEnd, bandEnd)
                    slotStart = slotEnd
                }
                bandStart = bandEnd
            }
            // Geometry, not numbering/orientation, defines a distinct template.
            val signature = cells.sortedWith(compareBy({ it.top }, { it.left })).flatMap {
                listOf(it.left, it.top, it.right, it.bottom).map { point -> (point * 10_000).roundToInt() }
            }
            if (seen.add(signature)) {
                val distortion = cells.sumOf {
                    val ar = (it.right - it.left) * ratio.aspect / (it.bottom - it.top)
                    abs(kotlin.math.ln(ar.toDouble()))
                }.toFloat() / count
                val score = distortion + if (style == 0) 0f else 0.06f
                candidates += score to CollageLayout(
                    (if (vertical) "v" else "h") + "-" + parts.joinToString("") + "-$style", cells,
                )
            }
        }
    }
    return candidates.sortedWith(compareBy({ it.first }, { it.second.id })).map { it.second }
}

/** The photo-booth template reuses a real partition, not a separate export path. */
internal fun collagePhotoBoothLayout(count: Int): CollageLayout? {
    if (count !in 2..4) return null
    return collageLayouts(count, CollageRatio.Booth).firstOrNull { layout ->
        layout.cells.all { it.left == 0f && it.right == 1f } &&
            layout.cells.all { abs((it.bottom - it.top) - 1f / count) < .0001f }
    }
}

internal fun collagePixelCells(
    layout: CollageLayout,
    width: Int,
    height: Int,
    gapPercent: Float,
    outerGapPercent: Float? = null,
): List<CollagePixelCell> {
    // Half the gap on inside edges = one full gap between adjacent cells.
    // Outer edges follow a full gap unless a separate margin was selected.
    // Both controls scale with the short side in preview and export.
    val shortSide = minOf(width, height)
    val gap = shortSide * gapPercent.coerceIn(0f, 4f) / 100f
    val outer = outerGapPercent?.let { shortSide * it.coerceIn(0f, 6f) / 100f } ?: gap
    fun start(edge: Float, size: Int): Int =
        (edge * size + if (edge == 0f) outer else gap / 2).roundToInt().coerceIn(0, size - 1)
    fun end(edge: Float, size: Int): Int =
        (edge * size - if (edge == 1f) outer else gap / 2).roundToInt().coerceIn(1, size)
    return layout.cells.map { slot ->
        val x = start(slot.left, width)
        val y = start(slot.top, height)
        CollagePixelCell(x, y, end(slot.right, width).coerceAtLeast(x + 1), end(slot.bottom, height).coerceAtLeast(y + 1))
    }
}

internal fun <T> swapCollageSlots(items: List<T>, from: Int, to: Int): List<T> {
    if (from !in items.indices || to !in items.indices || from == to) return items
    return items.toMutableList().apply {
        this[from] = items[to]
        this[to] = items[from]
    }
}

/**
 * Put an edited copy into the slot it came from, keeping count and order.
 * Null when the slot is no longer selected. If the copy already occupies
 * another slot, the two slots swap instead of collapsing into a duplicate
 * that would shrink the collage and change its layout.
 */
internal fun replaceCollageSlot(selected: List<String>, slot: String, replacement: String): List<String>? {
    val from = selected.indexOf(slot)
    if (from < 0) return null
    if (slot == replacement) return selected
    val existing = selected.indexOf(replacement)
    return if (existing >= 0) swapCollageSlots(selected, from, existing)
    else selected.toMutableList().apply { this[from] = replacement }
}

/** Pixel framing shared by collage preview and export. Both dimensions stay bounded. */
internal data class CollagePhotoFrame(val source: CollagePixelCell, val destination: CollagePixelCell)

internal fun collagePhotoFrame(
    sourceWidth: Int, sourceHeight: Int, cellWidth: Int, cellHeight: Int, fit: Boolean,
): CollagePhotoFrame {
    require(minOf(sourceWidth, sourceHeight, cellWidth, cellHeight) > 0)
    if (fit) {
        val scale = minOf(cellWidth.toDouble() / sourceWidth, cellHeight.toDouble() / sourceHeight)
        val width = (sourceWidth * scale).roundToInt().coerceIn(1, cellWidth)
        val height = (sourceHeight * scale).roundToInt().coerceIn(1, cellHeight)
        val left = (cellWidth - width) / 2
        val top = (cellHeight - height) / 2
        return CollagePhotoFrame(
            CollagePixelCell(0, 0, sourceWidth, sourceHeight),
            CollagePixelCell(left, top, left + width, top + height),
        )
    }
    val crop = if (sourceWidth.toLong() * cellHeight > sourceHeight.toLong() * cellWidth) {
        val width = (sourceHeight.toDouble() * cellWidth / cellHeight).roundToInt().coerceIn(1, sourceWidth)
        val left = (sourceWidth - width) / 2
        CollagePixelCell(left, 0, left + width, sourceHeight)
    } else {
        val height = (sourceWidth.toDouble() * cellHeight / cellWidth).roundToInt().coerceIn(1, sourceHeight)
        val top = (sourceHeight - height) / 2
        CollagePixelCell(0, top, sourceWidth, top + height)
    }
    return CollagePhotoFrame(crop, CollagePixelCell(0, 0, cellWidth, cellHeight))
}
