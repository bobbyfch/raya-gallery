package com.limaraya.raya.feature.viewer
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.uri
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaPickerResultEffect

import android.net.Uri
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.data.VoiceStoryStore
import com.limaraya.raya.data.VoiceImportResult
import com.limaraya.raya.data.inVisibleLibrary
import com.limaraya.raya.data.t
import com.limaraya.raya.data.voiceStorySource
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceStorySection(item: MediaItem, vm: RayaViewModel) {
    val source = item.voiceStorySource() ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val reviewing = LocalMediaScopeReview.current
    val scopeReview by rememberUpdatedState(reviewing)
    val visible = remember(items, prefs.hiddenBuckets, prefs.archived, source) {
        items.any { it.key == source.key && it.voiceStorySource() == source && inVisibleLibrary(
            it.key, it.bucketId, it.trashed, prefs.hiddenBuckets, prefs.archived,
        ) }
    }
    fun authorized(): Boolean {
        if (scopeReview) return false
        val currentPrefs = vm.prefs.value
        return vm.items.value.any { it.key == source.key && it.voiceStorySource() == source &&
            inVisibleLibrary(it.key, it.bucketId, it.trashed, currentPrefs.hiddenBuckets, currentPrefs.archived) }
    }
    var attachment by remember(source) { mutableStateOf<File?>(null) }
    var loading by remember(source) { mutableStateOf(true) }
    var busy by remember(source) { mutableStateOf(false) }
    var status by remember(source) { mutableStateOf<String?>(null) }
    var selected by remember(source) { mutableStateOf<Uri?>(null) }
    var confirmRemove by remember(source) { mutableStateOf(false) }
    var player by remember(source) { mutableStateOf<ExoPlayer?>(null) }
    var playing by remember(source) { mutableStateOf(false) }
    var duration by remember(attachment) { mutableStateOf<Long?>(null) }
    var position by remember(source) { mutableStateOf(0L) }
    LaunchedEffect(attachment) {
        duration = attachment?.let { file ->
            withContext(Dispatchers.IO) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.absolutePath)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()?.takeIf { it > 0 }
                } catch (_: Exception) { null }
                finally { runCatching { retriever.release() } }
            }
        }
    }
    LaunchedEffect(player, playing) {
        val active = player ?: return@LaunchedEffect
        if (!playing) return@LaunchedEffect
        while (player === active && playing) {
            position = active.currentPosition.coerceAtLeast(0L)
            active.duration.takeIf { it > 0 }?.let { duration = it }
            delay(250)
        }
    }
    fun stop() {
        player?.release()
        player = null
        playing = false
        position = 0L
    }
    DisposableEffect(source, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) stop()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); stop() }
    }
    LaunchedEffect(source, visible, reviewing) {
        if (!visible || reviewing) {
            stop()
            if (!visible && !reviewing) {
                attachment = null
                selected = null
            }
        } else {
            loading = true
            attachment = VoiceStoryStore.find(context, source)
            loading = false
        }
    }
    val pickerHost = LocalRayaDocumentPicker.current
    RayaPickerResultEffect("voice-story") { selected = it.uri }
    LaunchedEffect(selected, visible, reviewing) {
        val chosen = selected ?: return@LaunchedEffect
        if (reviewing || !visible) return@LaunchedEffect
        busy = true
        status = null
        try {
            val result = VoiceStoryStore.attach(context, source, chosen, ::authorized)
            status = when (result) {
                VoiceImportResult.Saved -> null
                VoiceImportResult.TooLarge -> t("Audio must fit within 10 MB and local story storage (100 MB).", "Audio maksimal 10 MB dan total penyimpanan cerita 100 MB.")
                VoiceImportResult.InvalidAudio -> t("Choose an audio-only file up to 10 minutes.", "Pilih berkas audio saja, maksimal 10 menit.")
                VoiceImportResult.Unavailable -> t("Couldn't attach the audio.", "Audio tidak dapat dilampirkan.")
                VoiceImportResult.AlreadyAttached -> t("Remove the existing attachment first.", "Lepas lampiran yang ada terlebih dahulu.")
            }
            attachment = VoiceStoryStore.find(context, source)
            selected = null
        } finally {
            busy = false
        }
    }
    if (!visible || reviewing) return
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
      Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RayaIcon(R.drawable.ic_raya_player_volume, null, Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(t("Voice story", "Cerita suara"), style = MaterialTheme.typography.titleSmall)
                Text(
                    if (attachment == null) t("Add a local audio memory", "Tambahkan kenangan suara lokal")
                    else t("Only on this device", "Hanya di perangkat ini"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            duration?.takeIf { attachment != null }?.let {
                Text(formatDuration(it), style = MaterialTheme.typography.labelMedium)
            }
        }
        if (loading) Text(t("Checking attachment…", "Memeriksa lampiran…"), style = MaterialTheme.typography.bodySmall)
        else if (attachment == null) FilledTonalButton(
            onClick = {
                if (authorized()) pickerHost?.launch(
                    "voice-story", RayaDocumentKind.AudioContent,
                    mimeTypes = arrayOf("audio/*"),
                )
            }, enabled = !busy,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            RayaIcon(R.drawable.ic_raya_plus_regular, null, Modifier.size(20.dp),
                tint = androidx.compose.material3.LocalContentColor.current)
            Text(if (busy) t("Attaching…", "Melampirkan…") else t("Attach audio", "Lampirkan audio"),
                Modifier.padding(start = 6.dp))
        }
        else {
            val total = duration
            if (playing && total != null && total > 0) {
                LinearProgressIndicator(
                    progress = { (position.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("${formatDuration(position)} / ${formatDuration(total)}",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = {
                if (!authorized()) return@FilledTonalButton
                val file = attachment ?: return@FilledTonalButton
                if (player != null) { stop(); return@FilledTonalButton }
                try {
                    val active = ExoPlayer.Builder(context).build()
                    active.setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, true)
                    active.setHandleAudioBecomingNoisy(true)
                    player = active
                    active.addListener(object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState == Player.STATE_ENDED && player === active) stop()
                        }
                        override fun onPlayerError(error: PlaybackException) {
                            if (player === active) {
                                stop()
                                status = t("Audio couldn't be played.", "Audio tidak dapat diputar.")
                            }
                        }
                    })
                    active.setMediaItem(androidx.media3.common.MediaItem.fromUri(Uri.fromFile(file)))
                    active.prepare()
                    active.play()
                    playing = true
                } catch (_: Exception) {
                    stop()
                    status = t("Audio couldn't be played.", "Audio tidak dapat diputar.")
                }
            }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                if (!playing) RayaIcon(R.drawable.ic_play_arrow, null, Modifier.size(20.dp).padding(end = 2.dp),
                    tint = androidx.compose.material3.LocalContentColor.current)
                Text(if (playing) t("Stop", "Hentikan") else t("Play audio", "Putar audio"))
            }
            TextButton(onClick = { confirmRemove = true }, enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(t("Remove audio", "Lepas audio"), color = MaterialTheme.colorScheme.error)
            }
            }
        }
        if (attachment != null) Text(t("Not included when sharing the photo.", "Tidak ikut saat foto dibagikan."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        status?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
      }
    }
    if (confirmRemove) RayaAlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text(t("Remove voice story?", "Lepas cerita suara?")) },
        text = { Text(t("Your photo and original audio stay. Only this voice story is removed.",
            "Hanya cerita suara ini dihapus. Foto dan audio asli tetap utuh.")) },
        confirmButton = { TextButton(onClick = {
            confirmRemove = false
            stop()
            if (!authorized()) return@TextButton
            scope.launch {
                busy = true
                try {
                    if (VoiceStoryStore.remove(context, source)) attachment = null
                    else status = t("Couldn't remove audio.", "Audio tidak dapat dilepas.")
                } finally { busy = false }
            }
        }) { Text(t("Remove", "Lepas")) } },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(t("Cancel", "Batal")) } },
    )
}
