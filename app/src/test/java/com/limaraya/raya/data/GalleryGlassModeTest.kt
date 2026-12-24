package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class GalleryGlassModeTest {
    private fun material(
        mode: GalleryGlassMode = GalleryGlassMode.Auto,
        sdk: Int = 33,
        hardware: Boolean = true,
        contrast: Boolean = false,
        saver: Boolean = false,
        lowRam: Boolean = false,
        thermal: Boolean = false,
        ramGiB: Long = 8,
    ) = resolveGalleryGlassMaterial(
        mode, sdk, hardware, contrast, saver, lowRam, thermal, ramGiB * 1_073_741_824L,
    )

    @Test fun platformCapability() {
        assertEquals(GalleryGlassMaterial.Solid, material(sdk = 30))
        assertEquals(GalleryGlassMaterial.Frosted, material(sdk = 31))
        assertEquals(GalleryGlassMaterial.Frosted, material(sdk = 32))
        assertEquals(GalleryGlassMaterial.Liquid, material(sdk = 33))
    }

    @Test fun explicitLiquidNeverOverridesSafetyFallback() {
        assertEquals(GalleryGlassMaterial.Solid, material(GalleryGlassMode.Liquid, sdk = 30))
        assertEquals(GalleryGlassMaterial.Solid, material(GalleryGlassMode.Liquid, hardware = false))
        assertEquals(GalleryGlassMaterial.Solid, material(GalleryGlassMode.Liquid, contrast = true))
        assertEquals(GalleryGlassMaterial.Solid, material(GalleryGlassMode.Liquid, saver = true))
        assertEquals(GalleryGlassMaterial.Solid, material(GalleryGlassMode.Liquid, lowRam = true))
        assertEquals(GalleryGlassMaterial.Solid, material(GalleryGlassMode.Liquid, thermal = true))
    }

    @Test fun autoIsConservativeAndSolidAlwaysWins() {
        assertEquals(GalleryGlassMaterial.Solid, material(ramGiB = 0))
        assertEquals(GalleryGlassMaterial.Solid, material(ramGiB = 2))
        assertEquals(GalleryGlassMaterial.Frosted, material(ramGiB = 4))
        assertEquals(GalleryGlassMaterial.Liquid, material(ramGiB = 6))
        assertEquals(GalleryGlassMaterial.Solid, material(GalleryGlassMode.Solid))
    }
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
