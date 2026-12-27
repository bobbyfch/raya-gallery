package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickTabTest {
    @Test fun onlyFivePublicTabDestinations() {
        assertEquals(RayaTab.Timeline, quickTabDestination(QUICK_TAB_ACTION, "moments"))
        assertEquals(RayaTab.Search, quickTabDestination(QUICK_TAB_ACTION, "search"))
        assertEquals(RayaTab.Album, quickTabDestination(QUICK_TAB_ACTION, "albums"))
        assertEquals(RayaTab.Collections, quickTabDestination(QUICK_TAB_ACTION, "collections"))
        assertEquals(RayaTab.Tools, quickTabDestination(QUICK_TAB_ACTION, "tools"))
        for (value in listOf(null, "vault", "trash", "editor", "albums/secret", "Albums", "Search")) {
            assertNull(quickTabDestination(QUICK_TAB_ACTION, value))
        }
        assertNull(quickTabDestination("android.intent.action.VIEW", "albums"))
    }
}
