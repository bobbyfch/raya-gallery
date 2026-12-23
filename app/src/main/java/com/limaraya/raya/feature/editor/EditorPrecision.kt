package com.limaraya.raya.feature.editor

import kotlin.math.abs

/** Normalize only the UI input; the editor's original value domain is unchanged. */
internal fun editorPrecisionValue(text: String, displayScale: Float, range: ClosedFloatingPointRange<Float>): Float? {
    val shown = text.trim().replace(',', '.').toFloatOrNull() ?: return null
    if (!shown.isFinite() || displayScale <= 0f) return null
    return (shown / displayScale).takeIf { it in range }
}

internal fun editorNeutralSnap(value: Float, range: ClosedFloatingPointRange<Float>, neutral: Float): Float {
    val radius = (range.endInclusive - range.start) * .0075f
    return if (neutral in range && abs(value - neutral) <= radius) neutral else value
}
