package com.limaraya.raya.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import com.limaraya.raya.data.MotionMode

/**
 * One clock for navigation, shared media and its backdrop. Gesture previews
 * are linear in gesture progress; committed actions start promptly and settle
 * without a second acceleration or a delayed opacity cliff.
 */
internal object GalleryMotion {
    const val mediaMillis = 200
    const val routeMillis = 180
    const val chromeMillis = 140
    // Viewer chrome fades in just after the hero morph starts, so the
    // photo lands first and the controls settle over it.
    const val heroChromeDelayMillis = 70
    const val reducedMillis = 90
    const val settleGuardMillis = mediaMillis + 50
    const val returnMorphRetireMillis = mediaMillis + 150

    val settleEasing = CubicBezierEasing(.2f, .55f, .35f, 1f)

    /**
     * Hero buka/tutup viewer: spring halus teredam penuh ala Apple, tanpa
     * overshoot. Predictive back tetap linear mengikuti gestur.
     */
    fun <T> media(predictive: Boolean = false): FiniteAnimationSpec<T> =
        if (predictive) timed(mediaMillis, predictive = true)
        else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f)

    fun <T> route(predictive: Boolean = false): TweenSpec<T> =
        timed(routeMillis, predictive)

    fun <T> chrome(mode: MotionMode): TweenSpec<T> = timed(when (mode) {
        MotionMode.Penuh -> chromeMillis
        MotionMode.Ringan -> reducedMillis
        MotionMode.Mati -> 0
    })

    fun <T> reduced(predictive: Boolean = false): TweenSpec<T> =
        timed(reducedMillis, predictive)

    fun <T> timed(duration: Int, predictive: Boolean = false): TweenSpec<T> =
        tween(durationMillis = duration, easing = if (predictive) LinearEasing else settleEasing)
}

/** Marker exists only while a synchronous, verified grid click opens media.
 * Do not let an unrelated later callback borrow the previous grid's identity. */
internal class GalleryOpenIntent {
    var mediaKey: String? = null
        private set

    fun dispatch(key: String, open: () -> Unit) {
        val previous = mediaKey
        mediaKey = key
        try { open() } finally { mediaKey = previous }
    }
}

internal val LocalGalleryOpenIntent = compositionLocalOf<GalleryOpenIntent?> { null }
internal val LocalGalleryPredictiveMotion = compositionLocalOf { false }

/** Both ends of a shared image use identical bounds and blend timing. Only
 * the chosen tile registers; never animate every thumbnail in a scrolling grid. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.galleryMediaMorph(
    scope: SharedTransitionScope?,
    visibility: AnimatedVisibilityScope?,
    mediaKey: String,
): Modifier {
    if (scope == null || visibility == null) return this
    val predictive = LocalGalleryPredictiveMotion.current
    return with(scope) {
        this@galleryMediaMorph.sharedBounds(
            rememberSharedContentState(key = "media-$mediaKey"),
            animatedVisibilityScope = visibility,
            enter = fadeIn(GalleryMotion.media(predictive)),
            exit = fadeOut(GalleryMotion.media(predictive)),
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
            boundsTransform = { _, _ -> GalleryMotion.media(predictive) },
        )
    }
}
