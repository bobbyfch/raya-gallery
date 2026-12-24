package com.limaraya.raya.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.*

private enum class PickerTab { Photos, Screenshots, Albums }

/**
 * Local, ordered multi-photo picker. The caller supplies the live visible
 * library; draft identities are reconciled on every scope change.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RayaPhotoPicker(
    photos: List<MediaItem>,
    existing: List<String>,
    title: String,
    minimum: Int,
    maximum: Int,
    onDismiss: () -> Unit,
    onApply: (List<MediaItem>) -> Unit,
    preferScreenshots: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val byIdentity = remember(photos) { photos.filterNot { it.isVideo || it.trashed }.associateBy { it.photoPickerIdentity() } }
    var draft by rememberSaveable { mutableStateOf(ArrayList(existing)) }
    val selection = remember(draft, byIdentity, maximum) { pickerSelection(draft, byIdentity.keys, maximum) }
    LaunchedEffect(selection) { if (draft != selection) draft = ArrayList(selection) }
    val order = remember(selection) { selection.withIndex().associate { it.value to it.index + 1 } }
    var tab by rememberSaveable { mutableStateOf(if (preferScreenshots) PickerTab.Screenshots else PickerTab.Photos) }
    var albumId by rememberSaveable { mutableStateOf<String?>(null) }
    val browsingAlbums = tab == PickerTab.Albums
    val albums = remember(byIdentity, browsingAlbums) {
        if (!browsingAlbums) emptyList() else byIdentity.values.groupBy { it.photoPickerAlbumIdentity() }.entries.sortedWith(
            Comparator { a, b -> String.CASE_INSENSITIVE_ORDER.compare(a.value.first().bucketName, b.value.first().bucketName) }
        )
    }
    val activeAlbum = if (tab == PickerTab.Albums) albums.firstOrNull { it.key == albumId } else null
    LaunchedEffect(albumId, activeAlbum) { if (albumId != null && activeAlbum == null) albumId = null }
    val displayed = remember(tab, activeAlbum, byIdentity) {
        when (tab) {
            PickerTab.Photos -> byIdentity.values.toList()
            PickerTab.Screenshots -> byIdentity.values.filter { it.isScreenshot }
            PickerTab.Albums -> activeAlbum?.value.orEmpty()
        }
    }
    fun toggle(identity: String) { draft = ArrayList(togglePickerSelection(selection, identity, byIdentity.keys, maximum)) }
    if (LocalMediaScopeReview.current) return
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.92f).padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (activeAlbum != null) IconButton(onClick = { albumId = null }) {
                    RayaIcon(R.drawable.ic_arrow_back, t("Back to albums", "Kembali ke album"))
                }
                Column(Modifier.weight(1f)) {
                    Text(activeAlbum?.value?.firstOrNull()?.bucketName?.ifBlank { t("Album", "Album") } ?: title,
                        Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(t("${selection.size}/$maximum selected · min. $minimum", "${selection.size}/$maximum dipilih · min. $minimum"),
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) { RayaIcon(R.drawable.ic_close, t("Cancel", "Batal")) }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(PickerTab.entries.filter { it != PickerTab.Screenshots || preferScreenshots }, key = { it.name }) { option ->
                    FilterChip(selected = tab == option, onClick = { tab = option; albumId = null }, label = {
                        Text(when (option) {
                            PickerTab.Photos -> t("All photos", "Semua foto")
                            PickerTab.Screenshots -> t("Screenshots", "Screenshot")
                            PickerTab.Albums -> t("Albums", "Album")
                        })
                    })
                }
            }
            if (selection.isNotEmpty()) LazyRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(selection, key = { it }) { identity ->
                    byIdentity[identity]?.let { item ->
                        Box(Modifier.size(54.dp).clip(MaterialTheme.shapes.small).clickable(
                            role = Role.Button, onClickLabel = t("Remove", "Keluarkan"),
                        ) { toggle(identity) }.semantics { contentDescription = item.name }) {
                            MediaThumb(item, Modifier.fillMaxSize(), contentDescription = null, animateGif = false)
                            RayaIcon(R.drawable.ic_close, null, Modifier.align(Alignment.TopEnd).padding(3.dp)
                                .background(colors.surface, CircleShape).padding(2.dp).size(14.dp))
                        }
                    }
                }
            }
            val browsingAlbums = tab == PickerTab.Albums && activeAlbum == null
            if ((browsingAlbums && albums.isEmpty()) || (!browsingAlbums && displayed.isEmpty())) {
                Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    RayaIcon(R.drawable.ic_raya_images_light, null, Modifier.size(40.dp), tint = colors.onSurfaceVariant)
                    Text(if (tab == PickerTab.Screenshots) t("No available screenshots", "Tidak ada screenshot tersedia")
                        else t("No available photos", "Tidak ada foto tersedia"), style = MaterialTheme.typography.titleMedium)
                    if (tab == PickerTab.Screenshots) TextButton(onClick = { tab = PickerTab.Photos }) {
                        Text(t("Browse all photos", "Jelajahi semua foto"))
                    }
                }
            } else key(tab, albumId) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(if (browsingAlbums) 132.dp else 84.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (browsingAlbums) items(albums, key = { it.key }) { album ->
                        val cover = album.value.first()
                        Column(Modifier.clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { albumId = album.key }) {
                            MediaThumb(cover, Modifier.fillMaxWidth().aspectRatio(1f), contentDescription = null, animateGif = false)
                            Text(cover.bucketName.ifBlank { t("Album", "Album") }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge)
                            Text(t("${album.value.size} photos", "${album.value.size} foto"), style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant)
                        }
                    } else items(displayed, key = { it.photoPickerIdentity() }) { item ->
                        val identity = item.photoPickerIdentity()
                        val position = order[identity]
                        val shape = MaterialTheme.shapes.small
                        Box(Modifier.aspectRatio(1f).clip(shape)
                            .selectable(position != null, enabled = position != null || selection.size < maximum, role = Role.Checkbox) { toggle(identity) }
                            .semantics { contentDescription = item.name }) {
                            MediaThumb(item, Modifier.fillMaxSize(), contentDescription = null, animateGif = false)
                            if (position != null) {
                                Box(Modifier.fillMaxSize().border(2.dp, colors.primary, shape))
                                Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp)
                                    .background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                                    Text(position.toString(), color = colors.onPrimary, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(enabled = selection.isNotEmpty(), onClick = { draft = arrayListOf() }) { Text(t("Clear", "Hapus pilihan")) }
                Button(enabled = selection.size in minimum..maximum, modifier = Modifier.weight(1f), onClick = {
                    val chosen = pickerSelection(draft, byIdentity.keys, maximum).mapNotNull(byIdentity::get)
                    if (chosen.size in minimum..maximum) onApply(chosen)
                }) { Text(t(if (selection.size == 1) "Use 1 photo" else "Use ${selection.size} photos", "Gunakan ${selection.size} foto")) }
            }
        }
    }
}
