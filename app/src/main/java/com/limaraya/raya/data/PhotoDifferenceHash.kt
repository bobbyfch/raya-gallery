package com.limaraya.raya.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.os.CancellationSignal
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Shared local thumbnail signature. No full-size bitmap, network or persistent pixel data.
 * Cancellation is forwarded to the MediaStore/provider thumbnail request.
 */
internal suspend fun photoDifferenceHash(
    resolver: ContentResolver,
    item: MediaItem,
): PhotoSignature? = withContext(Dispatchers.IO) {
    suspendCancellableCoroutine { continuation ->
        val signal = CancellationSignal()
        continuation.invokeOnCancellation { signal.cancel() }
        if (!continuation.isActive) return@suspendCancellableCoroutine
        val result = try {
            val thumb = resolver.loadThumbnail(item.uri, Size(64, 64), signal)
            try {
                val scaled = Bitmap.createScaledBitmap(thumb, 9, 8, true)
                try {
                    val small = if (scaled.config == Bitmap.Config.HARDWARE) {
                        scaled.copy(Bitmap.Config.ARGB_8888, false) ?: scaled
                    } else scaled
                    try {
                        var hash = 0L
                        var bit = 0
                        var sum = 0
                        var min = 255
                        var max = 0
                        for (y in 0 until 8) {
                            var previous = 0
                            for (x in 0 until 9) {
                                val pixel = small.getPixel(x, y)
                                val value = gray(pixel)
                                sum += value
                                min = minOf(min, value)
                                max = maxOf(max, value)
                                if (x > 0) {
                                    if (previous > value) hash = hash or (1L shl bit)
                                    bit++
                                }
                                previous = value
                            }
                        }
                        PhotoSignature(hash, sum / 72, max - min)
                    } finally {
                        if (small !== scaled) small.recycle()
                    }
                } finally {
                    if (scaled !== thumb) scaled.recycle()
                }
            } finally {
                thumb.recycle()
            }
        } catch (_: Exception) {
            // Revoked access, an unsupported media provider, or cancelled decode.
            null
        }
        if (continuation.isActive) continuation.resume(result)
    }
}

private fun gray(pixel: Int): Int {
    val r = (pixel shr 16) and 0xFF
    val g = (pixel shr 8) and 0xFF
    val b = pixel and 0xFF
    return (r * 299 + g * 587 + b * 114) / 1000
}

/** Tiny in-memory, revision-aware cache only for opt-in Moments scans. */
private data class StackSignatureKey(
    val uri: String, val generation: Long, val modified: Long, val bytes: Long,
    val captured: Long, val width: Int, val height: Int,
)

private val stackSignatures = object : LinkedHashMap<StackSignatureKey, PhotoSignature>(256, .75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<StackSignatureKey, PhotoSignature>?) =
        size > 384
}

internal suspend fun cachedStackSignature(resolver: ContentResolver, item: MediaItem): PhotoSignature? {
    val key = StackSignatureKey(item.key, item.generationModified, item.dateModifiedSec,
        item.sizeBytes, item.dateTakenMs, item.width, item.height)
    synchronized(stackSignatures) { stackSignatures[key] }?.let { return it }
    return photoDifferenceHash(resolver, item)?.also {
        synchronized(stackSignatures) { stackSignatures[key] = it }
    }
}
