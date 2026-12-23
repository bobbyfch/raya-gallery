package com.limaraya.raya.feature.memories

import android.content.Context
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem as PlaybackMediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.VoiceStoryStore
import com.limaraya.raya.data.t
import com.limaraya.raya.data.voiceStorySource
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

private const val MAX_MAKER_FRAME_BYTES = 48L * 1024 * 1024
private const val MAX_MAKER_AUDIO_BYTES = 20L * 1024 * 1024
private const val MAX_MAKER_OUTPUT_BYTES = 128L * 1024 * 1024

private fun MediaItem.makerSource(): VideoMakerSource {
    val videoEligible = id >= 0 && uri.scheme == "content" && uri.authority == "media" && !trashed && isVideo &&
        mimeType.lowercase() in setOf("video/mp4", "video/quicktime", "video/webm", "video/3gpp")
    return VideoMakerSource(key, isVideo, id >= 0 && (videoEligible || toMemoryFilmCandidate().eligible),
        durationMs, dateTakenMs)
}

internal fun canCreateMemoryVideo(items: List<MediaItem>) =
    items.any { row -> row.makerSource().let { it.eligible && it.maxClipMs >= VIDEO_MAKER_MIN_CLIP_MS } }

private data class MakerSnapshot(
    val plan: VideoMakerPlan,
    val sources: List<MediaItem>,
    val fill: Boolean,
    val noteSource: MediaItem?,
    val externalSoundtrack: Uri?,
)
private data class MakerPreview(val file: File, val snapshot: MakerSnapshot)
private data class StagedAudio(val file: File, val durationMs: Long)
private class MakerAudioError : IOException("Could not use the selected soundtrack")

private fun videoDuration(context: Context, uri: Uri): Long {
    val extractor = MediaExtractor()
    return try {
        extractor.setDataSource(context, uri, null)
        (0 until extractor.trackCount).map(extractor::getTrackFormat).firstOrNull {
            it.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
        }?.let { if (it.containsKey(MediaFormat.KEY_DURATION)) it.getLong(MediaFormat.KEY_DURATION) / 1000 else 0L } ?: 0L
    } finally { extractor.release() }
}

/** Only an explicit file selection or a local attached voice note. Never bundles music. */
private suspend fun stageMakerAudio(context: Context, snapshot: MakerSnapshot, folder: File): StagedAudio? =
    withContext(Dispatchers.IO) {
        val chosen = snapshot.externalSoundtrack
        val note = snapshot.noteSource
        if (chosen == null && note == null) return@withContext null
        val source = if (chosen != null) {
            if (chosen.scheme != "content") throw MakerAudioError()
            context.contentResolver.openInputStream(chosen)
        } else {
            val ref = note?.voiceStorySource() ?: throw MakerAudioError()
            VoiceStoryStore.find(context, ref)?.inputStream()
        } ?: throw MakerAudioError()
        val file = File(folder, "soundtrack.audio")
        source.use { input ->
            file.outputStream().buffered().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (n == 0) throw MakerAudioError()
                    total += n
                    if (total > MAX_MAKER_AUDIO_BYTES) throw MakerAudioError()
                    output.write(buffer, 0, n)
                }
            }
        }
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            val tracks = (0 until extractor.trackCount).map(extractor::getTrackFormat)
            if (tracks.any { it.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true }) throw MakerAudioError()
            val audio = tracks.singleOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
                ?: throw MakerAudioError()
            val duration = audio.getLong(MediaFormat.KEY_DURATION) / 1000
            if (duration !in 1_000L..600_000L) throw MakerAudioError()
            StagedAudio(file, duration)
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { throw MakerAudioError() }
        finally { extractor.release() }
    }

