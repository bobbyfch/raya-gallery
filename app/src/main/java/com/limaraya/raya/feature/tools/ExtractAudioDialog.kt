package com.limaraya.raya.feature.tools
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.uri
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaPickerResultEffect

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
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
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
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
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.components.RayaSecondaryButton
import com.limaraya.raya.ui.components.RayaSheetHeader
import com.limaraya.raya.ui.components.RayaToolMediaPicker
import com.limaraya.raya.data.MediaItem as GalleryMediaItem
import com.limaraya.raya.data.PickerMediaType
import com.limaraya.raya.data.pickerInputCurrent
import com.limaraya.raya.data.pickerLocalReference
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExtractAudioDialog(onDismiss: () -> Unit, items: List<GalleryMediaItem> = emptyList()) {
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
    var localPicker by rememberSaveable { mutableStateOf(false) }
    var localRevision by rememberSaveable { mutableStateOf<String?>(null) }
    fun acceptVideo(selected: Uri?, revision: String? = null) {
        if (selected != null) {
            previewRequested = false
            inspection = null
            reading = true
            uri = selected
            localRevision = revision
            selectionRevision++
            result = null
            cancelled = false
            handoffError = false
        }
    }
    val pickerHost = LocalRayaDocumentPicker.current
    RayaPickerResultEffect("extract-audio") { acceptVideo(it.uri) }
    fun chooseSystemVideo() {
        previewRequested = false
        val launched = pickerHost?.launch(
            "extract-audio", RayaDocumentKind.VisualVideo,
        ) == true
        if (!launched) result = AudioExtractionResult.Unavailable
    }
    fun chooseVideo() {
        previewRequested = false
        if (items.any(PickerMediaType.Videos::accepts)) localPicker = true else chooseSystemVideo()
    }
    LaunchedEffect(uri, selectionRevision, localRevision) {
        inspection = null
        reading = uri != null
        try {
            uri?.let {
                inspection = if (pickerInputCurrent(context, it, localRevision))
                    inspectAudioExtraction(context.applicationContext, it)
                else AudioInspection.Unavailable
            }
        } finally {
            reading = false
        }
    }
    val source = (inspection as? AudioInspection.Ready)?.source
    val saved = result as? AudioExtractionResult.Saved
    val previewUri = saved?.uri ?: source?.uri
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    if (!localPicker) ModalBottomSheet(
        onDismissRequest = { if (!running) onDismiss() },
        sheetState = sheet, sheetGesturesEnabled = !running,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !running),
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RayaSheetHeader(
                title = t("Extract audio", "Ekstrak audio"),
                onClose = { if (running) job?.cancel() else onDismiss() },
                closeContentDescription = if (running) t("Cancel", "Batalkan") else t("Close", "Tutup"),
            )
            Column(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 520.dp).clipToBounds()
                .verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (source == null) Text(when {
                    reading -> t("Reading video…", "Membaca video…")
                    inspection == AudioInspection.NoAudio -> t("This video has no audio track.", "Video ini tidak memiliki trek audio.")
                    inspection == AudioInspection.Unsupported -> t("This is not a supported video.", "Format video ini tidak didukung.")
                    inspection == AudioInspection.Unavailable -> t("Video unavailable. Check access or choose another.",
                        "Video tidak tersedia. Cek akses atau pilih yang lain.")
                    else -> t("Choose a video to save its sound.", "Pilih video untuk menyimpan suaranya.")
                }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val request = remember(source.uri, selectionRevision, context) {
                            ImageRequest.Builder(context).data(source.uri).size(160, 160)
                                .memoryCachePolicy(CachePolicy.DISABLED)
                                .diskCachePolicy(CachePolicy.DISABLED).build()
                        }
                        Box(Modifier.size(60.dp).clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center) {
                            RayaIcon(R.drawable.ic_movie, null, Modifier.size(24.dp))
                            AsyncImage(model = request, contentDescription = null,
                                modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(source.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(t("Source video", "Video asal") +
                                (if (source.durationMs > 0) " · " + formatDuration(source.durationMs) else ""),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(enabled = !running, onClick = ::chooseVideo) {
                            RayaIcon(R.drawable.ic_raya_arrows_left_right_light, t("Replace video", "Ganti video"), Modifier.size(24.dp))
                        }
                    }
                    if (source.audioTracks > 1) Text(t("Uses the default audio track.", "Menggunakan trek audio bawaan."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (previewUri != null && !running) {
                    AudioExtractionPreview(previewUri, source?.durationMs ?: 0L, saved != null,
                        previewRequested, onRequest = {
                            val selected = uri
                            val expected = localRevision
                            val requestRevision = selectionRevision
                            scope.launch {
                                val permitted = saved != null || (selected != null && pickerInputCurrent(context, selected, expected))
                                if (uri == selected && localRevision == expected && selectionRevision == requestRevision &&
                                    !localPicker && !running) {
                                    if (permitted) previewRequested = true else inspection = AudioInspection.Unavailable
                                }
                            }
                        })
                }
                if (source != null && saved == null && !running) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(t("Audio format", "Format audio"), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("M4A · AAC", style = MaterialTheme.typography.labelLarge)
                    }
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
                        t("Saved in Music/Raya", "Tersimpan di Music/Raya"))
                    AudioExtractionResult.NoAudio -> CompressionOutcome(t("No audio found", "Tidak ada audio"), t("Choose a video with sound.", "Pilih video yang memiliki suara."))
                    AudioExtractionResult.Unavailable -> CompressionOutcome(t("Video unavailable", "Video tidak tersedia"), t("Choose it again or check access.", "Pilih ulang atau cek akses."))
                    AudioExtractionResult.Unsupported -> CompressionOutcome(t("Couldn't extract audio", "Audio tidak dapat diekstrak"),
                        t("Unsupported audio format. Try another video.", "Format audio tidak didukung. Coba video lain."))
                    AudioExtractionResult.SaveFailed -> CompressionOutcome(t("Couldn't save audio", "Audio gagal disimpan"),
                        t("Check available storage and retry.", "Periksa ruang penyimpanan lalu coba lagi."))
                    null -> Unit
                }
                if (handoffError) Text(t("No compatible app opened the file. Find it in Music/Raya.",
                    "Tidak ada aplikasi yang dapat membuka file. Cari di Music/Raya."),
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            when {
                running -> RayaSecondaryButton(
                    label = t("Cancel", "Batalkan"),
                    onClick = { job?.cancel() },
                    modifier = Modifier.fillMaxWidth(),
                )
                saved != null -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Bloom.step)) {
                        RayaSecondaryButton(
                            label = t("Done", "Selesai"),
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        )
                        RayaSecondaryButton(label = t("Open", "Buka"), onClick = {
                            previewRequested = false
                            val view = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(saved.uri, EXTRACTED_AUDIO_MIME)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            handoffError = runCatching { context.startActivity(com.limaraya.raya.ui.components.chooserWithGrant(context, view, t("Open with", "Buka dengan"), listOf(saved.uri))) }.isFailure
                        }, modifier = Modifier.weight(1f))
                        RayaPrimaryButton(label = t("Share", "Bagikan"), onClick = {
                            previewRequested = false
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = EXTRACTED_AUDIO_MIME
                                putExtra(Intent.EXTRA_STREAM, saved.uri)
                                clipData = ClipData.newRawUri("Raya audio", saved.uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            handoffError = runCatching { context.startActivity(com.limaraya.raya.ui.components.chooserWithGrant(context, send, null, listOf(saved.uri))) }.isFailure
                        }, modifier = Modifier.weight(1f))
                    }
                }
                source != null -> RayaPrimaryButton(
                    label = t("Save audio copy", "Simpan salinan audio"),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                    previewRequested = false
                    result = null
                    cancelled = false
                    handoffError = false
                    running = true
                    val expected = localRevision
                    val selected = uri
                    job = scope.launch {
                        try {
                            if (selected == null || !pickerInputCurrent(context, selected, expected)) {
                                inspection = AudioInspection.Unavailable
                                result = AudioExtractionResult.Unavailable
                                return@launch
                            }
                            result = extractAudioCopy(context.applicationContext, source)
                        } catch (cancel: CancellationException) {
                            cancelled = true
                            throw cancel
                        } finally {
                            running = false
                        }
                    }
                })
                else -> RayaPrimaryButton(
                    label = t("Choose video", "Pilih video"),
                    onClick = ::chooseVideo,
                    enabled = !reading,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    RayaToolMediaPicker(
        showing = localPicker && !running, items = items, currentRevisions = listOfNotNull(localRevision),
        mediaType = PickerMediaType.Videos, maximum = 1,
        onDismiss = { localPicker = false }, onSelect = { rows ->
            rows.firstOrNull()?.let { acceptVideo(it.uri, it.pickerLocalReference()) }
        },
        onBrowseSystem = ::chooseSystemVideo,
    )
}

/** Preview is opt-in. Even a source video plays audio only; no video surface/decoder. */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioExtractionPreview(uri: Uri, sourceDuration: Long, saved: Boolean,
    requested: Boolean, onRequest: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var player by remember(uri) { mutableStateOf<ExoPlayer?>(null) }
    var ready by remember(uri) { mutableStateOf(false) }
    var playing by remember(uri) { mutableStateOf(false) }
    var wantsPlayback by remember(uri) { mutableStateOf(false) }
    var error by remember(uri) { mutableStateOf(false) }
    var duration by remember(uri) { mutableLongStateOf(0L) }
    var position by remember(uri) { mutableLongStateOf(0L) }
    var seeking by remember(uri) { mutableStateOf(false) }
    if (requested) DisposableEffect(uri, lifecycle) {
        error = false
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
                    wantsPlayback = preview.playWhenReady && state != Player.STATE_ENDED
                }
                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    wantsPlayback = playWhenReady && preview.playbackState != Player.STATE_ENDED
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
                preview.playWhenReady = true
                player = preview
            }.onFailure { error = true }
            onDispose {
                lifecycle.removeObserver(observer)
                preview.removeListener(listener)
                preview.release()
                player = null
                ready = false
                playing = false
                wantsPlayback = false
                error = false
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
    val colors = MaterialTheme.colorScheme
    val elapsed = if (requested) position else 0L
    val total = if (duration > 0) duration else sourceDuration.coerceAtLeast(0L)
    val progress = (elapsed.toDouble() / total.coerceAtLeast(1L)).toFloat().coerceIn(0f, 1f)
    if (error) Text(t("Audio preview unavailable.", "Pratinjau audio tidak tersedia."),
        style = MaterialTheme.typography.bodySmall, color = colors.error)
    else Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
        .background(colors.surfaceContainerHigh).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (saved) t("Saved audio", "Audio tersimpan") else t("Preview sound", "Pratinjau suara"),
            style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val pauseControl = requested && (playing || wantsPlayback)
            IconButton(enabled = true, onClick = {
                if (!requested) onRequest() else player?.let {
                    when {
                        it.playbackState == Player.STATE_ENDED -> { it.seekTo(0); position = 0L; it.play() }
                        it.playWhenReady -> it.pause()
                        else -> it.play()
                    }
                }
            }, modifier = Modifier.size(48.dp).clip(CircleShape).background(colors.primary)) {
                RayaIcon(if (pauseControl) R.drawable.ic_raya_pause_regular else R.drawable.ic_raya_play_regular,
                    if (pauseControl) t("Pause", "Jeda") else t("Play", "Putar"),
                    Modifier.size(24.dp), tint = colors.onPrimary)
            }
            Column(Modifier.weight(1f)) {
                val slider = rememberSliderState()
                SideEffect { slider.value = progress }
                val canSeek = ready && duration > 0 && player?.isCurrentMediaItemSeekable == true
                val progressInk = if (canSeek) colors.primary else colors.onSurfaceVariant
                Slider(state = slider, enabled = canSeek,
                    onValueChange = { value ->
                        slider.value = value
                        seeking = true
                        position = (duration * value.toDouble()).toLong()
                    },
                    onValueChangeFinished = { player?.seekTo(position); seeking = false },
                    modifier = Modifier.fillMaxWidth().height(48.dp).semantics {
                        contentDescription = t("Playback position", "Posisi putar")
                        stateDescription = formatDuration(elapsed) + " / " + formatDuration(total)
                    },
                    thumb = { Box(Modifier.size(12.dp).clip(CircleShape).background(progressInk)) },
                    track = { state ->
                        Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                            val center = size.height / 2f
                            val start = Offset(0f, center)
                            val stroke = 3.dp.toPx()
                            drawLine(colors.outlineVariant, start, Offset(size.width, center), stroke, StrokeCap.Round)
                            if (state.value > 0f) {
                                drawLine(progressInk, start, Offset(size.width * state.value, center), stroke, StrokeCap.Round)
                            }
                        }
                    })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatDuration(elapsed), style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant)
                    Text(if (total > 0L) formatDuration(total) else "–:–",
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}
