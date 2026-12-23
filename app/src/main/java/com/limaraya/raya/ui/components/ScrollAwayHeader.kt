package com.limaraya.raya.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.dp
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.theme.LocalMotionMode
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Native-style enter-always: the header owns only the vertical distance that
 * actually changes its measured height. Remaining pixels go to the grid.
 * Layout reads the offset in measure, so a drag never toggles an entire toolbar
 * in/out of composition or reserves a stale spacer.
 */
internal class HeaderScrollState : NestedScrollConnection {
    private var heightPx = 0f
    private var forced = false
    private var gesture = false
    private var epoch = 0L
    private var snapMillis = 120
    var collapsedPx by mutableFloatStateOf(0f)
        private set

    fun configure(forceVisible: Boolean, durationMillis: Int) {
        snapMillis = durationMillis.coerceAtLeast(0)
        if (forced != forceVisible) {
            forced = forceVisible
            epoch++
            gesture = false
            if (forced) collapsedPx = 0f
        }
    }

    fun setMeasuredHeight(height: Int) {
        val next = height.coerceAtLeast(0).toFloat()
        if (heightPx != next) {
            val fraction = if (heightPx > 0f) collapsedPx / heightPx else 0f
            heightPx = next
            collapsedPx = if (forced) 0f else (next * fraction).coerceIn(0f, next)
            epoch++
        }
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (forced || !available.y.isFinite() || !available.x.isFinite() || available.y == 0f || abs(available.y) < abs(available.x)) return Offset.Zero
        if (source == NestedScrollSource.UserInput) {
            gesture = true
            epoch++ // invalidate an interrupted settling animation
        } else if (!gesture) return Offset.Zero
        val before = collapsedPx
        collapsedPx = (before - available.y).coerceIn(0f, heightPx)
        return Offset(0f, before - collapsedPx)
    }

    /** Explicit return to the top invalidates an interrupted settle animation. */
    fun reveal() {
        epoch++
        gesture = false
        collapsedPx = 0f
    }

    internal fun settleTarget(): Float = if (collapsedPx >= heightPx * .5f) heightPx else 0f

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (!gesture || forced) return Velocity.Zero
        gesture = false
        val target = settleTarget()
        val generation = ++epoch
        if (target != collapsedPx) {
            if (snapMillis == 0) collapsedPx = target
            else animate(collapsedPx, target, animationSpec = tween(snapMillis, easing = FastOutSlowInEasing)) { value, _ ->
                if (generation == epoch && !forced) collapsedPx = value.coerceIn(0f, heightPx)
            }
        }
        return Velocity.Zero
    }
}

@Composable
internal fun rememberHeaderScrollState(): HeaderScrollState = remember { HeaderScrollState() }

@Composable
internal fun ScrollAwayHeader(
    state: HeaderScrollState,
    forceVisible: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val motion = LocalMotionMode.current
    SideEffect {
        state.configure(forceVisible, when (motion) {
            MotionMode.Mati -> 0
            MotionMode.Ringan -> 80
            MotionMode.Penuh -> 120
        })
    }
    Layout(
        content = { Box(Modifier.fillMaxWidth().onSizeChanged { state.setMeasuredHeight(it.height) }) { content() } },
        modifier = modifier.clipToBounds(),
    ) { measurables, constraints ->
        val child = measurables.single().measure(constraints.copy(minHeight = 0))
        val offset = if (forceVisible) 0 else state.collapsedPx.roundToInt().coerceIn(0, child.height)
        layout(child.width, child.height - offset) {
            child.placeRelative(0, -offset)
        }
    }
}

/** Equal action slots keep the title centered instead of centering it in the leftover space. */
@Composable
internal fun CenteredGalleryBar(
    start: @Composable () -> Unit = {},
    end: @Composable () -> Unit = {},
    frosted: Boolean = true,
    highContrast: Boolean = false,
    title: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (frosted) Modifier.galleryChrome(top = true, highContrast = highContrast) else Modifier)
            .heightIn(min = 56.dp).padding(horizontal = Bloom.fine),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(Bloom.target), contentAlignment = Alignment.Center) { start() }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { title() }
        Box(Modifier.width(Bloom.target), contentAlignment = Alignment.Center) { end() }
    }
}

/** Edge-attached chrome without runtime blur; opaque for high contrast. */
@Composable
internal fun Modifier.galleryChrome(top: Boolean, highContrast: Boolean): Modifier {
    val palette = MaterialTheme.colorScheme
    val wash = if (highContrast) palette.surface else palette.surface.copy(alpha = if (top) .965f else .985f)
    val edge = palette.onSurface.copy(alpha = if (highContrast) .28f else .10f)
    return drawWithCache {
        onDrawBehind {
            drawRect(wash)
            // Top bars stay borderless unless the user asks for high contrast.
            if (size.height >= 1f && (!top || highContrast)) drawRect(
                edge,
                topLeft = Offset(0f, if (top) size.height - 1f else 0f),
                size = Size(size.width, 1f),
            )
        }
    }
}
