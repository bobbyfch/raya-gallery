package com.limaraya.raya.feature.viewer

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import java.io.InputStream
import kotlinx.coroutines.withContext
import java.io.IOException

// A deterministic, in-memory picker identity without retaining the media URI.
internal fun subtitlePickerOwner(mediaKey: String): String =
    "viewer-subtitle:" + java.util.UUID.nameUUIDFromBytes(mediaKey.toByteArray())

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

/** The reported size is advisory. Probe the actual stream within a byte
 * budget, including the overflow byte; no large subtitle allocation. */
internal fun subtitleWithinBudget(
    input: InputStream,
    limit: Long = MAX_SUBTITLE_BYTES,
    checkCurrent: () -> Unit = {},
): Boolean {
    require(limit > 0 && limit < Long.MAX_VALUE)
    val buffer = ByteArray(8192)
    var total = 0L
    while (total <= limit) {
        checkCurrent()
        val count = input.read(buffer, 0, minOf(buffer.size.toLong(), limit - total + 1).toInt())
        if (count < 0) return total in 1L..limit
        if (count == 0) return false
        total += count
    }
    return false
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
        // A provider can report a stale or understated size. Check the real
        // byte count for every candidate, without relying on the metadata.
        val readable = resolver.openInputStream(uri)?.use { input ->
            subtitleWithinBudget(input, checkCurrent = { ensureActive() })
        } ?: false
        if (!readable) return@withContext null
        val label = displayName.orEmpty().filterNot(Char::isISOControl).take(128).ifBlank { "Subtitle" }
        RayaSubtitle(uri, label, mimeType)
    } catch (_: IOException) {
        null
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: RuntimeException) {
        // Document providers can also throw on unsupported projections or stale cursors.
        null
    }
}
