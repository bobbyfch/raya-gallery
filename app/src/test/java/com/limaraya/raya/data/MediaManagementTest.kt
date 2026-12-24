package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaManagementTest {
    @Test fun grantedOnAndroid12PlusSkipsSystemDialog() {
        assertEquals(MediaConsentPath.ManageMedia, mediaConsentPath(31, true))
        assertEquals(MediaConsentPath.ManageMedia, mediaConsentPath(37, true))
    }

    @Test fun notGrantedKeepsSystemConsent() {
        assertEquals(MediaConsentPath.SystemConsent, mediaConsentPath(31, false))
        assertEquals(MediaConsentPath.SystemConsent, mediaConsentPath(37, false))
    }

    @Test fun belowAndroid12AlwaysSystemConsent() {
        assertEquals(MediaConsentPath.SystemConsent, mediaConsentPath(30, true))
        assertEquals(MediaConsentPath.SystemConsent, mediaConsentPath(30, false))
    }
}
