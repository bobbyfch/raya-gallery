package com.limaraya.raya.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.Route
import com.limaraya.raya.galleryUsesStationaryCanvas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryMotionTest {
    @Test fun heroSpringIsFullyDampedAndPredictiveStaysLinear() {
        // Hero buka/tutup viewer: spring teredam penuh ala Apple, tanpa
        // overshoot; predictive back tetap linear mengikuti gestur.
        val bounds = GalleryMotion.media<Float>() as SpringSpec<Float>
        assertEquals(Spring.DampingRatioNoBouncy, bounds.dampingRatio, .0001f)
        assertEquals(380f, bounds.stiffness, .0001f)
        val preview = GalleryMotion.media<Float>(predictive = true) as TweenSpec<Float>
        assertEquals(GalleryMotion.mediaMillis, preview.durationMillis)
        assertEquals(0, preview.delay)
        assertEquals(.5f, preview.easing.transform(.5f), .0001f)
    }

    @Test fun motionModesAreBoundedAndPredictiveIsSeekable() {
        assertEquals(0, GalleryMotion.chrome<Float>(MotionMode.Mati).durationMillis)
        assertTrue(GalleryMotion.chrome<Float>(MotionMode.Ringan).durationMillis <
            GalleryMotion.chrome<Float>(MotionMode.Penuh).durationMillis)
        val seek = GalleryMotion.route<Float>(predictive = true)
        for (index in 0..10) {
            val progress = index / 10f
            assertEquals(progress, seek.easing.transform(progress), .0001f)
        }
        assertTrue(GalleryMotion.settleGuardMillis > GalleryMotion.mediaMillis)
    }

    @Test fun openIntentIsSynchronousAndClearsOnFailure() {
        val origin = GalleryOpenIntent()
        assertEquals(null, origin.mediaKey)
        origin.dispatch("image") {
            assertEquals("image", origin.mediaKey)
            origin.dispatch("nested") { assertEquals("nested", origin.mediaKey) }
            assertEquals("image", origin.mediaKey)
        }
        assertEquals(null, origin.mediaKey)
        runCatching { origin.dispatch("image") { error("failed open") } }
        assertEquals(null, origin.mediaKey)
    }

    @Test fun mediaAndAlbumNavigationNeverScalesOrSlidesChrome() {
        val allRoutes = listOf(Route.Home, Route.Search, Route.AlbumDetail(1),
            Route.Trash, Route.Favorites, Route.Archive, Route.Viewer, Route.Editor,
            Route.Settings(), Route.Vault, Route.Cleanup, Route.Memories, Route.Slideshow, Route.Collage)
        for (route in allRoutes) {
            assertTrue(galleryUsesStationaryCanvas(Route.Viewer, route))
            assertTrue(galleryUsesStationaryCanvas(route, Route.Viewer))
            assertTrue(galleryUsesStationaryCanvas(Route.AlbumDetail(1), route))
            assertTrue(galleryUsesStationaryCanvas(route, Route.AlbumDetail(1)))
        }
        assertTrue(galleryUsesStationaryCanvas(null, Route.Home))
        assertTrue(!galleryUsesStationaryCanvas(Route.Home, Route.Settings()))
    }
}
