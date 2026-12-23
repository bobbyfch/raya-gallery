package com.limaraya.raya.feature.memories

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem as TransformerMediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.t
import com.limaraya.raya.feature.video.VideoEditResult
import com.limaraya.raya.feature.video.publishVideo
import com.limaraya.raya.ui.components.RayaDialog
import com.limaraya.raya.ui.components.RayaDialogPrimary
import com.limaraya.raya.ui.components.RayaDialogSecondary
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

internal fun MediaItem.toMemoryFilmCandidate() = MemoryFilmCandidate(
    key, mimeType, uri.scheme == "content", isVideo, trashed,
    isAnimated || rawFormat != null || needsExternalDecoder,
)

internal fun canCreateMemoryFilm(items: List<MediaItem>): Boolean =
    items.asSequence().filter { it.toMemoryFilmCandidate().eligible }.map { it.key }
        .distinct().take(MEMORY_FILM_MIN_PHOTOS).count() >= MEMORY_FILM_MIN_PHOTOS

private class UnsupportedFilmPhoto : IOException("Cannot use this still as a film frame")

/** Render an oriented, sRGB, bounded image to an opaque frame. No EXIF or source metadata is copied. */
private fun renderMemoryFilmFrame(context: Context, source: Uri, aspect: MemoryFilmAspect, destination: File) {
    val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, source)) { decoder, info, _ ->
        if (info.isAnimated) throw UnsupportedFilmPhoto()
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
        val (w, h) = memoryFilmFit(info.size.width, info.size.height, aspect) ?: throw UnsupportedFilmPhoto()
        decoder.setTargetSize(w.coerceAtMost(info.size.width), h.coerceAtMost(info.size.height))
    }
    try {
        val frame = Bitmap.createBitmap(aspect.width, aspect.height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(frame)
            canvas.drawColor(android.graphics.Color.BLACK)
            val (w, h) = memoryFilmFit(bitmap.width, bitmap.height, aspect) ?: throw UnsupportedFilmPhoto()
            val left = (aspect.width - w) / 2f
            val top = (aspect.height - h) / 2f
            canvas.drawBitmap(bitmap, null, RectF(left, top, left + w, top + h), Paint(Paint.FILTER_BITMAP_FLAG))
            destination.outputStream().buffered().use {
                if (!frame.compress(Bitmap.CompressFormat.JPEG, 93, it)) throw IOException("Could not prepare frame")
            }
        } finally {
            frame.recycle()
        }
    } finally {
        bitmap.recycle()
    }
}

@OptIn(UnstableApi::class)
private suspend fun transformMemoryFilm(
    context: Context, frames: List<File>, durationMs: Long, destination: File,
): Boolean = withContext(Dispatchers.Main.immediate) {
    var transformer: Transformer? = null
    var completed = false
    try {
        val edits = frames.map { frame ->
            val media = TransformerMediaItem.Builder().setUri(Uri.fromFile(frame))
                .setMimeType(MimeTypes.IMAGE_JPEG).setImageDurationMs(durationMs).build()
            EditedMediaItem.Builder(media).setFrameRate(30).build()
        }
        val sequence = EditedMediaItemSequence.withVideoFrom(edits)
        val composition = Composition.Builder(listOf(sequence)).build()
        suspendCancellableCoroutine { outcome ->
            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    completed = true
                    if (outcome.isActive) outcome.resume(true)
                }

                override fun onError(composition: Composition, exportResult: ExportResult, error: ExportException) {
                    completed = true
                    if (outcome.isActive) outcome.resume(false)
                }
            }
            if (outcome.isActive) {
                val active = Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setUsePlatformDiagnostics(false).addListener(listener).build()
                transformer = active
                active.start(composition, destination.absolutePath)
            }
        }
    } finally {
        // Transformer is looper-confined, even on cancellation.
        if (!completed) runCatching { transformer?.cancel() }
    }
}

