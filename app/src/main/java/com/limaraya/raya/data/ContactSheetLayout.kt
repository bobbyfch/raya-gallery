package com.limaraya.raya.data

import kotlin.math.roundToInt

internal const val CONTACT_SHEET_LIMIT = 24

/** A4-proportioned JPEG at 10 px/mm (approximately 254 dpi when printed at A4 size). */
internal enum class ContactSheetPaper(val width: Int, val height: Int) {
    Portrait(2100, 2970),
    Landscape(2970, 2100),
}

internal enum class ContactSheetCaption { Number, Filename, Both, None }

internal data class ContactSheetOptions(
    val paper: ContactSheetPaper = ContactSheetPaper.Portrait,
    val columns: Int = 3,
    val caption: ContactSheetCaption = ContactSheetCaption.Number,
)

internal data class ContactSheetRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

internal data class ContactSheetCell(val image: ContactSheetRect, val caption: ContactSheetRect?)
internal data class ContactSheetLayout(val width: Int, val height: Int, val cells: List<ContactSheetCell>)

/** Shared geometry for preview and export. No source photo is cropped. */
internal fun contactSheetLayout(
    count: Int,
    options: ContactSheetOptions,
    preview: Boolean = false,
): ContactSheetLayout {
    require(count in 1..CONTACT_SHEET_LIMIT)
    require(options.columns in 2..4)
    val factor = if (preview) 4 else 1
    val width = options.paper.width / factor
    val height = options.paper.height / factor
    val short = minOf(width, height)
    val margin = (short * .04).roundToInt().coerceAtLeast(1)
    val gap = (short * .012).roundToInt().coerceAtLeast(1)
    val columns = minOf(options.columns, count)
    val rows = (count + columns - 1) / columns
    val cellWidth = (width - 2 * margin - (columns - 1) * gap) / columns
    val captionHeight = if (options.caption == ContactSheetCaption.None) 0
        else (short * .022).roundToInt().coerceAtLeast(1)
    // Keep image regions square or shorter, even when only one row is needed.
    val rowHeight = minOf(cellWidth + captionHeight, (height - 2 * margin - (rows - 1) * gap) / rows)
    val sheetHeight = rows * rowHeight + (rows - 1) * gap
    val sheetWidth = columns * cellWidth + (columns - 1) * gap
    val top = (height - sheetHeight) / 2
    val left = (width - sheetWidth) / 2
    return ContactSheetLayout(width, height, List(count) { index ->
        val x = left + index % columns * (cellWidth + gap)
        val y = top + index / columns * (rowHeight + gap)
        val imageBottom = y + rowHeight - captionHeight
        ContactSheetCell(
            image = ContactSheetRect(x, y, x + cellWidth, imageBottom),
            caption = if (captionHeight == 0) null
                else ContactSheetRect(x, imageBottom, x + cellWidth, y + rowHeight),
        )
    })
}

/** Fits inside the target rectangle, preserving proportions (apart from pixel rounding). */
internal fun contactSheetFit(width: Int, height: Int, maxWidth: Int, maxHeight: Int, upscale: Boolean = true): Pair<Int, Int> {
    require(width > 0 && height > 0 && maxWidth > 0 && maxHeight > 0)
    val fit = minOf(maxWidth.toDouble() / width, maxHeight.toDouble() / height)
    val scale = if (upscale) fit else minOf(1.0, fit)
    return (width * scale).roundToInt().coerceIn(1, maxWidth) to
        (height * scale).roundToInt().coerceIn(1, maxHeight)
}

internal fun contactSheetLabel(index: Int, name: String?, mode: ContactSheetCaption): String {
    require(index in 0 until CONTACT_SHEET_LIMIT)
    val number = (index + 1).toString().padStart(2, '0')
    val cleaned = name?.take(300)?.replace(Regex("[\\p{Cc}\\p{Cf}]+"), " ")?.trim().orEmpty()
    return when (mode) {
        ContactSheetCaption.Number -> number
        ContactSheetCaption.Filename -> cleaned.ifBlank { number }
        ContactSheetCaption.Both -> if (cleaned.isBlank()) number else "$number  ·  $cleaned"
        ContactSheetCaption.None -> ""
    }
}
