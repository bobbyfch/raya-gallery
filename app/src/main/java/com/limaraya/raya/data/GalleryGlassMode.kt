package com.limaraya.raya.data

/** Appearance preference. Safety fallbacks remain in effect even in Liquid mode. */
enum class GalleryGlassMode { Auto, Liquid, Solid }

internal enum class GalleryGlassMaterial { Solid, Frosted, Liquid }

/** Pure policy; real hardware is always checked before recording media or creating shaders. */
internal fun resolveGalleryGlassMaterial(
    mode: GalleryGlassMode,
    sdk: Int,
    hardwareAccelerated: Boolean,
    highContrast: Boolean,
    batterySaver: Boolean,
    lowRam: Boolean,
    thermalConstrained: Boolean,
    totalRamBytes: Long,
): GalleryGlassMaterial {
    if (mode == GalleryGlassMode.Solid || sdk < 31 || !hardwareAccelerated ||
        highContrast || batterySaver || lowRam || thermalConstrained
    ) return GalleryGlassMaterial.Solid

    val gib = 1_073_741_824L
    // Auto favors smooth media browsing. The lower bound accounts for memory
    // reserved by the OS on a nominal 4 GB phone; unknown capacity stays solid.
    if (mode == GalleryGlassMode.Auto && totalRamBytes < 3 * gib) return GalleryGlassMaterial.Solid
    if (sdk < 33) return GalleryGlassMaterial.Frosted
    return if (mode == GalleryGlassMode.Liquid || totalRamBytes >= 5 * gib) {
        GalleryGlassMaterial.Liquid
    } else {
        GalleryGlassMaterial.Frosted
    }
}

/** Leave permission UI, tools and personal surfaces outside the status underlay. */
internal fun galleryUsesStatusUnderlay(tab: RayaTab, access: MediaAccess): Boolean =
    access == MediaAccess.Full && (tab == RayaTab.Timeline || tab == RayaTab.Album)
