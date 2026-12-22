package com.limaraya.raya.ui.components

/**
 * Async grid/search work may keep a previous result visible to avoid flicker.
 * Use SourcePresentationSnapshot when an input change could revoke visibility.
 * Only the exact generation prepared for the current request may take actions.
 */
internal data class PresentationSnapshot<T>(val generation: Any, val value: T) {
    fun currentFor(requested: Any): T? = value.takeIf { generation === requested }
}

internal fun Any?.matchesPresentation(current: Any?): Boolean =
    this != null && this === current

/**
 * A result may remain on screen during a query or layout change, but only if
 * its source (including any permission/visibility scope) is still current.
 * The separate generation gate still prevents stale gestures and actions.
 */
internal data class SourcePresentationSnapshot<S, T>(
    val source: S,
    val generation: Any,
    val value: T,
) {
    fun visibleFor(requestedSource: S): T? = value.takeIf { source == requestedSource }

    fun currentFor(requestedSource: S, requestedGeneration: Any): T? =
        visibleFor(requestedSource)?.takeIf { generation === requestedGeneration }
}
