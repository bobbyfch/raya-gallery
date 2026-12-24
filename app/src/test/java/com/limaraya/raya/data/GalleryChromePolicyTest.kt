package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class GalleryChromePolicyTest {
    @Test fun statusUnderlayIsRestrictedToFullyGrantedMediaTabs() {
        RayaTab.entries.forEach { tab ->
            MediaAccess.entries.forEach { access ->
                assertEquals(
                    access == MediaAccess.Full && (tab == RayaTab.Timeline || tab == RayaTab.Album),
                    galleryUsesStatusUnderlay(tab, access),
                )
            }
        }
    }
}
