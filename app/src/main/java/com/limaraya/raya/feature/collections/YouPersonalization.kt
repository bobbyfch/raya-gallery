package com.limaraya.raya.feature.collections

/** Presentation only. None of these keys identifies a file, collection, or account. */
internal enum class YouShortcut { Favorites, Vault, Archive, Trash, QuickReview, Memories }
internal enum class YouDensity { Large, Balanced, Compact }
internal enum class YouSection { Shortcuts, Collections }

internal data class YouPersonalization(
    val shortcuts: List<YouShortcut> = YouShortcut.entries.toList(),
    val collectionsFirst: Boolean = false,
    val automaticFirst: Boolean = false,
    val density: YouDensity = YouDensity.Balanced,
) {
    val sections: List<YouSection> get() = if (collectionsFirst)
        listOf(YouSection.Collections, YouSection.Shortcuts)
    else listOf(YouSection.Shortcuts, YouSection.Collections)

    fun moveShortcut(from: Int, to: Int): YouPersonalization {
        if (from !in shortcuts.indices || to !in shortcuts.indices || from == to) return this
        return copy(shortcuts = shortcuts.toMutableList().apply { add(to, removeAt(from)) })
    }
}

internal fun decodeYouPersonalization(raw: String?): YouPersonalization {
    val fields = raw.orEmpty().split('|')
    if (fields.size != 5 || fields[0] != "1") return YouPersonalization()
    val names = fields[4].split(',')
    val stored = names.mapNotNull { name -> YouShortcut.entries.firstOrNull { it.name == name } }.distinct()
    return YouPersonalization(
        shortcuts = stored + YouShortcut.entries.filterNot { it in stored },
        collectionsFirst = fields[1] == "true",
        automaticFirst = fields[2] == "true",
        density = YouDensity.entries.firstOrNull { it.name == fields[3] } ?: YouDensity.Balanced,
    )
}

internal fun encodeYouPersonalization(value: YouPersonalization): String =
    "1|${value.collectionsFirst}|${value.automaticFirst}|${value.density.name}|${value.shortcuts.joinToString(",") { it.name }}"

internal fun personalizedYouColumns(contentWidthDp: Float, fontScale: Float, density: YouDensity): Int {
    val balanced = youGridColumns(contentWidthDp, fontScale)
    if (balanced == 1) return 1
    // Density is one step either side of the width-driven balanced
    // count, so Large/Compact keep their meaning on tablets too
    // instead of freezing at the phone counts.
    return when (density) {
        YouDensity.Large -> (balanced - 1).coerceAtLeast(1)
        YouDensity.Balanced -> balanced
        YouDensity.Compact ->
            if (contentWidthDp >= 420f && fontScale < 1.25f) balanced + 1 else balanced
    }
}
