package com.limaraya.raya.data

/** Start manual order from the visible sorted order. Hidden tools stay registered. */
internal fun moveVisibleTool(
    visible: List<ToolEntry>,
    stored: List<ToolEntry>,
    pinnedNames: Set<String>,
    tool: ToolEntry,
    offset: Int,
): List<ToolEntry> {
    val peers = visible.filter { (it.name in pinnedNames) == (tool.name in pinnedNames) }
    val from = peers.indexOf(tool)
    if (from < 0 || offset !in listOf(-1, 1)) return stored
    val target = peers.getOrNull(from + offset) ?: return stored
    return (visible + stored + ToolEntry.entries).distinct().toMutableList().apply {
        val first = indexOf(tool)
        val second = indexOf(target)
        this[first] = target
        this[second] = tool
    }
}

internal enum class ToolSort {
    Category, Name, Frequent, Manual;
    val label: String get() = when (this) {
        Category -> t("Category", "Kategori")
        Name -> t("A–Z", "A–Z")
        Frequent -> t("Most used", "Sering dipakai")
        Manual -> t("Manual", "Manual")
    }
}

internal fun decodeToolOrder(raw: String?): List<ToolEntry> =
    (raw.orEmpty().split(',').mapNotNull { key ->
        ToolEntry.entries.firstOrNull { it.name == key.trim() }
    } + ToolEntry.entries).distinct()

/** One ordering policy for all visible views, with old stored preferences preserved. */
internal fun visibleTools(
    hasCopiedTone: Boolean,
    pinned: Set<String>,
    order: List<ToolEntry>,
    sort: ToolSort,
    counts: Map<ToolEntry, Int>,
): List<ToolEntry> {
    val visible = (order + ToolEntry.entries).distinct().filter { it.isAvailable(hasCopiedTone) }
    val sorted = when (sort) {
        ToolSort.Category -> visible.sortedWith(compareBy({ it.group.ordinal }, { it.ordinal }))
        ToolSort.Name -> visible.sortedBy { it.title.lowercase() }
        ToolSort.Frequent -> visible.sortedWith(compareByDescending<ToolEntry> { counts[it] ?: 0 }.thenBy { it.ordinal })
        ToolSort.Manual -> visible
    }
    return sorted.sortedByDescending { it.name in pinned }
}