@OptIn(UnstableApi::class)
private suspend fun makeVideoPreview(
    context: Context, snapshot: MakerSnapshot, folder: File,
    stillAllowed: () -> Boolean, progress: (Int?) -> Unit,
): File = try {
    val sourceMap = snapshot.sources.associateBy { it.key }
    require(snapshot.plan.clips.size in 1..VIDEO_MAKER_MAX_CLIPS && snapshot.plan.durationMs in VIDEO_MAKER_MIN_CLIP_MS..60_000L)
    val clips = withContext(Dispatchers.IO) {
        if (!folder.mkdir()) throw IOException("Cannot stage video")
        var totalFrameBytes = 0L
        snapshot.plan.clips.mapIndexed { index, clip ->
            ensureActive()
            if (!withContext(Dispatchers.Main.immediate) { stillAllowed() }) throw SecurityException("Selected media changed")
            val row = sourceMap[clip.key] ?: throw SecurityException("Selected item missing")
            require(row.makerSource().eligible && row.isVideo == clip.video)
            val media = PlaybackMediaItem.Builder()
            val edit = if (clip.video) {
                val actualDuration = videoDuration(context, row.uri)
                val end = clip.startMs + clip.durationMs
                if (actualDuration <= 0 || end > actualDuration + 50L) throw IOException("Video duration changed")
                media.setUri(row.uri).setClippingConfiguration(
                    PlaybackMediaItem.ClippingConfiguration.Builder().setStartPositionMs(clip.startMs)
                        .setEndPositionMs(end.coerceAtMost(actualDuration)).build(),
                )
                val layout = if (snapshot.fill) Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP else Presentation.LAYOUT_SCALE_TO_FIT
                EditedMediaItem.Builder(media.build()).setRemoveAudio(true)
                    .setEffects(Effects(emptyList(), listOf(Presentation.createForWidthAndHeight(720, 1280, layout))))
                    .setFrameRate(30).build()
            } else {
                val frame = File(folder, "frame-$index.jpg")
                renderMemoryFilmFrame(context, row.uri, MemoryFilmAspect.Portrait, frame, fill = snapshot.fill)
                totalFrameBytes += frame.length()
                if (totalFrameBytes > MAX_MAKER_FRAME_BYTES) throw IOException("Frame storage limit")
                media.setUri(Uri.fromFile(frame)).setMimeType(MimeTypes.IMAGE_JPEG).setImageDurationMs(clip.durationMs)
                EditedMediaItem.Builder(media.build()).setFrameRate(30).build()
            }
            withContext(Dispatchers.Main.immediate) { progress(index + 1) }
            edit
        }
    }
    val audio = stageMakerAudio(context, snapshot, folder)
    val result = File(folder, "preview.mp4")
    if (!withContext(Dispatchers.Main.immediate) { stillAllowed() }) throw SecurityException("Selected media changed")
    withContext(Dispatchers.Main.immediate) { progress(null) }
    val sequences = mutableListOf(EditedMediaItemSequence.withVideoFrom(clips))
    audio?.let {
        val item = PlaybackMediaItem.Builder().setUri(Uri.fromFile(it.file))
        if (it.durationMs > snapshot.plan.durationMs)
            item.setClippingConfiguration(PlaybackMediaItem.ClippingConfiguration.Builder()
                .setEndPositionMs(snapshot.plan.durationMs).build())
        val edit = EditedMediaItem.Builder(item.build()).setRemoveVideo(true).build()
        // Official Media3 looping terminates at the non-looping video sequence.
        val sequence = EditedMediaItemSequence.withAudioFrom(listOf(edit)).buildUpon()
            .setIsLooping(it.durationMs < snapshot.plan.durationMs).build()
        sequences.add(sequence)
    }
    val composition = Composition.Builder(sequences)
        .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL).build()
    runMakerTransformer(context, composition, result, audio != null)
    if (result.length() !in 1L..MAX_MAKER_OUTPUT_BYTES ||
        !verifyMemoryFilm(result, snapshot.plan.durationMs, MemoryFilmAspect.Portrait, 750L, expectAudio = audio != null))
        throw IOException("Encoded output did not match the plan")
    if (!withContext(Dispatchers.Main.immediate) { stillAllowed() }) throw SecurityException("Selected media changed")
    // The rendered file is the preview AND final output. Remove staged input copies.
    withContext(Dispatchers.IO) { folder.listFiles()?.filter { it != result }?.forEach { it.delete() } }
    result
} catch (failure: Throwable) {
    withContext(NonCancellable + Dispatchers.IO) { folder.deleteRecursively() }
    throw failure
}

