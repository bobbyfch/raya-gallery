package com.limaraya.raya.feature.tools

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.limaraya.raya.R
import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.t
import com.limaraya.raya.feature.video.AudioExtractionResult
import com.limaraya.raya.feature.video.AudioInspection
import com.limaraya.raya.feature.video.EXTRACTED_AUDIO_MIME
import com.limaraya.raya.feature.video.extractAudioCopy
import com.limaraya.raya.feature.video.inspectAudioExtraction
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExtractAudioDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var inspection by remember { mutableStateOf<AudioInspection?>(null) }
    var reading by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var cancelled by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var result by remember { mutableStateOf<AudioExtractionResult?>(null) }
    var handoffError by remember { mutableStateOf(false) }
    var previewRequested by remember { mutableStateOf(false) }
    var selectionRevision by remember { mutableLongStateOf(0L) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { selected ->
        if (selected != null) {
            previewRequested = false
            inspection = null
            reading = true
            uri = selected
            selectionRevision++
            result = null
            cancelled = false
            handoffError = false
        }
    }
    fun chooseVideo() {
        previewRequested = false
        runCatching { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
            .onFailure { result = AudioExtractionResult.Unavailable }
    }
    LaunchedEffect(uri, selectionRevision) {
        inspection = null
        reading = uri != null
        try {
            uri?.let { inspection = inspectAudioExtraction(context.applicationContext, it) }
        } finally {
            reading = false
        }
    }
    val source = (inspection as? AudioInspection.Ready)?.source
    val saved = result as? AudioExtractionResult.Saved
    val previewUri = saved?.uri ?: source?.uri
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { if (!running) onDismiss() },
        sheetState = sheet, sheetGesturesEnabled = !running,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !running),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Extract audio", "Ekstrak audio"), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = { if (running) job?.cancel() else onDismiss() }) {
                    RayaIcon(R.drawable.ic_close, if (running) t("Cancel", "Batalkan") else t("Close", "Tutup"),
                        Modifier.size(22.dp))
                }
            }
            Column(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 440.dp)
                .verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (source == null) Text(when {
                    reading -> t("Reading video…", "Membaca video…")
                    inspection == AudioInspection.NoAudio -> t("This video has no audio track.", "Video ini tidak memiliki trek audio.")
                    inspection == AudioInspection.Unsupported -> t("This is not a supported video.", "Format video ini tidak didukung.")
                    inspection == AudioInspection.Unavailable -> t("Video unavailable. Check access or choose another.",
                        "Video tidak tersedia. Cek akses atau pilih yang lain.")
                    else -> t("Save the sound of a video as a separate M4A file. Your video stays unchanged.",
                        "Simpan suara dari video sebagai file M4A terpisah. Video asli tidak berubah.")
                }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(source.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(if (source.durationMs > 0) formatDuration(source.durationMs) + " · M4A / AAC" else "M4A / AAC",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(enabled = !running, onClick = ::chooseVideo) { Text(t("Change", "Ganti")) }
                    }
                    if (source.audioTracks > 1) Text(t("Multiple audio tracks found; the default track will be used.",
                        "Video memiliki beberapa trek audio; trek bawaan akan digunakan."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (saved == null) Text(t("Compatible AAC is copied when possible; other codecs are converted to AAC.",
                        "Trek AAC disalin jika memungkinkan; codec lain dikonversi ke AAC."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (previewUri != null && !running) {
                    if (!previewRequested) OutlinedButton(onClick = { previewRequested = true }, modifier = Modifier.fillMaxWidth()) {
                        RayaIcon(R.drawable.ic_raya_play_regular, null, Modifier.size(18.dp))
                        Text(if (saved != null) t("Play saved audio", "Putar audio tersimpan") else t("Preview sound", "Pratinjau suara"),
                            Modifier.padding(start = 8.dp))
                    } else AudioExtractionPreview(previewUri)
                }
                if (running) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(t("Extracting locally…", "Mengekstrak di perangkat…"), style = MaterialTheme.typography.bodySmall)
                }
                if (cancelled) Text(t("Extraction stopped. Check Music/Raya if it finished just before you cancelled.",
                    "Ekstraksi dihentikan. Cek Music/Raya jika baru selesai sebelum dibatalkan."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when (val outcome = result) {
                    is AudioExtractionResult.Saved -> CompressionOutcome("M4A · AAC · " + formatSize(outcome.bytes),
                        t("Saved · Music/Raya · Original video unchanged.", "Tersimpan · Music/Raya · Video asli tetap aman."))
                    AudioExtractionResult.NoAudio -> CompressionOutcome(t("No audio found", "Tidak ada audio"), t("Choose a video with sound.", "Pilih video yang memiliki suara."))
                    AudioExtractionResult.Unavailable -> CompressionOutcome(t("Video unavailable", "Video tidak tersedia"), t("Choose it again or check access.", "Pilih ulang atau cek akses."))
                    AudioExtractionResult.Unsupported -> CompressionOutcome(t("Couldn't extract AAC", "Audio tidak dapat diekstrak"),
                        t("The format or encoder may be unsupported. No invalid audio copy was saved.",
                            "Format atau encoder mungkin tidak didukung. Salinan audio tidak valid tidak disimpan."))
                    AudioExtractionResult.SaveFailed -> CompressionOutcome(t("Couldn't save audio", "Audio gagal disimpan"),
                        t("Check available storage and retry.", "Periksa ruang penyimpanan lalu coba lagi."))
                    null -> Unit
                }
                if (handoffError) Text(t("No compatible app opened the file. Find it in Music/Raya.",
                    "Tidak ada aplikasi yang dapat membuka file. Cari di Music/Raya."),
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            when {
                running -> TextButton(onClick = { job?.cancel() }, modifier = Modifier.fillMaxWidth()) { Text(t("Cancel", "Batalkan")) }
                saved != null -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = {
                            previewRequested = false
                            val view = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(saved.uri, EXTRACTED_AUDIO_MIME)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            handoffError = runCatching { context.startActivity(view) }.isFailure
                        }, modifier = Modifier.weight(1f)) { Text(t("Open", "Buka")) }
                        Button(onClick = {
                            previewRequested = false
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = EXTRACTED_AUDIO_MIME
                                putExtra(Intent.EXTRA_STREAM, saved.uri)
                                clipData = ClipData.newRawUri("Raya audio", saved.uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            handoffError = runCatching { context.startActivity(Intent.createChooser(send, null)) }.isFailure
                        }, modifier = Modifier.weight(1f)) { Text(t("Share", "Bagikan")) }
                    }
                    TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(t("Done", "Selesai")) }
                }
                source != null -> Button(modifier = Modifier.fillMaxWidth(), onClick = {
                    previewRequested = false
                    result = null
                    cancelled = false
                    handoffError = false
                    running = true
                    job = scope.launch {
                        try {
                            result = extractAudioCopy(context.applicationContext, source)
                        } catch (cancel: CancellationException) {
                            cancelled = true
                            throw cancel
                        } finally {
                            running = false
                        }
                    }
                }) { Text(t("Save M4A copy", "Simpan salinan M4A")) }
                else -> Button(onClick = ::chooseVideo, enabled = !reading, modifier = Modifier.fillMaxWidth()) { Text(t("Choose video", "Pilih video")) }
            }
        }
    }
}

/** Preview is opt-in. Even a source video plays audio only; no video surface/decoder. */
@OptIn(UnstableApi::class)
@Composable
private fun AudioExtractionPreview(uri: Uri) {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var player by remember(uri) { mutableStateOf<ExoPlayer?>(null) }
    var ready by remember(uri) { mutableStateOf(false) }
    var playing by remember(uri) { mutableStateOf(false) }
    var error by remember(uri) { mutableStateOf(false) }
    var duration by remember(uri) { mutableLongStateOf(0L) }
    var position by remember(uri) { mutableLongStateOf(0L) }
    var seeking by remember(uri) { mutableStateOf(false) }
    DisposableEffect(uri, lifecycle) {
        val preview = runCatching {
            ExoPlayer.Builder(context).setAudioAttributes(AudioAttributes.DEFAULT, true)
                .setHandleAudioBecomingNoisy(true).build()
        }.getOrNull()
        if (preview == null) {
            error = true
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    ready = state == Player.STATE_READY || state == Player.STATE_ENDED
                    duration = preview.duration.coerceAtLeast(0L)
                    position = preview.currentPosition.coerceAtLeast(0L)
                }
                override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
                override fun onPlayerError(cause: PlaybackException) { error = true; ready = false }
            }
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) preview.pause()
            }
            preview.addListener(listener)
            lifecycle.addObserver(observer)
            runCatching {
                preview.trackSelectionParameters = preview.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true).build()
                preview.setMediaItem(MediaItem.fromUri(uri))
                preview.prepare()
                player = preview
            }.onFailure { error = true }
            onDispose {
                lifecycle.removeObserver(observer)
                preview.removeListener(listener)
                preview.release()
                player = null
            }
        }
    }
    LaunchedEffect(player, playing, seeking) {
        val active = player ?: return@LaunchedEffect
        if (!playing || seeking) return@LaunchedEffect
        while (isActive) {
            position = active.currentPosition.coerceAtLeast(0L)
            delay(200)
        }
    }
    if (error) Text(t("Preview unavailable. You can still open the saved file in another player.",
        "Pratinjau tidak tersedia. File tersimpan bisa dibuka dengan pemutar lain."),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    else Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(enabled = ready, onClick = {
                player?.let {
                    if (it.isPlaying) it.pause() else {
                        if (it.playbackState == Player.STATE_ENDED) { it.seekTo(0); position = 0L }
                        it.play()
                    }
                }
            }) {
                RayaIcon(if (playing) R.drawable.ic_raya_pause_regular else R.drawable.ic_raya_play_regular,
                    if (playing) t("Pause", "Jeda") else t("Play", "Putar"))
            }
            Text(if (ready) formatDuration(position) + " / " + formatDuration(duration)
                else t("Preparing audio…", "Menyiapkan audio…"), style = MaterialTheme.typography.bodySmall)
        }
        Slider(value = (position.toDouble() / duration.coerceAtLeast(1L)).toFloat().coerceIn(0f, 1f),
            enabled = ready && duration > 0 && player?.isCurrentMediaItemSeekable == true,
            onValueChange = { seeking = true; position = (duration * it.toDouble()).toLong() },
            onValueChangeFinished = { player?.seekTo(position); seeking = false })
    }
}
