package com.limaraya.raya

import org.junit.Assert.assertEquals
import org.junit.Test

class RouteRestoreTest {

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
}
