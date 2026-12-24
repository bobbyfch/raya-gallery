package com.limaraya.raya.data

/** View-only rule; explicit Screenshots/Favorites scopes are exempt in TimelineScope. */
internal fun momentClutterVisible(screenshot: Boolean, path: String, bucket: String,
    hideScreenshots: Boolean, hideDownloads: Boolean): Boolean {
    if (hideScreenshots && screenshot) return false
    if (hideDownloads && galleryInboxKind(screenshot, path, bucket) == GalleryInboxKind.Download) return false
    return true
}
