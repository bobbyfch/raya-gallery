package com.limaraya.raya.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaStoreThumbnailPolicyTest {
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
