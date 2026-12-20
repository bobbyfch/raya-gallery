package com.limaraya.raya.feature.viewer

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

private const val MAX_SUBTITLE_BYTES = 4L * 1024 * 1024
private const val SUBRIP = "application/x-subrip"
private const val WEBVTT = "text/vtt"
private const val SSA = "text/x-ssa"
private const val TTML = "application/ttml+xml"

internal data class RayaSubtitle(val uri: Uri, val displayName: String, val mimeType: String) {
    fun configuration(): MediaItem.SubtitleConfiguration =
        MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mimeType)
            .setLabel(displayName)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
}

internal fun rayaSubtitleMime(displayName: String?, providerMime: String?): String? {
    val name = displayName.orEmpty().trim()
    val extension = name.substringAfterLast('.', "").lowercase()
    val fromName = when (extension) {
        "srt" -> SUBRIP
        "vtt" -> WEBVTT
        "ssa", "ass" -> SSA
        "ttml", "dfxp" -> TTML
        else -> null
    }
    if (fromName != null) return fromName
    // Android providers often use text/plain or octet-stream. These don't establish a format.
    if (extension.isNotEmpty()) return null
    return when (providerMime?.substringBefore(';')?.trim()?.lowercase()) {
        SUBRIP, "text/srt", "application/srt" -> SUBRIP
        WEBVTT -> WEBVTT
        SSA, "text/x-ass", "application/x-ass", "application/x-ssa" -> SSA
        TTML, "application/dfxp+xml" -> TTML
        else -> null
    }
}

/** Only accept user-picked readable document URIs. No file paths or network URL parsing. */
internal suspend fun readRayaSubtitle(context: Context, uri: Uri): RayaSubtitle? = withContext(Dispatchers.IO) {
    if (uri.scheme != ContentResolver.SCHEME_CONTENT || uri.authority.isNullOrBlank()) return@withContext null
    val resolver = context.contentResolver
    try {
        var name: String? = null
        var size: Long? = null
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0) name = cursor.getString(nameIndex)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        }
        val displayName = name ?: uri.lastPathSegment?.substringAfterLast('/')
        val mimeType = rayaSubtitleMime(displayName, resolver.getType(uri)) ?: return@withContext null
        if (size?.let { it == 0L || it > MAX_SUBTITLE_BYTES } == true) return@withContext null
        // Some documents don't expose their size. Bound preflight reads and don't interpret bytes here.
        val readable = resolver.openInputStream(uri)?.use { input ->
            if (size != null && (size ?: 0L) > 0) {
                input.read() >= 0
            } else {
                val buffer = ByteArray(8192)
                var total = 0L
                var read: Int
                do {
                    read = input.read(buffer)
                    if (read > 0) total += read
                } while (read > 0 && total <= MAX_SUBTITLE_BYTES)
                total in 1L..MAX_SUBTITLE_BYTES
            }
        } ?: false
        if (!readable) return@withContext null
        val label = displayName.orEmpty().filterNot(Char::isISOControl).take(128).ifBlank { "Subtitle" }
        RayaSubtitle(uri, label, mimeType)
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
