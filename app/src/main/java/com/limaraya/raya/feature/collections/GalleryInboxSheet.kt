package com.limaraya.raya.feature.collections

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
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
import com.limaraya.raya.data.InboxReviewDelta
import com.limaraya.raya.data.applyInboxReview
import com.limaraya.raya.data.undoInboxReview
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.SourcePresentationSnapshot
import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val REVIEWED = "reviewed-v1"
private const val INBOX_PREFS = "gallery-inbox"
private val reviewLock = Any()

internal fun markInboxItemsReviewed(context: Context, items: List<MediaItem>) {
    val prefs = context.applicationContext.getSharedPreferences(INBOX_PREFS, Context.MODE_PRIVATE)
    val keys = items.map { inboxReviewKey(it.key, it.dateAddedSec, it.sizeBytes) }
    synchronized(reviewLock) {
        val updated = trimInboxReviewed(prefs.getStringSet(REVIEWED, emptySet()).orEmpty(), keys)
        prefs.edit().putStringSet(REVIEWED, updated).apply()
    }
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
    val revision = remember(items, reviewed, now) { Any() }
    val candidateSnapshot by produceState<SourcePresentationSnapshot<List<MediaItem>, List<InboxEntry>>?>(null, revision) {
        val ready = reviewed ?: return@produceState
        value = withContext(Dispatchers.Default) {
            val rows = items.asSequence().filterNot { it.trashed }
                .filter { galleryInboxRecent(it.dateAddedSec, it.dateTakenMs, now) }
                .distinctBy { it.key }
                .mapNotNull { item ->
                    galleryInboxKind(item.isScreenshot, item.relativePath, item.bucketName)?.let { InboxEntry(item, it) }
                }
                .filterNot { it.reviewKey in ready }
                .sortedWith(compareByDescending<InboxEntry> { it.item.dateAddedSec.takeIf { sec -> sec > 0 }
                    ?: (it.item.dateTakenMs / 1000) }.thenBy { it.item.key })
                .take(GALLERY_INBOX_LIMIT).toList()
            SourcePresentationSnapshot(items, revision, rows)
        }
    }
    val candidates = candidateSnapshot?.visibleFor(items)
    var filter by remember { mutableStateOf<GalleryInboxKind?>(null) }
    val shown = remember(candidates, filter, reviewed) {
        candidates.orEmpty().filter { (filter == null || it.kind == filter) && it.reviewKey !in reviewed.orEmpty() }
    }
    val openItems = remember(shown) { shown.map { it.item } }
    var selection by remember { mutableStateOf(setOf<String>()) }
    val selectedItems = remember(shown, selection) { shown.filter { it.reviewKey in selection } }
    var lastReview by remember { mutableStateOf<InboxReviewDelta?>(null) }
    var undoCounts by remember { mutableStateOf(mapOf<String, Int>()) }
    fun markReviewed(keys: List<String>) {
        val relevant = keys.intersect(shown.mapTo(HashSet()) { it.reviewKey })
        if (relevant.isEmpty()) return
        synchronized(reviewLock) {
            val previous = preferences.getStringSet(REVIEWED, emptySet()).orEmpty().toSet()
            val delta = applyInboxReview(previous, relevant)
            lastReview = delta.takeIf { it.added.isNotEmpty() }
            preferences.edit().putStringSet(REVIEWED, delta.updated).apply()
            localReviewed = delta.updated
        }
        selection = selection - relevant
    }
    fun undoLastReview() {
        val delta = lastReview ?: return
        val keys = delta.added
        synchronized(reviewLock) {
            val updated = undoInboxReview(preferences.getStringSet(REVIEWED, emptySet()).orEmpty().toSet(), delta)
            preferences.edit().putStringSet(REVIEWED, updated).apply()
            localReviewed = updated
        }
        undoCounts = undoCounts.toMutableMap().apply {
            keys.forEach { put(it, (get(it) ?: 0) + 1) }
        }
        lastReview = null
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Quick review", "Tinjau cepat"), Modifier.weight(1f).semantics { heading() },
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
            if (lastReview != null) Row(Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically) {
                Text(t("${lastReview?.added?.size ?: 0} marked reviewed", "${lastReview?.added?.size ?: 0} ditinjau"), Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = ::undoLastReview) { Text(t("Undo", "Urungkan")) }
            }
            if (candidates == null) GalleryLoading(Modifier.fillMaxWidth().heightIn(min = 96.dp), t("Finding media", "Mencari media"))
            else if (shown.isEmpty()) Text(t("All caught up", "Sudah selesai ditinjau"),
                style = MaterialTheme.typography.titleMedium)
            else Text(t("${shown.size} to review · Swipe to mark done", "${shown.size} perlu ditinjau · Geser untuk tandai selesai"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 410.dp)) {
                items(shown, key = { it.reviewKey }) { entry ->
                    val selected = entry.reviewKey in selection
                    key(undoCounts[entry.reviewKey] ?: 0) {
                        val swipe = rememberSwipeToDismissBoxState(positionalThreshold = { it * 0.45f })
                        SwipeToDismissBox(
                            state = swipe,
                            enableDismissFromStartToEnd = false,
                            enableDismissFromEndToStart = selection.isEmpty(),
                            onDismiss = { direction ->
                                if (direction == SwipeToDismissBoxValue.EndToStart) markReviewed(listOf(entry.reviewKey))
                            },
                            backgroundContent = {
                                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.secondaryContainer)
                                    .padding(horizontal = Bloom.gutter), contentAlignment = Alignment.CenterEnd) {
                                    RayaIcon(R.drawable.ic_raya_check_regular, null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            },
                        ) {
                            ListItem(
                                modifier = Modifier.clickable(role = Role.Button) {
                                    if (selection.isEmpty()) onOpen(openItems, entry.item)
                                    else selection = if (selected) selection - entry.reviewKey else selection + entry.reviewKey
                                }.semantics { this.selected = entry.reviewKey in selection },
                                headlineContent = { Text(entry.item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(inboxLabel(entry.kind)) },
                                leadingContent = { MediaThumb(entry.item, Modifier.size(52.dp), contentDescription = null) },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { markReviewed(listOf(entry.reviewKey)) }) {
                                            RayaIcon(R.drawable.ic_raya_check_regular, t("Mark reviewed", "Tandai selesai"))
                                        }
                                        Checkbox(checked = selected, onCheckedChange = {
                                            selection = if (it) selection + entry.reviewKey else selection - entry.reviewKey
                                        })
                                    }
                                },
                            )
                        }
                    }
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
