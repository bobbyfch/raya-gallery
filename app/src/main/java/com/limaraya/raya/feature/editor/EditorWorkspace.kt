package com.limaraya.raya.feature.editor

internal enum class EditorWorkspaceAnchor { Balanced, Image, Tools }

internal data class EditorWorkspace(
    val sideBySide: Boolean,
    val inspectorWidth: Float,
    val inlineHistory: Boolean,
    private val height: Float,
    val shortLandscape: Boolean = false,
    val spaciousInspector: Boolean = false,
    val iconOnlyExport: Boolean = false,
    private val anchor: EditorWorkspaceAnchor = EditorWorkspaceAnchor.Balanced,
) {
    /** Reserve material for both the photo and controls, after accounting for the command bar. */
    fun controlsHeight(requested: Float): Float {
        val available = (height - 56f).coerceAtLeast(0f)
        val imageFloor = (available * when (anchor) {
            EditorWorkspaceAnchor.Image -> .56f
            EditorWorkspaceAnchor.Balanced -> .27f
            EditorWorkspaceAnchor.Tools -> .18f
        }).coerceAtLeast(72f).coerceAtMost(available * .63f)
        val cap = (available - imageFloor).coerceAtLeast(0f)
        val desired = when (anchor) {
            EditorWorkspaceAnchor.Balanced -> requested
            EditorWorkspaceAnchor.Image -> requested * .72f
            EditorWorkspaceAnchor.Tools -> cap
        }
        return desired.coerceAtMost(cap)
    }
}

/** Width/height are measured content constraints, not physical display dimensions. */
internal fun editorWorkspace(
    width: Float,
    height: Float,
    fontScale: Float,
    anchor: EditorWorkspaceAnchor = EditorWorkspaceAnchor.Balanced,
): EditorWorkspace {
    // Landscape 568×320dp can have only ~248dp available after system bars.
    // The previous height gate inverted that case into the portrait stack.
    val side = width >= 840f || (width >= 500f && width >= height * 1.22f)
    val short = side && height < 400f
    val inspectorFraction = when (anchor) {
        EditorWorkspaceAnchor.Image -> .38f
        EditorWorkspaceAnchor.Tools -> .56f
        EditorWorkspaceAnchor.Balanced -> if (fontScale > 1.2f || short) .50f else .43f
    }
    val upper = when (anchor) {
        EditorWorkspaceAnchor.Image -> 420f
        EditorWorkspaceAnchor.Balanced -> 520f
        EditorWorkspaceAnchor.Tools -> 640f
    }
    val inspectorMax = (width - 188f).coerceIn(240f, upper)
    val inspectorMin = minOf(if (short) 248f else 258f, inspectorMax)
    val inspectorWidth = (width * inspectorFraction).coerceIn(inspectorMin, inspectorMax)
    return EditorWorkspace(
        sideBySide = side,
        inspectorWidth = inspectorWidth,
        inlineHistory = width >= if (fontScale > 1.3f) 520f else 404f,
        height = height,
        shortLandscape = short,
        spaciousInspector = side && height >= 560f && inspectorWidth >= 310f && fontScale <= 1.3f,
        iconOnlyExport = (width < 360f && fontScale > 1.25f) || width < 300f,
        anchor = anchor,
    )
}

/** Select one stable workspace anchor after a user moves the desktop/tablet divider. */
internal fun editorInspectorAnchor(width: Float, height: Float, fontScale: Float, desired: Float): EditorWorkspaceAnchor =
    EditorWorkspaceAnchor.entries.minBy { kotlin.math.abs(editorWorkspace(width, height, fontScale, it).inspectorWidth - desired) }
