package com.limaraya.raya.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaOriginalTest {
    @Test fun mediaStoreUriWithLocationPermissionRequiresOriginal() {
        assertTrue(shouldRequireOriginal("media", mediaLocationGranted = true))
    }

    @Test fun withoutLocationPermissionStaysRedacted() {
        assertFalse(shouldRequireOriginal("media", mediaLocationGranted = false))
    }

    @Test fun nonMediaStoreUrisAreUntouched() {
        assertFalse(shouldRequireOriginal("com.android.externalstorage.documents", true))
        assertFalse(shouldRequireOriginal("com.limaraya.raya.fileprovider", true))
        assertFalse(shouldRequireOriginal(null, true))
    }
}
