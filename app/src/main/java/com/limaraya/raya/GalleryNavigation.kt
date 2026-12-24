package com.limaraya.raya

import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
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
import com.limaraya.raya.ui.components.LocalGalleryPreviewReturnKey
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

// Navigation3 scene keys identify content, not the Route itself (default
// content keys are saveable strings/composites). Carry explicit metadata or
// ordinary button-back silently takes the generic slide branch.
private const val RAYA_ROUTE_METADATA = "raya.motion.route"
internal fun Scene<Route>.rayaMotionRoute(): Route? =
    entries.lastOrNull()?.metadata?.get(RAYA_ROUTE_METADATA) as? Route

internal fun galleryUsesStationaryCanvas(from: Route?, to: Route?): Boolean =
    from == null || to == null || from == Route.Viewer || to == Route.Viewer ||
        from is Route.AlbumDetail || to is Route.AlbumDetail

/**
 * Gallery media and album surfaces never scale their page. Only the matched
 * media pixels move in the shared transition overlay; chrome/canvas are static
 * and fade away. Missing/filtered/unavailable targets fade in place rather
 * than pretending the whole screen is a thumbnail.
 */
internal fun routeTransition(
    scope: AnimatedContentTransitionScope<Scene<Route>>,
    motion: MotionMode,
    popping: Boolean = false,
    rtl: Boolean = false,
): ContentTransform {
    if (motion == MotionMode.Mati) return EnterTransition.None togetherWith ExitTransition.None
    if (motion == MotionMode.Ringan) {
        return if (popping) EnterTransition.None togetherWith fadeOut(GalleryMotion.reduced())
        else fadeIn(GalleryMotion.reduced()) togetherWith ExitTransition.None
    }
    val from = scope.initialState.rayaMotionRoute()
    val to = scope.targetState.rayaMotionRoute()
    val direction = if (rtl) -1 else 1
    return when {
        galleryUsesStationaryCanvas(from, to) -> gallerySceneTransition(popping)
        popping -> EnterTransition.None togetherWith
            (slideOutHorizontally(GalleryMotion.route()) { direction * it / 5 } +
                fadeOut(GalleryMotion.route()))
        else -> (slideInHorizontally(GalleryMotion.route()) { direction * it / 5 } +
            fadeIn(GalleryMotion.route())) togetherWith ExitTransition.None
    }
}

private fun gallerySceneTransition(popping: Boolean, predictive: Boolean = false): ContentTransform =
    if (popping) EnterTransition.None togetherWith fadeOut(GalleryMotion.media(predictive))
    else fadeIn(GalleryMotion.media(predictive)) togetherWith ExitTransition.None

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
    previewReturnKeyFor: (Route) -> String?,
    provider: (Route) -> NavEntry<Route>,
): (Route) -> NavEntry<Route> = { route ->
    val original = provider(route)
    NavEntry<Route>(
        key = route, contentKey = original.contentKey,
        metadata = original.metadata + (RAYA_ROUTE_METADATA to route),
    ) {
        CompositionLocalProvider(
            LocalRouteActive provides (stack.lastOrNull() == route),
            LocalGalleryMorphKey provides morphKeyFor(route),
            LocalGalleryMorphScope provides morphScope,
            LocalGalleryReturnReady provides returnReadyFor(route),
            LocalGalleryReturnIndex provides returnIndexFor(route),
            LocalGalleryPreviewReturnKey provides previewReturnKeyFor(route),
        ) {
            original.Content()
        }
    }
}

/** The shared media remains registered during predictive back. Only the
 * viewport backdrop/chrome fades; no route-level scale or slide for media. */
internal fun predictiveRouteTransition(
    motion: MotionMode, swipeEdge: Int, leaving: Route?, destination: Route?,
): ContentTransform = when (motion) {
    MotionMode.Mati, MotionMode.Ringan -> EnterTransition.None togetherWith ExitTransition.None
    MotionMode.Penuh -> when {
        galleryUsesStationaryCanvas(leaving, destination) ->
            gallerySceneTransition(popping = true, predictive = true)
        else -> EnterTransition.None togetherWith
            slideOutHorizontally(GalleryMotion.route(predictive = true)) { width ->
                if (swipeEdge == BackEventCompat.EDGE_RIGHT) -width / 5 else width / 5
            }
    }
}
