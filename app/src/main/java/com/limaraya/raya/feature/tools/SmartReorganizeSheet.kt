package com.limaraya.raya.feature.tools

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.OrganizerMediaKey
import com.limaraya.raya.data.organizerKey
import com.limaraya.raya.data.OrganizeInput
import com.limaraya.raya.data.OrganizeReason
import com.limaraya.raya.data.OrganizeSuggestion
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.collectionFolderKey
import com.limaraya.raya.data.normalizedCollectionName
import com.limaraya.raya.data.suggestOrganization
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import java.time.Instant
import java.time.ZoneId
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
    val revision = remember(libraryItems) { Any() }
    val result by produceState<OrganizeScan?>(null, revision) {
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
    }
    val scan = result?.takeIf { it.revision === revision }
    var chosenId by remember { mutableStateOf<String?>(null) }
    val chosen = scan?.suggestions?.firstOrNull { it.id == chosenId }
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var savedName by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val currentBusy by rememberUpdatedState(busy)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
        confirmValueChange = { target -> target != SheetValue.Hidden || !currentBusy })
    val thumb = with(LocalDensity.current) { 100.dp.roundToPx() }
    BackHandler(enabled = busy) { }
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = sheetState) {
        LazyColumn(
            Modifier.fillMaxWidth().fillMaxHeight(.80f).imePadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(t("Organize suggestions", "Saran rapikan"), style = MaterialTheme.typography.headlineSmall)
                Text(t("Group media without moving or deleting originals.",
                    "Kelompokkan foto dan video tanpa memindahkan atau menghapus file asli."))
            }
            if (chosen == null && savedName.isEmpty()) item {
                OutlinedButton(onClick = { onPhysicalOrganize(emptySet()) }) {
                    Text(t("Choose files or folders", "Pilih file atau folder"))
                }
            }
            if (savedName.isNotEmpty()) {
                item {
                    Text(t("Collection created: $savedName", "Koleksi dibuat: $savedName"))
                    Button(onClick = onDismiss) { Text(t("Done", "Selesai")) }
                }
            } else if (scan == null) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            } else if (chosen != null) {
                item {
                    Text(chosen.suggestionTitle(), style = MaterialTheme.typography.titleLarge)
                    Text(chosen.evidence())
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
                    OutlinedTextField(name, { name = it.take(64); error = false }, enabled = !busy,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        singleLine = true, label = { Text(t("Collection name", "Nama koleksi")) })
                    if (error) Text(t("Could not save. Check the name or try another.", "Gagal menyimpan. Cek atau ganti nama lalu coba lagi."),
                        color = MaterialTheme.colorScheme.error)
                    Button(
                        enabled = !busy && normalizedCollectionName(name) != null,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        onClick = {
                            val title = name.trim()
                            busy = true
                            scope.launch {
                                try {
                                    val media = withContext(Dispatchers.Default) { chosen.keys.mapNotNull(scan.items::get) }
                                    if (store.createWithItems(title, media) == null) error = true
                                    else savedName = title
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    ) { Text(t("Create collection", "Buat koleksi")) }
                    OutlinedButton(enabled = !busy, onClick = {
                        val seed = chosen.keys.mapNotNull { scan.items[it]?.organizerKey() }.toSet()
                        if (seed.isNotEmpty()) onPhysicalOrganize(seed)
                    }) { Text(t("Choose a device folder", "Pilih folder perangkat")) }
                    OutlinedButton(enabled = !busy, onClick = { chosenId = null; error = false }) {
                        Text(t("Back to suggestions", "Kembali ke saran"))
                    }
                }
            } else if (scan.suggestions.isEmpty()) {
                item { Text(t("No matching groups across albums yet.", "Belum ada kelompok yang cocok dari beberapa album.")) }
            } else {
                items(scan.suggestions, key = { it.id }) { suggestion ->
                    val title = suggestion.suggestionTitle()
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { chosenId = suggestion.id; name = title; error = false },
                    ) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Text(suggestion.evidence(), style = MaterialTheme.typography.bodySmall)
                        }
                    }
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
