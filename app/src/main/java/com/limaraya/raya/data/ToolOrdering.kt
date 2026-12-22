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
