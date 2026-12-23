package com.limaraya.raya.data

import kotlin.math.abs

/** Direct, deliberate horizontal swipes only. The system owns both edges. */
internal fun tabSwipeStartsInside(x: Float, width: Float, edge: Float): Boolean =
    width > 2 * edge && x.isFinite() && x > edge && x < width - edge

internal fun tabSwipeOwnsAxis(dx: Float, dy: Float, slop: Float): Boolean =
    dx.isFinite() && dy.isFinite() && abs(dx) > slop && abs(dx) > abs(dy) * 1.35f

internal fun tabSwipeDestination(
    from: RayaTab,
    order: List<RayaTab>,
    dx: Float,
    dy: Float,
    distance: Float,
    rtl: Boolean,
): RayaTab? {
    if (!tabSwipeOwnsAxis(dx, dy, distance)) return null
    val tabs = normalizeTabOrder(order)
    val step = if ((dx < 0) != rtl) 1 else -1
    return tabs.getOrNull(tabs.indexOf(from) + step)
}
