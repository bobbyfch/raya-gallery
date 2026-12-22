package com.limaraya.raya.data

import java.util.Locale

/** Standard MediaStore types plus common type aliases reported by document providers. */
internal val rawImageMimeByExtension = mapOf(
    "DNG" to "image/x-adobe-dng",
    "CR2" to "image/x-canon-cr2",
    "CR3" to "image/x-canon-cr3",
    "NEF" to "image/x-nikon-nef",
    "NRW" to "image/x-nikon-nrw",
    "ARW" to "image/x-sony-arw",
    "ORF" to "image/x-olympus-orf",
    "RW2" to "image/x-panasonic-rw2",
    "RAF" to "image/x-fuji-raf",
    "PEF" to "image/x-pentax-pef",
    "SRW" to "image/x-samsung-srw",
)

private val rawAliases = mapOf(
    "image/dng" to "DNG",
    "image/x-dng" to "DNG",
    "image/x-fujifilm-raf" to "RAF",
)

private val rawImageExtensionByMime = rawImageMimeByExtension.entries.associate { (ext, mime) ->
    mime to ext
} + rawAliases

internal val rawImageMimes = rawImageExtensionByMime.keys
private val genericRawMimeTypes = setOf(
    "image/*", "image/tiff", "application/octet-stream", "binary/octet-stream", "*/*",
)

internal fun rawImageExtension(name: String, mime: String?): String? {
    val normalized = mime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
    rawImageExtensionByMime[normalized]?.let { return it }
    if (normalized != null && normalized.isNotEmpty() &&
        normalized !in genericRawMimeTypes
    ) return null
    return name.substringAfterLast('.', "").uppercase(Locale.ROOT)
            .takeIf { it in rawImageMimeByExtension }
}

internal fun isSafeRawPreviewRange(range: LongArray?): Boolean =
    range != null && range.size == 2 && range[0] >= 0 &&
        range[1] in 1..(8L * 1024 * 1024) && range[0] <= Long.MAX_VALUE - range[1]
