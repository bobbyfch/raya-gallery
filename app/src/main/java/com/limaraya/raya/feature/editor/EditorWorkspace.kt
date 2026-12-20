package com.limaraya.raya.feature.editor

internal data class EditorWorkspace(
    val sideBySide: Boolean,
    val inspectorWidth: Float,
    val inlineHistory: Boolean,
    private val height: Float,
) {
    fun controlsHeight(requested: Float): Float {
        // Bound the inspector by visible height. Its contents remain independently scrollable.
        val cap = height * if (height < 560f) .56f else .48f
        return requested.coerceAtMost(cap.coerceAtLeast(112f))
    }
}

internal fun editorWorkspace(width: Float, height: Float, fontScale: Float): EditorWorkspace {
    val side = width >= 840f || (width >= 568f && width > height && height >= 280f)
    val inspectorWidth = (width * if (fontScale > 1.2f) .48f else .43f).coerceIn(258f, 408f)
    return EditorWorkspace(side, inspectorWidth, width >= if (fontScale > 1.3f) 460f else 404f, height)
}
