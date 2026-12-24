package com.limaraya.raya.feature.cleanup

import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.t

import android.content.ContentResolver
import android.content.Context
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.photoDifferenceHash
import com.limaraya.raya.data.dayLabel
import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.NativeIconAction
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.ui.components.RouteSelectionBar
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
import java.io.FileInputStream
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class CleanupTab {
    Duplikat,
    Mirip,
    Tinjau,
    ;

    val label: String
        get() = when (this) {
            Duplikat -> t("Duplicates", "Duplikat")
            Mirip -> t("Similar", "Foto mirip")
            Tinjau -> t("Review", "Tinjau")
        }
}

/**
 * Bersih-bersih galeri, semuanya lokal dan atas pilihan eksplisit:
 * - Duplikat persis: ukuran sama → hash sampel (awal+tengah+akhir) →
 *   hash penuh hanya untuk kandidat yang masih sama.
 * - Foto mirip: dHash 64-bit dari thumbnail kecil, jarak Hamming.
 * - Tinjau: screenshot lama, berkas terbesar, video terpanjang.
 *
 * Pemindaian async dengan progres dan bisa dibatalkan; yang disimpan
 * di memori hanya hash + referensi item, bukan bitmap. Penghapusan
 * selalu lewat trash sistem (bisa dipulihkan), tidak pernah permanen
 * dari layar ini, dan tidak ada yang terpilih otomatis untuk dihapus
 * tanpa ketukan pengguna.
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

    // State pemindaian bersama (satu pemindaian dalam satu waktu).
    var scanJob by remember { mutableStateOf<Job?>(null) }
    var scanLabel by remember { mutableStateOf("") }
    var scanDone by remember { mutableIntStateOf(0) }
    var scanTotal by remember { mutableIntStateOf(0) }
    var scanMessage by remember { mutableStateOf<String?>(null) }
    val scanning = scanJob?.isActive == true

    var dupGroups by remember { mutableStateOf<List<List<MediaItem>>?>(null) }
    var similarHashes by remember {
        mutableStateOf<List<Pair<MediaItem, Long>>?>(null)
    }
    var similarSkipped by remember { mutableIntStateOf(0) }
    var threshold by remember { mutableStateOf(6f) }
    var similarGroups by remember { mutableStateOf<List<List<MediaItem>>>(emptyList()) }
    var grouping by remember { mutableStateOf(false) }

    // Pilihan "yang disimpan" per grup; kunci grup = key item pertama
    // menurut urutan abjad, stabil selama isi grup tidak berubah.
    var keeperOverrides by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val validKeys = remember(items) { items.filterNot { it.trashed }.mapTo(mutableSetOf()) { it.key } }

    fun groupId(group: List<MediaItem>): String = group.minOf { it.key }

    fun keeperOf(group: List<MediaItem>, preferLargest: Boolean): MediaItem {
        val override = keeperOverrides[groupId(group)]
        group.firstOrNull { it.key == override }?.let { return it }
        return if (preferLargest) {
            group.maxWithOrNull(
                compareBy<MediaItem> { it.sizeBytes }.thenBy { it.sortTimeMs },
            ) ?: group.first()
        } else {
            // Duplikat persis ukurannya sama; simpan yang terbaru.
            group.maxWithOrNull(
                compareBy<MediaItem> { it.sortTimeMs }.thenBy { it.sizeBytes },
            ) ?: group.first()
        }
    }

    fun setKeeper(group: List<MediaItem>, keeper: MediaItem) {
        keeperOverrides = keeperOverrides + (groupId(group) to keeper.key)
        selectedKeys = selectedKeys - keeper.key
    }

    val exactGroups = remember(dupGroups, validKeys) {
        dupGroups?.map { group -> group.filter { it.key in validKeys } }?.filter { it.size > 1 }
    }
    val validSimilarGroups = remember(similarGroups, validKeys) {
        similarGroups.map { group -> group.filter { it.key in validKeys } }.filter { it.size > 1 }
    }
    val protectedKeys = remember(exactGroups, validSimilarGroups, keeperOverrides) {
        buildSet {
            exactGroups?.forEach { add(keeperOf(it, false).key) }
            validSimilarGroups.forEach { add(keeperOf(it, true).key) }
        }
    }
    val selectedItems = remember(items, selectedKeys, protectedKeys, validKeys) {
        items.filter { it.key in selectedKeys && it.key !in protectedKeys && it.key in validKeys }
    }
    val selectedSize = selectedItems.sumOf { it.sizeBytes }
    androidx.compose.runtime.LaunchedEffect(validKeys, protectedKeys) {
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
            scanMessage = t("Canceled. ", "Dibatalkan. ") +
                consentReceiptText(0, sent.size, 0, sent.size)
        }
        sentToTrash = emptySet()
    }
    fun launchTrash(items: List<MediaItem>) {
        scope.launch {
            val launched = trashConsent.launchJournaled(
                context,
                com.limaraya.raya.data.ConsentJournalEntry(
                    "cleanup-trash", 0, items.size,
                    items.map {
                        com.limaraya.raya.data.ConsentCheck(
                            it.uri.toString(), com.limaraya.raya.data.ConsentCheckKind.Trashed,
                        )
                    },
                ),
                trashRequest(context, items, trash = true),
                draftPayload = items.mapTo(mutableSetOf()) { it.key },
            )
            if (!launched) {
                sentToTrash = emptySet()
                scanMessage = consentBusyText()
            }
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

    fun startScan(block: suspend CoroutineScope.() -> Unit) {
        if (scanning) return
        scanMessage = null
        scanDone = 0
        scanTotal = 0
        scanJob = scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                scanMessage = t(
                    "Scan cancelled. Nothing was changed.",
                    "Pemindaian dibatalkan. Tidak ada yang diubah.",
                )
                throw e
            } catch (_: Exception) {
                scanMessage = t("Scan failed. Try again.", "Pemindaian gagal. Coba lagi.")
            } finally {
                scanJob = null
            }
        }
    }

    // Pengelompokan foto mirip dari hash yang sudah ada; slider mengubah
    // ambang tanpa memindai ulang.
    androidx.compose.runtime.LaunchedEffect(similarHashes, threshold, items) {
        val hashes = similarHashes ?: return@LaunchedEffect
        grouping = true
        similarGroups = withContext(Dispatchers.Default) {
            groupSimilar(
                hashes.filter { it.first.key in validKeys },
                threshold.toInt(),
            )
        }
        grouping = false
    }

    fun scanExact() = startScan {
        scanLabel = t("Scanning duplicates…", "Memindai duplikat…")
        dupGroups = withContext(Dispatchers.IO) {
            findExactDuplicates(context, items.filterNot { it.trashed }) { done, total ->
                if (done % 16 == 0 || done == total) {
                    scanDone = done
                    scanTotal = total
                }
            }
        }
    }

    fun scanSimilar() = startScan {
        scanLabel = t("Scanning photos…", "Memindai foto…")
        val result = withContext(Dispatchers.IO) {
            computeHashes(context, items.filterNot { it.trashed }) { done, total ->
                if (done % 32 == 0 || done == total) {
                    scanDone = done
                    scanTotal = total
                }
            }
        }
        similarHashes = result.first
        similarSkipped = result.second
    }

    val canRescan = when (tab) {
        CleanupTab.Duplikat -> exactGroups != null && items.isNotEmpty()
        CleanupTab.Mirip -> similarHashes != null && items.any { !it.isVideo && !it.trashed }
        CleanupTab.Tinjau -> false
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
            Text(
                t("Cleanup", "Bersih-bersih"),
                Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            if (scanning) {
                NativeIconAction(R.drawable.ic_close, t("Cancel scan", "Batalkan pemindaian"), onClick = { scanJob?.cancel() })
            } else if (canRescan) {
                NativeIconAction(
                    R.drawable.ic_editor_retry, t("Scan again", "Pindai ulang"),
                    onClick = { if (tab == CleanupTab.Duplikat) scanExact() else scanSimilar() },
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CleanupTab.entries.forEach { entry ->
                val active = tab == entry
                Column(
                    Modifier.heightIn(min = 48.dp)
                        .selectable(selected = active, role = Role.Tab, onClick = { tab = entry })
                        .padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        entry.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.width(18.dp).height(2.dp)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                                RoundedCornerShape(1.dp),
                            ),
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.56f))
        if (scanning) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    if (scanTotal > 0) "$scanLabel $scanDone/$scanTotal" else scanLabel,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (scanTotal > 0) {
                    LinearProgressIndicator(
                        progress = { (scanDone.toFloat() / scanTotal).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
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
                CleanupTab.Duplikat -> when {
                    exactGroups == null -> ScanIntro(
                        title = t("Identical files", "File yang sama"),
                        message = t("Find files with exactly the same contents.", "Cari file yang isinya sama persis."),
                        icon = R.drawable.ic_native_copy,
                        buttonLabel = t("Find duplicates", "Cari duplikat"),
                        enabled = !scanning && items.isNotEmpty(),
                        showButton = !scanning,
                        onScan = ::scanExact,
                    )
                    exactGroups.isEmpty() -> EmptyState(
                        title = t("No duplicates", "Tidak ada duplikat"),
                        message = t("Try Similar photos for look-alikes.", "Coba Foto mirip untuk mencari yang serupa."),
                        icon = R.drawable.ic_native_copy,
                        modifier = Modifier.fillMaxSize(),
                    )
                    else -> GroupList(
                        groups = exactGroups,
                        header = I18n.count(exactGroups.size, "group", "groups", "grup"),
                        keeperOf = { keeperOf(it, false) },
                        protectedKeys = protectedKeys,
                        selectedKeys = selectedKeys,
                        onToggle = ::toggle,
                        onSetKeeper = ::setKeeper,
                        onSelectAll = { selectAllExceptKeepers(exactGroups) },
                    )
                }

                CleanupTab.Mirip -> Column(Modifier.fillMaxSize()) {
                    if (similarHashes != null) {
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
                                modifier = Modifier.semantics {
                                    contentDescription = t("Photo similarity range", "Rentang kemiripan foto")
                                },
                            )
                            if (similarSkipped > 0) {
                                Text(
                                    I18n.count(similarSkipped, "photo", "photos", "foto") +
                                        t(" could not be read.", " tidak bisa dibaca."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        when {
                            similarHashes == null -> ScanIntro(
                                title = t("Similar photos", "Foto mirip"),
                                message = t("Similar photos can be different shots. Review them before marking any.", "Foto mirip belum tentu sama. Tinjau sebelum menandai."),
                                icon = R.drawable.ic_raya_images_light,
                                buttonLabel = t("Find similar photos", "Cari foto mirip"),
                                enabled = !scanning && items.any { !it.isVideo && !it.trashed },
                                showButton = !scanning,
                                onScan = ::scanSimilar,
                            )
                            grouping -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(t("Finding matches…", "Mencari kemiripan…"))
                            }
                            validSimilarGroups.isEmpty() -> EmptyState(
                                title = t("No similar photos found", "Foto mirip tidak ditemukan"),
                                icon = R.drawable.ic_raya_images_light,
                                message = t("Increase the match range to look more broadly.", "Perbesar rentang untuk pencarian yang lebih longgar."),
                                modifier = Modifier.fillMaxSize(),
                            )
                            else -> GroupList(
                                groups = validSimilarGroups,
                                header = I18n.count(validSimilarGroups.size, "group", "groups", "grup"),
                                keeperOf = { keeperOf(it, true) },
                                protectedKeys = protectedKeys,
                                selectedKeys = selectedKeys,
                                onToggle = ::toggle,
                                onSetKeeper = ::setKeeper,
                                onSelectAll = { selectAllExceptKeepers(validSimilarGroups) },
                            )
                        }
                    }
                }
                CleanupTab.Tinjau -> ReviewList(
                    items = items,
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

    reviewedKeys?.let { snapshot ->
        val byKey = remember(selectedItems) { selectedItems.associateBy { it.key } }
        val reviewed = remember(snapshot, byKey) { snapshot.mapNotNull(byKey::get) }
        AlertDialog(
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
                    if (selectedItems.size > reviewed.size) {
                        Text(
                            t("Only the items in this list are included. The rest stay marked.",
                                "Hanya item di daftar ini yang diproses. Sisanya tetap ditandai."),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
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
                        } else {
                            scanMessage = t("No items could be moved.", "Tidak ada item yang bisa dipindahkan.")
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
) {
    // Judul seksi dibangun dengan t(); kunci bahasa supaya ikut berganti.
    val sections = remember(items, I18n.language) {
        val cutoff = System.currentTimeMillis() - 90L * 24 * 60 * 60 * 1000
        listOf(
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

// ---------------------------------------------------------------------
// Pemindaian (semua di Dispatchers.IO / Default, bisa dibatalkan)
// ---------------------------------------------------------------------

private const val SAMPLE_CHUNK = 64 * 1024

/**
 * Duplikat persis bertahap:
 * 1. Kelompokkan berdasarkan ukuran (gratis, tanpa baca berkas).
 * 2. Hash sampel awal+tengah+akhir untuk kandidat berukuran sama.
 * 3. Hash penuh SHA-256 hanya untuk yang sampelnya masih sama.
 */
