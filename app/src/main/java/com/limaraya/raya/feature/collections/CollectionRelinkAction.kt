package com.limaraya.raya.feature.collections

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.limaraya.raya.data.CollectionFolderKey
import com.limaraya.raya.data.CollectionFolderVisibility
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaCollection
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.collectionFolderKey
import com.limaraya.raya.data.missingCollectionFolders
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaChoiceChip
import com.limaraya.raya.ui.components.rayaDisplayPath
import com.limaraya.raya.ui.components.rayaStorageLabel
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class CollectionRelinkIndex(
    val missing: Map<CollectionFolderKey, CollectionFolderVisibility> = emptyMap(),
    val destinations: List<CollectionFolderKey> = emptyList(),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CollectionRelinkAction(
    collection: RayaCollection,
    library: List<MediaItem>,
    fullLibrary: List<MediaItem> = library,
    loading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (loading || collection.folderKeys.isEmpty()) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val store = remember(context) { RayaCollectionsStore(context) }
    var refresh by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val availability by produceState(CollectionRelinkIndex(), collection.folderKeys, library, fullLibrary, refresh) {
        val volumes = withContext(Dispatchers.IO) {
            runCatching { MediaStore.getExternalVolumeNames(context) }.getOrNull()
        }
        val hasFullAccess = if (Build.VERSION.SDK_INT >= 33) {
            context.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED &&
                context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        } else context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        value = withContext(Dispatchers.Default) {
            val indexed = fullLibrary.asSequence().filterNot { it.trashed }.mapNotNull(::collectionFolderKey).toHashSet()
            val missing = missingCollectionFolders(collection.folderKeys, indexed, volumes, hasFullAccess)
            val candidates = if (missing.isEmpty()) emptyList() else library.asSequence()
                .filterNot { it.trashed }.mapNotNull(::collectionFolderKey).distinct()
                .filter { volumes == null || it.volume in volumes }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.relativePath }).toList()
            CollectionRelinkIndex(missing, candidates)
        }
    }
    if (availability.missing.isEmpty()) return
    var opened by remember(collection.id) { mutableStateOf(false) }
    var source by remember(collection.id) { mutableStateOf<CollectionFolderKey?>(null) }
    var target by remember(collection.id) { mutableStateOf<CollectionFolderKey?>(null) }
    var query by remember(collection.id) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }

    RayaChoiceChip(
        label = t("Relink folder", "Tautkan ulang folder"),
        selected = false,
        onClick = {
            source = availability.missing.keys.singleOrNull()
            target = null
            query = ""
            error = false
            opened = true
        },
        modifier = modifier,
    )
    if (!opened) return
    val pendingSource = source?.takeIf(availability.missing::containsKey)
    val pendingTarget = target?.takeIf { it != pendingSource && it in availability.destinations }
    val currentBusy by rememberUpdatedState(busy)
    val confirmState = remember { { targetState: SheetValue -> targetState != SheetValue.Hidden || !currentBusy } }
    ModalBottomSheet(
        onDismissRequest = { if (!busy) opened = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = confirmState),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(.8f).imePadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(t("Relink a folder", "Tautkan ulang folder"), style = MaterialTheme.typography.titleLarge)
            if (pendingSource == null) {
                Text(t("Choose the folder to replace.", "Pilih folder yang ingin diganti."))
                LazyColumn(Modifier.weight(1f)) {
                    items(availability.missing.entries.toList(), key = { it.key.rowKey() }) { (folder, status) ->
                        ListItem(
                            modifier = Modifier.selectable(selected = false, role = Role.RadioButton) {
                                source = folder; target = null; query = ""; error = false
                            },
                            headlineContent = { Text(rayaDisplayPath(folder.relativePath), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text("${rayaStorageLabel(folder.volume)} · ${status.hint()}") },
                            trailingContent = { RadioButton(false, onClick = null) },
                        )
                    }
                }
            } else {
                val reason = availability.missing.getValue(pendingSource)
                Text("${rayaDisplayPath(pendingSource.relativePath)} · ${rayaStorageLabel(pendingSource.volume)}",
                    style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(reason.hint(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (availability.missing.size > 1) androidx.compose.material3.TextButton(onClick = {
                    source = null; target = null; query = ""; error = false
                }, enabled = !busy) { Text(t("Choose another source", "Ganti folder asal")) }
                OutlinedTextField(query, { query = it }, label = { Text(t("Find replacement", "Cari folder pengganti")) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(), enabled = !busy)
                val destinations = remember(availability.destinations, pendingSource, query) {
                    val needle = query.trim()
                    availability.destinations.filter {
                        it != pendingSource && (it.relativePath.contains(needle, true) || it.volume.contains(needle, true))
                    }
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 2.dp)) {
                    if (destinations.isEmpty()) item { Text(t("No accessible folder found.", "Tidak ada folder yang bisa diakses.")) }
                    items(destinations, key = { it.rowKey() }) { folder ->
                        val selected = folder == pendingTarget
                        ListItem(
                            modifier = Modifier.selectable(selected, enabled = !busy, role = Role.RadioButton) {
                                target = folder; error = false
                            },
                            headlineContent = { Text(rayaDisplayPath(folder.relativePath), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(rayaStorageLabel(folder.volume)) },
                            trailingContent = { RadioButton(selected, onClick = null) },
                        )
                    }
                }
                if (pendingTarget != null) Text(
                    t("Follow ${rayaDisplayPath(pendingTarget.relativePath)} instead. Files stay where they are.",
                        "Koleksi akan mengikuti ${rayaDisplayPath(pendingTarget.relativePath)}. Lokasi file tidak berubah."),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (error) Text(t("Link was not changed. Refresh and try again.", "Tautan belum berubah. Muat ulang lalu coba lagi."),
                    color = MaterialTheme.colorScheme.error)
                Button(
                    onClick = {
                        val replacement = pendingTarget ?: return@Button
                        busy = true
                        scope.launch {
                            val changed = try {
                                store.relinkFolder(collection.id, pendingSource, replacement)
                            } finally {
                                busy = false
                            }
                            if (changed) opened = false else error = true
                        }
                    },
                    enabled = pendingTarget != null && !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(t("Confirm relink", "Tautkan ulang")) }
            }
        }
    }
}

private fun CollectionFolderKey.rowKey(): String = "$volume:$relativePath"

private fun CollectionFolderVisibility.hint(): String = when (this) {
    CollectionFolderVisibility.StorageUnavailable ->
        t("Storage isn’t mounted. Reconnect it to restore the existing link.", "Penyimpanan tidak terpasang. Sambungkan kembali agar tautan lama aktif.")
    CollectionFolderVisibility.AccessLimited ->
        t("Media access is limited. The folder may still exist.", "Akses media terbatas. Folder mungkin masih ada.")
    CollectionFolderVisibility.NotInLibrary ->
        t("Not in the media library. It may be empty, moved, or not indexed.", "Tidak terlihat di galeri. Folder bisa kosong, pindah, atau belum terindeks.")
}
