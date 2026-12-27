package com.limaraya.raya.data

/** Public shortcuts can request a destination, never grant media or Vault access. */
internal const val QUICK_TAB_ACTION = "com.limaraya.raya.OPEN_TAB"
internal const val QUICK_TAB_EXTRA = "raya_tab"

internal fun quickTabDestination(action: String?, value: String?): RayaTab? {
    if (action != QUICK_TAB_ACTION) return null
    return when (value) {
        "moments" -> RayaTab.Timeline
        "search" -> RayaTab.Search
        "albums" -> RayaTab.Album
        "collections" -> RayaTab.Collections
        "tools" -> RayaTab.Tools
        else -> null
    }
}

/** Only public actions are accepted. The intent conveys no media grants or object IDs. */
internal enum class QuickDestination(val wireId: String, val tab: RayaTab? = null) {
    Moments("moments", RayaTab.Timeline), Albums("albums", RayaTab.Album),
    Collections("collections", RayaTab.Collections), Search("search", RayaTab.Search),
    Tools("tools", RayaTab.Tools),
    Editor("editor"), Collage("collage"), Redact("redact"), Compress("compress");
}

internal fun quickDestination(action: String?, value: String?): QuickDestination? =
    if (action == QUICK_TAB_ACTION) QuickDestination.entries.firstOrNull { it.wireId == value } else null

internal const val QUICK_WIDGET_MAX = 4
internal val defaultQuickWidgetActions = listOf(QuickDestination.Moments, QuickDestination.Albums,
    QuickDestination.Collections, QuickDestination.Tools)

/** Drop unknown/duplicate entries, preserve intentional order, cap binder/UI work. */
internal fun normalizeQuickWidgetActions(values: Iterable<String>): List<QuickDestination> = values.mapNotNull {
    value -> QuickDestination.entries.firstOrNull { it.wireId == value }
}.distinct().take(QUICK_WIDGET_MAX)

internal fun moveQuickWidgetAction(order: List<QuickDestination>, index: Int, offset: Int): List<QuickDestination> {
    val next = index + offset
    if (index !in order.indices || next !in order.indices) return order
    return order.toMutableList().apply { add(next, removeAt(index)) }
}

internal enum class QuickWidgetLayout(val capacity: Int) { Compact(2), Wide(4), Grid(4) }
internal fun quickWidgetLayout(width: Float, height: Float): QuickWidgetLayout = when {
    width >= 244f -> QuickWidgetLayout.Wide
    width >= 110f && height >= 112f -> QuickWidgetLayout.Grid
    else -> QuickWidgetLayout.Compact
}