private suspend fun findExactDuplicates(
    context: Context,
    items: List<MediaItem>,
    onProgress: (done: Int, total: Int) -> Unit,
): List<List<MediaItem>> {
    val resolver = context.contentResolver
    val sizeGroups = items
        .filter { it.sizeBytes > 0 }
        .groupBy { it.sizeBytes }
        .values
        .filter { it.size > 1 }
    val candidates = sizeGroups.flatten()
    if (candidates.isEmpty()) return emptyList()

    // Tahap sampel paralel terbatas (4): ribuan kandidat berukuran
    // sama tidak lagi di-hash satu per satu.
    val doneCounter = AtomicInteger(0)
    val semaphore = Semaphore(4)
    val sampleGroups = coroutineScope {
        sizeGroups.map { group ->
            async {
                val bySample = mutableMapOf<String, MutableList<MediaItem>>()
                val actualSizes = HashMap<String, Long>()
                val hashed = group.map { item ->
                    async {
                        semaphore.withPermit {
                            currentCoroutineContext().ensureActive()
                            val result = sampleHash(resolver, item)
                            val done = doneCounter.incrementAndGet()
                            onProgress(done, candidates.size)
                            item to result
                        }
                    }
                }.awaitAll()
                hashed.forEach { (item, result) ->
                    if (result != null) {
                        bySample.getOrPut(result.first) { mutableListOf() }
                            .add(item)
                        actualSizes[item.key] = result.second
                    }
                }
                bySample.values.filter { it.size > 1 }
                    .map { groupItems -> groupItems to actualSizes }
            }
        }.awaitAll().flatten()
    }

    val fullCandidates = sampleGroups.sumOf { it.first.size }
    val fullDone = AtomicInteger(0)
    val result = coroutineScope {
        sampleGroups.map { (group, actualSizes) ->
            async {
                // Berkas kecil sudah ter-hash utuh di tahap sampel
                // (sampel = seluruh isi terverifikasi ukuran aktual),
                // tidak perlu dibaca lagi.
                val allSmall = group.all {
                    (actualSizes[it.key] ?: Long.MAX_VALUE) <=
                        SAMPLE_CHUNK * 3L
                }
                if (allSmall) {
                    onProgress(
                        fullDone.addAndGet(group.size), fullCandidates,
                    )
                    listOf(group.sortedByDescending { it.sortTimeMs })
                } else {
                    val byFull = mutableMapOf<String, MutableList<MediaItem>>()
                    val hashed = group.map { item ->
                        async {
                            semaphore.withPermit {
                                val hash = fullHash(resolver, item)
                                onProgress(
                                    fullDone.incrementAndGet(),
                                    fullCandidates,
                                )
                                item to hash
                            }
                        }
                    }.awaitAll()
                    hashed.forEach { (item, hash) ->
                        if (hash != null) {
                            byFull.getOrPut(hash) { mutableListOf() }
                                .add(item)
                        }
                    }
                    byFull.values
                        .filter { it.size > 1 }
                        .map { it.sortedByDescending { item -> item.sortTimeMs } }
                }
            }
        }.awaitAll().flatten()
    }

    return result.sortedByDescending { group ->
        group.first().sizeBytes * (group.size - 1)
    }
}

