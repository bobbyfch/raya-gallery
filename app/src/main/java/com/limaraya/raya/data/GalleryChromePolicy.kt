package com.limaraya.raya.data

/** Leave permission UI, tools and personal surfaces outside the status underlay. */
internal fun galleryUsesStatusUnderlay(tab: RayaTab, access: MediaAccess): Boolean =
    access == MediaAccess.Full && (tab == RayaTab.Timeline || tab == RayaTab.Album)