private suspend fun verifyMemoryFilm(file: File, expectedMs: Long, aspect: MemoryFilmAspect): Boolean =
    withContext(Dispatchers.IO) {
        if (file.length() <= 0) return@withContext false
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            val formats = (0 until extractor.trackCount).map(extractor::getTrackFormat)
            val video = formats.singleOrNull { it.getString(MediaFormat.KEY_MIME) == MimeTypes.VIDEO_H264 }
                ?: return@withContext false
            if (formats.any { it.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }) return@withContext false
            val duration = video.getLong(MediaFormat.KEY_DURATION)
            val width = video.getInteger(MediaFormat.KEY_WIDTH)
            val height = video.getInteger(MediaFormat.KEY_HEIGHT)
            // Transformer can encode portrait frames as landscape plus a 90° metadata rotation.
            val rotation = if (video.containsKey(MediaFormat.KEY_ROTATION)) video.getInteger(MediaFormat.KEY_ROTATION) else 0
            val turned = rotation == 90 || rotation == 270 || rotation == -90
            val displayWidth = if (turned) height else width
            val displayHeight = if (turned) width else height
            ensureActive()
            kotlin.math.abs(duration / 1000 - expectedMs) <= 500L &&
                displayWidth == aspect.width && displayHeight == aspect.height
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            false
        } finally {
            runCatching { extractor.release() }
        }
    }

private suspend fun saveMemoryFilm(
    context: Context,
    photos: List<MediaItem>,
    aspect: MemoryFilmAspect,
    secondsPerPhoto: Int,
    stillAllowed: () -> Boolean,
    report: (Int?) -> Unit,
): VideoEditResult {
    val expectedMs = memoryFilmDurationMs(photos.size, secondsPerPhoto) ?: return VideoEditResult.InvalidRange
    if (photos.any { !it.toMemoryFilmCandidate().eligible } || photos.map { it.key }.distinct().size != photos.size)
        return VideoEditResult.Unavailable
    val work = File(context.cacheDir, "raya-memory-film-${UUID.randomUUID()}")
    try {
        val frames = withContext(Dispatchers.IO) {
            if (!work.mkdir()) throw IOException("Cannot stage film")
            photos.mapIndexed { index, photo ->
                ensureActive()
                if (!withContext(Dispatchers.Main.immediate) { stillAllowed() }) throw SecurityException("Photo no longer visible")
                val frame = File(work, "frame-$index.jpg")
                renderMemoryFilmFrame(context, photo.uri, aspect, frame)
                ensureActive()
                withContext(Dispatchers.Main.immediate) { report(index + 1) }
                frame
            }
        }
        withContext(Dispatchers.Main.immediate) { report(null) }
        val staged = File(work, "film.mp4")
        if (!transformMemoryFilm(context, frames, secondsPerPhoto * 1000L, staged)) return VideoEditResult.Unsupported
        if (!verifyMemoryFilm(staged, expectedMs, aspect)) return VideoEditResult.Unsupported
        if (!withContext(Dispatchers.Main.immediate) { stillAllowed() }) return VideoEditResult.Unavailable
        return publishVideo(context, staged, "raya-memory")
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: SecurityException) {
        return VideoEditResult.Unavailable
    } catch (_: OutOfMemoryError) {
        return VideoEditResult.Unsupported
    } catch (_: UnsupportedFilmPhoto) {
        return VideoEditResult.Unsupported
    } catch (_: IOException) {
        return VideoEditResult.SaveFailed
    } catch (_: RuntimeException) {
        return VideoEditResult.Unsupported
    } finally {
        withContext(NonCancellable + Dispatchers.IO) { work.deleteRecursively() }
    }
}

/**
 * Opt-in photo-only film composer. The caller must supply the current visible
 * eligible media scope, not a saved snapshot that can outlive permission changes.
 */
