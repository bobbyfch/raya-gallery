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

/** The fast path is for bounded, still MediaStore previews, not full viewers,
 * RAW/animated media, or files with temporary external URI permissions. */
internal fun usesProviderThumbnail(
    id: Long, authority: String?, sizePx: Int, animated: Boolean, raw: Boolean, external: Boolean,
): Boolean = id >= 0 && authority == "media" && sizePx in 1..768 &&
    !animated && !raw && !external

// Limit provider IPC/decoding when a fling replaces an entire screen of cells.
private val thumbnailIo = Dispatchers.IO.limitedParallelism(4)

/** Request-scoped Coil hook. Returning null lets Coil's ordinary URI
 * fetcher (and video decoder) handle OEM/provider compatibility failures. */
internal class MediaStoreThumbnailFactory(
    private val uri: Uri,
    private val sizePx: Int,
) : Fetcher.Factory<coil3.Uri> {
    override fun create(data: coil3.Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null
        val resolver = options.context.contentResolver
        return Fetcher {
            withContext(thumbnailIo) {
                suspendCancellableCoroutine<ImageFetchResult?> { continuation ->
                    val signal = CancellationSignal()
                    continuation.invokeOnCancellation { runCatching { signal.cancel() } }
                    try {
                        signal.throwIfCanceled()
                        val bitmap = resolver.loadThumbnail(uri, Size(sizePx, sizePx), signal)
                        // Provider previews can be too small after crop, especially
                        // for wide/tall pictures or large album tiles. Keep the
                        // existing decoder rather than making the image blurry.
                        if (minOf(bitmap.width, bitmap.height) * 4 < sizePx * 3) {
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
