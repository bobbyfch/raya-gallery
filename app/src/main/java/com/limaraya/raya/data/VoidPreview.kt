package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private const val PREVIEW_COUNT_LIMIT = 250
private const val PREVIEW_BYTE_LIMIT = 512L * 1024 * 1024
private const val DISK_RESERVE = 64L * 1024 * 1024

internal data class PreparedVoidCopy(
    val file: File,
    val format: VoidFormat,
    val observation: VoidSourceObservation,
)

/**
 * Own temporary copies across suspend/cancel/dismiss. A preview never publishes
 * media. Only a successful chooser launch transfers the files to the normal
 * expiring share cache. A racing close rejects and deletes a late preparation.
 */
internal class VoidPreviewSession {
    private val owned = ArrayList<PreparedVoidCopy>()
    private var closed = false

    @Synchronized
    fun track(copy: PreparedVoidCopy): Boolean {
        if (closed) {
            copy.file.delete()
            return false
        }
        owned += copy
        return true
    }

    @Synchronized
    fun copies(): List<PreparedVoidCopy> = if (closed) emptyList() else owned.toList()

    @Synchronized
    fun releaseForChooser() {
        owned.clear()
        closed = true
    }

    @Synchronized
    fun close() {
        closed = true
        owned.forEach { it.file.delete() }
        owned.clear()
    }
}

private suspend fun observeVoidSource(context: Context, item: MediaItem): VoidSourceObservation {
    val source = readMediaInfo(context, item)
    val categories = buildSet {
        if (source.traces.any { it.label.contains("GPS") }) add(VoidTraceCategory.Gps)
        if (source.camera != null || source.lens != null || source.software != null ||
            source.traces.any { it.label == "Info perangkat" }) add(VoidTraceCategory.DeviceExif)
        if (listOf(source.iso, source.aperture, source.shutter, source.focal, source.takenAt).any { it != null }) {
            add(VoidTraceCategory.CaptureDetails)
        }
        if (source.traces.any { it.label.contains("XMP") }) add(VoidTraceCategory.Xmp)
        if (source.traces.any { it.label.contains("IPTC") }) add(VoidTraceCategory.Iptc)
        if (source.traces.any { it.label.startsWith("AI") || it.label.contains("C2PA") }) add(VoidTraceCategory.AiCredentials)
    }
    return VoidSourceObservation(source.sourceHeaderReadable, categories)
}

/** Create and structurally verify exact output files once, before user approval. */
internal suspend fun prepareVoidPreview(
    context: Context,
    items: List<MediaItem>,
    settings: RayaSettings,
    session: VoidPreviewSession,
    progress: (Int) -> Unit = {},
): VoidPreviewSummary = withContext(Dispatchers.IO) {
    var unsupported = 0
    var failed = 0
    val failures = linkedMapOf<VoidFailureReason, Int>()
    var limited = 0
    var bytes = 0L
    var prepared = 0
    val observations = ArrayList<VoidSourceObservation>()
    val formats = linkedSetOf<String>()
    for ((index, item) in items.withIndex()) {
        ensureActive()
        if (!supportsVoid(item)) {
            unsupported++
        } else if (prepared >= PREVIEW_COUNT_LIMIT || bytes >= PREVIEW_BYTE_LIMIT ||
            context.cacheDir.usableSpace < DISK_RESERVE) {
            limited++
        } else {
            val observation = try {
                observeVoidSource(context, item)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                VoidSourceObservation(false, emptySet())
            }
            ensureActive()
            when (val encoded = encodeVoidResult(context, item, settings)) {
                is VoidEncodeResult.Failed -> {
                    if (encoded.reason == VoidFailureReason.Unsupported) unsupported++
                    else {
                        failed++
                        failures[encoded.reason] = (failures[encoded.reason] ?: 0) + 1
                    }
                }
                is VoidEncodeResult.Ready -> {
                    val file = encoded.file
                    val size = file.length()
                    if (size <= 0 || size > PREVIEW_BYTE_LIMIT - bytes ||
                        context.cacheDir.usableSpace < DISK_RESERVE) {
                        file.delete()
                        limited++
                    } else {
                        val format = VoidFormat.forItem(item, settings)
                        if (!session.track(PreparedVoidCopy(file, format, observation))) {
                            throw CancellationException("Void preview closed")
                        }
                        observations += observation
                        formats += format.suffix.uppercase()
                        prepared++
                        bytes += size
                    }
                }
            }
        }
        if ((index + 1) % 16 == 0 || index == items.lastIndex) {
            withContext(Dispatchers.Main.immediate) { progress(index + 1) }
        }
    }
    summarizeVoidPreview(items.size, observations, formats, bytes, unsupported, failed, limited, failures)
}

