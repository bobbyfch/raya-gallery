package com.limaraya.raya.feature.editor

import kotlin.math.roundToInt

internal enum class EditorExportFormat(val label: String, val extension: String, val mimeType: String) {
    Jpeg("JPEG", "jpg", "image/jpeg"),
    Webp("WebP", "webp", "image/webp"),
}

internal data class EditorExportOptions(
    val format: EditorExportFormat,
    val maxEdge: Int,
    val quality: Int,
    val keepCameraDate: Boolean,
)

internal enum class EditorExportProfile(val options: EditorExportOptions) {
    Full(EditorExportOptions(EditorExportFormat.Jpeg, 0, 95, false)),
    Share(EditorExportOptions(EditorExportFormat.Jpeg, 2048, 85, false)),
    Small(EditorExportOptions(EditorExportFormat.Webp, 1280, 75, false)),
}

/** Versioned settings only; no photo references or metadata are stored. */
internal fun encodeEditorExportProfile(options: EditorExportOptions): String =
    listOf("1", options.format.name, options.maxEdge, options.quality, options.keepCameraDate).joinToString(":")

internal fun decodeEditorExportProfile(encoded: String?): EditorExportOptions? {
    val fields = encoded?.split(':') ?: return null
    if (fields.size != 5 || fields[0] != "1") return null
    val format = EditorExportFormat.entries.firstOrNull { it.name == fields[1] } ?: return null
    val edge = fields[2].toIntOrNull()?.takeIf { it in listOf(0, 2048, 1280) } ?: return null
    val quality = fields[3].toIntOrNull()?.takeIf { it in 40..100 && it % 5 == 0 } ?: return null
    val keepDate = fields[4].toBooleanStrictOrNull() ?: return null
    return EditorExportOptions(format, edge, quality, keepDate)
}

/** Downsample before rendering small copies, but retain source pixels needed by a crop. */
internal fun editorExportDecodeEdge(state: EditorState, requestedEdge: Int, heapLimit: Int): Int {
    if (requestedEdge <= 0 || requestedEdge >= heapLimit) return heapLimit
    // Fixed ratios may trim the source even when the normalized crop spans the whole image.
    val fullFrame = state.crop.left == 0f && state.crop.top == 0f &&
        state.crop.right == 1f && state.crop.bottom == 1f && state.pixelAspect.width == 0
    return if (fullFrame) requestedEdge else heapLimit
}

internal fun editorExportDimensions(width: Int, height: Int, maxEdge: Int, exactRatio: Boolean = false): Pair<Int, Int> {
    val longest = maxOf(width, height)
    require(width > 0 && height > 0)
    if (maxEdge <= 0 || longest <= maxEdge) return width to height
    if (exactRatio) {
        var a = width
        var b = height
        while (b != 0) {
            val next = a % b
            a = b
            b = next
        }
        val unitW = width / a
        val unitH = height / a
        val multiplier = maxEdge / maxOf(unitW, unitH)
        if (multiplier > 0) return unitW * multiplier to unitH * multiplier
    }
    val scale = maxEdge.toDouble() / longest
    return (width * scale).roundToInt().coerceIn(1, maxEdge) to (height * scale).roundToInt().coerceIn(1, maxEdge)
}
