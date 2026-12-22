package com.limaraya.raya.feature.memories

/** Timer advance is the same for every motion mode; only the page transition changes. */
internal data class SlideshowAdvance(val page: Int, val animate: Boolean)

internal fun slideshowAdvance(currentPage: Int, count: Int, allowAnimatedPage: Boolean): SlideshowAdvance? {
    if (count <= 1 || currentPage !in 0 until count) return null
    val target = (currentPage + 1) % count
    return SlideshowAdvance(target, allowAnimatedPage && target != 0)
}
