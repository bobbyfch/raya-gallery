package com.limaraya.raya.ui.components

/** Results distinguish absent contacts from a
 * pointer contact whose ownership was already lost to a scroll or pinch. */
internal enum class GridHoldResult { Armed, NoPointer, Blocked }

/**
 * One continuous marking contact owned by the grid pointer detector.
 * The selectable cell at DOWN supplies the flat media index, frozen
 * before marking chrome changes the layout.
 */
internal class GridHold {
    var contact: Any? = null
        private set
    var anchor: Int? = null
        private set
    var forceAdd = false
        private set
    var lastTarget: Int? = null
    private var eligible = false

    private var downKey: String? = null
    var invalidated = false
        private set

    fun begin(itemKey: String? = null) {
        downKey = itemKey
        invalidated = false
        contact = Any()
        eligible = true
        anchor = null
        forceAdd = false
        lastTarget = null
    }

    /** Keep refreshes that retain the same media at the anchor. A replacement
     * must neither start a range nor receive a click on the following UP. */
    fun validateAnchor(currentKey: String?): Boolean {
        if (!eligible || contact == null) return false
        if (downKey == null || downKey == currentKey) return true
        invalidated = true
        reject()
        return false
    }

    fun note(flatIndex: Int, add: Boolean): GridHoldResult {
        if (contact == null) return GridHoldResult.NoPointer
        if (!eligible || flatIndex < 0 || anchor != null) return GridHoldResult.Blocked
        anchor = flatIndex
        forceAdd = add
        return GridHoldResult.Armed
    }

    fun reject() {
        eligible = false
        anchor = null
        forceAdd = false
        lastTarget = null
    }

    fun end() {
        reject()
        downKey = null
        invalidated = false
        contact = null
    }
}

/** Layout indices count the full-span detail hero when one is composed;
 * entry indices do not. Every layout-index lookup into the entry list must
 * shift by [headerOffset] first, or the hero row resolves to the wrong
 * entry (and its key check then rejects every touch, killing hold-marking
 * in album/collection/AI detail grids). The hero itself maps to -1. */
internal fun gridEntryIndexForLayoutIndex(layoutIndex: Int, headerOffset: Int): Int =
    layoutIndex - headerOffset.coerceAtLeast(0)

/** LazyGridItemInfo.offset is relative to the content origin. AndroidX adds
 * visual left/top padding only when placing the item. Translate viewport
 * touch coordinates back into that space before comparing actual bounds. */
internal fun gridCellContainsTouch(
    x: Float, y: Float,
    leftPaddingPx: Int, viewportStartOffset: Int,
    itemX: Int, itemY: Int, itemWidth: Int, itemHeight: Int,
): Boolean {
    if (itemWidth <= 0 || itemHeight <= 0) return false
    val contentX = x - leftPaddingPx
    val contentY = y + viewportStartOffset
    return contentX >= itemX && contentX < itemX + itemWidth &&
        contentY >= itemY && contentY < itemY + itemHeight
}
