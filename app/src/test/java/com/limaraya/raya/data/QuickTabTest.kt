package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickTabTest {
    @Test fun onlyThreePublicDestinations() {
        assertEquals(RayaTab.Timeline, quickTabDestination(QUICK_TAB_ACTION, "moments"))
        assertEquals(RayaTab.Album, quickTabDestination(QUICK_TAB_ACTION, "albums"))
        assertEquals(RayaTab.Collections, quickTabDestination(QUICK_TAB_ACTION, "collections"))
        for (value in listOf(null, "vault", "trash", "editor", "albums/secret", "Albums", "tools")) {
            assertNull(quickTabDestination(QUICK_TAB_ACTION, value))
        }
        assertNull(quickTabDestination("android.intent.action.VIEW", "albums"))
    }
}
