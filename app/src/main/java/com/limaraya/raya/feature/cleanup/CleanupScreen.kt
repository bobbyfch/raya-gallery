package com.limaraya.raya.feature.cleanup

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.util.Size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.dayLabel
import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.GlassSurface
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.rememberMediaRequestLauncher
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

private enum class CleanupTab(val label: String) {
    Duplikat("Duplikat persis"),
    Mirip("Foto mirip"),
    Tinjau("Tinjau"),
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
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CleanupScreen(
    items: List<MediaItem>,
    onBack: () -> Unit,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(CleanupTab.Duplikat) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showConfirm by remember { mutableStateOf(false) }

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

    val validKeys = remember(items) { items.mapTo(mutableSetOf()) { it.key } }
    val selectedItems = remember(items, selectedKeys) {
        items.filter { it.key in selectedKeys }
    }
    val selectedSize = selectedItems.sumOf { it.sizeBytes }

    val launchTrash = rememberMediaRequestLauncher { ok ->
        if (ok) {
            selectedKeys = emptySet()
            scanMessage = "Item terpilih dipindah ke sampah. " +
                "Bisa dipulihkan dari Sampah selama 30 hari."
            onChanged()
        }
    }

    fun toggle(item: MediaItem) {
        selectedKeys = if (item.key in selectedKeys) {
            selectedKeys - item.key
        } else {
            selectedKeys + item.key
        }
    }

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

    fun selectAllExceptKeepers(
        groups: List<List<MediaItem>>,
        preferLargest: Boolean,
    ) {
        val toSelect = groups.flatMap { group ->
            val keeper = keeperOf(group, preferLargest)
            group.filter { it.key != keeper.key }
        }.map { it.key }
        selectedKeys = selectedKeys + toSelect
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
                scanMessage = "Pemindaian dibatalkan. Tidak ada yang diubah."
                throw e
            } catch (e: Exception) {
                scanMessage = "Pemindaian gagal: " +
                    (e.message ?: "kesalahan tidak diketahui")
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

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                RayaIcon(R.drawable.ic_arrow_back, contentDescription = "Kembali")
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "Bersih-bersih",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "${items.size} item · " + formatSize(
                        remember(items) { items.sumOf { it.sizeBytes } },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CleanupTab.entries.forEach { entry ->
                FilterChip(
                    selected = tab == entry,
                    onClick = { tab = entry },
                    label = { Text(entry.label) },
                )
            }
        }

        if (scanning) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(
                    scanLabel,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                if (scanTotal > 0) {
                    LinearProgressIndicator(
                        progress = {
                            (scanDone.toFloat() / scanTotal).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "$scanDone dari $scanTotal",
                        Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                TextButton(onClick = { scanJob?.cancel() }) {
                    Text("Batalkan pemindaian")
                }
            }
        }
        scanMessage?.let { message ->
            Text(
                message,
                Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Box(Modifier.weight(1f)) {
            when (tab) {
                CleanupTab.Duplikat -> {
                    val groups = remember(dupGroups, items) {
                        dupGroups
                            ?.map { group -> group.filter { it.key in validKeys } }
                            ?.filter { it.size > 1 }
                    }
                    when {
                        groups == null -> ScanIntro(
                            title = "Cari salinan yang persis sama",
                            message = "Berkas berukuran sama di-hash sampelnya " +
                                "(awal, tengah, akhir), lalu hanya kandidat yang " +
                                "masih sama yang di-hash penuh. Tidak ada yang " +
                                "dihapus tanpa pilihanmu.",
                            buttonLabel = "Pindai duplikat",
                            enabled = !scanning && items.isNotEmpty(),
                            onScan = {
                                startScan {
                                    scanLabel = "Memindai duplikat persis…"
                                    dupGroups = withContext(Dispatchers.IO) {
                                        findExactDuplicates(context, items) { done, total ->
                                            if (done % 16 == 0 || done == total) {
                                                scanDone = done
                                                scanTotal = total
                                            }
                                        }
                                    }
                                }
                            },
                        )
                        groups.isEmpty() -> Column(Modifier.fillMaxSize()) {
                            EmptyState(
                                title = "Tidak ada duplikat persis",
                                message = "Semua berkas di galeri ini isinya berbeda. " +
                                    "Foto yang mirip tapi tidak identik bisa dicek " +
                                    "di tab Foto mirip.",
                                modifier = Modifier.weight(1f),
                            )
                            RescanButton(enabled = !scanning) {
                                startScan {
                                    scanLabel = "Memindai duplikat persis…"
                                    dupGroups = withContext(Dispatchers.IO) {
                                        findExactDuplicates(context, items) { done, total ->
                                            if (done % 16 == 0 || done == total) {
                                                scanDone = done
                                                scanTotal = total
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> Column(Modifier.fillMaxSize()) {
                            RescanButton(enabled = !scanning) {
                                startScan {
                                    scanLabel = "Memindai duplikat persis…"
                                    dupGroups = withContext(Dispatchers.IO) {
                                        findExactDuplicates(context, items) { done, total ->
                                            if (done % 16 == 0 || done == total) {
                                                scanDone = done
                                                scanTotal = total
                                            }
                                        }
                                    }
                                }
                            }
                            Box(Modifier.weight(1f)) {
                        GroupList(
                            groups = groups,
                            header = "${groups.size} grup duplikat · bisa hemat " +
                                formatSize(
                                    groups.sumOf { group ->
                                        group.first().sizeBytes * (group.size - 1)
                                    },
                                ),
                            selectAllLabel = "Pilih semua salinan",
                            keeperOf = { keeperOf(it, preferLargest = false) },
                            selectedKeys = selectedKeys,
                            onToggle = ::toggle,
                            onSetKeeper = ::setKeeper,
                            onSelectAll = {
                                selectAllExceptKeepers(groups, preferLargest = false)
                            },
                        )
                            }
                        }
                    }
                }

                CleanupTab.Mirip -> {
                    Column(Modifier.fillMaxSize()) {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                            Text(
                                "Sensitivitas kemiripan: jarak maks ${threshold.toInt()}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "Makin besar makin longgar — foto yang cuma mirip " +
                                    "sedikit ikut terkelompok. Salinan persis juga " +
                                    "muncul di sini (jarak 0).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Slider(
                                value = threshold,
                                onValueChange = { threshold = it },
                                valueRange = 0f..16f,
                                steps = 15,
                                modifier = Modifier.semantics {
                                    contentDescription = "Sensitivitas kemiripan foto"
                                },
                            )
                        }
                        Box(Modifier.weight(1f)) {
                        when {
                            similarHashes == null -> ScanIntro(
                                title = "Cari foto yang mirip",
                                message = "Setiap foto dihitung sidik visualnya " +
                                    "(dHash 64-bit) dari thumbnail kecil — cepat dan " +
                                    "hemat memori. Video tidak ikut.",
                                buttonLabel = "Pindai foto mirip",
                                enabled = !scanning && items.any { !it.isVideo },
                                onScan = {
                                    startScan {
                                        scanLabel = "Menghitung sidik visual foto…"
                                        val result = withContext(Dispatchers.IO) {
                                            computeHashes(context, items) { done, total ->
                                                if (done % 32 == 0 || done == total) {
                                                    scanDone = done
                                                    scanTotal = total
                                                }
                                            }
                                        }
                                        similarHashes = result.first
                                        similarSkipped = result.second
                                    }
                                },
                            )
                            grouping -> Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("Mengelompokkan foto mirip…")
                            }
                            similarGroups.isEmpty() -> Column(Modifier.fillMaxSize()) {
                                EmptyState(
                                    title = "Tidak ada foto mirip",
                                    message = "Pada sensitivitas ini tidak ada foto " +
                                        "yang cukup mirip untuk dikelompokkan. " +
                                        "Geser sensitivitas lebih besar untuk " +
                                        "pencarian yang lebih longgar." +
                                        if (similarSkipped > 0) {
                                            " $similarSkipped foto dilewati karena " +
                                                "thumbnail-nya tidak bisa dibaca."
                                        } else {
                                            ""
                                        },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            else -> Column(Modifier.fillMaxSize()) {
                                if (similarSkipped > 0) {
                                    Text(
                                        "$similarSkipped foto dilewati karena " +
                                            "thumbnail-nya tidak bisa dibaca.",
                                        Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Box(Modifier.weight(1f)) {
                                GroupList(
                                    groups = similarGroups,
                                    header = "${similarGroups.size} grup mirip · " +
                                        "${similarGroups.sumOf { it.size }} foto",
                                    selectAllLabel = "Pilih semua selain terbesar",
                                    keeperOf = { keeperOf(it, preferLargest = true) },
                                    selectedKeys = selectedKeys,
                                    onToggle = ::toggle,
                                    onSetKeeper = ::setKeeper,
                                    onSelectAll = {
                                        selectAllExceptKeepers(
                                            similarGroups,
                                            preferLargest = true,
                                        )
                                    },
                                )
                                }
                            }
                        }
                        }
                    }
                }

                CleanupTab.Tinjau -> ReviewList(
                    items = items,
                    selectedKeys = selectedKeys,
                    onToggle = ::toggle,
                    onSelectSection = { section ->
                        val keys = section.map { it.key }.toSet()
                        selectedKeys = if (keys.all { it in selectedKeys }) {
                            selectedKeys - keys
                        } else {
                            selectedKeys + keys
                        }
                    },
                )
            }
        }

        if (selectedItems.isNotEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                GlassSurface(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${selectedItems.size} dipilih",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Membebaskan ${formatSize(selectedSize)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { selectedKeys = emptySet() }) {
                            Text("Batal pilih")
                        }
                        Button(onClick = { showConfirm = true }) {
                            RayaIcon(
                                R.drawable.ic_delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Ke sampah")
                        }
                    }
                }
            }
        }
    }

    if (showConfirm) {
        // Seleksi bersama antar tab: keeper grup duplikat/mirip bisa
        // ikut terpilih dari tab Tinjau. Peringatkan eksplisit.
        val keeperKeys = remember(dupGroups, similarGroups, keeperOverrides) {
            val keys = HashSet<String>()
            dupGroups?.forEach { group ->
                val valid = group.filter { it.key in validKeys }
                if (valid.size > 1) keys += keeperOf(valid, false).key
            }
            similarGroups.forEach { group ->
                if (group.size > 1) keys += keeperOf(group, true).key
            }
            keys
        }
        val selectedKeepers = selectedItems.count { it.key in keeperKeys }
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Pindah ke sampah?") },
            text = {
                Text(
                    "${selectedItems.size} item (${formatSize(selectedSize)}) akan " +
                        "dipindah ke sampah dan ruangnya dibebaskan. Item masih " +
                        "bisa dipulihkan dari Sampah selama 30 hari sebelum " +
                        "dihapus permanen oleh sistem." +
                        if (selectedKeepers > 0) {
                            "\n\nPerhatian: $selectedKeepers item di antaranya " +
                                "adalah salinan yang ditandai Disimpan di grup " +
                                "duplikat/mirip."
                        } else {
                            ""
                        },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirm = false
                        if (selectedItems.isNotEmpty()) {
                            launchTrash(trashRequest(context, selectedItems, trash = true))
                        }
                    },
                ) {
                    Text("Pindah ke sampah")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun ScanIntro(
    title: String,
    message: String,
    buttonLabel: String,
    enabled: Boolean,
    onScan: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onScan, enabled = enabled) {
            RayaIcon(
                R.drawable.ic_search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.width(8.dp))
            Text(buttonLabel)
        }
    }
}

@Composable
private fun RescanButton(enabled: Boolean, onRescan: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Button(onClick = onRescan, enabled = enabled) {
            Text("Pindai ulang")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupList(
    groups: List<List<MediaItem>>,
    header: String,
    selectAllLabel: String,
    keeperOf: (List<MediaItem>) -> MediaItem,
    selectedKeys: Set<String>,
    onToggle: (MediaItem) -> Unit,
    onSetKeeper: (List<MediaItem>, MediaItem) -> Unit,
    onSelectAll: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                header,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
            )
            TextButton(onClick = onSelectAll) {
                Text(selectAllLabel)
            }
        }
        LazyColumn(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(
                groups,
                key = { group -> group.minOf { it.key } + "#" + group.size },
            ) { group ->
                val keeper = keeperOf(group)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(12.dp),
                ) {
                    Text(
                        "${group.size} item · yang disimpan ditandai",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        group.forEach { item ->
                            val isKeeper = item.key == keeper.key
                            val isSelected = item.key in selectedKeys
                            Column(Modifier.width(92.dp)) {
                                Box(
                                    Modifier
                                        .size(92.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .then(
                                            when {
                                                isKeeper -> Modifier.border(
                                                    3.dp,
                                                    MaterialTheme.colorScheme.primary,
                                                    RoundedCornerShape(12.dp),
                                                )
                                                isSelected -> Modifier.border(
                                                    3.dp,
                                                    MaterialTheme.colorScheme.error,
                                                    RoundedCornerShape(12.dp),
                                                )
                                                else -> Modifier
                                            },
                                        )
                                        .clickable(enabled = !isKeeper) { onToggle(item) }
                                        .semantics {
                                            contentDescription = item.name + when {
                                                isKeeper -> ", disimpan"
                                                isSelected -> ", terpilih untuk sampah"
                                                else -> ", ketuk untuk memilih ke sampah"
                                            }
                                        },
                                ) {
                                    MediaThumb(
                                        item = item,
                                        modifier = Modifier.fillMaxSize(),
                                        contentDescription = null,
                                        cornerRadius = 12,
                                    )
                                    Box(
                                        Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(5.dp)
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isKeeper ->
                                                        MaterialTheme.colorScheme.primary
                                                    isSelected ->
                                                        MaterialTheme.colorScheme.error
                                                    else -> Color.Black.copy(alpha = 0.45f)
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        RayaIcon(
                                            if (isKeeper) {
                                                R.drawable.ic_check
                                            } else {
                                                R.drawable.ic_delete
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                            tint = Color.White,
                                        )
                                    }
                                }
                                Text(
                                    item.name,
                                    Modifier.padding(top = 5.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${formatSize(item.sizeBytes)} · " +
                                        dayLabel(item.sortTimeMs),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (isKeeper) {
                                    Text(
                                        "Disimpan",
                                        Modifier.padding(top = 4.dp, bottom = 10.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                } else {
                                    TextButton(
                                        onClick = { onSetKeeper(group, item) },
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Text("Simpan ini")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewList(
    items: List<MediaItem>,
    selectedKeys: Set<String>,
    onToggle: (MediaItem) -> Unit,
    onSelectSection: (List<MediaItem>) -> Unit,
) {
    val sections = remember(items) {
        val cutoff = System.currentTimeMillis() - 90L * 24 * 60 * 60 * 1000
        listOf(
            Triple(
                "Screenshot lama",
                "Screenshot lebih dari 90 hari",
                items.filter { it.isScreenshot && it.sortTimeMs < cutoff }
                    .sortedBy { it.sortTimeMs },
            ),
            Triple(
                "Berkas terbesar",
                "50 berkas paling besar",
                items.sortedByDescending { it.sizeBytes }.take(50),
            ),
            Triple(
                "Video terpanjang",
                "50 video dengan durasi paling panjang",
                items.filter { it.isVideo && it.durationMs > 0 }
                    .sortedByDescending { it.durationMs }
                    .take(50),
            ),
        )
    }

    if (sections.all { it.third.isEmpty() }) {
        EmptyState(
            title = "Tidak ada yang perlu ditinjau",
            message = "Tidak ada screenshot lama, berkas besar, atau video " +
                "panjang di galeri ini.",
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
        sections.forEach { (title, subtitle, sectionItems) ->
            if (sectionItems.isEmpty()) return@forEach
            item(key = "header-$title") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "$subtitle · ${sectionItems.size} item · " +
                                formatSize(sectionItems.sumOf { it.sizeBytes }),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onSelectSection(sectionItems) }) {
                        Text(
                            if (sectionItems.all { it.key in selectedKeys }) {
                                "Batalkan semua"
                            } else {
                                "Pilih semua"
                            },
                        )
                    }
                }
            }
            items(sectionItems, key = { "$title-${it.key}" }) { item ->
                val isSelected = item.key in selectedKeys
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onToggle(item) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .semantics {
                            contentDescription = item.name +
                                if (isSelected) ", terpilih" else ", tidak terpilih"
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MediaThumb(
                        item = item,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentDescription = null,
                        cornerRadius = 10,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            buildString {
                                append(formatSize(item.sizeBytes))
                                if (item.isVideo && item.durationMs > 0) {
                                    append(" · ${formatDuration(item.durationMs)}")
                                }
                                append(" · ${dayLabel(item.sortTimeMs)}")
                                if (item.bucketName.isNotBlank()) {
                                    append(" · ${item.bucketName}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggle(item) },
                    )
                }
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
                    val hash = dHash(resolver, item)
                    onProgress(doneCounter.incrementAndGet(), photos.size)
                    if (hash != null) item to hash else null
                }
            }
        }.awaitAll()
    }
    val hashes = results.filterNotNull()
    return hashes to (photos.size - hashes.size)
}

private fun dHash(resolver: ContentResolver, item: MediaItem): Long? {
    val thumb: Bitmap = runCatching {
        resolver.loadThumbnail(item.uri, Size(64, 64), null)
    }.getOrNull() ?: return null
    val small = Bitmap.createScaledBitmap(thumb, 9, 8, true)
    try {
        var hash = 0L
        var bit = 0
        for (y in 0 until 8) {
            var previous = gray(small.getPixel(0, y))
            for (x in 1 until 9) {
                val current = gray(small.getPixel(x, y))
                if (previous > current) hash = hash or (1L shl bit)
                bit++
                previous = current
            }
        }
        return hash
    } finally {
        if (small !== thumb) small.recycle()
        thumb.recycle()
    }
}

private fun gray(pixel: Int): Int {
    val r = (pixel shr 16) and 0xFF
    val g = (pixel shr 8) and 0xFF
    val b = pixel and 0xFF
    return (r * 299 + g * 587 + b * 114) / 1000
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
