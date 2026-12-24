package com.limaraya.raya

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device-only smoke checks for the installed package contract.
 * No media, permissions, or user data are touched.
 */
@RunWith(AndroidJUnit4::class)
class PackageTargetSdkTest {

    private val targetContext get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun packageNameIsRaya() {
        assertEquals("com.limaraya.raya", targetContext.packageName)
    }

    @Test
    fun targetSdkIsAndroid17() {
        assertEquals(37, targetContext.applicationInfo.targetSdkVersion)
    }

    @Test
    fun minSdkStaysAndroid11() {
        assertEquals(30, targetContext.applicationInfo.minSdkVersion)
    }
}
