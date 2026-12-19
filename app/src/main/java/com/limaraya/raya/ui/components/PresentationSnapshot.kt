package com.limaraya.raya.ui.components

/**
 * Async grid/search work keeps the previous result visible to avoid flicker.
 * Only the exact generation prepared for the current request may take actions.
 */
internal data class PresentationSnapshot<T>(val generation: Any, val value: T) {
    fun currentFor(requested: Any): T? = value.takeIf { generation === requested }
}

internal fun Any?.matchesPresentation(current: Any?): Boolean =
    this != null && this === current
