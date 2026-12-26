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
    // Medium windows (720dp+, e.g. tablet portrait) also split: Google
    // Photos and Lightroom move edit tools into a right side panel instead
    // of stretching a bottom panel across the whole width.
    val side = width >= 720f || (width >= 500f && width >= height * 1.22f)
    val short = side && height < 400f
    // The inspector is a fixed supporting pane (M3: 360dp expanded,
    // 412dp large), not a fraction of the window. A fraction gave the
    // panel 422dp of an 844dp landscape phone and 520dp of a tablet,
    // squeezing the photo the tools are meant to serve. Large text gets
    // a wider pane, still capped, and the preview keeps a floor.
    val largeText = fontScale > 1.2f
    val inspectorFraction = if (largeText) .46f else .40f
    val paneCap = when {
        width >= 1200f -> 412f
        width >= 840f -> 360f
        else -> 340f
    } + if (largeText) 48f else 0f
    val inspectorMax = minOf(paneCap, (width - 188f).coerceAtLeast(240f))
    val inspectorMin = minOf(if (short) 272f else 288f, inspectorMax)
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
