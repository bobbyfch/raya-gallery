package com.limaraya.raya.ui.components

/** Results distinguish hardware/semantic accessibility long-clicks from a
 * pointer contact whose ownership was already lost to a scroll or pinch. */
internal enum class GridHoldResult { Armed, NoPointer, Blocked }

/**
 * One continuous marking contact. A Compose cell owns the actual long-click;
 * its current flat media index is the authoritative anchor, not the grid's
 * independent hit test before layout and content padding have settled.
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

    fun begin() {
        contact = Any()
        eligible = true
        anchor = null
        forceAdd = false
        lastTarget = null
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
        contact = null
    }
}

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
