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

internal enum class MemoryLetterStyle { Classic, Letter, Keepsake }

internal enum class MemoryPostcardPalette(
    val paper: Int, val ink: Int, val accent: Int, val style: MemoryLetterStyle,
    val english: String, val indonesian: String,
) {
    White(0xFFFFFFFF.toInt(), 0xFF171C2A.toInt(), 0xFF2948B8.toInt(), MemoryLetterStyle.Classic, "White", "Putih"),
    Ink(0xFF111B42.toInt(), 0xFFF1F4FF.toInt(), 0xFFBAC7F4.toInt(), MemoryLetterStyle.Classic, "Ink blue", "Biru tinta"),
    Sky(0xFFE8EDFC.toInt(), 0xFF172353.toInt(), 0xFF354DA6.toInt(), MemoryLetterStyle.Letter, "Sky", "Biru langit"),
    Petal(0xFFFAE8EE.toInt(), 0xFF502C3B.toInt(), 0xFF88495E.toInt(), MemoryLetterStyle.Keepsake, "Petal", "Kelopak"),
    Sage(0xFFE7F2E9.toInt(), 0xFF263B30.toInt(), 0xFF355E45.toInt(), MemoryLetterStyle.Letter, "Sage", "Hijau lembut"),
    Lilac(0xFFEFEBFC.toInt(), 0xFF34294E.toInt(), 0xFF61508A.toInt(), MemoryLetterStyle.Keepsake, "Lilac", "Ungu lila"),
}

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
    val photoLeft: Int,
    val photoRight: Int,
    val noteTop: Float,
    val mat: Int,
    val cells: List<CollagePixelCell>,
)

internal fun postcardGeometry(ratio: MemoryPostcardRatio, count: Int, longEdge: Int,
    style: MemoryLetterStyle = MemoryLetterStyle.Classic): MemoryPostcardGeometry? {
    if (count !in 1..MEMORY_POSTCARD_MAX_PHOTOS || longEdge !in 240..2048) return null
    val scale = (longEdge / maxOf(ratio.x, ratio.y)).coerceAtLeast(1)
    val width = ratio.x * scale
    val height = ratio.y * scale
    val shortEdge = minOf(width, height)
    val padding = (shortEdge * when (style) {
        MemoryLetterStyle.Classic -> .048f
        MemoryLetterStyle.Letter -> .055f
        MemoryLetterStyle.Keepsake -> .054f
    }).roundToInt()
    val mat = if (style == MemoryLetterStyle.Keepsake) (shortEdge * .012f).roundToInt() else 0
    val photoLeft = padding + mat
    val photoRight = width - photoLeft
    val photoTop = padding + mat
    val landscape = ratio == MemoryPostcardRatio.Landscape
    val photoBottom = (height * when (style) {
        MemoryLetterStyle.Classic -> if (landscape) .64f else .69f
        MemoryLetterStyle.Letter -> if (landscape) .56f else .60f
        MemoryLetterStyle.Keepsake -> if (landscape) .60f else .65f
    }).roundToInt()
    val noteTop = photoBottom + mat + padding * (if (style == MemoryLetterStyle.Classic) .53f else .76f)
    val layout = if (count == 1) CollageLayout("single", listOf(CollageCell(0f, 0f, 1f, 1f)))
        else collageLayouts(count, ratio.photoRatio).first()
    val cells = collagePixelCells(layout, photoRight - photoLeft, photoBottom - photoTop, 0.75f).map {
        CollagePixelCell(it.left + photoLeft, it.top + photoTop, it.right + photoLeft, it.bottom + photoTop)
    }
    return MemoryPostcardGeometry(width, height, padding, photoTop, photoBottom, photoLeft, photoRight, noteTop, mat, cells)
}
