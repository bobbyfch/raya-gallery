package com.limaraya.raya.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.theme.Bloom
import kotlin.math.sign

internal class HeaderScrollState(threshold: Float) : NestedScrollConnection {
    private val threshold = threshold.coerceAtLeast(1f)
    private var travel = 0f
    var shown by mutableStateOf(true)
        private set

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        // Don't intercept pull to refresh, gestures in the grid or flings.
        if (source == NestedScrollSource.UserInput && consumed.y != 0f) {
            if (travel.sign != consumed.y.sign) travel = 0f
            travel = (travel + consumed.y).coerceIn(-threshold, threshold)
            if (travel <= -threshold) shown = false
            if (travel >= threshold) shown = true
        }
        // A small reverse gesture that reaches the top should reveal it too.
        if (source == NestedScrollSource.UserInput && available.y > 0f) shown = true
        return Offset.Zero
    }
}

@Composable
internal fun rememberHeaderScrollState(): HeaderScrollState {
    val threshold = with(LocalDensity.current) { 12.dp.toPx() }
    return remember(threshold) { HeaderScrollState(threshold) }
}

@Composable
internal fun ScrollAwayHeader(
    state: HeaderScrollState,
    forceVisible: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val motion = LocalMotionMode.current
    AnimatedVisibility(
        visible = forceVisible || state.shown,
        modifier = modifier,
        enter = when (motion) {
            MotionMode.Penuh -> slideInVertically(motionSpec(motion)) { -it / 2 } + fadeIn(motionEffectsSpec(motion))
            MotionMode.Ringan -> fadeIn(motionEffectsSpec(motion))
            MotionMode.Mati -> EnterTransition.None
        },
        exit = when (motion) {
            MotionMode.Penuh -> slideOutVertically(motionSpec(motion)) { -it / 2 } + fadeOut(motionEffectsSpec(motion))
            MotionMode.Ringan -> fadeOut(motionEffectsSpec(motion))
            MotionMode.Mati -> ExitTransition.None
        },
    ) { content() }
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
