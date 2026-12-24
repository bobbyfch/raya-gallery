package com.limaraya.raya.ui.components

import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.Route
import com.limaraya.raya.galleryUsesStationaryCanvas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryMotionTest {
    @Test fun sharedBoundsAndRouteHaveOneClockWithNoDelayedFade() {
        val bounds = GalleryMotion.media<Float>()
        val preview = GalleryMotion.media<Float>(predictive = true)
        assertEquals(bounds.durationMillis, preview.durationMillis)
        assertEquals(0, bounds.delay)
        assertEquals(0, preview.delay)
        assertEquals(.5f, preview.easing.transform(.5f), .0001f)
        assertEquals(0f, bounds.easing.transform(0f), .0001f)
        assertEquals(1f, bounds.easing.transform(1f), .0001f)
        // A tap should move immediately, then decelerate; no dead interval
        // or late burst as in a delayed fade or double-eased transformation.
        val firstQuarter = bounds.easing.transform(.25f)
        val lastQuarter = 1f - bounds.easing.transform(.75f)
        assertTrue(firstQuarter > .25f)
        assertTrue(firstQuarter > lastQuarter)
        var previous = 0f
        for (index in 1..100) {
            val step = bounds.easing.transform(index / 100f)
            assertTrue(step >= previous && step <= 1f)
            previous = step
        }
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
            Route.Settings, Route.Vault, Route.Cleanup, Route.Memories, Route.Slideshow, Route.Collage)
        for (route in allRoutes) {
            assertTrue(galleryUsesStationaryCanvas(Route.Viewer, route))
            assertTrue(galleryUsesStationaryCanvas(route, Route.Viewer))
            assertTrue(galleryUsesStationaryCanvas(Route.AlbumDetail(1), route))
            assertTrue(galleryUsesStationaryCanvas(route, Route.AlbumDetail(1)))
        }
        assertTrue(galleryUsesStationaryCanvas(null, Route.Home))
        assertTrue(!galleryUsesStationaryCanvas(Route.Home, Route.Settings))
    }
}
