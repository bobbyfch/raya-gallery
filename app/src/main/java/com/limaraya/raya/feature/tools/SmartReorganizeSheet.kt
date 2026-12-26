package com.limaraya.raya.feature.tools

import com.limaraya.raya.ui.components.ActiveRouteBackHandler as BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.OrganizerMediaKey
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.OrganizeInput
import com.limaraya.raya.data.OrganizeReason
import com.limaraya.raya.data.OrganizeSuggestion
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.collectionFolderKey
import com.limaraya.raya.data.normalizedCollectionName
import com.limaraya.raya.data.suggestOrganization
import com.limaraya.raya.data.t
import com.limaraya.raya.R
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.ui.theme.Bloom
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class OrganizeScan(
    val revision: Any,
    val items: Map<String, MediaItem>,
    val suggestions: List<OrganizeSuggestion>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SmartReorganizeSheet(
    libraryItems: List<MediaItem>,
    onDismiss: () -> Unit,
    onPhysicalOrganize: (Set<OrganizerMediaKey>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context.applicationContext) { RayaCollectionsStore(context.applicationContext) }
    var retryAttempt by remember { mutableStateOf(0) }
    val revision = remember(libraryItems, retryAttempt) { Any() }
    var scanFailed by remember(revision) { mutableStateOf(false) }
    val result by produceState<OrganizeScan?>(null, revision) {
        try {
            value = withContext(Dispatchers.Default) {
                val indexed = libraryItems.asSequence().filterNot(MediaItem::trashed).associateBy(MediaItem::key)
                val zone = ZoneId.systemDefault()
                val inputs = indexed.values.mapNotNull { item ->
                    val album = collectionFolderKey(item) ?: return@mapNotNull null
                    OrganizeInput(item.key, "${album.volume.length}:${album.volume}${album.relativePath}",
                        item.bucketName.ifBlank { album.relativePath.substringAfterLast('/') },
                        item.isScreenshot, item.isVideo,
                        item.dateTakenMs.takeIf { it > 0L }?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toString() },
                    )
                }
                OrganizeScan(revision, indexed, suggestOrganization(inputs))
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            value = null
            scanFailed = true
        }
    }
    val scan = result?.takeIf { it.revision === revision }
    var chosenId by remember(revision) { mutableStateOf<String?>(null) }
    val chosen = scan?.suggestions?.firstOrNull { it.id == chosenId }
    var name by remember { mutableStateOf("") }
    var error by remember(revision) { mutableStateOf(false) }
    var savedName by remember { mutableStateOf("") }
    var savedSuggestion by remember(revision) { mutableStateOf<OrganizeSuggestion?>(null) }
    var busy by remember { mutableStateOf(false) }
    val currentBusy by rememberUpdatedState(busy)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
        confirmValueChange = { target -> target != SheetValue.Hidden || !currentBusy })
    val thumb = with(LocalDensity.current) { 100.dp.roundToPx() }
    BackHandler(enabled = busy) { }
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = sheetState,
        dragHandle = null, sheetGesturesEnabled = !busy, containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight().imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (chosen != null && savedName.isEmpty()) IconButton(enabled = !busy, onClick = { chosenId = null; error = false }) {
                    RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Back to suggestions", "Kembali ke saran"))
                }
                Text(t("Suggested collections", "Saran koleksi"), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge)
                IconButton(enabled = !busy, onClick = onDismiss) {
                    RayaIcon(R.drawable.ic_raya_x_regular, t("Close", "Tutup"))
                }
            }
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f).clipToBounds(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            item {
                Text(t("Groups photos and videos without moving or deleting originals.",
                    "Kelompokkan foto dan video tanpa memindahkan atau menghapus file asli."),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (chosen == null && savedName.isEmpty()) item {
                TextButton(onClick = { onPhysicalOrganize(emptySet()) }) {
                    Text(t("Move or copy files instead", "Pindahkan atau salin file"))
                }
            }
            if (savedName.isNotEmpty()) {
                item {
                    savedSuggestion?.let {
                        OrganizeFlow(it, scan?.items.orEmpty(), thumb, completed = true)
                    }
                    Text(t("Collection created: $savedName", "Koleksi dibuat: $savedName"),
                        style = MaterialTheme.typography.titleMedium)
                }
            } else if (scanFailed) {
                item {
                    Text(t("Couldn't find suggestions. Try again.", "Gagal mencari saran. Coba lagi."),
                        color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { retryAttempt++ }) { Text(t("Retry", "Coba lagi")) }
                }
            } else if (scan == null) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            } else if (chosen != null) {
                item {
                    Text(chosen.suggestionTitle(), style = MaterialTheme.typography.titleLarge)
                    Text(chosen.evidence())
                    OutlinedTextField(name, { name = it.take(64); error = false }, enabled = !busy,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        singleLine = true, label = { Text(t("Collection name", "Nama koleksi")) })
                    if (error) Text(t("Could not save. Check the name or try another.", "Gagal menyimpan. Cek atau ganti nama lalu coba lagi."),
                        color = MaterialTheme.colorScheme.error)
                    OrganizeFlow(chosen, scan.items, thumb, showSourceLabels = true)
                    val previews = chosen.keys.take(6).mapNotNull(scan.items::get)
                    for (row in previews.chunked(3)) Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        row.forEach { item ->
                            MediaThumb(item, Modifier.weight(1f).aspectRatio(1f), sizePx = thumb, animateGif = false)
                        }
                        repeat(3 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                    }
                }
            } else if (scan.suggestions.isEmpty()) {
                item { Text(t("No matching groups across albums yet.", "Belum ada kelompok yang cocok dari beberapa album.")) }
            } else {
                items(scan.suggestions, key = { it.id }) { suggestion ->
                    val title = suggestion.suggestionTitle()
                    Surface(
                        modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        onClick = { chosenId = suggestion.id; name = title; error = false },
                    ) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 9.dp, horizontal = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Text(suggestion.evidence(), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OrganizeFlow(suggestion, scan.items, thumb)
                        }
                    }
                }
            }
            }
            // Persistent action for review/receipt; it no longer hides below
            // the generated preview or behind the keyboard.
            if (savedName.isNotEmpty()) {
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(t("Done", "Selesai")) }
            } else if (scan != null && chosen != null) {
                Button(
                    enabled = !busy && normalizedCollectionName(name) != null,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val title = name.trim()
                        busy = true
                        scope.launch {
                            try {
                                val media = withContext(Dispatchers.Default) { chosen.keys.mapNotNull(scan.items::get) }
                                if (store.createWithItems(title, media) == null) error = true
                                else {
                                    savedSuggestion = chosen
                                    savedName = title
                                }
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (_: Exception) {
                                error = true
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { Text(if (busy) t("Creating…", "Membuat…") else t("Create collection", "Buat koleksi")) }
            }
        }
    }
}

@Composable
private fun OrganizeFlow(
    suggestion: OrganizeSuggestion,
    items: Map<String, MediaItem>,
    thumb: Int,
    completed: Boolean = false,
    showSourceLabels: Boolean = false,
) {
    val animation = completed && LocalMotionMode.current == MotionMode.Penuh
    var ready by remember(animation) { mutableStateOf(!animation) }
    LaunchedEffect(animation) { ready = true }
    val progress by animateFloatAsState(
        if (ready) 1f else 0f,
        animationSpec = tween(if (animation) 240 else 0),
        label = "organize-result",
    )
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        suggestion.sources.forEach { source ->
            Column(Modifier.weight(1f)) {
                val image = items[source.coverKey]
                if (image == null) {
                    Surface(Modifier.fillMaxWidth().aspectRatio(1.2f), shape = shape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh) {}
                } else {
                    MediaThumb(image, Modifier.fillMaxWidth().aspectRatio(1.2f).clip(shape),
                        contentDescription = null, sizePx = thumb, animateGif = false, showDurationBadge = false)
                }
                if (showSourceLabels) Text(source.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp))
            }
        }
        Text("→", style = MaterialTheme.typography.titleMedium)
        val resultScale = if (animation) .92f + .08f * progress else 1f
        Surface(
            Modifier.weight(1.1f).heightIn(min = 48.dp).aspectRatio(1.2f)
                .graphicsLayer { scaleX = resultScale; scaleY = resultScale; alpha = .68f + .32f * progress },
            shape = shape,
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RayaIcon(R.drawable.ic_photo_album, null, Modifier.size(18.dp))
                    Text(suggestion.keys.size.toString(), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun OrganizeSuggestion.suggestionTitle(): String = when (reason) {
    OrganizeReason.SameAlbumName -> albumName.orEmpty()
    OrganizeReason.SameCaptureDay -> t("Photos · ${albumName.orEmpty()}", "Foto · ${albumName.orEmpty()}")
    OrganizeReason.Screenshots -> t("Screenshots", "Tangkapan layar")
    OrganizeReason.Videos -> t("Videos", "Video")
}

private fun OrganizeSuggestion.evidence(): String {
    val reasonText = when (reason) {
        OrganizeReason.SameAlbumName -> t("Same album name", "Nama album sama")
        OrganizeReason.SameCaptureDay -> t("Same capture date", "Tanggal pengambilan sama")
        OrganizeReason.Screenshots -> t("Screenshot name or location", "Nama atau lokasi tangkapan layar")
        OrganizeReason.Videos -> t("Video type", "Jenis media video")
    }
    return t("$reasonText · ${keys.size} items in $albumCount albums", "$reasonText · ${keys.size} item dari $albumCount album")
}
