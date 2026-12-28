package com.limaraya.raya.feature.cleanup

import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.t

import com.limaraya.raya.ui.components.ActiveRouteBackHandler as BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.SmartInsight
import com.limaraya.raya.data.SmartInsightsCache
import com.limaraya.raya.data.dayLabel
import com.limaraya.raya.data.exactDuplicateGroups
import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.groupSimilarHashes
import com.limaraya.raya.data.reclaimableBytes
import com.limaraya.raya.feature.collections.AutoCollections
import com.limaraya.raya.feature.collections.AutoCollectionsState
import com.limaraya.raya.feature.collections.AutoScanPhase
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.NativeIconAction
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.ui.components.RouteSelectionBar
import com.limaraya.raya.ui.components.rippleClip
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.rememberBrokerConsent
import com.limaraya.raya.ui.components.launchJournaled
import com.limaraya.raya.ui.components.clearJournal
import com.limaraya.raya.ui.components.consentBusyText
import com.limaraya.raya.ui.components.consentReceiptText
import com.limaraya.raya.ui.components.trashRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class CleanupTab {
    Duplikat, Mirip, Buram, Tinjau;

    val label: String
        get() = when (this) {
            Duplikat -> t("Duplicates", "Duplikat")
            Mirip -> t("Similar", "Foto mirip")
            Buram -> t("Blurry", "Mungkin buram")
            Tinjau -> t("Review", "Tinjau")
        }
}

/**
 * Bersih-bersih dari indeks smart otomatis yang sama dengan pencarian
 * warna dan album pintar. Tidak ada pemindaian manual terpisah, tidak ada
 * hapus otomatis: pengguna memilih keeper, menandai, meninjau, lalu
 * konfirmasi pindah ke Sampah. Hasil bisa disimpan sebagai koleksi.
 */