@Composable
internal fun MemoryFilmDialog(
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onSaved: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val eligible = remember(items) { items.filter { it.toMemoryFilmCandidate().eligible }.distinctBy { it.key } }
    val selected = remember(eligible) {
        val byKey = eligible.associateBy { it.key }
        memoryFilmSelection(eligible.map { it.toMemoryFilmCandidate() }).mapNotNull(byKey::get)
    }
    val liveMap = remember(eligible) { eligible.associateBy { it.key } }
    val liveItems by rememberUpdatedState(liveMap)
    var aspectName by rememberSaveable { mutableStateOf(MemoryFilmAspect.Portrait.name) }
    val aspect = MemoryFilmAspect.entries.firstOrNull { it.name == aspectName } ?: MemoryFilmAspect.Portrait
    var seconds by rememberSaveable { mutableStateOf(3) }
    val durationMs = memoryFilmDurationMs(selected.size, seconds)
    var job by remember { mutableStateOf<Job?>(null) }
    var writing by remember { mutableStateOf(false) }
    var prepared by remember { mutableStateOf<Int?>(null) }
    var total by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf<String?>(null) }
    var exported by remember { mutableStateOf(false) }
    var runningPhotos by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    fun stillAllowed() = runningPhotos.all { liveItems[it.key] == it }

    LaunchedEffect(eligible, writing) {
        if (writing && !stillAllowed()) job?.cancel()
    }

    RayaDialog(
        title = t("Create memory film", "Buat film kenangan"),
        onDismissRequest = { if (!writing) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !writing, dismissOnClickOutside = !writing),
        contextLabel = t("Photo film · MP4", "Film foto · MP4"),
        message = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t("A short, silent film from JPG, PNG or HEIF stills. Videos and animated files are not included.",
                    "Film pendek tanpa suara dari foto JPG, PNG atau HEIF. Video dan file animasi tidak disertakan."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (selected.isNotEmpty() && !writing) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(selected, key = { _, photo -> photo.key }) { index, photo ->
                            Column(Modifier.width(78.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.fillMaxWidth()
                                    .aspectRatio(aspect.width.toFloat() / aspect.height)
                                    .clip(RoundedCornerShape(6.dp)).background(Color.Black)) {
                                    val request = remember(photo.uri, photo.generationModified, photo.dateModifiedSec) {
                                        ImageRequest.Builder(context).data(photo.uri).size(320).build()
                                    }
                                    AsyncImage(model = request, contentDescription = photo.name,
                                        modifier = Modifier.matchParentSize(), contentScale = ContentScale.Fit)
                                }
                                Text("${index + 1}", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (durationMs != null && !writing) {
                    Text(t("${selected.size} of ${eligible.size} supported photos · ${durationMs / 1000} s",
                        "${selected.size} dari ${eligible.size} foto yang didukung · ${durationMs / 1000} dtk"),
                        style = MaterialTheme.typography.labelLarge)
                    if (eligible.size > selected.size) Text(t("Frames are sampled evenly in the memory order.",
                        "Foto dipilih merata mengikuti urutan kenangan."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(t("Frame", "Bingkai"), style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MemoryFilmAspect.entries.forEach { option ->
                            FilterChip(selected = aspect == option, onClick = { aspectName = option.name },
                                modifier = Modifier.weight(1f), label = { Text(option.label) })
                        }
                    }
                    Text(t("Seconds per photo", "Detik per foto"), style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MEMORY_FILM_SECONDS.forEach { value ->
                            FilterChip(selected = seconds == value, onClick = { seconds = value },
                                modifier = Modifier.weight(1f), label = { Text("$value") })
                        }
                    }
                } else if (!writing) {
                    Text(t("At least two supported photos are required.", "Butuh minimal dua foto yang didukung."))
                }
                if (writing) {
                    if (prepared == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else LinearProgressIndicator(progress = { (prepared ?: 0).toFloat() / total.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth())
                    Text(prepared?.let { t("Preparing $it of $total photos…", "Menyiapkan $it dari $total foto…") }
                        ?: t("Encoding and saving MP4…", "Membuat dan menyimpan MP4…"))
                }
                status?.let { Text(it, color = if (exported) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        actions = {
            if (writing) {
                RayaDialogSecondary(t("Cancel export", "Batalkan ekspor"), onClick = { job?.cancel() })
            } else {
                RayaDialogPrimary(
                    label = if (exported) t("Save another film", "Simpan film lain") else t("Save MP4", "Simpan MP4"),
                    enabled = durationMs != null,
                    onClick = {
                        runningPhotos = selected.toList()
                        val outputAspect = aspect
                        val outputSeconds = seconds
                        writing = true
                        prepared = 0
                        total = selected.size
                        status = null
                        exported = false
                        job = scope.launch {
                            try {
                                val result = saveMemoryFilm(context.applicationContext, runningPhotos, outputAspect, outputSeconds,
                                    stillAllowed = ::stillAllowed, report = { prepared = it })
                                when (result) {
                                    is VideoEditResult.Saved -> {
                                        exported = true
                                        status = t("Saved to Movies/Raya", "Tersimpan di Movies/Raya")
                                        onSaved(result.uri)
                                    }
                                    VideoEditResult.Unavailable -> status = t("A photo is no longer accessible.", "Foto tidak lagi bisa diakses.")
                                    VideoEditResult.Unsupported -> status = t("This device could not encode the film.", "Perangkat gagal membuat film ini.")
                                    else -> status = t("Could not save film. Check available storage.", "Film gagal disimpan. Periksa ruang penyimpanan.")
                                }
                            } catch (cancel: CancellationException) {
                                status = t("Export cancelled.", "Ekspor dibatalkan.")
                                throw cancel
                            } finally {
                                writing = false
                                job = null
                                runningPhotos = emptyList()
                            }
                        }
                    },
                )
                RayaDialogSecondary(t("Close", "Tutup"), onClick = onDismiss)
            }
        },
    )
}
