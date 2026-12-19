package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceAlbumsStoreTest {
    private val mounted = setOf("external_primary", "5d8b-29a5")

    @Test
    fun regularNamesAreTrimmedAndUnicodeCanonicalized() {
        assertEquals("Liburan 2026", validDeviceAlbumName("  Liburan 2026  "))
        assertEquals("Café", validDeviceAlbumName("Cafe\u0301"))
        assertEquals("冬", validDeviceAlbumName("冬"))
    }

    @Test
    fun rejectsPathsHiddenOrReservedNamesAndOversizedInputs() {
        for (bad in listOf("", "../Camera", "a/b", "a\\b", "a:b", "a\n", ".hidden", "name.", "NUL.jpg", "COM1", "a".repeat(61))) {
            assertNull(bad, validDeviceAlbumName(bad))
        }
        assertNull(validDeviceAlbumName("a\nb"))
    }

    @Test
    fun acceptsPrimaryAndMountedSdMediaLocations() {
        assertEquals(DeviceAlbumLocation("external_primary", "Pictures/Raya/"), deviceAlbumLocation("primary:Pictures/Raya", mounted))
        assertEquals(DeviceAlbumLocation("5d8b-29a5", "DCIM/"), deviceAlbumLocation("5D8B-29A5:DCIM", mounted))
    }

    @Test
    fun rejectsUnmountedVolumesRootsCloudIdsAndHiddenMediaPaths() {
        for (location in listOf(
            "primary:", "5D8B-29A5:", "5D8B-29A6:Pictures", "external:Pictures", "primary:Download",
            "primary:Android/obb", "primary:Pictures/../Secrets", "primary:Pictures/.hidden", "primary:/Pictures",
            "primary:Movies", "drive:Pictures",
        )) {
            assertNull(location, deviceAlbumLocation(location, mounted))
        }
    }
}
