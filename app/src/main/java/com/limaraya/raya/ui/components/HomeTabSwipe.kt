package com.limaraya.raya.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.RayaTab
import com.limaraya.raya.data.tabSwipeDestination
import com.limaraya.raya.data.tabSwipeOwnsAxis
import com.limaraya.raya.data.tabSwipeStartsInside
import kotlin.math.abs

/**
 * Root page only. Observe child input in Main pass: the nested carousel,
 * vertical scroller, marking and pinch get first refusal. Commit only on lift.
 * No speculative adjacent gallery composition or bitmap animation.
 */
internal fun Modifier.homeTabSwipe(
    enabled: Boolean,
    tab: RayaTab,
    order: List<RayaTab>,
    onTab: (RayaTab) -> Unit,
): Modifier = composed {
    val currentOnTab = rememberUpdatedState(onTab)
    val currentEnabled = rememberUpdatedState(enabled)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Keep the pointer node mounted when a long hold enters marking.
    // Removing the ancestor node mid-contact can cancel a child grid stroke.
    pointerInput(tab, order, rtl) {
        val edge = 36.dp.toPx()
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (!currentEnabled.value) return@awaitEachGesture
            if (!tabSwipeStartsInside(down.position.x, size.width.toFloat(), edge)) return@awaitEachGesture
            var owned = false
            var initialSign = 0
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Main)
                if (!currentEnabled.value) break
                val change = e.changes.firstOrNull { it.id == down.id } ?: break
                if (e.changes.any { it.id != down.id && (it.pressed || it.previousPressed) }) break
                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y
                if (change.isConsumed) break
                if (!change.pressed) {
                    if (owned) {
                        change.consume()
                        if (if (dx < 0f) initialSign == -1 else initialSign == 1) {
                            tabSwipeDestination(
                                tab, order, dx, dy,
                                maxOf(64.dp.toPx(), size.width * .14f),
                                rtl,
                            )?.let(currentOnTab.value)
                        }
                    }
                    break
                }
                if (!owned) {
                    if (change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) break
                    if (abs(dy) > slop && !tabSwipeOwnsAxis(dx, dy, slop)) break
                    if (tabSwipeOwnsAxis(dx, dy, slop)) {
                        owned = true
                        initialSign = if (dx < 0f) -1 else 1
                    }
                }
                if (owned) change.consume()
            }
        }
    }
}
