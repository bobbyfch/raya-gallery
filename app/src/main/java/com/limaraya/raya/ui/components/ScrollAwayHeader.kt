package com.limaraya.raya.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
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
        enter = slideInVertically(motionSpec(motion)) { -it / 2 } + fadeIn(motionSpec(motion)),
        exit = slideOutVertically(motionSpec(motion)) { -it / 2 } + fadeOut(motionSpec(motion)),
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
            .heightIn(min = 56.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) { start() }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { title() }
        Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) { end() }
    }
}

/** Translucent wash and one-pixel edge, without sampling or blurring the photo grid. */
@Composable
internal fun Modifier.galleryChrome(top: Boolean, highContrast: Boolean): Modifier {
    val palette = MaterialTheme.colorScheme
    val base = palette.surface
    val edge = palette.onSurface.copy(alpha = if (highContrast) 0.30f else 0.12f)
    val colors = if (top) {
        listOf(base.copy(alpha = 0.99f), base.copy(alpha = 0.88f))
    } else {
        listOf(lerp(base, palette.onSurface, 0.07f).copy(alpha = 0.90f),
            lerp(base, palette.primary, 0.06f).copy(alpha = 0.99f))
    }
    return drawWithCache {
        val gradient = Brush.verticalGradient(colors, endY = size.height.coerceAtLeast(1f))
        onDrawBehind {
            if (highContrast) drawRect(base) else drawRect(gradient)
            if (size.height >= 1f) drawRect(
                edge,
                topLeft = Offset(0f, if (top) size.height - 1f else 0f),
                size = Size(size.width, 1f),
            )
        }
    }
}
