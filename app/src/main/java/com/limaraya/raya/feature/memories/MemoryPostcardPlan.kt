package com.limaraya.raya.feature.memories

import com.limaraya.raya.data.CollageCell
import com.limaraya.raya.data.CollageLayout
import com.limaraya.raya.data.CollageRatio
import com.limaraya.raya.data.collageLayouts
import com.limaraya.raya.data.collagePixelCells
import com.limaraya.raya.data.CollagePixelCell
import kotlin.math.roundToInt

internal const val MEMORY_POSTCARD_MAX_PHOTOS = 4
internal const val MEMORY_POSTCARD_TITLE_LIMIT = 48
internal const val MEMORY_POSTCARD_MESSAGE_LIMIT = 160
internal const val MEMORY_POSTCARD_DATE_LIMIT = 32

internal enum class MemoryPostcardRatio(val x: Int, val y: Int, val label: String, val photoRatio: CollageRatio) {
    Square(1, 1, "1:1", CollageRatio.Landscape),
    Portrait(4, 5, "4:5", CollageRatio.Square),
    Landscape(3, 2, "3:2", CollageRatio.Wide),
}

internal enum class MemoryPostcardPalette { White, Ink }

internal data class MemoryPostcardText(val title: String, val message: String, val date: String) {
    val hasText get() = title.isNotBlank() || message.isNotBlank() || date.isNotBlank()
}

internal fun postcardInput(raw: String, limit: Int, multiline: Boolean = false): String {
    val clean = buildString {
        raw.forEach { ch ->
            when {
                ch == '\n' && multiline -> append(ch)
                ch.isWhitespace() -> append(' ')
                !ch.isISOControl() -> append(ch)
            }
        }
    }
    val count = clean.codePointCount(0, clean.length)
    return if (count > limit) clean.substring(0, clean.offsetByCodePoints(0, limit)) else clean
}

/** Even spacing through the supplied order; explicit 1–4 photo count. */
internal fun <T> postcardSamples(rows: List<T>, count: Int): List<T> {
    if (rows.isEmpty() || count !in 1..MEMORY_POSTCARD_MAX_PHOTOS) return emptyList()
    val size = minOf(count, rows.size)
    if (size == 1) return rows.take(1)
    return List(size) { index -> rows[(index.toLong() * (rows.size - 1) / (size - 1)).toInt()] }
}

internal data class MemoryPostcardGeometry(
    val width: Int,
    val height: Int,
    val padding: Int,
    val photoTop: Int,
    val photoBottom: Int,
    val cells: List<CollagePixelCell>,
)

internal fun postcardGeometry(ratio: MemoryPostcardRatio, count: Int, longEdge: Int): MemoryPostcardGeometry? {
    if (count !in 1..MEMORY_POSTCARD_MAX_PHOTOS || longEdge !in 240..2048) return null
    val scale = (longEdge / maxOf(ratio.x, ratio.y)).coerceAtLeast(1)
    val width = ratio.x * scale
    val height = ratio.y * scale
    val padding = (minOf(width, height) * .048f).roundToInt()
    val photoTop = padding
    val photoBottom = (height * if (ratio == MemoryPostcardRatio.Landscape) .64f else .69f).roundToInt()
    val layout = if (count == 1) CollageLayout("single", listOf(CollageCell(0f, 0f, 1f, 1f)))
        else collageLayouts(count, ratio.photoRatio).first()
    val cells = collagePixelCells(layout, width - padding * 2, photoBottom - photoTop, 0.75f).map {
        CollagePixelCell(it.left + padding, it.top + photoTop, it.right + padding, it.bottom + photoTop)
    }
    return MemoryPostcardGeometry(width, height, padding, photoTop, photoBottom, cells)
}