/**
 * MD5 atas 64 KB awal + tengah + akhir; berkas <=192 KB di-hash
 * SELURUHNYA. Mengembalikan (hash, ukuran aktual dari FD).
 *
 * Bug lama: berkas 64-192 KB hanya dibaca 64 KB pertamanya lalu
 * dinyatakan duplikat persis tanpa hash penuh — dua berkas berbeda
 * sesudah byte 65536 bisa ikut terhapus. Ukuran MediaStore juga
 * bisa basi, jadi posisi sampel memakai statSize aktual.
 */
private fun sampleHash(
    resolver: ContentResolver,
    item: MediaItem,
): Pair<String, Long>? {
    return runCatching {
        resolver.openFileDescriptor(item.uri, "r")?.use { pfd ->
            val actualSize = pfd.statSize.takeIf { it > 0 } ?: item.sizeBytes
            if (actualSize <= 0) return@use null
            FileInputStream(pfd.fileDescriptor).use { input ->
                val channel = input.channel
                val digest = MessageDigest.getInstance("MD5")
                val buffer = ByteArray(SAMPLE_CHUNK)
                if (actualSize <= SAMPLE_CHUNK * 3L) {
                    var remaining = actualSize
                    while (remaining > 0) {
                        val read = input.read(
                            buffer, 0,
                            minOf(buffer.size.toLong(), remaining).toInt(),
                        )
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        remaining -= read
                    }
                    // Berkas menyusut di tengah baca: hash tidak utuh.
                    if (remaining > 0) return@use null
                } else {
                    val positions = listOf(
                        0L,
                        actualSize / 2 - SAMPLE_CHUNK / 2,
                        actualSize - SAMPLE_CHUNK,
                    )
                    for (position in positions) {
                        channel.position(position)
                        var remaining = SAMPLE_CHUNK
                        while (remaining > 0) {
                            val read = input.read(buffer, 0, remaining)
                            if (read <= 0) break
                            digest.update(buffer, 0, read)
                            remaining -= read
                        }
                        if (remaining > 0) return@use null
                    }
                }
                digest.digest().joinToString("") { "%02x".format(it) } to
                    actualSize
            }
        }
    }.getOrNull()
}

