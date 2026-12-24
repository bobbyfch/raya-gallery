package com.limaraya.raya.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaStoreThumbnailPolicyTest {
    @Test fun aspectAwareProviderRequestAvoidsNeedlessSecondDecode() {
        val wide = providerThumbnailPlan(256, 4000, 2250, false)
        assertEquals(455, wide.width)
        assertEquals(256, wide.height)
        assertTrue(providerThumbnailAccepted(wide, 455, 256))
        assertFalse(providerThumbnailAccepted(wide, 90, 50))
        val fit = providerThumbnailPlan(512, 4000, 2000, true)
        assertEquals(512, fit.width); assertEquals(256, fit.height)
        assertFalse(providerThumbnailAccepted(fit, 512, 512))
        assertTrue(providerThumbnailAccepted(fit, 512, 256))
        val panorama = providerThumbnailPlan(768, 12000, 1000, false)
        assertTrue(panorama.width <= 1024 && panorama.height <= 1024)
        assertTrue(providerThumbnailAccepted(panorama, panorama.width, panorama.height))
        val tiny = providerThumbnailPlan(256, 80, 60, false)
        assertTrue(providerThumbnailAccepted(tiny, 80, 60))
    }

    @Test fun boundedLocalStillMediaUsesProvider() {
        assertTrue(usesProviderThumbnail(1, "media", 256, false, false, false))
        assertTrue(usesProviderThumbnail(1, "media", 768, false, false, false))
    }

    @Test fun externalAnimatedRawAndLargeRequestsKeepExistingDecode() {
        assertFalse(usesProviderThumbnail(-1, "media", 256, false, false, false))
        assertFalse(usesProviderThumbnail(1, "documents", 256, false, false, false))
        assertFalse(usesProviderThumbnail(1, "media", 0, false, false, false))
        assertFalse(usesProviderThumbnail(1, "media", 1024, false, false, false))
        assertFalse(usesProviderThumbnail(1, "media", 256, true, false, false))
        assertFalse(usesProviderThumbnail(1, "media", 256, false, true, false))
        assertFalse(usesProviderThumbnail(1, "media", 256, false, false, true))
    }
}
