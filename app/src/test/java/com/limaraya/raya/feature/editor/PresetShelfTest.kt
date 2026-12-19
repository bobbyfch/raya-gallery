package com.limaraya.raya.feature.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class PresetShelfTest {
    private fun known(id: String): Boolean = id.startsWith("p-")

    @Test fun recentMovesToFrontDeduplicatesAndCaps() {
        val shelf = (0..30).fold(PresetShelf()) { history, index -> history.select("p-$index", ::known) }
            .select("p-12", ::known)
        assertEquals(RECENT_PRESET_LIMIT, shelf.recent.size)
        assertEquals(listOf("p-12", "p-30", "p-29"), shelf.recent.take(3))
        assertEquals(shelf.recent, shelf.recent.distinct())
    }

    @Test fun favoritesAreIndependentFromHistoryAndWantLatestFirst() {
        val shelf = PresetShelf().select("p-01", ::known)
            .toggleFavorite("p-01", ::known).toggleFavorite("p-02", ::known)
        assertEquals(listOf("p-02", "p-01"), shelf.favorites)
        assertEquals(listOf("p-01"), shelf.recent)
        assertEquals(listOf("p-02"), shelf.toggleFavorite("p-01", ::known).favorites)
    }

    @Test fun originalAndUnknownDoNotEnterShelf() {
        val empty = PresetShelf()
        assertEquals(empty, empty.select(null, ::known).select("deleted", ::known).toggleFavorite("deleted", ::known))
        val restored = PresetShelf(listOf("p-04", "deleted", "p-04"), listOf("deleted", "p-02", "p-02"))
            .normalize(::known)
        assertEquals(PresetShelf(favorites = listOf("p-04"), recent = listOf("p-02")), restored)
    }
}
