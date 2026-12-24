package com.limaraya.raya

import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideOutHorizontally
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
import com.limaraya.raya.ui.components.LocalGalleryReturnIndex
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.components.GalleryMotion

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

/** Keep the parent destination still. Shared media bounds own the spatial
 * morph; the enclosing viewer canvas only blends when a match is possible.
 * Unmatched media uses the same short, restrained scale/fade as predictive back. */
internal fun routeTransition(
    scope: AnimatedContentTransitionScope<Scene<Route>>,
    motion: MotionMode,
    popping: Boolean = false,
    viewerFallback: Boolean = false,
    rtl: Boolean = false,
): ContentTransform {
    if (motion == MotionMode.Mati) return EnterTransition.None togetherWith ExitTransition.None
    if (motion == MotionMode.Ringan) {
        return if (popping) EnterTransition.None togetherWith fadeOut(GalleryMotion.reduced())
        else fadeIn(GalleryMotion.reduced()) togetherWith ExitTransition.None
    }
    val from = scope.initialState.key
    val to = scope.targetState.key
    val direction = if (rtl) -1 else 1
    return when {
        from == Route.Viewer && popping -> mediaExit(viewerFallback)
        to == Route.Viewer && !popping -> {
            val enter = fadeIn(GalleryMotion.media())
            (if (viewerFallback) enter + scaleIn(GalleryMotion.media(),
                initialScale = GalleryMotion.viewerFallbackScale) else enter) togetherWith ExitTransition.None
        }
        from is Route.AlbumDetail && to == Route.Home ->
            albumExit()
        to is Route.AlbumDetail ->
            (scaleIn(GalleryMotion.media(), initialScale = GalleryMotion.albumScale) +
                fadeIn(GalleryMotion.media())) togetherWith ExitTransition.None
        popping -> EnterTransition.None togetherWith
            (slideOutHorizontally(GalleryMotion.route()) { direction * it / 5 } +
                fadeOut(GalleryMotion.route()))
        else -> (slideInHorizontally(GalleryMotion.route()) { direction * it / 5 } +
            fadeIn(GalleryMotion.route())) togetherWith ExitTransition.None
    }
}

private fun mediaExit(fallback: Boolean, predictive: Boolean = false): ContentTransform {
    // Keep the preview opaque throughout an interactive back gesture;
    // fading it would overlay both chrome bars at partial progress.
    val exit = if (predictive) {
        scaleOut(GalleryMotion.media(predictive = true), targetScale = GalleryMotion.viewerFallbackScale)
    } else {
        val fade = fadeOut(GalleryMotion.media())
        if (fallback) fade + scaleOut(GalleryMotion.media(),
            targetScale = GalleryMotion.viewerFallbackScale) else fade
    }
    return EnterTransition.None togetherWith exit
}

private fun albumExit(predictive: Boolean = false): ContentTransform =
    EnterTransition.None togetherWith (
        scaleOut(GalleryMotion.media(predictive), targetScale = GalleryMotion.albumScale) +
            if (predictive) ExitTransition.None else fadeOut(GalleryMotion.media())
    )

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
    returnIndexFor: (Route) -> Int?,
    provider: (Route) -> NavEntry<Route>,
): (Route) -> NavEntry<Route> = { route ->
    val original = provider(route)
    NavEntry<Route>(navEntry = original) {
        CompositionLocalProvider(
            LocalRouteActive provides (stack.lastOrNull() == route),
            LocalGalleryMorphKey provides morphKeyFor(route),
            LocalGalleryMorphScope provides morphScope,
            LocalGalleryReturnReady provides returnReadyFor(route),
            LocalGalleryReturnIndex provides returnIndexFor(route),
        ) {
            original.Content()
        }
    }
}

/** Predictive progress maps linearly to the same end geometry as a committed
 * fallback. No separately delayed fade or conflicting shared-bounds overlay. */
internal fun predictiveRouteTransition(motion: MotionMode, swipeEdge: Int, leaving: Route?): ContentTransform =
    when (motion) {
        MotionMode.Mati -> EnterTransition.None togetherWith ExitTransition.None
        MotionMode.Ringan -> EnterTransition.None togetherWith ExitTransition.None
        MotionMode.Penuh -> when (leaving) {
            Route.Viewer -> mediaExit(fallback = true, predictive = true)
            is Route.AlbumDetail -> albumExit(predictive = true)
            else -> EnterTransition.None togetherWith
                slideOutHorizontally(GalleryMotion.route(predictive = true)) { width ->
                    if (swipeEdge == BackEventCompat.EDGE_RIGHT) -width / 5 else width / 5
                }
        }
    }