internal data class VoidShareTargets(
    val uris: List<Uri>,
    val mimeTypes: List<String>,
)

internal fun previewShareTargets(context: Context, session: VoidPreviewSession): VoidShareTargets {
    val copies = session.copies()
    if (copies.isEmpty() || copies.any { !it.file.isFile }) return VoidShareTargets(emptyList(), emptyList())
    return runCatching {
        VoidShareTargets(
            copies.map { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it.file) },
            copies.map { it.format.mime },
        )
    }.getOrElse { VoidShareTargets(emptyList(), emptyList()) }
}

/** Publish only the reviewed bytes. Verify pending provider readback before exposing the copy. */
internal suspend fun savePreparedVoidCopies(
    context: Context,
    session: VoidPreviewSession,
    summary: VoidPreviewSummary,
    progress: (Int) -> Unit,
): VoidBatchResult = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    var saved = 0
    var failed = summary.notVerified + summary.limitReached
    val reviewed = session.copies()
    // Closed/missing preview must not become a new unseen output.
    if (reviewed.size != summary.verified) {
        return@withContext VoidBatchResult(0, summary.unsupported, failed + summary.verified)
    }
    val buffer = ByteArray(64 * 1024)
    for ((index, copy) in reviewed.withIndex()) {
        ensureActive()
        var target: Uri? = null
        var published = false
        try {
            val originalSize = copy.file.length()
            if (originalSize <= 0 || !copy.file.inputStream().use { isCleanImageContainer(it, copy.format.mime) }) {
                throw IOException("Prepared copy is missing or no longer verified")
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, copy.file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, copy.format.mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Raya")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                ?: throw IOException("Cannot create destination")
            target = uri
            val expected = MessageDigest.getInstance("SHA-256")
            val written = resolver.openOutputStream(uri, "w")?.use { output ->
                copy.file.inputStream().use { input ->
                    var size = 0L
                    while (true) {
                        ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        if (n == 0) continue
                        output.write(buffer, 0, n)
                        expected.update(buffer, 0, n)
                        size += n
                    }
                    size
                }
            } ?: throw IOException("Cannot write destination")
            if (written != originalSize) throw IOException("Prepared copy changed while saving")
            val actual = MessageDigest.getInstance("SHA-256")
            val verified = resolver.openInputStream(uri)?.use { input ->
                var size = 0L
                while (true) {
                    ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (n == 0) continue
                    size += n
                    if (size > written) throw IOException("Destination size exceeds copy")
                    actual.update(buffer, 0, n)
                }
                size
            } ?: throw IOException("Cannot verify destination")
            if (verified != written || !expected.digest().contentEquals(actual.digest())) {
                throw IOException("Destination verification failed")
            }
            ensureActive()
            published = resolver.update(uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) == 1
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            published = false
        } finally {
            if (!published) target?.let { runCatching { resolver.delete(it, null, null) } }
        }
        if (published) saved++ else failed++
        withContext(Dispatchers.Main.immediate) { progress(index + 1) }
    }
    VoidBatchResult(saved, summary.unsupported, failed)
}
