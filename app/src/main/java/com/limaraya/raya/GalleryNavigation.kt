package com.limaraya.raya

import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.ui.draw.clipToBounds
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import com.limaraya.raya.ui.components.LocalRouteActive
import com.limaraya.raya.ui.components.LocalGalleryMorphKey
import com.limaraya.raya.ui.components.LocalGalleryMorphScope
import com.limaraya.raya.ui.components.LocalGalleryReturnReady
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.limaraya.raya.data.MotionMode

internal sealed interface Route : NavKey {
    data object Home : Route
    data object Search : Route
    data class AlbumDetail(val bucketId: Long) : Route
    data object Trash : Route
    data object Favorites : Route
    data object Archive : Route
    data object Viewer : Route
    data object Editor : Route
    data object Settings : Route
    data object Vault : Route
    data object Cleanup : Route
    data object Memories : Route
    data object Slideshow : Route
    data object Collage : Route
}

/** Keep the parent destination still. Shared photo/poster bounds render in the
 * overlay; only one opaque route moves. No full-screen crossfade. */
internal fun routeTransition(
    scope: AnimatedContentTransitionScope<Scene<Route>>,
    motion: MotionMode,
    popping: Boolean = false,
): ContentTransform {
    if (motion != MotionMode.Penuh) return EnterTransition.None togetherWith ExitTransition.None
    val from = scope.initialState.key
    val to = scope.targetState.key
    return when {
        from == Route.Viewer && popping -> EnterTransition.None togetherWith (
            scaleOut(tween(220), targetScale = .82f) + fadeOut(tween(45, delayMillis = 175))
        )
        to == Route.Viewer && !popping -> (scaleIn(tween(180), initialScale = .96f) + fadeIn(tween(100))) togetherWith ExitTransition.None
        // Albums are content containers rather than detail panes sliding
        // across the whole screen. Keep the underlying grid stationary.
        from is Route.AlbumDetail && to == Route.Home ->
            EnterTransition.None togetherWith (scaleOut(tween(200), targetScale = .96f) +
                fadeOut(tween(90, delayMillis = 110)))
        to is Route.AlbumDetail ->
            (scaleIn(tween(200), initialScale = .96f) + fadeIn(tween(120))) togetherWith ExitTransition.None
        popping -> EnterTransition.None togetherWith slideOutHorizontally(tween(170)) { it }
        else -> slideInHorizontally(tween(170)) { it } togetherWith ExitTransition.None
    }
}

/** A predictive gesture renders both the current and previous destinations.
 * Give every entry its own opaque, clipped canvas instead of relying on the
 * activity's shared background. Otherwise empty grid cells reveal the previous
 * screen and both top/bottom bars can be painted over one another. */
internal class OpaqueRouteDecorator : NavEntryDecorator<Route>(
    decorate = { entry ->
        Surface(
            modifier = Modifier.fillMaxSize().clipToBounds(),
            color = MaterialTheme.colorScheme.background,
        ) {
            entry.Content()
        }
    },
)

@OptIn(ExperimentalSharedTransitionApi::class)
internal fun activeRouteProvider(
    stack: List<Route>,
    morphScope: SharedTransitionScope,
    morphKeyFor: (Route) -> String?,
    returnReadyFor: (Route) -> Boolean,
    provider: (Route) -> NavEntry<Route>,
): (Route) -> NavEntry<Route> = { route ->
    val original = provider(route)
    NavEntry<Route>(navEntry = original) {
        CompositionLocalProvider(
            LocalRouteActive provides (stack.lastOrNull() == route),
            LocalGalleryMorphKey provides morphKeyFor(route),
            LocalGalleryMorphScope provides morphScope,
            LocalGalleryReturnReady provides returnReadyFor(route),
        ) {
            original.Content()
        }
    }
}

/** Predictive back seeks only one opaque route. The destination remains
 * stationary; the interactive gesture never races a shared-bounds overlay. */
internal fun predictiveRouteTransition(motion: MotionMode, swipeEdge: Int, leaving: Route?): ContentTransform =
    if (motion == MotionMode.Penuh && (leaving == Route.Viewer || leaving is Route.AlbumDetail)) {
        val scale = if (leaving == Route.Viewer) .82f else .96f
        EnterTransition.None togetherWith scaleOut(tween(220, easing = LinearEasing), targetScale = scale)
    } else if (motion == MotionMode.Penuh) {
        EnterTransition.None togetherWith slideOutHorizontally(
            animationSpec = tween(180, easing = LinearEasing),
            targetOffsetX = { width ->
                if (swipeEdge == BackEventCompat.EDGE_RIGHT) -width else width
            },
        )
    } else {
        EnterTransition.None togetherWith ExitTransition.None
    }
