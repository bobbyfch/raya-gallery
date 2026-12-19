package com.limaraya.raya.feature.viewer

internal data class ComparePhotoInput(
    val key: String,
    val mimeType: String,
    val fileExtension: String,
    val video: Boolean = false,
    val trashed: Boolean = false,
    val animated: Boolean = false,
    val externalDecoder: Boolean = false,
)

internal fun canComparePhotoPair(items: List<ComparePhotoInput>): Boolean {
    if (items.size != 2 || items[0].key == items[1].key) return false
    return items.all {
        // This dialog is for the device MediaStore gallery, not photo-picker
        // cloud URIs or media URLs. Don't hand rejected models to Coil.
        LOCAL_PHOTO_URI.matches(it.key) &&
            it.mimeType.startsWith("image/", ignoreCase = true) &&
            !it.video && !it.trashed && !it.animated && !it.externalDecoder &&
            !it.mimeType.endsWith("-sequence", ignoreCase = true) &&
            !it.mimeType.equals("image/apng", ignoreCase = true) &&
            !it.mimeType.equals("image/gif", ignoreCase = true) &&
            !it.fileExtension.equals("apng", ignoreCase = true) &&
            !it.fileExtension.equals("gif", ignoreCase = true)
    }
}

private val LOCAL_PHOTO_URI = Regex("""content://media/[^/?#]+/images/media/[0-9]+""")

internal fun useCompareColumns(widthDp: Float, heightDp: Float): Boolean =
    widthDp >= 600f || (widthDp >= 480f && widthDp > heightDp)

internal const val COMPARE_PREVIEW_MAX_EDGE = 1536
