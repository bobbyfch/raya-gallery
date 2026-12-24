package com.limaraya.raya.feature.collections

import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.data.t

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.limaraya.raya.ui.components.RayaFullscreenDialogBars
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.ItemMeta
import com.limaraya.raya.data.SmartAlbum
import com.limaraya.raya.data.evalSmartAlbum
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal enum class SmartAlbumTemplate(val query: String) {
    RecentVideos("video minggu ini"), Screenshots("screenshot"), LargeFiles(">50mb"), RecentlyAdded("added:7d"), RecentlyChanged("changed:7d"), Downloads("source:download");

    val title: String
        get() = when (this) {
            RecentVideos -> t("Last 7 days · Videos", "7 hari terakhir · Video")
            Screenshots -> t("Screenshots", "Tangkapan layar")
            LargeFiles -> t("50 MB or more", "Minimal 50 MB")
            RecentlyAdded -> t("Recently added", "Baru disimpan")
            RecentlyChanged -> t("Recently changed", "Baru diubah")
            Downloads -> t("Downloads", "Unduhan")
        }

    val icon: Int
        get() = when (this) {
            RecentVideos -> R.drawable.ic_movie
            Screenshots -> R.drawable.ic_screenshot_monitor
            LargeFiles -> R.drawable.ic_raya_folder_light
            RecentlyAdded -> R.drawable.ic_photo_album
            RecentlyChanged -> R.drawable.ic_native_edit
            Downloads -> R.drawable.ic_raya_folder_light
        }
}

private fun displaySmartRule(query: String): String =
    SmartAlbumTemplate.entries.firstOrNull { query.equals(it.query, ignoreCase = true) }?.title ?: query

@Composable
private fun SmartAlbumMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSlideshow: (() -> Unit)? = null,
) {
    RayaDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        RayaDropdownMenuItem(
            text = { Text(t("Edit automatic collection", "Edit koleksi otomatis")) },
            leadingIcon = { RayaIcon(R.drawable.ic_raya_dots_three_light, null) },
            onClick = { onDismiss(); onEdit() },
        )
        if (onSlideshow != null) {
            RayaDropdownMenuItem(
                text = { Text(t("Slideshow", "Tayangan foto")) },
                leadingIcon = { RayaIcon(R.drawable.ic_slideshow, null) },
                onClick = { onDismiss(); onSlideshow() },
            )
        }
        RayaDropdownMenuItem(
            text = { Text(t("Delete collection", "Hapus koleksi")) },
            leadingIcon = { RayaIcon(R.drawable.ic_raya_trash_regular, null) },
            onClick = { onDismiss(); onDelete() },
        )
    }
}

@Composable
internal fun SmartAlbumEditor(
    draft: SmartAlbum,
    editing: Boolean,
    allItems: List<MediaItem>,
    itemMeta: Map<String, ItemMeta>,
    onDismiss: () -> Unit,
    onSave: (SmartAlbum) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(draft.name) }
    var query by rememberSaveable { mutableStateOf(draft.query) }
    val rule = query.trim()
    val count by produceState<Int?>(null, rule, allItems, itemMeta) {
        value = null
        if (rule.isNotBlank()) {
            delay(250)
            value = withContext(Dispatchers.Default) { evalSmartAlbum(rule, allItems, itemMeta).size }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing) t("Edit automatic collection", "Edit koleksi otomatis") else t("New automatic collection", "Koleksi otomatis baru")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(100) },
                    label = { Text(t("Name", "Nama")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = query, onValueChange = { query = it.take(250) },
                    label = { Text(t("Search rule", "Filter pencarian")) }, singleLine = true,
                    placeholder = { Text(t("e.g. screenshot or >50mb", "Mis. screenshot atau >50mb")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    count?.let { t("$it matching items", "$it item cocok") }
                        ?: if (rule.isNotBlank()) t("Checking…", "Memeriksa…")
                        else t("Matches update automatically.", "Hasil diperbarui otomatis."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = rule.isNotBlank() && name.isNotBlank(),
                onClick = { onSave(draft.copy(name = name.trim(), query = rule)) },
            ) { Text(t("Save", "Simpan")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) } },
    )
}

@Composable
internal fun SmartAlbumContents(
    smart: SmartAlbum,
    allItems: List<MediaItem>,
    itemMeta: Map<String, ItemMeta>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
    onSlideshow: (List<MediaItem>) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val revision = remember(smart.query, allItems, itemMeta) { Any() }
    val latest by produceState<Pair<Any, List<MediaItem>>?>(null, revision) {
        value = withContext(Dispatchers.Default) { revision to evalSmartAlbum(smart.query, allItems, itemMeta) }
    }
    val output = latest?.takeIf { it.first === revision }?.second
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        RayaFullscreenDialogBars(MaterialTheme.colorScheme.background)
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Back", "Kembali"))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(smart.name, Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(displaySmartRule(smart.query),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Box {
                        IconButton(onClick = { menu = true }) {
                            RayaIcon(R.drawable.ic_raya_dots_three_light, t("Collection options", "Opsi koleksi"))
                        }
                        SmartAlbumMenu(
                            menu, { menu = false }, onEdit, onDelete,
                            onSlideshow = output?.takeIf { it.isNotEmpty() }?.let { items ->
                                { onSlideshow(items) }
                            },
                        )
                    }
                }
                val results = output
                if (results == null) {
                    GalleryLoading(Modifier.weight(1f).fillMaxWidth(), t("Finding album contents", "Memuat isi album"))
                } else if (results.isEmpty()) {
                    EmptyState(
                        title = t("No matches yet", "Belum ada yang cocok"),
                        message = t("Edit the search rule to include more.", "Edit filter untuk menampilkan lebih banyak."),
                        icon = R.drawable.raya_smart_album,
                    )
                } else {
                    val thumbnailPx = with(LocalDensity.current) { 128.dp.roundToPx() }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 104.dp),
                            modifier = Modifier.widthIn(max = 1080.dp).fillMaxSize(),
                            contentPadding = PaddingValues(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(results, key = { it.key }) { item ->
                                MediaThumb(
                                    item = item,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(role = Role.Button) { onOpen(results, item) },
                                    contentDescription = item.name,
                                    cornerRadius = 8,
                                    sizePx = thumbnailPx,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

