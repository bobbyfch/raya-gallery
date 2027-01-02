package com.limaraya.raya

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteRestoreTest {
    @Test fun restoreRequiresCurrentKeyInSavedWindow() {
        assertFalse(canRestoreViewerSession(emptyList(), null))
        assertFalse(canRestoreViewerSession(listOf("old"), "external"))
        assertTrue(canRestoreViewerSession(listOf("a", "b"), "b"))
    }


    @Test
    fun `routes round trip through saved state encoding`() {
        val routes = listOf(
            Route.Home, Route.Search, Route.AlbumDetail(42L), Route.Trash,
            Route.Favorites, Route.Archive, Route.Viewer, Route.Settings(),
            Route.Cleanup, Route.Memories,
        )
        assertEquals(routes, routes.map { decodeRoute(encodeRoute(it)) })
    }

    @Test
    fun `transient routes are dropped on restore`() {
        val saved = listOf("Home", "Vault", "Editor", "Slideshow", "Collage", "Viewer")
        assertEquals(listOf(Route.Home, Route.Viewer), restorableBackStack(saved))
    }

    @Test
    fun `viewer stays on top and home is guaranteed`() {
        assertEquals(
            listOf(Route.Home, Route.Viewer),
            restorableBackStack(listOf("Viewer", "Settings")),
        )
        assertEquals(listOf(Route.Home), restorableBackStack(listOf("bogus")))
        assertEquals(
            listOf(Route.Home, Route.AlbumDetail(7L)),
            restorableBackStack(listOf("AlbumDetail:7")),
        )
    }

    @Test
    fun `seeded random saved stacks always restore to a sane stack`() {
        // Process-death adversarial: arbitrary persisted route strings,
        // reproducible seed. Invariants: Home first, no duplicates, no
        // transient routes, Viewer only on top, never empty.
        val pool = listOf(
            "Home", "Search", "Trash", "Favorites", "Archive", "Viewer",
            "Editor", "Slideshow", "Collage", "Vault", "Cleanup",
            "Memories", "Settings", "AlbumDetail:7", "AlbumDetail:-3",
            "AlbumDetail:abc", "bogus", "", "Viewer:extra",
        )
        val random = Random(20270102)
        repeat(2_000) {
            val saved = List(random.nextInt(0, 10)) { pool[random.nextInt(pool.size)] }
            val restored = restorableBackStack(saved)
            assertTrue(restored.isNotEmpty())
            assertEquals(Route.Home, restored.first())
            assertEquals(restored.distinct(), restored)
            assertTrue(
                restored.none {
                    it is Route.Editor || it is Route.Slideshow ||
                        it is Route.Collage || it is Route.Vault
                },
            )
            val viewerAt = restored.indexOf(Route.Viewer)
            assertTrue(viewerAt < 0 || viewerAt == restored.lastIndex)
        }
    }
}
