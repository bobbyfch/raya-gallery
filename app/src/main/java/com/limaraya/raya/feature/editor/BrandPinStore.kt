package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.safeStringSet

import android.content.Context

internal class BrandPinStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("editor_brand_shelf", Context.MODE_PRIVATE)

    fun load(): Set<String> = prefs.safeStringSet("pinned").map(::canonicalPresetFamily).intersect(presetBrowseFamilies.toSet())

    fun toggle(id: String): Set<String> {
        val existing = load()
        if (id !in presetBrowseFamilies) return existing
        val next = if (id in existing) existing - id else existing + id
        prefs.edit().putStringSet("pinned", next).apply()
        return next
    }
}

internal fun orderBrandTiles(families: List<String>, pinned: Set<String>, label: (String) -> String): List<String> =
    families.distinct().sortedWith(compareBy<String> { it !in pinned }.thenBy(String.CASE_INSENSITIVE_ORDER, label))
