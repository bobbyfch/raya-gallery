package com.limaraya.raya.feature.collections

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.GALLERY_INBOX_DAYS
import com.limaraya.raya.data.GALLERY_INBOX_LIMIT
import com.limaraya.raya.data.GalleryInboxKind
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.galleryInboxKind
import com.limaraya.raya.data.galleryInboxRecent
import com.limaraya.raya.data.inboxReviewKey
import com.limaraya.raya.data.trimInboxReviewed
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val REVIEWED = "reviewed-v1"
private const val INBOX_PREFS = "gallery-inbox"

internal fun markInboxItemsReviewed(context: Context, items: List<MediaItem>) {
    val prefs = context.applicationContext.getSharedPreferences(INBOX_PREFS, Context.MODE_PRIVATE)
    val keys = items.map { inboxReviewKey(it.key, it.dateAddedSec, it.sizeBytes) }
    val updated = trimInboxReviewed(prefs.getStringSet(REVIEWED, emptySet()).orEmpty(), keys)
    prefs.edit().putStringSet(REVIEWED, updated).apply()
}
private data class InboxEntry(val item: MediaItem, val kind: GalleryInboxKind) {
    val reviewKey = inboxReviewKey(item.key, item.dateAddedSec, item.sizeBytes)
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GalleryInboxSheet(
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
    onOrganize: (List<MediaItem>) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val preferences = remember(context) { context.getSharedPreferences(INBOX_PREFS, Context.MODE_PRIVATE) }
    val initialReviewed by produceState<Set<String>?>(null, preferences) {
        value = withContext(Dispatchers.IO) { preferences.getStringSet(REVIEWED, emptySet()).orEmpty().toSet() }
    }
    var localReviewed by remember { mutableStateOf<Set<String>?>(null) }
    val reviewed = localReviewed ?: initialReviewed
    val now = remember { System.currentTimeMillis() }
    val candidates by produceState<List<InboxEntry>?>(null, items, reviewed, now) {
        val ready = reviewed ?: return@produceState
        value = withContext(Dispatchers.Default) {
            items.asSequence().filterNot { it.trashed }
                .filter { galleryInboxRecent(it.dateAddedSec, it.dateTakenMs, now) }
                .distinctBy { it.key }
                .mapNotNull { item ->
                    galleryInboxKind(item.isScreenshot, item.relativePath, item.bucketName)?.let { InboxEntry(item, it) }
                }
                .filterNot { it.reviewKey in ready }
                .sortedWith(compareByDescending<InboxEntry> { it.item.dateAddedSec.takeIf { sec -> sec > 0 }
                    ?: (it.item.dateTakenMs / 1000) }.thenBy { it.item.key })
                .take(GALLERY_INBOX_LIMIT).toList()
        }
    }
    var filter by remember { mutableStateOf<GalleryInboxKind?>(null) }
    val shown = remember(candidates, filter, reviewed) {
        candidates.orEmpty().filter { (filter == null || it.kind == filter) && it.reviewKey !in reviewed.orEmpty() }
    }
    val openItems = remember(shown) { shown.map { it.item } }
    var selection by remember { mutableStateOf(setOf<String>()) }
    val selectedItems = remember(shown, selection) { shown.filter { it.reviewKey in selection } }
    fun markReviewed(keys: List<String>) {
        val updated = trimInboxReviewed(reviewed.orEmpty(), keys)
        preferences.edit().putStringSet(REVIEWED, updated).apply()
        localReviewed = updated
        selection = selection - keys.toSet()
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Gallery inbox", "Kotak Masuk"), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    RayaIcon(R.drawable.ic_close, t("Close", "Tutup"), Modifier.size(22.dp))
                }
            }
            Text(t("Past $GALLERY_INBOX_DAYS days · Review without moving or deleting files.",
                "$GALLERY_INBOX_DAYS hari terakhir · Tinjau tanpa memindah atau menghapus file."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (candidates != null && candidates.orEmpty().isNotEmpty()) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf(null) + GalleryInboxKind.entries).forEach { entry ->
                        FilterChip(selected = filter == entry, onClick = { filter = entry; selection = emptySet() },
                            label = { Text(entry?.let(::inboxLabel) ?: t("All", "Semua")) })
                    }
                }
            }
            if (candidates == null) Text(t("Finding recent media…", "Mencari media terbaru…"))
            else if (shown.isEmpty()) Text(t("Nothing to review here.", "Tidak ada yang perlu ditinjau di sini."),
                style = MaterialTheme.typography.bodyMedium)
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 410.dp)) {
                items(shown, key = { it.reviewKey }) { entry ->
                    val selected = entry.reviewKey in selection
                    ListItem(
                        modifier = Modifier.clickable {
                            if (selection.isEmpty()) onOpen(openItems, entry.item)
                            else selection = if (selected) selection - entry.reviewKey else selection + entry.reviewKey
                        },
                        headlineContent = { Text(entry.item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(inboxLabel(entry.kind)) },
                        leadingContent = { MediaThumb(entry.item, Modifier.size(45.dp), contentDescription = null) },
                        trailingContent = {
                            FilterChip(
                                selected = selected,
                                onClick = { selection = if (selected) selection - entry.reviewKey else selection + entry.reviewKey },
                                label = { Text(if (selected) t("Selected", "Dipilih") else t("Select", "Pilih")) },
                            )
                        },
                    )
                }
            }
            if (selectedItems.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { markReviewed(selectedItems.map { it.reviewKey }) }, Modifier.weight(1f)) {
                        Text(t("Mark reviewed", "Tandai selesai"))
                    }
                    Button(onClick = { onOrganize(selectedItems.map { it.item }) }, Modifier.weight(1f)) {
                        Text(t("Add to collection", "Tambah ke koleksi"))
                    }
                }
            }
        }
    }
}

private fun inboxLabel(kind: GalleryInboxKind): String = when (kind) {
    GalleryInboxKind.Screenshot -> t("Screenshots", "Tangkapan layar")
    GalleryInboxKind.Download -> t("Downloads", "Unduhan")
    GalleryInboxKind.Received -> t("Received", "Diterima")
}
