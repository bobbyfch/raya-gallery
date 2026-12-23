package com.limaraya.raya.feature.viewer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.VoiceStoryStore
import com.limaraya.raya.data.VoiceImportResult
import com.limaraya.raya.data.inVisibleLibrary
import com.limaraya.raya.data.t
import com.limaraya.raya.data.voiceStorySource
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import java.io.File
import kotlinx.coroutines.launch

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
    fun stop() {
        player?.release()
        player = null
        playing = false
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
    val launchAudio = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selected = uri
    }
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
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(t("Voice story", "Cerita suara"), style = MaterialTheme.typography.titleSmall)
        Text(t("Audio stays on this device, separate from the photo and sharing.", "Audio tersimpan di perangkat ini, terpisah dari foto dan hasil berbagi."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (loading) Text(t("Checking attachment…", "Memeriksa lampiran…"), style = MaterialTheme.typography.bodySmall)
        else if (attachment == null) TextButton(
            onClick = { if (authorized()) launchAudio.launch("audio/*") },
            enabled = !busy,
        ) { Text(if (busy) t("Attaching…", "Melampirkan…") else t("Attach audio", "Lampirkan audio")) }
        else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                if (!authorized()) return@TextButton
                val file = attachment ?: return@TextButton
                if (player != null) { stop(); return@TextButton }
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
            }, enabled = !busy) { Text(if (playing) t("Stop", "Hentikan") else t("Play audio", "Putar audio")) }
            TextButton(onClick = { confirmRemove = true }, enabled = !busy) {
                Text(t("Remove audio", "Lepas audio"), color = MaterialTheme.colorScheme.error)
            }
        }
        status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (confirmRemove) AlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text(t("Remove voice story?", "Lepas cerita suara?")) },
        text = { Text(t("Only Raya's audio attachment will be removed. The photo and original audio file are unchanged.",
            "Hanya lampiran audio Raya yang dihapus. Foto dan berkas audio asli tetap utuh.")) },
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
