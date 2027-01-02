package com.limaraya.raya.data

import java.util.Locale

internal const val MAX_INCOMING_MEDIA = 250

/** Check the next chunk before writing; subtract rather than overflow a sum. */
internal fun incomingCopyFits(expected: Long, written: Long, next: Int): Boolean =
    written >= 0L && next >= 0 && (expected == 0L || (expected >= written && next.toLong() <= expected - written))


/** A VIEW grant is for one item; never traverse unrelated ClipData entries. */
internal fun <T> incomingTargets(
    directView: Boolean,
    data: T?,
    streams: Sequence<T>,
    clips: Sequence<T>,
    local: (T) -> Boolean,
): List<T> {
    if (directView) return listOfNotNull(data ?: clips.firstOrNull()).filter(local)
    return (streams + clips).take(MAX_INCOMING_MEDIA * 2 + 1)
        .filter(local).distinct().take(MAX_INCOMING_MEDIA + 1).toList()
}

private val genericProviderTypes = setOf(
    "application/octet-stream", "binary/octet-stream", "application/unknown",
    "application/x-unknown", "application/force-download", "*/*",
)
private val localMediaMimeByExtension = mapOf(
    "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "jpe" to "image/jpeg",
    "png" to "image/png", "apng" to "image/apng", "webp" to "image/webp",
    "gif" to "image/gif", "bmp" to "image/bmp", "heic" to "image/heic",
    "heif" to "image/heif", "avif" to "image/avif", "jxl" to "image/jxl",
    "tiff" to "image/tiff", "tif" to "image/tiff", "svg" to "image/svg+xml",
    "ico" to "image/x-icon",
    "mp4" to "video/mp4", "m4v" to "video/mp4", "mkv" to "video/x-matroska",
    "webm" to "video/webm", "mov" to "video/quicktime", "avi" to "video/x-msvideo",
    "wmv" to "video/x-ms-wmv", "asf" to "video/x-ms-asf", "flv" to "video/x-flv",
    "mpeg" to "video/mpeg", "mpg" to "video/mpeg", "mpe" to "video/mpeg",
    "ts" to "video/mp2t", "m2ts" to "video/mp2t", "mts" to "video/mp2t",
    "3gp" to "video/3gpp", "3g2" to "video/3gpp2", "ogv" to "video/ogg",
    "vob" to "video/mpeg", "rm" to "video/vnd.rn-realvideo", "rmvb" to "video/vnd.rn-realvideo",
)
private val aliases = mapOf(
    "application/dng" to "image/x-adobe-dng",
    "application/x-adobe-dng" to "image/x-adobe-dng",
    "application/x-matroska" to "video/x-matroska",
)
private val playlistExtensions = setOf("m3u", "m3u8", "mpd", "pls", "xspf", "ism", "isml", "smil", "smi")
private val playlistTypes = setOf(
    "application/vnd.apple.mpegurl", "application/x-mpegurl", "application/dash+xml",
    "application/vnd.ms-sstr+xml", "application/smil+xml", "application/pls+xml",
    "audio/mpegurl", "audio/x-mpegurl", "video/mpegurl", "video/x-mpegurl", "video/vnd.mpegurl",
)
private fun normalizedIncomingType(type: String?): String? =
    type?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }

/** Provider MIME wins; fallback names/types only fill a truly generic provider result.
 * Playlists are excluded: Raya opens a local media file, never a network manifest. */
internal fun incomingMediaMime(name: String, providerType: String?, extensionType: String?, declaredType: String?): String? {
    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val provider = normalizedIncomingType(providerType)
    val declared = normalizedIncomingType(declaredType)
    if (ext in playlistExtensions || provider in playlistTypes || declared in playlistTypes ||
        normalizedIncomingType(extensionType) in playlistTypes) return null
    val namedType = normalizedIncomingType(extensionType)
    val extension = rawImageMimeByExtension[ext.uppercase(Locale.ROOT)]
        ?: localMediaMimeByExtension[ext]
        ?: normalizedIncomingType(extensionType)?.takeIf { it.startsWith("image/") || it.startsWith("video/") }
    fun media(type: String?) = type?.takeIf { it.startsWith("image/") || it.startsWith("video/") }
    fun concrete(type: String?) = media(type)?.takeUnless { '*' in it }
    fun alias(type: String?): String? = when (type) {
        "application/x-raw-image", "image/x-raw", "image/x-raw-image" -> rawImageMimeByExtension[ext.uppercase(Locale.ROOT)] ?: "image/x-raw"
        "application/mp4" -> extension?.takeIf { it == "video/mp4" }
            ?: concrete(declared)?.takeIf { it == "video/mp4" && (namedType == null || namedType in genericProviderTypes) }
        "application/x-matroska" -> if (ext != "mka" && (ext in setOf("mkv", "webm") || declared?.startsWith("video/") == true))
            aliases[type] else null
        else -> aliases[type]
    }

    if (provider != null && provider !in genericProviderTypes) {
        val providerRaw = rawImageExtension(name, provider)?.let(rawImageMimeByExtension::get)
        val actual = providerRaw ?: alias(provider) ?: media(provider) ?: return null
        if ('*' !in actual) return actual
        val group = actual.substringBefore('/')
        return extension?.takeIf { it.substringBefore('/') == group }
            ?: concrete(declared)?.takeIf { it.substringBefore('/') == group }
            ?: alias(declared)?.takeIf { it.substringBefore('/') == group }
            ?: actual
    }
    // A known media extension is stronger than an intent sender's wildcard.
    if (extension == null && namedType != null && namedType !in genericProviderTypes &&
        alias(namedType) == null && media(namedType) == null) return null
    return extension ?: alias(namedType) ?: alias(declared) ?: media(declared)
}
