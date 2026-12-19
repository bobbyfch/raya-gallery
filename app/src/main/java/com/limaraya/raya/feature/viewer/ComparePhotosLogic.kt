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

/** RIFF WebP header only; extended animated flag is in the VP8X feature byte. */
internal fun isStaticWebpHeader(data: ByteArray): Boolean {
    if (data.size < 21) return false
    fun at(i: Int, token: String) = token.indices.all { data[i + it].toInt() and 255 == token[it].code }
    if (!at(0, "RIFF") || !at(8, "WEBP")) return false
    return when {
        at(12, "VP8 ") || at(12, "VP8L") -> true
        at(12, "VP8X") -> data[16] == 10.toByte() && data[17] == 0.toByte() &&
            data[18] == 0.toByte() && data[19] == 0.toByte() && (data[20].toInt() and 0x02) == 0
        else -> false
    }
}