@OptIn(UnstableApi::class)
private suspend fun runMakerTransformer(context: Context, composition: Composition, result: File, hasAudio: Boolean) =
    withContext(Dispatchers.Main.immediate) {
        var transformer: Transformer? = null
        var completed = false
        try {
            val success = suspendCancellableCoroutine<Boolean> { continuation ->
                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        completed = true
                        if (continuation.isActive) continuation.resume(true)
                    }
                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        completed = true
                        if (continuation.isActive) continuation.resume(false)
                    }
                }
                if (continuation.isActive) {
                    val builder = Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setUsePlatformDiagnostics(false).addListener(listener)
                    if (hasAudio) builder.setAudioMimeType(MimeTypes.AUDIO_AAC)
                    transformer = builder.build()
                    transformer!!.start(composition, result.absolutePath)
                }
            }
            if (!success) throw IOException("Device could not encode composition")
        } finally {
            if (!completed) runCatching { transformer?.cancel() }
        }
    }

@OptIn(UnstableApi::class)
@Composable
private fun MakerPlayback(file: File, onReady: (Boolean) -> Unit, onError: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var player by remember(file) { mutableStateOf<ExoPlayer?>(null) }
    val latestReady by rememberUpdatedState(onReady)
    val latestError by rememberUpdatedState(onError)
    DisposableEffect(file, lifecycle) {
        val active = ExoPlayer.Builder(context).setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true).build()
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) { latestReady(state == Player.STATE_READY || state == Player.STATE_ENDED) }
            override fun onPlayerError(error: PlaybackException) { latestReady(false); latestError() }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) active.pause()
        }
        lifecycle.addObserver(observer)
        active.addListener(listener)
        active.setMediaItem(PlaybackMediaItem.fromUri(Uri.fromFile(file)))
        active.prepare()
        player = active
        onDispose {
            player = null
            lifecycle.removeObserver(observer)
            active.removeListener(listener)
            active.release()
        }
    }
    AndroidView(factory = { PlayerView(it).apply { useController = true } },
        update = { it.player = player },
        modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp).aspectRatio(9f / 16f).background(Color.Black))
}

/** A local, non-destructive auto-compose workflow. Caller may provide a system-selected
 * audio URI from a scope-review-safe picker; existing local voice notes also work.
 * Never save if the original visible source revisions have changed. */