@Composable
fun CleanupScreen(
    items: List<MediaItem>,
    onBack: () -> Unit,
    onChanged: () -> Unit,
    allowTrash: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(CleanupTab.Duplikat) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    BackHandler(enabled = selectedKeys.isNotEmpty()) { selectedKeys = emptySet() }
    var reviewedKeys by remember { mutableStateOf<List<String>?>(null) }
    var sentToTrash by remember { mutableStateOf<Set<String>>(emptySet()) }
    var scanMessage by remember { mutableStateOf<String?>(null) }
    var threshold by remember { mutableStateOf(6f) }
    var keeperOverrides by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var saveCollection by remember { mutableStateOf<List<MediaItem>?>(null) }
    var collectionName by remember { mutableStateOf("") }
    var savingCollection by remember { mutableStateOf(false) }

    val progress by AutoCollectionsState.progress.collectAsState()
    val paused by AutoCollectionsState.paused.collectAsState()
    val smartVersion by AutoCollectionsState.smartVersion.collectAsState()
    val scanning = progress?.phase == AutoScanPhase.Smart
    LaunchedEffect(Unit) {
        AutoCollections.isPaused(context)
        AutoCollections.enqueue(context, AutoScanPhase.Smart)
    }
    val insights by produceState<Map<String, SmartInsight>>(emptyMap(), items, smartVersion) {
        value = SmartInsightsCache.snapshot(context, items.filterNot { it.trashed })
    }
    val visible = remember(items) { items.filterNot { it.trashed } }
    val validKeys = remember(visible) { visible.mapTo(mutableSetOf()) { it.key } }
    val exactGroups = remember(visible, insights) { exactDuplicateGroups(visible, insights) }
    val similarGroups by produceState<List<List<MediaItem>>>(emptyList(), visible, insights, threshold) {
        value = withContext(Dispatchers.Default) {
            groupSimilarHashes(
                visible.mapNotNull { item -> insights[item.key]?.dHash?.let { item to it } },
                threshold.toInt(),
            )
        }
    }
    val blurry = remember(visible, insights) {
        visible.filter { !it.isVideo && !it.isScreenshot && insights[it.key]?.possiblyBlurry == true }
            .sortedBy { insights[it.key]?.sharpness ?: Float.MAX_VALUE }
    }
    val indexed = insights.size
    val potential = reclaimableBytes(exactGroups) + reclaimableBytes(similarGroups)

    fun groupId(group: List<MediaItem>): String = group.minOf { it.key }
    fun keeperOf(group: List<MediaItem>, preferLargest: Boolean): MediaItem {
        keeperOverrides[groupId(group)]?.let { override ->
            group.firstOrNull { it.key == override }?.let { return it }
        }
        return if (preferLargest) {
            group.maxWithOrNull(compareBy<MediaItem> { it.sizeBytes }.thenBy { it.sortTimeMs }) ?: group.first()
        } else {
            group.maxWithOrNull(compareBy<MediaItem> { it.sortTimeMs }.thenBy { it.sizeBytes }) ?: group.first()
        }
    }
    fun setKeeper(group: List<MediaItem>, keeper: MediaItem) {
        keeperOverrides = keeperOverrides + (groupId(group) to keeper.key)
        selectedKeys = selectedKeys - keeper.key
    }
    val protectedKeys = remember(exactGroups, similarGroups, keeperOverrides) {
        buildSet {
            exactGroups.forEach { add(keeperOf(it, false).key) }
            similarGroups.forEach { add(keeperOf(it, true).key) }
        }
    }
    val selectedItems = remember(visible, selectedKeys, protectedKeys) {
        visible.filter { it.key in selectedKeys && it.key !in protectedKeys }
    }
    val selectedSize = selectedItems.sumOf { it.sizeBytes }
    LaunchedEffect(validKeys, protectedKeys) {
        selectedKeys = selectedKeys.filterTo(mutableSetOf()) { it in validKeys && it !in protectedKeys }
    }

    lateinit var trashConsent: com.limaraya.raya.ui.components.BrokerConsent
    trashConsent = rememberBrokerConsent("cleanup-trash") { ok, token ->
        val sent = trashConsent.takeDraft<Set<String>>(token) ?: sentToTrash
        trashConsent.clearJournal(context)
        if (ok) {
            selectedKeys = selectedKeys - sent
            val count = I18n.count(sent.size, "item", "items", "item")
            scanMessage = t("$count moved to Trash.", "$count dipindahkan ke Sampah.")
            onChanged()
        } else if (sent.isNotEmpty()) {
            scanMessage = t("Canceled. ", "Dibatalkan. ") + consentReceiptText(0, sent.size, 0, sent.size)
        }
        sentToTrash = emptySet()
    }
    fun launchTrash(batch: List<MediaItem>) {
        scope.launch {
            val launched = trashConsent.launchJournaled(
                context,
                com.limaraya.raya.data.ConsentJournalEntry(
                    "cleanup-trash", 0, batch.size,
                    batch.map {
                        com.limaraya.raya.data.ConsentCheck(
                            it.uri.toString(), com.limaraya.raya.data.ConsentCheckKind.Trashed,
                        )
                    },
                ),
                trashRequest(context, batch, trash = true),
                draftPayload = batch.mapTo(mutableSetOf()) { it.key },
            )
            if (!launched) { sentToTrash = emptySet(); scanMessage = consentBusyText() }
        }
    }
    fun toggle(item: MediaItem) {
        if (item.key in protectedKeys || item.key !in validKeys) return
        selectedKeys = if (item.key in selectedKeys) selectedKeys - item.key else selectedKeys + item.key
    }
    fun selectAllExceptKeepers(groups: List<List<MediaItem>>) {
        val keys = groups.flatMap { group -> group.map { it.key } }.toSet() - protectedKeys
        selectedKeys = if (keys.all { it in selectedKeys }) selectedKeys - keys else selectedKeys + keys
    }
    fun currentTabItems(): List<MediaItem> = when (tab) {
        CleanupTab.Duplikat -> exactGroups.flatten().distinctBy { it.key }
        CleanupTab.Mirip -> similarGroups.flatten().distinctBy { it.key }
        CleanupTab.Buram -> blurry
        CleanupTab.Tinjau -> visible.filter { it.isScreenshot || it.sizeBytes >= 50_000_000L }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NativeIconAction(
                R.drawable.ic_arrow_back, t("Back", "Kembali"),
                onClick = { if (selectedKeys.isNotEmpty()) selectedKeys = emptySet() else onBack() },
            )
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    t("Cleanup", "Bersih-bersih"),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    when {
                        paused -> t("Automatic indexing is paused.", "Indeks otomatis dijeda.")
                        scanning -> {
                            val p = progress
                            if (p != null && p.total > 0) t("Indexing ${p.processed} of ${p.total}…", "Mengindeks ${p.processed} dari ${p.total}…")
                            else t("Indexing…", "Mengindeks…")
                        }
                        potential > 0 -> t(
                            "Up to ${formatSize(potential)} in extra copies.",
                            "Sampai ${formatSize(potential)} salinan ekstra.",
                        )
                        else -> t(
                            "$indexed of ${visible.size} indexed on this device.",
                            "$indexed dari ${visible.size} terindeks di perangkat ini.",
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            if (paused) {
                TextButton(onClick = { AutoCollections.resume(context, AutoScanPhase.Smart) }) {
                    Text(t("Resume", "Lanjutkan"))
                }
            } else if (scanning) {
                NativeIconAction(R.drawable.ic_close, t("Pause indexing", "Jeda indeks"), onClick = {
                    AutoCollections.pause(context); AutoCollections.notifyPaused(context)
                })
            } else {
                NativeIconAction(
                    R.drawable.ic_editor_retry, t("Index again", "Indeks ulang"),
                    onClick = { AutoCollections.enqueue(context, AutoScanPhase.Smart) },
                )
            }
            NativeIconAction(
                R.drawable.ic_photo_album, t("Save results as collection", "Simpan hasil sebagai koleksi"),
                onClick = {
                    val rows = selectedItems.ifEmpty { currentTabItems() }
                    if (rows.isNotEmpty()) {
                        saveCollection = rows
                        collectionName = tab.label
                    } else scanMessage = t("Nothing to save yet.", "Belum ada hasil untuk disimpan.")
                },
            )
        }
        if (scanning) {
            val p = progress
            if (p != null && p.total > 0) {
                LinearProgressIndicator(
                    progress = { (p.processed.toFloat() / p.total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp).selectableGroup()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(50))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CleanupTab.entries.forEach { entry ->
                val active = tab == entry
                val count = when (entry) {
                    CleanupTab.Duplikat -> exactGroups.size
                    CleanupTab.Mirip -> similarGroups.size
                    CleanupTab.Buram -> blurry.size
                    CleanupTab.Tinjau -> 0
                }
                Box(
                    Modifier.heightIn(min = 48.dp)
                        .rippleClip()
                        .background(
                            if (active) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
                            RoundedCornerShape(50),
                        )
                        .selectable(selected = active, role = Role.Tab, onClick = { tab = entry })
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (count > 0) "${entry.label} $count" else entry.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.56f))
        scanMessage?.let { status ->
            Text(
                status, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                CleanupTab.Duplikat -> if (exactGroups.isEmpty()) {
                    EmptyState(
                        title = t("No exact duplicates", "Tidak ada duplikat persis"),
                        message = if (scanning) t("Indexing is still running.", "Indeks masih berjalan.")
                            else t("Identical files will appear here automatically.", "File yang sama persis muncul di sini otomatis."),
                        icon = R.drawable.ic_native_copy,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else GroupList(
                    groups = exactGroups,
                    header = I18n.count(exactGroups.size, "group", "groups", "grup") +
                        " · " + formatSize(reclaimableBytes(exactGroups)),
                    keeperOf = { keeperOf(it, false) },
                    protectedKeys = protectedKeys,
                    selectedKeys = selectedKeys,
                    onToggle = ::toggle,
                    onSetKeeper = ::setKeeper,
                    onSelectAll = { selectAllExceptKeepers(exactGroups) },
                )
                CleanupTab.Mirip -> Column(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Text(
                            t("Match range: ${threshold.toInt()}", "Rentang kemiripan: ${threshold.toInt()}"),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Slider(
                            value = threshold,
                            onValueChange = { threshold = it },
                            valueRange = 0f..16f,
                            steps = 15,
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        if (similarGroups.isEmpty()) EmptyState(
                            title = t("No similar photos found", "Foto mirip tidak ditemukan"),
                            icon = R.drawable.ic_raya_images_light,
                            message = t("Similar shots can be different moments. Review before marking any.", "Foto mirip bisa momen berbeda. Tinjau sebelum menandai."),
                            modifier = Modifier.fillMaxSize(),
                        ) else GroupList(
                            groups = similarGroups,
                            header = I18n.count(similarGroups.size, "group", "groups", "grup") +
                                " · " + formatSize(reclaimableBytes(similarGroups)),
                            keeperOf = { keeperOf(it, true) },
                            protectedKeys = protectedKeys,
                            selectedKeys = selectedKeys,
                            onToggle = ::toggle,
                            onSetKeeper = ::setKeeper,
                            onSelectAll = { selectAllExceptKeepers(similarGroups) },
                        )
                    }
                }
                CleanupTab.Buram -> if (blurry.isEmpty()) {
                    EmptyState(
                        title = t("No blurry photos found", "Tidak ada foto buram"),
                        message = t("Soft or out-of-focus photos will appear here. The check is a hint, not a verdict.", "Foto lembut atau tidak fokus muncul di sini. Ini petunjuk, bukan vonis."),
                        icon = R.drawable.ic_raya_images_light,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else ReviewList(
                    items = blurry,
                    selectedKeys = selectedKeys,
                    protectedKeys = protectedKeys,
                    onToggle = ::toggle,
                    onSelectSection = { section ->
                        val keys = section.map { it.key }.toSet() - protectedKeys
                        selectedKeys = if (keys.all { it in selectedKeys }) selectedKeys - keys else selectedKeys + keys
                    },
                    blurryOnly = true,
                )
                CleanupTab.Tinjau -> ReviewList(
                    items = visible,
                    selectedKeys = selectedKeys,
                    protectedKeys = protectedKeys,
                    onToggle = ::toggle,
                    onSelectSection = { section ->
                        val keys = section.map { it.key }.toSet() - protectedKeys
                        selectedKeys = if (keys.all { it in selectedKeys }) selectedKeys - keys else selectedKeys + keys
                    },
                )
            }
        }
        RouteSelectionBar(
            state = if (selectedItems.isEmpty()) null else SelectionBarState(
                count = selectedItems.size,
                onClose = { selectedKeys = emptySet() },
                subtitle = formatSize(selectedSize),
                actions = listOf(
                    SelectionAction(SelectionActionId.Hapus, R.drawable.ic_check, t("Review", "Tinjau")) {
                        if (allowTrash) {
                            reviewedKeys = cleanupTrashBatch(selectedItems.map { it.key }, selectedKeys, protectedKeys)
                        } else {
                            scanMessage = t(
                                "Turn on Android Trash to clean up without deleting permanently.",
                                "Aktifkan Sampah Android untuk bersih-bersih tanpa hapus permanen.",
                            )
                        }
                    },
                ),
            ),
        )
    }

    saveCollection?.let { rows ->
        RayaAlertDialog(
            onDismissRequest = { if (!savingCollection) saveCollection = null },
            title = { Text(t("Save as collection", "Simpan sebagai koleksi")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(t("${rows.size} items. This is a snapshot; new matches stay separate.", "${rows.size} item. Ini potret saat ini; hasil baru tidak ikut otomatis."))
                    OutlinedTextField(
                        value = collectionName,
                        onValueChange = { if (it.length <= 64) collectionName = it },
                        label = { Text(t("Name", "Nama")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !savingCollection && collectionName.isNotBlank(),
                    onClick = {
                        savingCollection = true
                        scope.launch {
                            val id = runCatching {
                                RayaCollectionsStore(context.applicationContext)
                                    .createWithItems(collectionName.trim(), rows)
                            }.getOrNull()
                            savingCollection = false
                            if (id != null) {
                                saveCollection = null
                                scanMessage = t("Collection saved.", "Koleksi tersimpan.")
                            } else {
                                scanMessage = t("Could not save. The name may already exist.", "Tidak tersimpan. Nama mungkin sudah ada.")
                            }
                        }
                    },
                ) { Text(t("Save", "Simpan")) }
            },
            dismissButton = {
                TextButton(enabled = !savingCollection, onClick = { saveCollection = null }) {
                    Text(t("Cancel", "Batal"))
                }
            },
        )
    }

    reviewedKeys?.let { snapshot ->
        val byKey = remember(selectedItems) { selectedItems.associateBy { it.key } }
        val reviewed = remember(snapshot, byKey) { snapshot.mapNotNull(byKey::get) }
        RayaAlertDialog(
            onDismissRequest = { reviewedKeys = null },
            title = { Text(t("Review items for Trash", "Tinjau item untuk Sampah")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        I18n.count(reviewed.size, "item", "items", "item") + " · " +
                            formatSize(reviewed.sumOf { it.sizeBytes }),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        t("You can restore these items from Trash. Moving them does not free space yet.",
                            "Item bisa dipulihkan dari Sampah. Ruang belum langsung bebas."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (reviewed.isNotEmpty()) {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 206.dp)) {
                            items(reviewed, key = { it.key }) { item ->
                                Text(item.name, Modifier.padding(vertical = 5.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = allowTrash && reviewed.isNotEmpty() && sentToTrash.isEmpty(),
                    onClick = {
                        if (reviewed.isNotEmpty()) {
                            sentToTrash = reviewed.mapTo(mutableSetOf()) { it.key }
                            launchTrash(reviewed)
                        }
                        reviewedKeys = null
                    },
                ) { Text(t("Move to Trash", "Pindah ke Sampah"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { reviewedKeys = null }) { Text(t("Cancel", "Batal")) } },
        )
    }
}

internal fun cleanupTrashBatch(
    orderedKeys: List<String>,
    marked: Set<String>,
    protected: Set<String>,
    maxSize: Int = 2_000,
): List<String> = orderedKeys.asSequence().distinct()
    .filter { it in marked && it !in protected }.take(maxSize.coerceIn(0, 2_000)).toList()

@Composable
private fun ScanIntro(
    title: String,
    message: String,
    icon: Int,
    buttonLabel: String,
    enabled: Boolean,
    showButton: Boolean,
    onScan: () -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        val scroll = if (constraints.hasBoundedHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier
        Column(
            Modifier.widthIn(max = 360.dp).then(scroll),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RayaIcon(icon, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                message,
                modifier = Modifier.widthIn(max = 320.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (showButton) {
                Spacer(Modifier.height(4.dp))
                Button(onClick = onScan, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                    RayaIcon(R.drawable.ic_search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(buttonLabel)
                }
            }
        }
    }
}

@Composable
private fun GroupList(
    groups: List<List<MediaItem>>,
    header: String,
    keeperOf: (List<MediaItem>) -> MediaItem,
    protectedKeys: Set<String>,
    selectedKeys: Set<String>,
    onToggle: (MediaItem) -> Unit,
    onSetKeeper: (List<MediaItem>, MediaItem) -> Unit,
    onSelectAll: () -> Unit,
) {
    val candidates = remember(groups, protectedKeys) {
        groups.asSequence().flatten().map { it.key }.filterNot { it in protectedKeys }.toSet()
    }
    val allMarked = candidates.isNotEmpty() && candidates.all { it in selectedKeys }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        item(key = "summary") {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    header, Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                )
                if (candidates.isNotEmpty()) {
                    NativeIconAction(
                        if (allMarked) R.drawable.ic_close else R.drawable.ic_done_all,
                        if (allMarked) t("Unmark copies", "Batal tandai salinan")
                        else t("Mark eligible items for review", "Tandai item untuk ditinjau"),
                        onClick = onSelectAll,
                    )
                }
            }
        }
        groups.forEachIndexed { index, group ->
            val id = group.minOf { it.key }
            val keeper = keeperOf(group)
            item(key = "group-$id") {
                Text(
                    t("Group ${index + 1}", "Grup ${index + 1}") + " · " +
                        I18n.count(group.size, "item", "items", "item"),
                    Modifier.padding(start = 4.dp, top = 10.dp, bottom = 3.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            items(group, key = { item -> "row-$id-${item.key}" }) { item ->
                CleanupMediaRow(
                    item = item,
                    isKept = item.key in protectedKeys,
                    isMarked = item.key in selectedKeys && item.key !in protectedKeys,
                    onToggle = { onToggle(item) },
                    onMakeKeeper = if (item.key == keeper.key) null else ({ onSetKeeper(group, item) }),
                )
            }
        }
    }
}

@Composable
private fun CleanupMediaRow(
    item: MediaItem,
    isKept: Boolean,
    isMarked: Boolean,
    onToggle: () -> Unit,
    onMakeKeeper: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(8.dp)
    val state = when {
        isKept -> t("Kept", "Disimpan")
        isMarked -> t("Marked for Trash", "Ditandai untuk Sampah")
        else -> t("Not marked", "Belum ditandai")
    }
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(
                when {
                    isMarked -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.27f)
                    else -> androidx.compose.ui.graphics.Color.Transparent
                },
            )
            .then(if (isKept) Modifier else Modifier.toggleable(isMarked, role = Role.Checkbox) { onToggle() })
            .semantics { stateDescription = state }
            .heightIn(min = 64.dp)
            .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MediaThumb(
            item, Modifier.size(54.dp).clip(RoundedCornerShape(8.dp)),
            contentDescription = null, cornerRadius = 8, animateGif = false,
        )
        Column(Modifier.weight(1f).padding(start = 9.dp, end = 4.dp)) {
            Text(
                item.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            Text(
                buildString {
                    append(formatSize(item.sizeBytes))
                    if (item.isVideo && item.durationMs > 0) append(" · ${formatDuration(item.durationMs)}")
                    append(" · ${dayLabel(item.sortTimeMs)}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (isKept || isMarked) {
                Text(
                    state,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isKept) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
        }
        if (onMakeKeeper != null) {
            NativeIconAction(
                R.drawable.ic_verified_user, t("Keep this item", "Simpan item ini"),
                onClick = onMakeKeeper,
            )
        }
        if (!isKept) Checkbox(checked = isMarked, onCheckedChange = null)
    }
}

private data class ReviewSection(
    // Kunci stabil antar bahasa, terpisah dari judul tampil.
    val id: String,
    val title: String,
    val subtitle: String,
    val items: List<MediaItem>,
)

@Composable
private fun ReviewList(
    items: List<MediaItem>,
    selectedKeys: Set<String>,
    protectedKeys: Set<String>,
    onToggle: (MediaItem) -> Unit,
    onSelectSection: (List<MediaItem>) -> Unit,
    blurryOnly: Boolean = false,
) {
    // Judul seksi dibangun dengan t(); kunci bahasa supaya ikut berganti.
    val sections = remember(items, I18n.language, blurryOnly) {
        val cutoff = System.currentTimeMillis() - 90L * 24 * 60 * 60 * 1000
        if (blurryOnly) listOf(
            ReviewSection(
                id = "blurry",
                title = t("Possibly blurry", "Mungkin buram"),
                subtitle = t("Softest first. Review before marking.", "Paling lembut dulu. Tinjau sebelum menandai."),
                items = items,
            ),
        ) else listOf(
            ReviewSection(
                id = "old-screenshots",
                title = t("Old screenshots", "Screenshot lama"),
                subtitle = t(
                    "Screenshots older than 90 days",
                    "Screenshot lebih dari 90 hari",
                ),
                items = items
                    .filter { it.isScreenshot && it.sortTimeMs < cutoff }
                    .sortedBy { it.sortTimeMs },
            ),
            ReviewSection(
                id = "largest-files",
                title = t("Largest files", "Berkas terbesar"),
                subtitle = t("50 biggest files", "50 berkas paling besar"),
                items = items.sortedByDescending { it.sizeBytes }.take(50),
            ),
            ReviewSection(
                id = "longest-videos",
                title = t("Longest videos", "Video terpanjang"),
                subtitle = t(
                    "50 videos with the longest duration",
                    "50 video dengan durasi paling panjang",
                ),
                items = items.filter { it.isVideo && it.durationMs > 0 }
                    .sortedByDescending { it.durationMs }
                    .take(50),
            ),
        )
    }

    if (sections.all { it.items.isEmpty() }) {
        EmptyState(
            title = t("Nothing to review", "Tidak ada yang perlu ditinjau"),
            message = t(
                "No old screenshots, large files, or long videos " +
                    "in this gallery.",
                "Tidak ada screenshot lama, berkas besar, atau video " +
                    "panjang di galeri ini.",
            ),
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = 24.dp,
        ),
    ) {
        sections.forEach { section ->
            val title = section.title
            val subtitle = section.subtitle
            val sectionItems = section.items
            if (sectionItems.isEmpty()) return@forEach
            item(key = "header-${section.id}") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "$subtitle · " + I18n.count(
                                sectionItems.size,
                                "item",
                                "items",
                                "item",
                            ) + " · " +
                                formatSize(sectionItems.sumOf { it.sizeBytes }),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val candidates = sectionItems.filterNot { it.key in protectedKeys }
                    val allMarked = candidates.isNotEmpty() && candidates.all { it.key in selectedKeys }
                    if (candidates.isNotEmpty()) {
                        NativeIconAction(
                            if (allMarked) R.drawable.ic_close else R.drawable.ic_done_all,
                            if (allMarked) t("Unmark section", "Batal tandai bagian ini")
                            else t("Mark section for review", "Tandai bagian untuk ditinjau"),
                            onClick = { onSelectSection(candidates) },
                        )
                    }
                }
            }
            items(sectionItems, key = { "${section.id}-${it.key}" }) { item ->
                CleanupMediaRow(
                    item = item,
                    isKept = item.key in protectedKeys,
                    isMarked = item.key in selectedKeys && item.key !in protectedKeys,
                    onToggle = { onToggle(item) },
                )
            }
        }
    }
}
