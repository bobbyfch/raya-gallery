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
