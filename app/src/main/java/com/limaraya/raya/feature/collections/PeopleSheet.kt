package com.limaraya.raya.feature.collections

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PeopleState
import com.limaraya.raya.data.PeopleStore
import com.limaraya.raya.data.PersonGroup
import com.limaraya.raya.data.PersonMeta
import com.limaraya.raya.data.clusterFaces
import com.limaraya.raya.data.faceCoverTransform
import com.limaraya.raya.data.peopleIsScanned
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaAlertDialog
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Model embedding MobileFaceNet (Qualcomm AI Hub, Apache-2.0) dibundel di
 * assets: tidak ada unduhan model yang bisa gagal di perangkat. Deteksi
 * memakai ML Kit unbundled dan runtime LiteRT dari Play services.
 * Wajah tidak pernah dikirim ke mana pun.
 *
 * Pemindaian sendiri jalan di [AutoCollectionsWorker] di belakang layar
 * dengan progres di bilah notifikasi; sheet ini hanya menampilkan hasil
 * dan keadaan, bukan pemilik pekerjaan.
 */
internal const val PEOPLE_MODEL_ASSET = "models/mobile_facenet.tflite"
internal const val PEOPLE_MODEL_SHA256 =
    "2254b01065c1f69ff501e9501042441b85323710e3d5a7b6be04a5084b647651"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleSheet(
    vm: RayaViewModel,
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val store = remember(appContext) { PeopleStore(appContext) }
    val saveMutex = remember { Mutex() }
    var state by remember { mutableStateOf<PeopleState?>(null) }
    var diagnosticCopied by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<PersonGroup?>(null) }
    var merging by remember { mutableStateOf<PersonGroup?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showHidden by remember { mutableStateOf(false) }
    var openPersonId by remember { mutableStateOf<String?>(null) }

    val progress by AutoCollectionsState.progress.collectAsState()
    val peopleVersion by AutoCollectionsState.peopleVersion.collectAsState()
    val error by AutoCollectionsState.peopleError.collectAsState()
    val diagnostic by AutoCollectionsState.peopleDiagnostic.collectAsState()
    val scanning = progress?.phase == AutoScanPhase.People
    val paused by AutoCollectionsState.paused.collectAsState()
    LaunchedEffect(Unit) { AutoCollections.isPaused(appContext) }

    // Muat ulang tiap checkpoint worker tersimpan, jadi grup muncul
    // bertahap tanpa menunggu seluruh pemindaian selesai.
    LaunchedEffect(peopleVersion) {
        state = withContext(Dispatchers.IO) { store.load() }
    }
    // Sudah opt-in: pemindaian otomatis, tanpa tombol manual. Worker
    // sendiri yang memutuskan ada pekerjaan atau tidak.
    LaunchedEffect(state?.optedIn) {
        if (state?.optedIn == true) {
            // Pengguna yang opt-in sebelum izin notifikasi ada tidak
            // pernah diminta; minta di konteks sheet ini, sekali buka.
            if (!AutoCollections.notificationGranted(appContext)) {
                (context as? Activity)?.let {
                    AutoCollections.requestNotificationPermission(it)
                }
            }
            AutoCollections.enqueue(appContext, AutoScanPhase.People)
            AutoCollections.schedulePeriodic(appContext)
        }
    }

    val photos = remember(items) { items.filter { !it.isVideo && !it.trashed } }
    val byKey = remember(photos) { photos.associateBy { it.key } }
    val groups = remember(state, byKey) {
        val s = state ?: return@remember emptyList()
        clusterFaces(s.faces.filter { it.itemKey in byKey }, s.peopleMeta)
    }
    val visibleGroups = groups.filter { showHidden || !it.hidden }
    val scannedCount = remember(state, photos) {
        val s = state ?: return@remember 0
        photos.count { peopleIsScanned(it, s.scannedKeys) }
    }

    fun persist(next: PeopleState) {
        state = next
        scope.launch(Dispatchers.IO) { saveMutex.withLock { runCatching { store.save(next) } } }
    }

    fun updateMeta(id: String, change: (PersonMeta) -> PersonMeta) {
        val s = state ?: return
        val group = groups.firstOrNull { it.id == id }
        val current = s.peopleMeta[id] ?: PersonMeta(centroid = group?.centroid ?: FloatArray(0))
        persist(s.copy(peopleMeta = s.peopleMeta + (id to change(current))))
    }

    fun enablePeople() {
        val current = state ?: return
        // Opt-in sekali: sesudah ini pengelompokan otomatis selamanya,
        // termasuk foto baru, tanpa tombol pindai manual lagi.
        val next = current.copy(optedIn = true)
        state = next
        (context as? Activity)?.let { AutoCollections.requestNotificationPermission(it) }
        scope.launch(Dispatchers.IO) {
            saveMutex.withLock { runCatching { store.save(next) } }
            AutoCollections.enqueue(appContext, AutoScanPhase.People)
            AutoCollections.schedulePeriodic(appContext)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CollectionSheetHeader(
                icon = R.drawable.ic_raya_user_circle_light,
                title = t("People", "Orang"),
                subtitle = t(
                    "Grouped by face, automatically on this device",
                    "Dikelompokkan menurut wajah, otomatis di perangkat ini"),
                onClose = onDismiss,
            )
            error?.let {
                CollectionErrorBanner(it, t("Try now", "Coba sekarang")) {
                    AutoCollections.enqueue(appContext, AutoScanPhase.People)
                }
            }
            diagnostic?.let { report ->
                TextButton(
                    onClick = {
                        val clipboard = appContext.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Raya diagnostik", report))
                        diagnosticCopied = true
                    },
                    modifier = Modifier.heightIn(min = Bloom.target),
                ) {
                    Text(
                        if (diagnosticCopied) t("Diagnostic copied", "Diagnostik tersalin")
                        else t("Copy diagnostic", "Salin diagnostik"))
                }
            }
            val s = state
            when {
                s == null -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(
                        t("Loading…", "Memuat…"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                !s.optedIn && groups.isEmpty() -> {
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CollectionHeroPanel(
                            headline = t(
                                "Find your people, not just photos",
                                "Temukan orang-orangmu, bukan cuma foto"),
                            body = t(
                                "Turn it on once and Raya groups photos of the same face " +
                                    "automatically, including new photos.",
                                "Aktifkan sekali, sesudah itu Raya mengelompokkan foto wajah " +
                                    "yang sama secara otomatis, termasuk foto baru."),
                        )
                        CollectionBenefitRow(
                            R.drawable.ic_raya_shield_check_light,
                            t("Faces stay on your phone", "Wajah tetap di HP kamu"),
                            t(
                                "Faces and embeddings never leave this device and are stored encrypted. " +
                                    "The detection module comes from Google Play services; photos are never sent.",
                                "Wajah dan embedding tidak pernah meninggalkan perangkat ini dan tersimpan terenkripsi. " +
                                    "Modul deteksi datang dari Google Play services; foto tidak pernah dikirim."),
                        )
                        CollectionBenefitRow(
                            R.drawable.ic_raya_sparkle_light,
                            t("Automatic, in the background", "Otomatis, di belakang layar"),
                            t(
                                "Scanning runs behind the scenes and progress shows in the " +
                                    "notification bar. Close this sheet or leave the app; it keeps going.",
                                "Pemindaian jalan di belakang layar dan progresnya muncul di bilah " +
                                    "notifikasi. Sheet ini boleh ditutup, aplikasi boleh ditinggal; tetap jalan."),
                        )
                        CollectionBenefitRow(
                            R.drawable.ic_raya_lock_key_light,
                            t("Private places are never scanned", "Tempat privat tidak pernah dipindai"),
                            t(
                                "Vault, archive, hidden albums and trash are left alone.",
                                "Brankas, arsip, album tersembunyi, dan sampah tidak disentuh."),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CollectionStatChip(
                                t("${photos.size} photos ready", "${photos.size} foto siap dipindai"))
                        }
                        CollectionPrimaryAction(
                            text = t("Turn on automatic grouping", "Aktifkan pengelompokan otomatis"),
                            icon = R.drawable.ic_raya_user_circle_light,
                            enabled = photos.isNotEmpty(),
                        ) { enablePeople() }
                        if (photos.isEmpty()) {
                            Text(
                                t("No photos visible to scan yet.",
                                    "Belum ada foto yang terlihat untuk dipindai."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                else -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CollectionStatChip(t(
                            "${groups.count { !it.hidden }} people",
                            "${groups.count { !it.hidden }} orang"))
                        CollectionStatChip(t(
                            "$scannedCount of ${photos.size} photos scanned",
                            "$scannedCount dari ${photos.size} foto dipindai"))
                    }
                    if (scanning) {
                        val p = progress
                        CollectionProgressPanel(
                            title = t("Grouping people…", "Mengelompokkan orang…"),
                            detail = t(
                                "${p?.processed ?: 0} of ${p?.total ?: 0} photos · " +
                                    "progress also shows in the notification bar",
                                "${p?.processed ?: 0} dari ${p?.total ?: 0} foto · " +
                                    "progres juga muncul di bilah notifikasi"),
                            fraction = if (p == null || p.total == 0) null
                                else p.processed.toFloat() / p.total,
                            cancelText = t("Pause", "Jeda"),
                        ) { AutoCollections.pause(appContext) }
                        if (!AutoCollections.notificationGranted(appContext)) {
                            TextButton(
                                onClick = {
                                    (context as? Activity)?.let {
                                        AutoCollections.requestNotificationPermission(it)
                                    }
                                },
                                modifier = Modifier.heightIn(min = Bloom.target),
                            ) {
                                Text(t(
                                    "Show progress in the notification bar",
                                    "Tampilkan progres di bilah notifikasi"))
                            }
                        }
                    } else {
                        if (paused) {
                            CollectionHeroPanel(
                                headline = t("Automatic grouping paused", "Pengelompokan otomatis dijeda"),
                                body = t(
                                    "New photos will not be grouped until you resume.",
                                    "Foto baru tidak dikelompokkan sampai kamu melanjutkan."),
                            )
                            CollectionPrimaryAction(
                                text = t("Resume", "Lanjutkan"),
                                icon = R.drawable.ic_raya_user_circle_light,
                            ) { AutoCollections.resume(appContext, AutoScanPhase.People) }
                        }
                        if (!AutoCollections.notificationGranted(appContext)) {
                            TextButton(
                                onClick = {
                                    (context as? Activity)?.let {
                                        AutoCollections.requestNotificationPermission(it)
                                    }
                                },
                                modifier = Modifier.heightIn(min = Bloom.target),
                            ) {
                                Text(t(
                                    "Show progress in the notification bar",
                                    "Tampilkan progres di bilah notifikasi"))
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.weight(1f)) {
                                CollectionPrimaryAction(
                                    text = if (scannedCount >= photos.size && photos.isNotEmpty()) {
                                        t("Scan again", "Pindai ulang")
                                    } else {
                                        t("Scan now", "Pindai sekarang")
                                    },
                                    icon = R.drawable.ic_raya_user_circle_light,
                                    enabled = photos.isNotEmpty(),
                                ) {
                                    if (scannedCount >= photos.size && photos.isNotEmpty()) {
                                        AutoCollections.enqueueForcePeople(appContext)
                                    } else {
                                        AutoCollections.resume(appContext, AutoScanPhase.People)
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                modifier = Modifier.heightIn(min = 52.dp),
                                shape = RoundedCornerShape(Bloom.panelRadius),
                            ) { Text(t("Delete face data", "Hapus data wajah")) }
                        }
                        Text(
                            t(
                                "New photos are grouped automatically in the background.",
                                "Foto baru dikelompokkan otomatis di belakang layar."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (groups.any { it.hidden }) {
                        TextButton(
                            onClick = { showHidden = !showHidden },
                            modifier = Modifier.heightIn(min = Bloom.target),
                        ) {
                            Text(
                                if (showHidden) t("Hide hidden people", "Sembunyikan yang disembunyikan")
                                else t("Show hidden people", "Tampilkan yang disembunyikan"))
                        }
                    }
                    if (visibleGroups.isEmpty() && !scanning) {
                        CollectionEmptyPanel(
                            icon = R.drawable.ic_raya_user_circle_light,
                            title = t("No people yet", "Belum ada orang"),
                            body = t(
                                "A person appears after the same face is found in at least two photos.",
                                "Seseorang muncul sesudah wajah yang sama ditemukan di minimal dua foto."),
                        )
                    }
                    if (visibleGroups.isNotEmpty()) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(104.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            items(visibleGroups, key = { it.id }) { group ->
                                PersonCard(
                                    group = group,
                                    cover = group.coverFace?.let { byKey[it.itemKey] }
                                        ?: group.itemKeys.firstNotNullOfOrNull { byKey[it] },
                                    // Nama/gabung/sembunyi dikunci selama
                                    // worker jalan agar checkpoint-nya tidak
                                    // menimpa perubahan pengguna.
                                    actionsEnabled = !scanning,
                                    // Ketuk orang masuk detail koleksi
                                    // (hero + grid), bukan langsung viewer.
                                    onOpen = { openPersonId = group.id },
                                    onRename = { renaming = group },
                                    onMerge = { merging = group },
                                    onToggleHidden = {
                                        updateMeta(group.id) { it.copy(hidden = !group.hidden) }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Detail satu orang: koleksi sejati dengan hero, sama seperti album.
    val openGroup = groups.firstOrNull { it.id == openPersonId }
    if (openGroup != null) {
        val groupItems = remember(openGroup, byKey) {
            openGroup.itemKeys.mapNotNull { byKey[it] }
        }
        var detailMenu by remember(openGroup.id) { mutableStateOf(false) }
        AutoCollectionDetail(
            vm = vm,
            title = openGroup.name.ifEmpty { t("Unnamed", "Tanpa nama") },
            kindLabel = t("Person", "Orang"),
            description = t(
                "Grouped by face on this device. Rename, merge or hide from the menu.",
                "Dikelompokkan menurut wajah di perangkat ini. Ganti nama, gabung, atau sembunyikan dari menu."),
            items = groupItems,
            cover = openGroup.coverFace?.let { byKey[it.itemKey] } ?: groupItems.firstOrNull(),
            emptyTitle = t("No visible photos", "Tidak ada foto yang terlihat"),
            onBack = { openPersonId = null },
            onOpenViewer = onOpen,
            menu = {
                Box {
                    IconButton(onClick = { detailMenu = true }, enabled = !scanning) {
                        RayaIcon(
                            R.drawable.ic_raya_dots_three_light,
                            t("Person options", "Opsi orang"))
                    }
                    RayaDropdownMenu(expanded = detailMenu, onDismissRequest = { detailMenu = false }) {
                        RayaDropdownMenuItem(
                            text = { Text(t("Name", "Beri nama")) },
                            onClick = { detailMenu = false; renaming = openGroup },
                        )
                        RayaDropdownMenuItem(
                            text = { Text(t("Merge into another person", "Gabung ke orang lain")) },
                            onClick = { detailMenu = false; merging = openGroup },
                        )
                        RayaDropdownMenuItem(
                            text = {
                                Text(if (openGroup.hidden) t("Show", "Tampilkan")
                                    else t("Hide", "Sembunyikan"))
                            },
                            onClick = {
                                detailMenu = false
                                updateMeta(openGroup.id) { it.copy(hidden = !openGroup.hidden) }
                                if (!openGroup.hidden) openPersonId = null
                            },
                        )
                    }
                }
            },
        )
    }


    renaming?.let { group ->
        var name by remember(group.id) { mutableStateOf(group.name) }
        RayaAlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(t("Person name", "Nama orang")) },
            text = {
                OutlinedTextField(
                    name, { name = it }, singleLine = true,
                    label = { Text(t("Name", "Nama")) })
            },
            confirmButton = {
                TextButton(onClick = {
                    updateMeta(group.id) { it.copy(name = name.trim()) }
                    renaming = null
                }) { Text(t("Save", "Simpan")) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) { Text(t("Cancel", "Batal")) }
            },
        )
    }
    merging?.let { group ->
        RayaAlertDialog(
            onDismissRequest = { merging = null },
            title = { Text(t("Merge into…", "Gabung ke…")) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    groups.filter { it.id != group.id && !it.hidden }.forEach { target ->
                        TextButton(
                            onClick = {
                                updateMeta(group.id) { it.copy(mergedInto = target.id) }
                                merging = null
                                if (openPersonId == group.id) openPersonId = null
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = Bloom.target),
                        ) {
                            Text(
                                target.name.ifEmpty {
                                    t("Unnamed (${target.itemKeys.size} photos)",
                                        "Tanpa nama (${target.itemKeys.size} foto)")
                                },
                                Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { merging = null }) { Text(t("Cancel", "Batal")) }
            },
        )
    }
    if (confirmDelete) {
        RayaAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(t("Delete face data?", "Hapus data wajah?")) },
            text = {
                Text(t(
                    "All face embeddings, names and groupings on this device will be deleted, " +
                        "and automatic grouping will turn off. Photos stay untouched.",
                    "Semua embedding wajah, nama, dan pengelompokan di perangkat ini akan dihapus, " +
                        "dan pengelompokan otomatis dimatikan. Foto tidak berubah."))
            },
            confirmButton = {
                TextButton(onClick = {
                    // Generasi naik dulu: worker yang sedang jalan berhenti
                    // sebelum checkpoint berikutnya membangkitkan data ini.
                    AutoCollectionsState.peopleGeneration++
                    AutoCollections.cancel(appContext)
                    scope.launch(Dispatchers.IO) {
                        saveMutex.withLock { store.clear() }
                        AutoCollectionsState.peopleVersion.value++
                    }
                    AutoCollectionsState.peopleError.value = null
                    AutoCollectionsState.peopleDiagnostic.value = null
                    state = PeopleState()
                    confirmDelete = false
                }) { Text(t("Delete", "Hapus")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(t("Cancel", "Batal")) }
            },
        )
    }
}

@Composable
private fun PersonCard(
    group: PersonGroup,
    cover: MediaItem?,
    actionsEnabled: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onMerge: () -> Unit,
    onToggleHidden: () -> Unit,
) {
    var menu by remember(group.id) { mutableStateOf(false) }
    val name = group.name.ifEmpty { t("Unnamed", "Tanpa nama") }
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                Modifier.size(96.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(role = Role.Button, onClickLabel = name) { onOpen() }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) {
                    val face = group.coverFace?.takeIf { it.itemKey == cover.key }
                    val transform = face?.let { faceCoverTransform(it, cover.width, cover.height) }
                    MediaThumb(
                        cover,
                        Modifier.size(96.dp),
                        contentDescription = null,
                        cornerRadius = 48,
                        sizePx = 288,
                        imageModifier = if (transform != null) {
                            Modifier.graphicsLayer {
                                scaleX = transform.scale
                                scaleY = transform.scale
                                translationX = transform.shiftX * size.width
                                translationY = transform.shiftY * size.height
                            }
                        } else Modifier,
                    )
                } else {
                    RayaIcon(
                        R.drawable.ic_raya_user_circle_light, null, Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (group.hidden) {
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
                            .padding(vertical = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            t("Hidden", "Disembunyikan"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.inverseOnSurface, maxLines = 1)
                    }
                }
            }
            Box {
                IconButton(
                    onClick = { menu = true },
                    enabled = actionsEnabled,
                    modifier = Modifier.size(Bloom.target),
                ) {
                    RayaIcon(
                        R.drawable.ic_raya_dots_three_light,
                        t("Actions for $name", "Aksi untuk $name"), Modifier.size(20.dp))
                }
                RayaDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    RayaDropdownMenuItem(
                        text = { Text(t("Name", "Beri nama")) },
                        onClick = { menu = false; onRename() },
                    )
                    RayaDropdownMenuItem(
                        text = { Text(t("Merge into another person", "Gabung ke orang lain")) },
                        onClick = { menu = false; onMerge() },
                    )
                    RayaDropdownMenuItem(
                        text = {
                            Text(if (group.hidden) t("Show", "Tampilkan")
                                else t("Hide", "Sembunyikan"))
                        },
                        onClick = { menu = false; onToggleHidden() },
                    )
                }
            }
        }
        Text(
            name, style = MaterialTheme.typography.labelLarge, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        Text(
            t("${group.itemKeys.size} photos", "${group.itemKeys.size} foto"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
