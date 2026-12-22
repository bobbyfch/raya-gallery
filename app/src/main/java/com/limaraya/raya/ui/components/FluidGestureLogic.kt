package com.limaraya.raya.ui.components

/** Convert physical touch X to a logical tab centre. The indicator is bounded
 * to real cells, and logical offsets remain RTL safe under Modifier.offset. */
internal fun logicalTabCentre(x: Float, width: Int, count: Int, rtl: Boolean): Float? {
    if (!x.isFinite() || width <= 0 || count <= 0) return null
    val logical = (x / width * count - .5f).coerceIn(0f, (count - 1).toFloat())
    return if (rtl) count - 1f - logical else logical
}

/** Once the held pointer leaves the bar or a second finger joins, do not
 * navigate on release, even if the pointer later passes over a valid tab. */
internal fun cancelTabScrub(
    x: Float, y: Float, width: Int, height: Int, slop: Float,
    deltaX: Float, deltaY: Float, didScrub: Boolean, otherFinger: Boolean,
): Boolean {
    if (otherFinger || !x.isFinite() || !y.isFinite() || width <= 0 || height <= 0) return true
    if (x < -slop || x > width + slop || y < -slop || y > height + slop) return true
    return !didScrub && kotlin.math.abs(deltaY) > slop &&
        kotlin.math.abs(deltaY) > kotlin.math.abs(deltaX)
}

/** Smooth, bounded edge-autoscroll velocity. The caller integrates against
 * elapsed frame time so 60 Hz and 120 Hz move the same physical distance. */
internal fun edgeDragVelocity(y: Float, height: Float, edge: Float, maxPxPerSecond: Float): Float {
    if (!y.isFinite() || height <= 0f || edge <= 0f || maxPxPerSecond <= 0f) return 0f
    val band = edge.coerceAtMost(height / 2)
    val amount = when {
        y < band -> -((band - y) / band).coerceIn(0f, 1f)
        y > height - band -> ((y - height + band) / band).coerceIn(0f, 1f)
        else -> 0f
    }
    return amount * kotlin.math.abs(amount) * maxPxPerSecond
}
