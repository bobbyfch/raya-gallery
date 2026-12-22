package com.limaraya.raya.data

/** Public shortcuts can request a destination, never grant media or Vault access. */
internal const val QUICK_TAB_ACTION = "com.limaraya.raya.OPEN_TAB"
internal const val QUICK_TAB_EXTRA = "raya_tab"

internal fun quickTabDestination(action: String?, value: String?): RayaTab? {
    if (action != QUICK_TAB_ACTION) return null
    return when (value) {
        "moments" -> RayaTab.Timeline
        "albums" -> RayaTab.Album
        "collections" -> RayaTab.Collections
        else -> null
    }
}
