package com.limaraya.raya.data

import android.content.ContentResolver
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.Options
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

/** The fast path is for bounded, still MediaStore previews, not full viewers,
 * RAW/animated media, or files with temporary external URI permissions. */
internal fun usesProviderThumbnail(
    id: Long, authority: String?, sizePx: Int, animated: Boolean, raw: Boolean, external: Boolean,
): Boolean = id >= 0 && authority == "media" && sizePx in 1..768 &&
    !animated && !raw && !external

/** Ask for the source aspect instead of a square that often returns an
 * undersized short edge (then forces the expensive second full decode).
 * A 1024px long-edge cap bounds transient thumbnail memory. */
internal data class ProviderThumbnailPlan(val width: Int, val height: Int, val minEdge: Int,
                                          val sourceRatio: Float?, val fit: Boolean)

internal fun providerThumbnailPlan(target: Int, sourceWidth: Int, sourceHeight: Int, fit: Boolean): ProviderThumbnailPlan {
    val edge = target.coerceIn(1, 768)
    if (sourceWidth <= 0 || sourceHeight <= 0)
        return ProviderThumbnailPlan(edge, edge, edge, null, fit)
    val long = maxOf(sourceWidth, sourceHeight)
    val short = minOf(sourceWidth, sourceHeight)
    val scale = minOf(1f, if (fit) edge.toFloat() / long else edge.toFloat() / short, 1024f / long)
    val w = (sourceWidth * scale).roundToInt().coerceAtLeast(1)
    val h = (sourceHeight * scale).roundToInt().coerceAtLeast(1)
    return ProviderThumbnailPlan(w, h, if (fit) maxOf(w, h) else minOf(w, h), long.toFloat() / short, fit)
}

internal fun providerThumbnailAccepted(plan: ProviderThumbnailPlan, width: Int, height: Int): Boolean {
    if (width <= 0 || height <= 0) return false
    val long = maxOf(width, height)
    val short = minOf(width, height)
    if (plan.fit) {
        val ratio = plan.sourceRatio ?: return false
        val outputRatio = long.toFloat() / short
        // FIT must preserve the full source aspect. A cropped provider preview
        // falls back to the decoder rather than silently clipping the original.
        if (outputRatio / ratio !in .88f..1.12f) return false
    }
    val edge = if (plan.fit) long else short
    return edge.toLong() * 4 >= plan.minEdge.toLong() * 3
}

// Limit provider IPC/decoding when a fling replaces an entire screen of cells.
private val thumbnailIo = Dispatchers.IO.limitedParallelism(4)

/** Request-scoped Coil hook. Returning null lets Coil's ordinary URI
 * fetcher (and video decoder) handle OEM/provider compatibility failures. */
internal class MediaStoreThumbnailFactory(
    private val uri: Uri,
    private val sizePx: Int,
    private val sourceWidth: Int,
    private val sourceHeight: Int,
    private val fit: Boolean,
) : Fetcher.Factory<coil3.Uri> {
    override fun create(data: coil3.Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null
        val resolver = options.context.contentResolver
        val plan = providerThumbnailPlan(sizePx, sourceWidth, sourceHeight, fit)
        return Fetcher {
            withContext(thumbnailIo) {
                suspendCancellableCoroutine<ImageFetchResult?> { continuation ->
                    val signal = CancellationSignal()
                    continuation.invokeOnCancellation { runCatching { signal.cancel() } }
                    try {
                        signal.throwIfCanceled()
                        val bitmap = resolver.loadThumbnail(uri, Size(plan.width, plan.height), signal)
                        if (!providerThumbnailAccepted(plan, bitmap.width, bitmap.height)) {
                            bitmap.recycle()
                            continuation.resume(null)
                        } else {
                            // A cancelled fling can lose delivery after the provider returns.
                            // Release only an undelivered bitmap; Coil owns successful results.
                            continuation.resume(ImageFetchResult(bitmap.asImage(),
                                isSampled = true, dataSource = DataSource.DISK)) { _, _, _ -> bitmap.recycle() }
                        }
                    } catch (cancelled: OperationCanceledException) {
                        if (continuation.isActive) continuation.resume(null)
                    } catch (cancelled: CancellationException) {
                        continuation.cancel(cancelled)
                    } catch (denied: SecurityException) {
                        // Do not treat revoked access as a recoverable decoder failure.
                        continuation.resumeWithException(denied)
                    } catch (_: Exception) {
                        continuation.resume(null)
                    }
                }
            }
        }
    }
}
