package com.limaraya.raya.feature.shortcuts

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.*
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaChoiceChip
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.theme.Bloom

private enum class StudioTab { Photos, Albums, Collections, Favorites }
private data class StudioGroup(val id: String, val name: String, val photos: List<MediaItem>)

/** Ordered, deduplicated snapshots from every explicitly selected group and still. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StudioPhotoPicker(photos: List<MediaItem>, collections: List<RayaCollection>, favorites: Set<String>,
                               existing: List<String>, onDismiss: () -> Unit, onApply: (List<MediaItem>) -> Unit) {
    val byId = remember(photos) { photos.associateBy { it.photoPickerIdentity() } }
    var draft by remember { mutableStateOf(pickerSelection(existing, byId.keys, WIDGET_STUDIO_MAX_PHOTOS)) }
    val selected = pickerSelection(draft, byId.keys, WIDGET_STUDIO_MAX_PHOTOS)
    val order = remember(selected) { selected.withIndex().associate { it.value to it.index + 1 } }
    val colors = MaterialTheme.colorScheme
    var tab by remember { mutableStateOf(StudioTab.Photos) }
    var opened by remember { mutableStateOf<String?>(null) }
    val albums = remember(photos) {
        photos.groupBy { it.photoPickerAlbumIdentity() }.map { (id, list) -> StudioGroup(id, list.first().bucketName, list) }
    }
    val groups = remember(photos, collections) {
        collections.mapNotNull { collection ->
            val list = resolveCollectionItems(collection, photos)
            StudioGroup(collection.id, collection.name, list).takeIf { list.isNotEmpty() }
        }
    }
    val tabs = when (tab) {
        StudioTab.Albums -> albums
        StudioTab.Collections -> groups
        else -> emptyList()
    }
    val group = tabs.firstOrNull { it.id == opened }
    val browseGroups = (tab == StudioTab.Albums || tab == StudioTab.Collections) && group == null
    val displayed = when (tab) {
        StudioTab.Photos -> photos
        StudioTab.Favorites -> photos.filter { it.key in favorites }
        else -> group?.photos.orEmpty()
    }
    val state = rememberLazyGridState()
    LaunchedEffect(tab, opened) { if (state.layoutInfo.totalItemsCount > 0) state.scrollToItem(0) }
    fun addGroup(members: List<MediaItem>) {
        draft = widgetGroupSelection(selected, members.map { it.photoPickerIdentity() }, byId.keys)
    }
    fun toggle(id: String) { draft = togglePickerSelection(selected, id, byId.keys, WIDGET_STUDIO_MAX_PHOTOS) }
    fun dragAdd(id: String) {
        if (id in byId) draft = widgetGroupSelection(draft, listOf(id), byId.keys)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.93f).padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (group != null) IconButton(onClick = { opened = null }) { RayaIcon(R.drawable.ic_arrow_back, t("Back", "Kembali")) }
                Column(Modifier.weight(1f)) {
                    Text(group?.name ?: t("Choose photos", "Pilih foto"), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLarge)
                    Text(t("${selected.size}/$WIDGET_STUDIO_MAX_PHOTOS selected", "${selected.size}/$WIDGET_STUDIO_MAX_PHOTOS dipilih"),
                        style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) { RayaIcon(R.drawable.ic_close, t("Close", "Tutup")) }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                items(StudioTab.entries) { option ->
                    RayaChoiceChip(
                        label = when (option) {
                            StudioTab.Photos -> t("Photos", "Foto")
                            StudioTab.Albums -> t("Albums", "Album")
                            StudioTab.Collections -> t("Collections", "Koleksi")
                            StudioTab.Favorites -> t("Favorites", "Favorit")
                        },
                        selected = tab == option,
                        onClick = { tab = option; opened = null },
                    )
                }
            }
            if (selected.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                items(selected, key = { it }) { id ->
                    byId[id]?.let { item ->
                        Box(Modifier.size(54.dp).clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { toggle(id) }) {
                            MediaThumb(item, Modifier.fillMaxSize(), contentDescription = null, animateGif = false)
                            RayaIcon(R.drawable.ic_close, t("Remove", "Keluarkan"), Modifier.align(Alignment.TopEnd)
                                .padding(3.dp).background(colors.surface, CircleShape).padding(2.dp).size(16.dp))
                        }
                    }
                }
            }
            if (group != null || tab == StudioTab.Favorites) TextButton(enabled = selected.size < WIDGET_STUDIO_MAX_PHOTOS,
                onClick = { addGroup(displayed) }) { Text(t("Add available photos", "Tambah foto yang muat")) }
            if ((browseGroups && tabs.isEmpty()) || (!browseGroups && displayed.isEmpty())) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(t("No photos here", "Belum ada foto"), color = colors.onSurfaceVariant)
                }
            } else key(tab, opened) {
                val dragModifier = if (browseGroups) Modifier else Modifier.pointerInput(displayed) {
                    var point = Offset.Zero
                    fun hit(offset: Offset) {
                        val item = state.layoutInfo.visibleItemsInfo.firstOrNull {
                            offset.x >= it.offset.x && offset.x < it.offset.x + it.size.width &&
                                offset.y + state.layoutInfo.viewportStartOffset >= it.offset.y &&
                                offset.y + state.layoutInfo.viewportStartOffset < it.offset.y + it.size.height
                        }
                        (item?.key as? String)?.let(::dragAdd)
                    }
                    detectDragGesturesAfterLongPress(onDragStart = { point = it; hit(point) },
                        onDrag = { change, amount -> change.consume(); point += amount; hit(point) })
                }
                LazyVerticalGrid(columns = GridCells.Adaptive(if (browseGroups) 142.dp else 85.dp),
                    state = state, modifier = Modifier.weight(1f).then(dragModifier),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (browseGroups) items(tabs, key = { it.id }) { g ->
                        Column(Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button) { opened = g.id }) {
                            MediaThumb(g.photos.first(), Modifier.fillMaxWidth().aspectRatio(1f), null, animateGif = false)
                            Text(g.name.ifBlank { t("Album", "Album") }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleSmall)
                            Text(t("${g.photos.size} photos", "${g.photos.size} foto"), style = MaterialTheme.typography.labelSmall)
                            TextButton(enabled = selected.size < WIDGET_STUDIO_MAX_PHOTOS, onClick = { addGroup(g.photos) }) {
                                Text(t("Add ${minOf(WIDGET_STUDIO_MAX_PHOTOS - selected.size, g.photos.count { it.photoPickerIdentity() !in order })}",
                                    "Tambah ${minOf(WIDGET_STUDIO_MAX_PHOTOS - selected.size, g.photos.count { it.photoPickerIdentity() !in order })}"))
                            }
                        }
                    } else items(displayed, key = { it.photoPickerIdentity() }) { item ->
                        val id = item.photoPickerIdentity()
                        val position = order[id]
                        Box(Modifier.aspectRatio(1f).clip(MaterialTheme.shapes.small)
                            .selectable(position != null, role = Role.Checkbox, enabled = position != null || selected.size < WIDGET_STUDIO_MAX_PHOTOS) {
                                toggle(id)
                            }.semantics { contentDescription = item.name }) {
                            MediaThumb(item, Modifier.fillMaxSize(), null, animateGif = false)
                            if (position != null) {
                                Box(Modifier.fillMaxSize().border(2.dp, colors.primary, MaterialTheme.shapes.small))
                                Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(25.dp).background(colors.primary, CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    Text(position.toString(), color = colors.onPrimary, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { draft = emptyList() }, enabled = selected.isNotEmpty()) { Text(t("Clear", "Hapus pilihan")) }
                Button(onClick = { onApply(selected.mapNotNull(byId::get)) }, enabled = selected.isNotEmpty(), modifier = Modifier.weight(1f)) {
                    Text(t("Use ${selected.size} photos", "Pakai ${selected.size} foto"))
                }
            }
        }
    }
}
