package com.limaraya.raya.feature.video

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.limaraya.raya.ui.components.RayaFullscreenDialogBars
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem as PlaybackItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.data.captureVideoFrame
import com.limaraya.raya.data.t
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoEditorDialog(item: MediaItem, onDismiss: () -> Unit, onSaved: () -> Unit = {}) {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var duration by remember(item.key) { mutableLongStateOf(0) }
    var start by rememberSaveable(item.key) { mutableLongStateOf(0) }
    var end by rememberSaveable(item.key) { mutableLongStateOf(0) }
    var position by rememberSaveable(item.key) { mutableLongStateOf(0) }
    var muted by rememberSaveable(item.key) { mutableStateOf(false) }
    var player by remember(item.key) { mutableStateOf<ExoPlayer?>(null) }
    var playing by remember(item.key) { mutableStateOf(false) }
    var ready by remember(item.key) { mutableStateOf(false) }
    var previewError by remember(item.key) { mutableStateOf(false) }
    var seeking by remember(item.key) { mutableStateOf(false) }
    var exporting by remember(item.key) { mutableStateOf(false) }
    var savingFrame by remember(item.key) { mutableStateOf(false) }
    var job by remember(item.key) { mutableStateOf<Job?>(null) }
    var status by remember(item.key) { mutableStateOf<String?>(null) }
    val busy = exporting || savingFrame
    val trim = boundedVideoTrim(duration, start, end, true)
    var hostStarted by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) hostStarted = true
            if (event == Lifecycle.Event.ON_STOP) hostStarted = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    DisposableEffect(item.key, exporting, lifecycle, hostStarted) {
        ready = false
        if (exporting || !hostStarted || !item.isVideo || item.uri.scheme != "content") {
            if (!exporting && hostStarted) previewError = true
            onDispose { }
        } else {
            val preview = ExoPlayer.Builder(context)
                .setAudioAttributes(AudioAttributes.DEFAULT, true)
                .setHandleAudioBecomingNoisy(true)
                .build()
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state != Player.STATE_READY) return
                    previewError = !preview.isCurrentMediaItemSeekable || preview.duration <= 0
                    ready = !previewError
                    if (ready) {
                        val full = end == 0L || end == duration
                        duration = preview.duration
                        boundedVideoTrim(duration, start, if (full) duration else end, true)?.let {
                            start = it.startMs
                            end = it.endMs
                        }
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
                override fun onPlayerError(error: PlaybackException) { previewError = true; ready = false }
            }
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE) preview.pause()
            }
            preview.addListener(listener)
            lifecycle.addObserver(observer)
            preview.setMediaItem(PlaybackItem.fromUri(item.uri), position)
            preview.volume = if (muted) 0f else 1f
            preview.prepare()
            player = preview
            onDispose {
                lifecycle.removeObserver(observer)
                preview.removeListener(listener)
                position = preview.currentPosition.coerceAtLeast(0L)
                player = null
                preview.release()
                playing = false
            }
        }
    }
    LaunchedEffect(player, muted) { player?.volume = if (muted) 0f else 1f }
    LaunchedEffect(player, seeking, start, end) {
        val preview = player ?: return@LaunchedEffect
        if (seeking) return@LaunchedEffect
        while (isActive && player === preview) {
            position = preview.currentPosition.coerceAtLeast(0L)
            if (preview.playWhenReady && end > start && position >= end) {
                preview.pause()
                preview.seekTo(end - 1)
            }
            delay(if (preview.playWhenReady) 50 else 150)
        }
    }
    fun seek(ms: Long) {
        position = ms
        player?.seekTo(ms)
    }
    fun ratio(ms: Long) = (ms.toDouble() / duration.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f)
    fun markPosition(markStart: Boolean) {
        val point = position
        player?.pause()
        boundedVideoTrim(duration, if (markStart) point else start, if (markStart) end else point, markStart)
            ?.let { range ->
                start = range.startMs
                end = range.endMs
                seek(point.coerceIn(start, end - 1))
                status = null
            }
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false, dismissOnBackPress = !busy,
            dismissOnClickOutside = false, decorFitsSystemWindows = false,
        ),
    ) {
        RayaFullscreenDialogBars(MaterialTheme.colorScheme.background)
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                val previewHeight = (maxHeight * 0.42f).coerceIn(140.dp, 420.dp)
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("Edit video", "Sunting video"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        IconButton(
                            enabled = !savingFrame,
                            onClick = { if (exporting) job?.cancel() else onDismiss() },
                        ) {
                            RayaIcon(R.drawable.ic_raya_x_regular, if (exporting) t("Cancel export", "Batalkan ekspor") else t("Close", "Tutup"))
                        }
                    }
                    Box(
                        Modifier.fillMaxWidth().height(previewHeight).background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        val preview = player
                        if (preview != null && !previewError && !exporting) {
                            AndroidView(
                                factory = { PlayerView(it).apply { useController = false } },
                                modifier = Modifier.fillMaxSize(), update = { it.player = preview },
                            )
                        } else {
                            Text(when {
                                exporting -> t("Exporting…", "Mengekspor…")
                                previewError -> t("Can't preview this video. Check access or format.", "Video tidak bisa dipratinjau. Cek akses atau format.")
                                else -> t("Loading video…", "Memuat video…")
                            }, color = Color.White, modifier = Modifier.padding(16.dp))
                        }
                    }
                    Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (ready && trim != null && !exporting) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(enabled = !busy, onClick = {
                                val preview = player ?: return@IconButton
                                if (playing) preview.pause() else {
                                    if (preview.currentPosition !in start until (end - 1)) seek(start)
                                    preview.play()
                                }
                            }) {
                                RayaIcon(
                                    if (playing) R.drawable.ic_raya_pause_regular else R.drawable.ic_raya_play_regular,
                                    if (playing) t("Pause", "Jeda") else t("Play", "Putar"),
                                )
                            }
                            Text(videoTime(position), Modifier.weight(1f))
                            TextButton(enabled = !busy && !seeking, onClick = {
                                val preview = player ?: return@TextButton
                                preview.pause()
                                val at = preview.currentPosition.coerceIn(start, end - 1)
                                savingFrame = true
                                scope.launch {
                                    try {
                                        if (captureVideoFrame(context, item, at) != null) {
                                            onSaved()
                                            status = t("Frame saved.", "Bingkai tersimpan.")
                                        } else {
                                            status = t("Couldn't save this frame.", "Bingkai ini gagal disimpan.")
                                        }
                                    } finally {
                                        savingFrame = false
                                    }
                                }
                            }) { Text(t("Save frame", "Simpan bingkai")) }
                        }
                        val playbackLabel = t("Playback position", "Posisi pemutaran")
                        Slider(
                            value = ratio(position.coerceIn(start, end)),
                            onValueChange = {
                                player?.pause()
                                seeking = true
                                position = (it.toDouble() * duration).roundToLong().coerceIn(start, end - 1)
                            },
                            onValueChangeFinished = { seek(position); seeking = false },
                            enabled = !busy,
                            valueRange = ratio(start)..ratio(end),
                            modifier = Modifier.semantics { contentDescription = playbackLabel },
                        )
                        val trimLabel = t("Trim range", "Rentang pangkas")
                        Text(trimLabel, style = MaterialTheme.typography.titleMedium)
                        RangeSlider(
                            value = ratio(start)..ratio(end),
                            onValueChange = {
                                player?.pause()
                                seeking = true
                                val left = (it.start.toDouble() * duration).roundToLong()
                                val right = (it.endInclusive.toDouble() * duration).roundToLong()
                                val moveStart = abs(left - start) >= abs(right - end)
                                boundedVideoTrim(duration, left, right, moveStart)?.let { range ->
                                    start = range.startMs
                                    end = range.endMs
                                    position = if (moveStart) start else end - 1
                                }
                                status = null
                            },
                            onValueChangeFinished = { seek(position); seeking = false },
                            enabled = !busy,
                            modifier = Modifier.semantics { contentDescription = trimLabel },
                        )
                        Text("${videoTime(start)} – ${videoTime(end)} · ${videoTime(trim.durationMs)}",
                            style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                modifier = Modifier.weight(1f), enabled = !busy && !seeking && position > start,
                                onClick = { markPosition(true) },
                            ) { Text(t("Start here", "Mulai di sini"), maxLines = 2) }
                            TextButton(
                                modifier = Modifier.weight(1f), enabled = !busy && !seeking && position > start && position < end,
                                onClick = { markPosition(false) },
                            ) { Text(t("End here", "Akhiri di sini"), maxLines = 2) }
                        }
                        val muteLabel = t("Mute video", "Bisukan video")
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(muteLabel, Modifier.weight(1f))
                            Switch(
                                checked = muted, enabled = !busy, onCheckedChange = { muted = it; status = null },
                                modifier = Modifier.semantics { contentDescription = muteLabel },
                            )
                        }
                        Button(
                            enabled = !busy && !seeking && (muted || start > 0 || end < duration),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                player?.pause()
                                val sourceDuration = duration
                                val removeAudio = muted
                                status = null
                                exporting = true
                                job = scope.launch {
                                    try {
                                        status = when (saveVideoEdit(context, item.uri, sourceDuration, trim, removeAudio)) {
                                            is VideoEditResult.Saved -> {
                                                onSaved()
                                                t("Copy saved in Movies/Raya. Original unchanged.", "Salinan tersimpan di Movies/Raya. Video asli tidak diubah.")
                                            }
                                            VideoEditResult.Unavailable -> t("Can't read this video. Check media access.", "Video tidak bisa dibaca. Cek izin media.")
                                            VideoEditResult.InvalidRange -> t("Choose a valid trim range.", "Pilih rentang pangkas yang valid.")
                                            VideoEditResult.Unsupported -> t("This device couldn't export this format.", "Perangkat ini tidak bisa mengekspor format tersebut.")
                                            VideoEditResult.SaveFailed -> t("Couldn't save the copy. Check storage.", "Salinan gagal disimpan. Cek penyimpanan.")
                                        }
                                    } catch (cancelled: CancellationException) {
                                        status = t("Export cancelled.", "Ekspor dibatalkan.")
                                        throw cancelled
                                    } finally {
                                        exporting = false
                                    }
                                }
                            },
                        ) { Text(t("Save video copy", "Simpan salinan video")) }
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    status?.let { Text(it) }
                }
            }
        }
    }
}

private fun videoTime(ms: Long): String {
    val time = ms.coerceAtLeast(0L)
    val minutes = time / 60_000
    val seconds = (time / 1_000 % 60).toString().padStart(2, '0')
    return "$minutes:$seconds.${time / 100 % 10}"
}
