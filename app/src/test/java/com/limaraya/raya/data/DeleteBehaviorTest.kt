package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DeleteBehaviorTest {
    @Test fun onlyExplicitRecoverableTrashSkipsTheGalleryPrompt() {
        for (mode in DeleteBehavior.entries) {
            for (ask in listOf(true, false)) {
                for (forced in listOf(true, false)) {
                    val expected = forced || ask || mode == DeleteBehavior.Permanent
                    assertEquals(expected, mode.requiresGalleryConfirmation(ask, forced))
                }
            }
        }
    }
}