@Composable
internal fun MemoryVideoMakerDialog(
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onSaved: (Uri) -> Unit,
    externalSoundtrack: Uri? = null,
    onChooseSoundtrack: ((MakerDraft) -> Unit)? = null,
    onClearSoundtrack: (() -> Unit)? = null,
    sourceReady: Boolean = true,
    initialDraft: MakerDraft = MakerDraft(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selected = remember(items, sourceReady) { if (sourceReady) items.filter { it.makerSource().eligible }.distinctBy { it.key } else emptyList() }
    val readyScope by rememberUpdatedState(sourceReady)
    val live by rememberUpdatedState(remember(selected) { selected.associateBy { it.key } })
    val latestAudio by rememberUpdatedState(externalSoundtrack)
    val latestSaved by rememberUpdatedState(onSaved)
    var target by rememberSaveable { mutableStateOf(initialDraft.target.takeIf { it in VIDEO_MAKER_TARGET_SECONDS } ?: 15) }
    var fill by rememberSaveable { mutableStateOf(initialDraft.fill) }
    var noteKey by rememberSaveable { mutableStateOf(initialDraft.noteKey) }
    LaunchedEffect(externalSoundtrack) { if (externalSoundtrack != null) noteKey = null }
    val plan = remember(selected, target) { planMemoryVideo(selected.map { it.makerSource() }, target) }
    val sources = remember(selected, plan) {
        val byKey = selected.associateBy { it.key }
        plan?.clips.orEmpty().mapNotNull { byKey[it.key] }
    }
    val notes by produceState<List<MediaItem>>(emptyList(), sources, sourceReady) {
        value = emptyList()
        if (!sourceReady) return@produceState
        value = sources.filter { row -> row.voiceStorySource()?.let { VoiceStoryStore.find(context, it) } != null }
    }
    val note = notes.firstOrNull { it.key == noteKey }.takeIf { externalSoundtrack == null }
    var active by remember { mutableStateOf<MakerSnapshot?>(null) }
    var preview by remember { mutableStateOf<MakerPreview?>(null) }
    var playerReady by remember { mutableStateOf(false) }
    var playerFailed by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val busy = active != null || saving
    fun stillAllowed(snapshot: MakerSnapshot) =
        readyScope && snapshot.sources.all { live[it.key] == it } && snapshot.noteSource?.let { live[it.key] == it } != false &&
            latestAudio == snapshot.externalSoundtrack
    LaunchedEffect(selected, externalSoundtrack, active, preview, sourceReady) {
        if (active?.let(::stillAllowed) == false) job?.cancel()
        if (preview?.snapshot?.let(::stillAllowed) == false) {
            job?.cancel()
            preview = null
            playerReady = false
            playerFailed = false
        }
    }
    // Preview belongs to this visible dialog; on navigation/review it is disposed,
    // and a running render uses its own finally cleanup.
    DisposableEffect(preview?.file) {
        val owned = preview?.file
        onDispose { owned?.parentFile?.deleteRecursively() }
    }
    // Keep only draft controls mounted during a picker permission/scope review.
    // Never compose a preview or expose original thumbnails before the refreshed scope.
    if (!sourceReady) return
    RayaDialog(
        title = t("Video maker", "Pembuat video"),
        contextLabel = t("9:16 · MP4", "9:16 · MP4"),
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !busy, dismissOnClickOutside = !busy),
        message = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val rendered = preview
                if (busy) {
                    val count = active?.sources?.size ?: 1
                    val done = progress
                    if (done == null || saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else LinearProgressIndicator(progress = { (done.toFloat() / count).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text(if (saving) t("Saving video…", "Menyimpan video…")
                    else done?.let { t("Preparing $it of $count clips…", "Menyiapkan $it dari $count klip…") }
                        ?: t("Rendering preview…", "Membuat pratinjau…"))
                } else if (rendered != null && stillAllowed(rendered.snapshot)) {
                    MakerPlayback(rendered.file, onReady = { playerReady = it }, onError = { playerFailed = true })
                    Text(t("This is the actual video. Saving uses these exact frames and sound.",
                        "Ini video yang sebenarnya. Penyimpanan memakai gambar dan suara yang sama."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (playerFailed) Text(t("Preview playback failed on this device. Edit again to try a different plan.",
                        "Video tidak dapat diputar pada perangkat ini. Ubah rencana untuk mencoba lagi."),
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    else if (!playerReady) Text(t("Waiting for playable preview…", "Menunggu video siap diputar…"),
                        style = MaterialTheme.typography.bodySmall)
                } else if (plan == null) {
                    Text(t("Choose accessible JPG, PNG, HEIF or supported video clips.", "Pilih foto JPG, PNG, HEIF atau video yang dapat diakses."))
                } else {
                    Text(t("An automatic portrait montage. Photos and video clips are never repeated to fill time.",
                        "Montase potret otomatis. Foto dan klip tidak diulang untuk memenuhi durasi."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(plan.clips, key = { it.key }) { clip ->
                            val row = sources.firstOrNull { it.key == clip.key }
                            if (row != null) Column(Modifier.width(74.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(RoundedCornerShape(5.dp)).background(Color.Black)) {
                                    val request = remember(row.uri, row.generationModified, row.dateModifiedSec) {
                                        ImageRequest.Builder(context).data(row.uri).size(256).build()
                                    }
                                    AsyncImage(request, row.name, Modifier.matchParentSize(),
                                        contentScale = if (fill) ContentScale.Crop else ContentScale.Fit)
                                }
                                Text(t(if (clip.video) "Clip" else "Photo", if (clip.video) "Klip" else "Foto") + " · " +
                                    String.format(java.util.Locale.ROOT, "%.1fs", clip.durationMs / 1000.0),
                                    style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text(t("Target length", "Target durasi"), style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VIDEO_MAKER_TARGET_SECONDS.forEach { seconds ->
                            FilterChip(selected = target == seconds, onClick = { target = seconds },
                                modifier = Modifier.weight(1f), label = { Text("${seconds}s") })
                        }
                    }
                    Text(t("Frame", "Bingkai"), style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(fill, { fill = true }, { Text(t("Fill", "Isi")) }, modifier = Modifier.weight(1f))
                        FilterChip(!fill, { fill = false }, { Text(t("Fit", "Muat")) }, modifier = Modifier.weight(1f))
                    }
                    Text(t("Soundtrack", "Suara latar"), style = MaterialTheme.typography.labelLarge)
                    if (externalSoundtrack != null) {
                        Text(t("Your selected audio file", "Berkas audio pilihanmu"))
                        if (onClearSoundtrack != null) TextButton(onClick = onClearSoundtrack) { Text(t("Remove", "Lepas")) }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(note == null, { noteKey = null }, { Text(t("Silent", "Senyap")) })
                            if (onChooseSoundtrack != null) TextButton(onClick = { onChooseSoundtrack(MakerDraft(target, fill, noteKey)) }) { Text(t("Choose audio", "Pilih audio")) }
                        }
                        if (notes.isNotEmpty()) {
                            Text(t("Attached voice notes", "Catatan suara terlampir"), style = MaterialTheme.typography.bodySmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(notes, key = { it.key }) { row ->
                                    FilterChip(noteKey == row.key, { noteKey = row.key }, { Text(row.name.take(24)) })
                                }
                            }
                        }
                    }
                    Text(t("Original clip audio is muted. Chosen audio is trimmed or looped to fit.", "Suara klip asli dibisukan. Audio pilihan dipangkas atau diulang sesuai durasi."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val duration = String.format(java.util.Locale.ROOT, "%.1f", plan.durationMs / 1000.0)
                    Text(t("$duration s · ${plan.clips.size} clips · 720p", "$duration dtk · ${plan.clips.size} klip · 720p"),
                        style = MaterialTheme.typography.labelLarge)
                }
                message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        actions = {
            val rendered = preview
            if (busy) {
                RayaDialogSecondary(t("Cancel", "Batal"), onClick = { job?.cancel() })
            } else if (rendered != null && stillAllowed(rendered.snapshot)) {
                RayaDialogPrimary(t("Save MP4", "Simpan MP4"), enabled = playerReady && !playerFailed, onClick = {
                    saving = true
                    playerReady = false
                    playerFailed = false
                    message = null
                    job = scope.launch {
                        try {
                            if (!stillAllowed(rendered.snapshot)) throw SecurityException()
                            when (val result = publishVideo(context.applicationContext, rendered.file, "raya-maker",
                                authorize = { withContext(Dispatchers.Main.immediate) { stillAllowed(rendered.snapshot) } })) {
                                is VideoEditResult.Saved -> latestSaved(result.uri)
                                else -> message = t("Could not save video. Check storage.", "Video gagal disimpan. Periksa penyimpanan.")
                            }
                        } catch (cancel: CancellationException) { throw cancel }
                        catch (_: Exception) { message = t("Cannot save this preview.", "Pratinjau tidak dapat disimpan.") }
                        finally { saving = false; job = null }
                    }
                })
                RayaDialogSecondary(t("Edit again", "Edit lagi"), onClick = { preview = null; playerReady = false; playerFailed = false; message = null })
            } else {
                RayaDialogPrimary(t("Render preview", "Buat pratinjau"), enabled = plan != null && sources.size == plan.clips.size, onClick = {
                    val currentPlan = plan ?: return@RayaDialogPrimary
                    val snapshot = MakerSnapshot(currentPlan, sources, fill, note, externalSoundtrack)
                    val folder = File(context.cacheDir, "raya-maker-${UUID.randomUUID()}")
                    active = snapshot
                    progress = 0
                    playerReady = false
                    playerFailed = false
                    message = null
                    job = scope.launch {
                        var owned = false
                        try {
                            val file = makeVideoPreview(context.applicationContext, snapshot, folder,
                                stillAllowed = { stillAllowed(snapshot) }, progress = { progress = it })
                            if (!stillAllowed(snapshot)) throw SecurityException()
                            preview = MakerPreview(file, snapshot)
                            owned = true
                        } catch (cancel: CancellationException) { throw cancel }
                        catch (_: MakerAudioError) { message = t("Choose an accessible audio-only file under 20 MB.", "Pilih berkas audio yang dapat diakses, di bawah 20 MB.") }
                        catch (_: SecurityException) { message = t("A selected source is no longer accessible.", "Media pilihan tidak lagi dapat diakses.") }
                        catch (_: OutOfMemoryError) { message = t("Not enough memory. Try a shorter video.", "Memori tidak cukup. Coba video lebih pendek.") }
                        catch (_: Exception) { message = t("This device could not render the composition. Try fewer clips or another format.", "Perangkat gagal membuat video. Coba lebih sedikit klip atau format lain.") }
                        finally {
                            if (!owned) withContext(NonCancellable + Dispatchers.IO) { folder.deleteRecursively() }
                            active = null
                            job = null
                        }
                    }
                })
                RayaDialogSecondary(t("Close", "Tutup"), onClick = onDismiss)
            }
        },
    )
}
