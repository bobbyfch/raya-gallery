package com.limaraya.raya.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
