package com.limaraya.raya.feature.editor

internal data class EditorWorkspace(
    val sideBySide: Boolean,
    val inspectorWidth: Float,
    val inlineHistory: Boolean,
    private val height: Float,
    private val fontScale: Float,
    val shortLandscape: Boolean = false,
    val spaciousInspector: Boolean = false,
    val iconOnlyExport: Boolean = false,
) {
    /**
     * Maximum portrait inspector height, not its measured height.
     * A single slider or other short tool should occupy only its natural size.
     * Short windows and enlarged text can scroll the inspector without hiding
     * the photo. Taller windows give the majority of space back to the image.
     */
    fun controlsHeight(requested: Float): Float {
        val available = (height - 56f).coerceAtLeast(0f)
        val compact = fontScale > 1.3f || height < 540f
        val imageFloor = (available * if (compact) .27f else .52f)
            .coerceAtLeast(72f).coerceAtMost(available * .63f)
        return requested.coerceIn(0f, (available - imageFloor).coerceAtLeast(0f))
    }
}

/** Width/height are measured content constraints, not physical display dimensions. */
internal fun editorWorkspace(width: Float, height: Float, fontScale: Float): EditorWorkspace {
    // Landscape 568×320dp can have only ~248dp available after system bars.
    // Keep a predictable side inspector on wide and short landscape windows.
    val side = width >= 840f || (width >= 500f && width >= height * 1.22f)
    val short = side && height < 400f
    val inspectorFraction = if (fontScale > 1.2f || short) .50f else .43f
    val inspectorMax = (width - 188f).coerceIn(240f, 520f)
    val inspectorMin = minOf(if (short) 248f else 258f, inspectorMax)
    val inspectorWidth = (width * inspectorFraction).coerceIn(inspectorMin, inspectorMax)
    return EditorWorkspace(
        sideBySide = side,
        inspectorWidth = inspectorWidth,
        inlineHistory = width >= if (fontScale > 1.3f) 520f else 404f,
        height = height,
        fontScale = fontScale,
        shortLandscape = short,
        spaciousInspector = side && height >= 560f && inspectorWidth >= 310f && fontScale <= 1.3f,
        iconOnlyExport = (width < 360f && fontScale > 1.25f) || width < 300f,
    )
}