/** SHA-256 streaming, buffer tetap 64 KB berapa pun ukuran berkasnya. */
private suspend fun fullHash(resolver: ContentResolver, item: MediaItem): String? {
    return try {
        resolver.openInputStream(item.uri)?.use { input ->
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(SAMPLE_CHUNK)
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                if (read > 0) digest.update(buffer, 0, read)
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/**
 * dHash 64-bit per foto dari thumbnail sistem (maks 64×64), diskalakan
 * ke 9×8 abu-abu lalu dibandingkan antar piksel bersebelahan.
 * Yang disimpan hanya Long per foto; bitmap langsung dibuang.
 * Mengembalikan (hash, jumlah foto yang dilewati).
 */
private suspend fun computeHashes(
    context: Context,
    items: List<MediaItem>,
    onProgress: (done: Int, total: Int) -> Unit,
): Pair<List<Pair<MediaItem, Long>>, Int> {
    val resolver = context.contentResolver
    val photos = items.filter { !it.isVideo }
    // loadThumbnail adalah IPC per foto; paralel 6 jauh lebih cepat
    // untuk ribuan foto dan tetap bisa dibatalkan.
    val doneCounter = AtomicInteger(0)
    val semaphore = Semaphore(6)
    val results = coroutineScope {
        photos.map { item ->
            async {
                semaphore.withPermit {
                    currentCoroutineContext().ensureActive()
                    val hash = photoDifferenceHash(resolver, item)?.hash
                    onProgress(doneCounter.incrementAndGet(), photos.size)
                    if (hash != null) item to hash else null
                }
            }
        }.awaitAll()
    }
    val hashes = results.filterNotNull()
    return hashes to (photos.size - hashes.size)
}

/**
 * Kelompokkan hash dengan union-find: dua foto satu grup bila jarak
 * Hamming-nya <= ambang (transitif lewat anggota lain). O(n²) atas
 * Long saja — untuk ~5 ribu foto ±12 juta perbandingan, ringan di
 * Dispatchers.Default dan tidak menahan bitmap apa pun.
 */
private suspend fun groupSimilar(
    hashes: List<Pair<MediaItem, Long>>,
    threshold: Int,
): List<List<MediaItem>> {
    if (hashes.size < 2) return emptyList()
    val parent = IntArray(hashes.size) { it }
    fun find(i: Int): Int {
        var root = i
        while (parent[root] != root) root = parent[root]
        var current = i
        while (parent[current] != root) {
            val next = parent[current]
            parent[current] = root
            current = next
        }
        return root
    }
    fun union(a: Int, b: Int) {
        val ra = find(a)
        val rb = find(b)
        if (ra != rb) parent[rb] = ra
    }

    for (i in hashes.indices) {
        if (i % 256 == 0) currentCoroutineContext().ensureActive()
        val hashI = hashes[i].second
        for (j in i + 1 until hashes.size) {
            if (java.lang.Long.bitCount(hashI xor hashes[j].second) <= threshold) {
                union(i, j)
            }
        }
    }

    return hashes.indices
        .groupBy { find(it) }
        .values
        .filter { it.size > 1 }
        .map { indices ->
            indices.map { hashes[it].first }
                .sortedByDescending { it.sizeBytes }
        }
        .sortedWith(
            compareByDescending<List<MediaItem>> { it.size }
                .thenByDescending { group -> group.sumOf { it.sizeBytes } },
        )
        .take(200)
}
