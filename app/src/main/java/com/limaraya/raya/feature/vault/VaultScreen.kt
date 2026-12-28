package com.limaraya.raya.feature.vault

import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.t

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.provider.MediaStore
import android.view.WindowManager
import android.widget.MediaController
import android.widget.VideoView
import com.limaraya.raya.ui.components.ActiveRouteBackHandler as BackHandler
import androidx.activity.result.IntentSenderRequest
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.limaraya.raya.R
import com.limaraya.raya.data.AppLock
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.VaultItem
import com.limaraya.raya.data.VaultAlbumCopyProgress
import com.limaraya.raya.data.cleanVaultAlbumLabel
import com.limaraya.raya.data.visibleVaultAlbumMedia
import com.limaraya.raya.data.VaultStore
import com.limaraya.raya.data.VaultRestoreResult
import com.limaraya.raya.data.VaultRestoreDestination
import com.limaraya.raya.data.VaultAvailabilityChange
import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.fullDateLabel
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaDocumentReturned
import com.limaraya.raya.ui.components.RayaDocumentValue
import com.limaraya.raya.ui.components.activity
import com.limaraya.raya.ui.components.consumeRayaDocument
import com.limaraya.raya.ui.components.uri
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Layar Vault terenkripsi.
 *
 * - Gerbang PIN (buat pertama kali dengan konfirmasi) dan/atau biometrik
 *   platform; perangkat tanpa biometrik cukup PIN.
 * - FLAG_SECURE selalu selama layar ini terbuka (screenshot/rekaman dan
 *   pratinjau recents diblokir), dilepas saat keluar. Kunci lagi otomatis
 *   saat composable keluar karena state terbuka tidak disimpan di mana pun.
 * - Tambah dari library: enkripsi + verifikasi dulu, baru minta hapus
 *   asli lewat dialog sistem; menolak hapus berarti item vault tetap ada
 *   dan status "asli masih di library" ditampilkan apa adanya.
 * - Ekspor/impor `.rayavault` berkatasandi untuk pindah perangkat.
 *
 * Catatan koordinator: biometrik butuh izin normal USE_BIOMETRIC di
 * manifest; tanpa itu prompt gagal dan layar jatuh ke PIN saja dengan aman.
 */
/** A device album captured by the caller before navigation, never a live query. */
data class VaultAlbumImport(val label: String, val items: List<MediaItem>)

@Composable
fun VaultScreen(
    items: List<MediaItem>,
    onBack: () -> Unit,
    onChanged: () -> Unit,
    blockScreenshot: Boolean = true,
    keepSecureAfterExit: Boolean = false,
    confirmPermanentDelete: Boolean = true,
    incomingAlbum: VaultAlbumImport? = null,
    onIncomingAlbumHandled: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findActivity() }

    // FLAG_SECURE selama vault terbuka; lepas saat keluar layar.
    val keepSecure by rememberUpdatedState(keepSecureAfterExit)
    DisposableEffect(activity, blockScreenshot) {
        if (blockScreenshot) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (!keepSecure) {
                activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
    // Temp plaintext hanya dibersihkan saat benar-benar keluar layar,
    // bukan tiap perubahan kunci DisposableEffect di atas.
    DisposableEffect(Unit) {
        onDispose { VaultStore.clearTemp(context) }
    }

    var unlocked by remember { mutableStateOf(false) }
    var vaultDisabled by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(context) {
        vaultDisabled = withContext(Dispatchers.IO) { VaultStore.isDisabled(context) }
    }
    var showAvailabilityDialog by remember { mutableStateOf(false) }
    var hasPin by remember { mutableStateOf(AppLock.hasPin(context)) }
    var allowBiometrics by remember { mutableStateOf(AppLock.vaultBiometricsEnabled(context)) }
    val pinRecoveryBlocked by produceState<Boolean?>(initialValue = null, key1 = hasPin) {
        value = if (hasPin) false else withContext(Dispatchers.IO) {
            runCatching { VaultStore.hasProtectedContents(context) }.getOrDefault(true)
        }
    }
    var showAccessSettings by remember { mutableStateOf(false) }
    var selectedVault by remember { mutableStateOf<Set<String>>(emptySet()) }
    var restoreCandidate by remember { mutableStateOf<List<VaultItem>>(emptyList()) }
    var restoreJob by remember { mutableStateOf<Job?>(null) }
    val stopRestore = remember { AtomicBoolean(false) }
    var stoppingRestore by remember { mutableStateOf(false) }
    var vaultItems by remember { mutableStateOf<List<VaultItem>?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var albumCandidate by remember { mutableStateOf<VaultAlbumImport?>(null) }
    var albumJob by remember { mutableStateOf<Job?>(null) }
    var expandedVaultAlbums by remember { mutableStateOf<Set<String>>(emptySet()) }
    val albumStop = remember { AtomicBoolean(false) }
    val albumProgressState = remember { MutableStateFlow<VaultAlbumCopyProgress?>(null) }
    val albumProgress by albumProgressState.collectAsState()
    var stoppingAlbum by remember { mutableStateOf(false) }
    var viewerItem by remember { mutableStateOf<VaultItem?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    // Dialog sistem (hapus asli / SAF) membuat activity berhenti;
    // itu bukan alasan mengunci di tengah alur.
    var expectingSystemUi by remember { mutableStateOf(false) }
    val thumbCache = remember { mutableStateMapOf<String, Bitmap>() }
    val thumbFailed = remember { mutableSetOf<String>() }

    // Auto-lock: aplikasi ke background (bukan dialog sistem) =
    // vault terkunci lagi, thumbnail + temp plaintext dibuang.
    val unlockedNow by rememberUpdatedState(unlocked)
    val expectingNow by rememberUpdatedState(expectingSystemUi)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    val disabled = withContext(Dispatchers.IO) { VaultStore.isDisabled(context) }
                    vaultDisabled = disabled
                    if (disabled) {
                        unlocked = false
                        vaultItems = null
                        viewerItem = null
                    }
                }
            }
            if (event == Lifecycle.Event.ON_STOP &&
                unlockedNow && !expectingNow
            ) {
                unlocked = false
                vaultItems = null
                viewerItem = null
                showPicker = false
                albumCandidate = null
                showAccessSettings = false
                showAvailabilityDialog = false
                showChangePinDialog = false
                showExportDialog = false
                pendingImportUri = null
                menuOpen = false
                selectedVault = emptySet()
                restoreCandidate = emptyList()
                stopRestore.set(true)
                expandedVaultAlbums = emptySet()
                albumStop.set(true)
                albumJob?.cancel()
                albumJob = null
                albumProgressState.value = null
                stoppingAlbum = false
                status = null
                thumbCache.clear()
                thumbFailed.clear()
                VaultStore.clearTemp(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    suspend fun reload() {
        val result = withContext(Dispatchers.IO) { runCatching { VaultStore.list(context) } }
        if (!unlocked) return
        vaultItems = result.getOrElse {
            status = t(
                "Vault could not be read. No files were changed.",
                "Brankas tidak bisa dibaca. Tidak ada file yang diubah.",
            )
            emptyList()
        }
    }

    fun toggleVaultMark(id: String) {
        if (!unlocked || busy != null) return
        selectedVault = if (id in selectedVault) selectedVault - id else selectedVault + id
    }

    fun restoreItems(source: List<VaultItem>, destination: VaultRestoreDestination) {
        if (vaultDisabled != false || !unlocked || busy != null || restoreJob?.isCompleted == false) return
        val snapshot = source.distinctBy(VaultItem::id)
        if (snapshot.isEmpty()) return
        restoreCandidate = emptyList()
        stopRestore.set(false)
        stoppingRestore = false
        busy = t("Restoring 1 of ${snapshot.size}…", "Mengeluarkan 1 dari ${snapshot.size}…")
        restoreJob = scope.launch {
            val moved = linkedSetOf<String>()
            var copied = 0
            var hiddenCopyRetained = 0
            var failed = 0
            var processed = 0
            try {
                for (item in snapshot) {
                    currentCoroutineContext().ensureActive()
                    if (!unlocked || stopRestore.get()) break
                    busy = t(
                        "Restoring ${processed + 1} of ${snapshot.size}…",
                        "Mengeluarkan ${processed + 1} dari ${snapshot.size}…",
                    )
                    val result = withContext(Dispatchers.IO) { VaultStore.restore(context, item, destination) }
                    processed++
                    when (result) {
                        VaultRestoreResult.Moved -> moved += item.id
                        VaultRestoreResult.CopyPublishedEncryptedFileRetained -> {
                            moved += item.id
                            hiddenCopyRetained++
                        }
                        VaultRestoreResult.CopyPublishedVaultRetained -> copied++
                        VaultRestoreResult.Failed -> failed++
                    }
                }
                if (moved.isNotEmpty() || copied > 0) onChanged()
                if (!unlocked) return@launch
                moved.forEach { thumbCache.remove(it) }
                selectedVault -= moved
                if (viewerItem?.id?.let(moved::contains) == true) viewerItem = null
                reload()
                status = buildString {
                    append(t("${moved.size} restored", "${moved.size} keluar dari Brankas"))
                    if (copied > 0) append(t(" · $copied copied, still in Vault", " · $copied tersalin, masih di Brankas"))
                    if (hiddenCopyRetained > 0) append(t(" · $hiddenCopyRetained encrypted files retained", " · $hiddenCopyRetained file terenkripsi tertinggal"))
                    if (failed > 0) append(t(" · $failed failed and kept", " · $failed gagal dan tetap di Brankas"))
                    val remaining = snapshot.size - processed
                    if (remaining > 0) append(t(" · $remaining not processed", " · $remaining belum diproses"))
                }
            } finally {
                busy = null
                stoppingRestore = false
                restoreJob = null
            }
        }
    }

    LaunchedEffect(unlocked) {
        if (unlocked) {
            // A delete consent whose callback was lost (lock, process
            // death) is settled from MediaStore truth here, never by
            // relaunching consent. Notice only when labels actually change.
            val reconciled = withContext(Dispatchers.IO) {
                VaultStore.reconcilePendingDeleteOriginals(context)
            }
            if (unlocked && reconciled > 0) {
                status = t(
                    "Checked the earlier delete request: " +
                        I18n.count(reconciled, "original was", "originals were", "file asli") +
                        " already gone from the device, so Vault labels were updated.",
                    "Permintaan hapus sebelumnya sudah diperiksa: " +
                        I18n.count(reconciled, "file asli", "file asli", "file asli") +
                        " ternyata sudah tidak ada di perangkat, label Vault diperbarui.",
                )
            } else if (unlocked && reconciled < 0) {
                status = t(
                    "An earlier delete request couldn't be verified. " +
                        "Originals keep their \"still in the library\" label.",
                    "Permintaan hapus sebelumnya tidak bisa diverifikasi. " +
                        "File asli tetap berlabel \"masih ada di library\".",
                )
            }
            reload()
        }
    }

    fun prepareAlbum(batch: VaultAlbumImport) {
        val available = visibleVaultAlbumMedia(batch.items)
        if (available.isEmpty()) {
            status = t("No local photos or videos in this album.", "Tidak ada foto atau video lokal di album ini.")
            return
        }
        val label = cleanVaultAlbumLabel(batch.label).ifEmpty { t("Album copy", "Salinan album") }
        showPicker = false
        albumCandidate = VaultAlbumImport(label, available)
    }

    LaunchedEffect(unlocked, incomingAlbum, busy) {
        // Do not read or show counts and labels until the existing gate opens.
        if (vaultDisabled == false && unlocked && incomingAlbum != null && busy == null && albumProgressState.value == null) {
            prepareAlbum(incomingAlbum)
            onIncomingAlbumHandled()
        }
    }

    fun copyPreparedAlbum(batch: VaultAlbumImport) {
        if (!unlocked || albumProgressState.value != null || busy != null) return
        albumCandidate = null
        albumStop.set(false)
        stoppingAlbum = false
        albumProgressState.value = VaultAlbumCopyProgress(batch.items.size)
        albumJob = scope.launch {
            val result = withContext(Dispatchers.IO) {
                val running = currentCoroutineContext()
                try {
                    VaultStore.copyAlbum(
                        context, batch.label, batch.items,
                        stopRequested = { albumStop.get() || !running.isActive },
                        onProgress = { if (running.isActive) albumProgressState.value = it },
                    )
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    null
                }
            }
            if (!unlocked) return@launch
            albumProgressState.value = null
            stoppingAlbum = false
            status = if (result == null) {
                t("Can't copy the album. Originals were kept.", "Album gagal disalin. File asli tetap utuh.")
            } else buildString {
                append(t("${result.copied} copied", "${result.copied} disalin"))
                if (result.failed != 0) append(t(", ${result.failed} failed", ", ${result.failed} gagal"))
                if (result.skipped != 0) append(t(", ${result.skipped} already in Vault", ", ${result.skipped} sudah di Brankas"))
                if (result.remaining != 0) append(t(", ${result.remaining} not processed", ", ${result.remaining} belum diproses"))
                append(t(". Originals kept.", ". File asli tetap ada."))
            }
            reload()
            onChanged()
            albumJob = null
        }
    }

    // --- Broker di atas gerbang kunci: hapus asli, ekspor, impor ---------
    // Hasil hanya dikonsumsi saat aplikasi terautentikasi DAN Vault
    // terbuka; hasil yang menunggu membuka lagi dialognya sesudah unlock,
    // dan yang kedaluwarsa jadi pemberitahuan interupsi eksplisit.
    val documentHost = LocalRayaDocumentPicker.current
    val vaultTransportActive = documentHost?.transportOwner in
        setOf("vault-delete", "vault-export", "vault-import")
    LaunchedEffect(vaultTransportActive) { expectingSystemUi = vaultTransportActive }

    fun receiveDelete(result: RayaDocumentReturned<RayaDocumentValue>) {
        val host = documentHost ?: return
        val ids = host.takeDraft<Set<String>>("vault-delete", result.request.token)
        val approved = result.activity?.resultCode == Activity.RESULT_OK
        if (!host.canProcess(result.request)) {
            // Jurnal tetap ada; reconcile saat unlock berikutnya yang
            // memutuskan dari keberadaan asli, bukan tebakan.
            status = t(
                "Access changed. The Vault will re-check the originals " +
                    "next time it opens.",
                "Akses berubah. Vault akan memeriksa ulang file asli " +
                    "saat dibuka lagi.",
            )
            return
        }
        scope.launch {
            if (!ids.isNullOrEmpty()) {
                withContext(Dispatchers.IO) {
                    if (approved) {
                        runCatching {
                            VaultStore.setOriginalRemaining(context, ids, remaining = false)
                        }
                    }
                    VaultStore.clearPendingDelete(context, ids)
                }
            } else {
                // Draft hilang (kedaluwarsa/proses mati): jurnal yang
                // memutuskan lewat reconcile, bukan callback ini.
                withContext(Dispatchers.IO) {
                    VaultStore.reconcilePendingDeleteOriginals(context)
                }
            }
            status = if (approved) {
                t(
                    "Added to the vault, and the originals were deleted " +
                        "from the device.",
                    "Berhasil masuk Brankas dan file asli sudah dihapus " +
                        "dari perangkat.",
                )
            } else {
                // Jujur: salinan terenkripsi ada, tetapi asli masih di library.
                t(
                    "Added to the vault, but deletion was cancelled: " +
                        "the originals are still in the library.",
                    "Masuk Brankas berhasil, tetapi penghapusan dibatalkan: " +
                        "file asli masih ada di library.",
                )
            }
            reload()
            onChanged()
        }
    }

    fun receiveExport(result: RayaDocumentReturned<RayaDocumentValue>) {
        val host = documentHost ?: return
        // Kata sandi hanya hidup sebagai CharArray di slot draft broker,
        // tidak pernah di state compose; diambil = slot dibersihkan.
        val password = host.takeDraft<CharArray>("vault-export", result.request.token)
        val uri = result.uri
        if (uri == null || password == null || !host.canProcess(result.request)) {
            password?.fill('\u0000')
            status = when {
                uri == null -> t("Export cancelled.", "Ekspor dibatalkan.")
                password == null -> t(
                    "Export cancelled: the password was lost midway. " +
                        "The chosen file may be empty; try again.",
                    "Ekspor batal: kata sandi hilang di tengah jalan. " +
                        "Berkas pilihan mungkin masih kosong; coba lagi.",
                )
                else -> t(
                    "Access changed, so nothing was exported. " +
                        "The chosen file may be empty; try again.",
                    "Akses berubah, jadi tidak ada yang diekspor. " +
                        "Berkas pilihan mungkin masih kosong; coba lagi.",
                )
            }
            return
        }
        busy = t("Encrypting vault export…", "Mengenkripsi ekspor Brankas…")
        scope.launch {
            val count = try {
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            VaultStore.exportTo(context, password, out)
                        } ?: -1
                    }.getOrDefault(-1)
                }
            } finally {
                password.fill('\u0000')
            }
            busy = null
            if (count < 0) {
                // Berkas parsial jangan ditinggal menyerupai ekspor utuh.
                runCatching {
                    android.provider.DocumentsContract.deleteDocument(
                        context.contentResolver, uri,
                    )
                }
            }
            status = if (count >= 0) {
                t("Export done: ", "Ekspor selesai: ") +
                    I18n.count(count, "item", "items", "item") + t(
                        " in the .rayavault file. Keep the password safe — " +
                            "without it the file can't be opened.",
                        " dalam berkas .rayavault. Simpan kata sandinya " +
                            "baik-baik, tanpa itu berkas tidak bisa dibuka.",
                    )
            } else {
                t(
                    "Export failed, and the incomplete destination file " +
                        "was deleted.",
                    "Ekspor gagal dan berkas tujuan yang tidak lengkap " +
                        "sudah dihapus.",
                )
            }
        }
    }

    fun receiveImport(result: RayaDocumentReturned<RayaDocumentValue>) {
        val host = documentHost ?: return
        val uri = result.uri ?: return
        if (!host.canProcess(result.request)) {
            status = t(
                "Access changed, so the vault file wasn't opened. Try again.",
                "Akses berubah, jadi berkas Brankas tidak dibuka. Coba lagi.",
            )
            return
        }
        // Dialog kata sandi membuka lagi sekarang Vault sudah terbuka.
        pendingImportUri = uri
    }

    val returnedDelete = if (unlocked) documentHost?.result("vault-delete") else null
    LaunchedEffect(returnedDelete?.request?.token, unlocked) {
        val host = documentHost ?: return@LaunchedEffect
        val token = returnedDelete?.request?.token ?: return@LaunchedEffect
        val result = consumeRayaDocument(host, "vault-delete", token, lifecycleOwner.lifecycle)
            ?: return@LaunchedEffect
        receiveDelete(result)
    }
    val returnedExport = if (unlocked) documentHost?.result("vault-export") else null
    LaunchedEffect(returnedExport?.request?.token, unlocked) {
        val host = documentHost ?: return@LaunchedEffect
        val token = returnedExport?.request?.token ?: return@LaunchedEffect
        val result = consumeRayaDocument(host, "vault-export", token, lifecycleOwner.lifecycle)
            ?: return@LaunchedEffect
        receiveExport(result)
    }
    val returnedImport = if (unlocked) documentHost?.result("vault-import") else null
    LaunchedEffect(returnedImport?.request?.token, unlocked) {
        val host = documentHost ?: return@LaunchedEffect
        val token = returnedImport?.request?.token ?: return@LaunchedEffect
        val result = consumeRayaDocument(host, "vault-import", token, lifecycleOwner.lifecycle)
            ?: return@LaunchedEffect
        receiveImport(result)
    }

    BackHandler(enabled = viewerItem != null || showPicker || albumCandidate != null ||
        albumProgress != null || incomingAlbum != null || selectedVault.isNotEmpty() || busy != null
    ) {
        when {
            albumProgress != null || busy != null -> Unit
            selectedVault.isNotEmpty() -> selectedVault = emptySet()
            albumCandidate != null -> albumCandidate = null
            viewerItem != null -> viewerItem = null
            showPicker -> showPicker = false
            incomingAlbum != null -> { onIncomingAlbumHandled(); onBack() }
        }
    }

    Box(Modifier.fillMaxSize()) {
        when {
            vaultDisabled == null -> GalleryLoading(
                Modifier.fillMaxSize(), t("Loading Vault", "Memuat Brankas"))

            vaultDisabled == true -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(t("Vault is off", "Brankas nonaktif"), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (hasPin) t("Your Vault PIN is still saved on this device.", "PIN Brankas tetap tersimpan di perangkat ini.")
                    else t("The original Vault PIN is unavailable. No files were changed.", "PIN asli Brankas tidak tersedia. Tidak ada file yang diubah."),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Button(enabled = hasPin, onClick = { showAvailabilityDialog = true }) {
                    Text(t("Enable Vault", "Aktifkan Brankas"))
                }
                TextButton(onClick = { if (incomingAlbum != null) onIncomingAlbumHandled(); onBack() }) {
                    Text(t("Back", "Kembali"))
                }
            }

            !unlocked && !hasPin && pinRecoveryBlocked == null -> GalleryLoading(
                Modifier.fillMaxSize(), t("Loading Vault", "Memuat Brankas"))

            !unlocked && !hasPin && pinRecoveryBlocked == true -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(t("Vault stays locked", "Brankas tetap terkunci"), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(t("The original PIN is unavailable. Existing files are kept; Raya won't reset access silently.",
                    "PIN asli tidak tersedia. File tetap disimpan; Raya tidak mereset akses otomatis."),
                    textAlign = TextAlign.Center)
                TextButton(onClick = { if (incomingAlbum != null) onIncomingAlbumHandled(); onBack() }) {
                    Text(t("Back", "Kembali"))
                }
            }

            !unlocked -> PinGate(
                setup = !hasPin,
                allowBiometrics = allowBiometrics,
                onBack = {
                    if (incomingAlbum != null) onIncomingAlbumHandled()
                    onBack()
                },
                onUnlocked = {
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        hasPin = true
                        unlocked = true
                    }
                },
            )

            showPicker -> VaultPicker(
                items = items,
                alreadyInVaultKeys = vaultItems.orEmpty().mapNotNull { it.sourceKey }.toSet(),
                busy = busy != null,
                onClose = { showPicker = false },
                onAlbumSelected = ::prepareAlbum,
                onConfirm = { selected ->
                    showPicker = false
                    busy = t("Encrypting into the vault…", "Mengenkripsi ke Brankas…")
                    scope.launch {
                        val added = ArrayList<Pair<VaultItem, Uri>>()
                        var failed = 0
                        selected.forEachIndexed { index, media ->
                            busy = t(
                                "Encrypting ${index + 1} of ${selected.size}…",
                                "Mengenkripsi ${index + 1} dari ${selected.size}…",
                            )
                            val vaultItem = withContext(Dispatchers.IO) {
                                VaultStore.add(context, media)
                            }
                            if (vaultItem == null) failed++ else {
                                added += vaultItem to media.uri
                            }
                        }
                        busy = null
                        reload()
                        onChanged()
                        if (added.isEmpty()) {
                            status = t(
                                "Couldn't add to the vault. " +
                                    "The originals weren't touched.",
                                "Gagal memasukkan ke Brankas. " +
                                    "File asli tidak disentuh.",
                            )
                        } else {
                            if (failed > 0) {
                                status = I18n.count(
                                    failed,
                                    "item",
                                    "items",
                                    "item",
                                ) + t(
                                    " couldn't be encrypted and stayed " +
                                        "in the library.",
                                    " gagal dienkripsi dan tetap di library.",
                                )
                            }
                            // Enkripsi terverifikasi. Jurnal dulu, baru
                            // minta sistem menghapus file asli: callback
                            // yang hilang tetap bisa di-reconcile.
                            val deleteIds = added.map { it.first.id }.toSet()
                            busy = t(
                                "Preparing the delete request…",
                                "Menyiapkan permintaan hapus…",
                            )
                            val journaled = withContext(Dispatchers.IO) {
                                VaultStore.journalPendingDelete(context, deleteIds)
                            }
                            val launched = journaled && runCatching {
                                val pendingIntent = MediaStore.createDeleteRequest(
                                    context.contentResolver,
                                    added.map { it.second },
                                )
                                expectingSystemUi = true
                                documentHost?.launchConsent(
                                    "vault-delete",
                                    IntentSenderRequest.Builder(
                                        pendingIntent.intentSender,
                                    ).build(),
                                    draftPayload = deleteIds,
                                ) == true
                            }.getOrDefault(false)
                            busy = null
                            if (!launched) {
                                expectingSystemUi = false
                                if (journaled) {
                                    withContext(Dispatchers.IO) {
                                        VaultStore.clearPendingDelete(context, deleteIds)
                                    }
                                }
                                status = t(
                                    "Added to the vault, but the request to " +
                                        "delete the originals couldn't be " +
                                        "created: the originals are still " +
                                        "in the library.",
                                    "Masuk Brankas berhasil, tetapi permintaan " +
                                        "hapus asli gagal dibuat: file asli " +
                                        "masih ada di library.",
                                )
                            }
                        }
                    }
                },
            )

            else -> Column(Modifier.fillMaxSize()) {
                // --- Bilah atas -------------------------------------------
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        enabled = busy == null,
                        onClick = { if (selectedVault.isEmpty()) onBack() else selectedVault = emptySet() },
                    ) {
                        RayaIcon(
                            if (selectedVault.isEmpty()) R.drawable.ic_arrow_back else R.drawable.ic_close,
                            t("Back", "Kembali").takeIf { selectedVault.isEmpty() } ?: t("Clear selection", "Hapus pilihan"),
                        )
                    }
                    Column(Modifier.weight(1f).padding(start = 4.dp)) {
                        Text(
                            if (selectedVault.isEmpty()) t("Vault", "Brankas")
                            else t("${selectedVault.size} selected", "${selectedVault.size} dipilih"),
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            if (selectedVault.isNotEmpty()) t("Select items to restore", "Pilih item untuk dikembalikan")
                            else vaultItems?.let {
                                I18n.count(
                                    it.size,
                                    "encrypted item",
                                    "encrypted items",
                                    "item terenkripsi",
                                )
                            } ?: t("Loading…", "Memuat…"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (selectedVault.isNotEmpty()) {
                        IconButton(enabled = busy == null, onClick = {
                            restoreCandidate = vaultItems.orEmpty().filter { it.id in selectedVault }
                        }) {
                            RayaIcon(R.drawable.ic_restore_from_trash, t("Restore selected", "Keluarkan pilihan"))
                        }
                    } else {
                        IconButton(enabled = busy == null, onClick = { showPicker = true }) {
                            RayaIcon(R.drawable.ic_raya_plus_regular, t("Add to Vault", "Tambah ke Brankas"))
                        }
                        Box {
                            IconButton(enabled = busy == null, onClick = { menuOpen = true }) {
                                RayaIcon(
                                    R.drawable.ic_raya_dots_three_light,
                                    t("Vault menu", "Menu Brankas"),
                                )
                            }
                            RayaDropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                            ) {
                                RayaDropdownMenuItem(
                                    text = { Text(t("Export vault (.rayavault)", "Ekspor Brankas (.rayavault)")) },
                                    onClick = { menuOpen = false; showExportDialog = true },
                                )
                                RayaDropdownMenuItem(
                                    text = { Text(t("Import vault", "Impor Brankas")) },
                                    onClick = {
                                        menuOpen = false
                                        expectingSystemUi = true
                                        val launched = documentHost?.launch(
                                            "vault-import", RayaDocumentKind.Open,
                                            mimeTypes = arrayOf("*/*"),
                                        ) == true
                                        if (!launched) {
                                            expectingSystemUi = false
                                            status = t(
                                                "Another system dialog is still open. " +
                                                    "Finish it, then import again.",
                                                "Dialog sistem lain masih terbuka. " +
                                                    "Selesaikan dulu, lalu impor lagi.",
                                            )
                                        }
                                    },
                                )
                                RayaDropdownMenuItem(
                                    text = { Text(t("Vault access", "Akses Brankas")) },
                                    onClick = { menuOpen = false; showAccessSettings = true },
                                )
                                RayaDropdownMenuItem(
                                    text = { Text(t("Lock now", "Kunci sekarang")) },
                                    onClick = {
                                        menuOpen = false
                                        expandedVaultAlbums = emptySet()
                                        selectedVault = emptySet()
                                        restoreCandidate = emptyList()
                                        showAccessSettings = false
                                        albumCandidate = null
                                        status = null
                                        unlocked = false
                                        vaultItems = null
                                        viewerItem = null
                                        thumbCache.clear()
                                        thumbFailed.clear()
                                        VaultStore.clearTemp(context)
                                    },
                                )
                            }
                        }
                    }
                }

                status?.let { message ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                message,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            IconButton(onClick = { status = null }) {
                                RayaIcon(
                                    R.drawable.ic_close,
                                    t("Close message", "Tutup pesan"),
                                )
                            }
                        }
                    }
                }

                // --- Isi ---------------------------------------------------
                val current = vaultItems
                val grouped = remember(current) { current.orEmpty().groupBy { it.albumId } }
                when {
                    current == null -> GalleryLoading(
                        Modifier.fillMaxSize(), t("Loading Vault", "Memuat Brankas"))
                    current.isEmpty() -> VaultEmptyState(
                        onAdd = { showPicker = true },
                    )
                    else -> BoxWithConstraints(Modifier.fillMaxSize()) {
                        val count = (maxWidth.value / 108f).toInt().coerceIn(3, 7)
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(count),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            grouped.forEach { (albumId, group) ->
                                if (albumId != null) {
                                    val expanded = albumId in expandedVaultAlbums
                                    item(key = "vault-album-$albumId", span = { GridItemSpan(maxLineSpan) }) {
                                        VaultAlbumRow(
                                            title = group.first().albumLabel ?: t("Album copy", "Salinan album"),
                                            count = group.size,
                                            expanded = expanded,
                                            onClick = {
                                                if (busy == null) {
                                                    expandedVaultAlbums = if (expanded) expandedVaultAlbums - albumId
                                                    else expandedVaultAlbums + albumId
                                                }
                                            },
                                            onRestore = if (busy == null && selectedVault.isEmpty()) {
                                                { restoreCandidate = group.toList() }
                                            } else null,
                                        )
                                    }
                                }
                                if (albumId == null || albumId in expandedVaultAlbums) {
                                    items(group, key = { it.id }) { item ->
                                        VaultCell(
                                            item = item,
                                            cache = thumbCache,
                                            failed = thumbFailed,
                                            selectedNow = item.id in selectedVault,
                                            enabled = busy == null,
                                            onClick = {
                                                if (selectedVault.isEmpty()) viewerItem = item else toggleVaultMark(item.id)
                                            },
                                            onMark = { toggleVaultMark(item.id) },
                                        )
                                    }
                                }
                            }
                            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(24.dp)) }
                        }
                    }
                }
            }
        }

        if (unlocked && restoreCandidate.isNotEmpty()) {
            val snapshot = restoreCandidate
            VaultRestoreDialog(
                count = snapshot.size,
                onDismiss = { restoreCandidate = emptyList() },
                onRestore = { destination -> restoreItems(snapshot, destination) },
            )
        }

        if (unlocked) albumCandidate?.let { batch ->
            RayaAlertDialog(
                onDismissRequest = { albumCandidate = null },
                icon = { RayaIcon(R.drawable.ic_shield, null) },
                title = { Text(t("Copy album to Vault?", "Salin album ke Brankas?")) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(batch.label, style = MaterialTheme.typography.titleMedium)
                        Text(I18n.count(batch.items.size, "local item", "local items", "item lokal"))
                        Text(t("Copies are encrypted. Originals remain visible in the gallery.",
                            "Salinan dienkripsi. File asli tetap terlihat di galeri."))
                    }
                },
                confirmButton = {
                    Button(onClick = { copyPreparedAlbum(batch) }) { Text(t("Copy album", "Salin album")) }
                },
                dismissButton = {
                    TextButton(onClick = { albumCandidate = null }) { Text(t("Cancel", "Batal")) }
                },
            )
        }
        if (unlocked) albumProgress?.let { progress ->
            RayaAlertDialog(
                onDismissRequest = {},
                title = { Text(t("Copying album", "Menyalin album")) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { if (progress.total > 0) progress.attempted.toFloat() / progress.total else 0f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(t("${progress.attempted} of ${progress.total} checked",
                            "${progress.attempted} dari ${progress.total} diperiksa"))
                        if (stoppingAlbum) Text(t("Stopping after the current file…", "Berhenti setelah file ini…"))
                    }
                },
                confirmButton = {
                    TextButton(enabled = !stoppingAlbum, onClick = {
                        stoppingAlbum = true
                        albumStop.set(true)
                    }) { Text(t("Stop", "Berhenti")) }
                },
            )
        }

        // --- Viewer --------------------------------------------------------
        viewerItem?.let { item ->
            VaultViewer(
                item = item,
                busy = busy != null,
                onClose = { viewerItem = null },
                onRestore = { viewerItem = null; restoreCandidate = listOf(item) },
                onDelete = {
                    busy = t("Deleting from the vault…", "Menghapus dari Brankas…")
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            VaultStore.delete(context, item)
                        }
                        busy = null
                        if (ok) {
                            viewerItem = null
                            thumbCache.remove(item.id)
                            status = t(
                                "Permanently deleted from the vault.",
                                "Terhapus permanen dari Brankas.",
                            )
                            reload()
                            onChanged()
                        } else {
                            status = t(
                                "Couldn't delete from the vault.",
                                "Gagal menghapus dari Brankas.",
                            )
                        }
                    }
                },
            )
        }

        // --- Dialog ekspor -------------------------------------------------
        if (unlocked && showExportDialog) {
            ExportPasswordDialog(
                onDismiss = { showExportDialog = false },
                onConfirm = { password ->
                    showExportDialog = false
                    if (vaultItems.isNullOrEmpty()) {
                        status = t(
                            "The vault is empty, nothing to export.",
                            "Brankas kosong, tidak ada yang diekspor.",
                        )
                    } else {
                        val chars = password.toCharArray()
                        expectingSystemUi = true
                        val launched = documentHost?.launchWithDraft(
                            "vault-export", RayaDocumentKind.Octet,
                            name = "raya-vault.rayavault",
                            draftPayload = chars,
                        ) == true
                        if (!launched) {
                            // Launch ditolak: draft tidak tersimpan, jadi
                            // salinan ini wajib dihapus di sini.
                            chars.fill('\u0000')
                            expectingSystemUi = false
                            status = t(
                                "Another system dialog is still open. " +
                                    "Finish it, then export again.",
                                "Dialog sistem lain masih terbuka. " +
                                    "Selesaikan dulu, lalu ekspor lagi.",
                            )
                        }
                    }
                },
            )
        }

        // --- Dialog impor --------------------------------------------------
        if (unlocked) pendingImportUri?.let { uri ->
            ImportPasswordDialog(
                onDismiss = { pendingImportUri = null },
                onConfirm = { password ->
                    pendingImportUri = null
                    busy = t("Opening vault file…", "Membuka berkas Brankas…")
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                context.contentResolver.openInputStream(uri)?.use { input ->
                                    VaultStore.importFrom(context, password, input)
                                }
                            }.getOrNull()
                        }
                        busy = null
                        if (result == null) {
                            status = t(
                                "Import failed: wrong password, or the file " +
                                    "isn't a valid .rayavault.",
                                "Impor gagal: kata sandi salah atau berkas " +
                                    "bukan .rayavault yang valid.",
                            )
                        } else {
                            status = buildString {
                                append(t("Import done: ", "Impor selesai: "))
                                append(
                                    I18n.count(
                                        result.first,
                                        "item",
                                        "items",
                                        "item",
                                    ),
                                )
                                append(
                                    t(
                                        " added to the vault",
                                        " masuk Brankas",
                                    ),
                                )
                                if (result.second > 0) {
                                    append(", ")
                                    append(
                                        I18n.count(
                                            result.second,
                                            "item",
                                            "items",
                                            "item",
                                        ),
                                    )
                                    append(
                                        t(
                                            " skipped (already there or damaged)",
                                            " dilewati (sudah ada atau rusak)",
                                        ),
                                    )
                                }
                                append(".")
                            }
                            reload()
                            onChanged()
                        }
                    }
                },
            )
        }

        if (unlocked && showAccessSettings) {
            VaultAccessDialog(
                allowBiometrics = allowBiometrics,
                onDismiss = { showAccessSettings = false },
                onBiometricsChanged = { allowBiometrics = it },
                onChangePin = { showAccessSettings = false; showChangePinDialog = true },
                canDisable = vaultItems?.isEmpty() == true && busy == null && albumProgress == null,
                onDisable = { showAccessSettings = false; showAvailabilityDialog = true },
            )
        }

        if (showAvailabilityDialog && (unlocked || vaultDisabled == true)) {
            VaultAvailabilityDialog(
                enable = vaultDisabled == true,
                onDismiss = { showAvailabilityDialog = false },
                onChanged = { enabled ->
                    showAvailabilityDialog = false
                    showAccessSettings = false
                    vaultDisabled = !enabled
                    unlocked = false
                    vaultItems = null
                    viewerItem = null
                    status = null
                    selectedVault = emptySet()
                    restoreCandidate = emptyList()
                    thumbCache.clear()
                    thumbFailed.clear()
                },
            )
        }

        // --- Dialog ganti PIN ----------------------------------------------
        if (unlocked && showChangePinDialog) {
            ChangePinDialog(
                onDismiss = { showChangePinDialog = false },
                onDone = { message ->
                    showChangePinDialog = false
                    allowBiometrics = AppLock.vaultBiometricsEnabled(context)
                    status = message
                },
            )
        }

        // --- Overlay sibuk ---------------------------------------------------
        if (unlocked) busy?.let { message ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(shape = RoundedCornerShape(20.dp)) {
                    Row(
                        Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Column(Modifier.weight(1f, fill = false)) {
                            Text(message, style = MaterialTheme.typography.bodyLarge)
                            if (restoreJob != null) {
                                TextButton(enabled = !stoppingRestore, onClick = {
                                    stopRestore.set(true)
                                    stoppingRestore = true
                                }) { Text(if (stoppingRestore) t("Stopping…", "Menghentikan…") else t("Stop after this item", "Berhenti setelah item ini")) }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Gerbang PIN + biometrik
// ---------------------------------------------------------------------------

@Composable
private fun VaultAvailabilityDialog(
    enable: Boolean,
    onDismiss: () -> Unit,
    onChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    RayaAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (enable) t("Enable Vault", "Aktifkan Brankas") else t("Disable Vault", "Nonaktifkan Brankas")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (enable) t("Confirm your existing PIN.", "Konfirmasi PIN Brankas yang sudah ada.")
                    else t("Vault can only be disabled when empty. No files or credentials will be deleted.",
                        "Brankas hanya bisa dinonaktifkan saat kosong. File dan PIN tidak dihapus."))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { ch -> ch in '0'..'9' }.take(8); message = null },
                    label = { Text(t("Vault PIN", "PIN Brankas")) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && pin.length >= 4, onClick = {
                val submitted = pin
                pin = ""
                busy = true
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching { VaultStore.changeAvailability(context, submitted, enable) }
                            .getOrDefault(VaultAvailabilityChange.Unverified)
                    }
                    busy = false
                    when (result) {
                        VaultAvailabilityChange.Changed -> onChanged(enable)
                        VaultAvailabilityChange.IncorrectPin ->
                            message = t("PIN not verified. Check it or wait if attempts are limited.",
                                "PIN belum terverifikasi. Cek PIN atau tunggu bila percobaan dibatasi.")
                        VaultAvailabilityChange.NotEmpty ->
                            message = t("Vault still contains data. Nothing was deleted.",
                                "Brankas masih berisi data. Tidak ada yang dihapus.")
                        VaultAvailabilityChange.Unverified ->
                            message = t("Vault's safe state could not be verified. The request was not completed.",
                                "Kondisi aman Brankas tidak bisa diverifikasi. Permintaan tidak diselesaikan.")
                    }
                }
            }) { Text(if (enable) t("Enable", "Aktifkan") else t("Disable", "Nonaktifkan")) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(t("Cancel", "Batal")) } },
    )
}

@Composable
private fun VaultRestoreDialog(
    count: Int,
    onDismiss: () -> Unit,
    onRestore: (VaultRestoreDestination) -> Unit,
) {
    var destination by remember { mutableStateOf(VaultRestoreDestination.Raya) }
    RayaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Restore $count items?", "Keluarkan $count item?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t("Restored files are visible in your gallery. Failed items stay in Vault.",
                    "File yang berhasil dikeluarkan akan terlihat di galeri. Item yang gagal tetap di Brankas."))
                VaultRestoreDestination.entries.forEach { option ->
                    val isSelected = option == destination
                    Row(
                        Modifier.fillMaxWidth().selectable(
                            selected = isSelected, role = Role.RadioButton, onClick = { destination = option },
                        ).padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RayaIcon(if (isSelected) R.drawable.ic_check else R.drawable.ic_photo_album, null)
                        Column {
                            Text(if (option == VaultRestoreDestination.Raya) "Raya" else t("Camera", "Kamera"))
                            Text(
                                if (option == VaultRestoreDestination.Raya) "Pictures/Raya · Movies/Raya" else "DCIM/Camera",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onRestore(destination) }) { Text(t("Restore", "Keluarkan")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) } },
    )
}

@Composable
private fun VaultAccessDialog(
    allowBiometrics: Boolean,
    onDismiss: () -> Unit,
    onBiometricsChanged: (Boolean) -> Unit,
    onChangePin: () -> Unit,
    canDisable: Boolean,
    onDisable: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var pin by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var signal by remember { mutableStateOf<android.os.CancellationSignal?>(null) }
    val available = isBiometricAvailable(context)
    DisposableEffect(Unit) { onDispose { signal?.cancel() } }

    fun persist(value: Boolean) {
        scope.launch {
            val saved = withContext(Dispatchers.IO) { AppLock.setVaultBiometricsEnabled(context, value) }
            busy = false
            if (saved) onBiometricsChanged(value)
            else error = t("Vault access setting could not be saved.", "Pengaturan akses Brankas tidak bisa disimpan.")
        }
    }

    RayaAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(t("Vault access", "Akses Brankas")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (allowBiometrics) t("PIN + optional biometrics", "PIN + biometrik opsional") else t("PIN only", "Hanya PIN"),
                    style = MaterialTheme.typography.titleMedium)
                Text(when {
                    allowBiometrics -> t("PIN still works. Biometrics never open automatically.", "PIN tetap bisa dipakai. Biometrik tidak dibuka otomatis.")
                    !available -> t("Strong biometrics are not configured on this device.", "Biometrik kuat belum disiapkan di perangkat ini.")
                    else -> t("Enter your Vault PIN to enable biometrics on this device.", "Masukkan PIN Brankas untuk mengaktifkan biometrik di perangkat ini.")
                })
                if (!allowBiometrics && available) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter { char -> char in '0'..'9' }.take(8); error = null },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(t("Vault PIN", "PIN Brankas")) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        enabled = !busy,
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                TextButton(enabled = !busy, onClick = onChangePin) { Text(t("Change PIN", "Ganti PIN")) }
                TextButton(
                    enabled = !busy && canDisable,
                    onClick = onDisable,
                ) { Text(t("Disable Vault", "Nonaktifkan Brankas")) }
                if (!canDisable) {
                    Text(t("Vault must be empty to turn it off.", "Brankas harus kosong sebelum dinonaktifkan."),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && (allowBiometrics || (available && pin.length >= 4)),
                onClick = {
                    busy = true
                    error = null
                    if (allowBiometrics) persist(false)
                    else {
                        val entered = pin
                        pin = ""
                        scope.launch {
                            val verified = withContext(Dispatchers.IO) {
                                runCatching { AppLock.verifyPin(context, entered) }.getOrDefault(false)
                            }
                            if (!verified || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                                busy = false
                                error = t("PIN not verified. Check it or wait if attempts are limited.",
                                    "PIN belum terverifikasi. Cek PIN atau tunggu bila percobaan dibatasi.")
                            } else {
                                signal?.cancel()
                                val challenge = android.os.CancellationSignal()
                                signal = challenge
                                promptBiometric(
                                    context,
                                    signal = challenge,
                                    onSuccess = {
                                        if (!challenge.isCanceled && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) persist(true)
                                        else busy = false
                                    },
                                    onError = {
                                        if (!challenge.isCanceled) {
                                            busy = false
                                            error = t("Biometrics weren't enabled.", "Biometrik tidak diaktifkan.")
                                        }
                                    },
                                    onCancel = { busy = false },
                                )
                            }
                        }
                    }
                },
            ) { Text(if (allowBiometrics) t("Use PIN only", "Pakai PIN saja") else t("Enable biometrics", "Aktifkan biometrik")) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(t("Close", "Tutup")) } },
    )
}

@Composable
private fun PinGate(
    setup: Boolean,
    allowBiometrics: Boolean,
    onBack: () -> Unit,
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var lockoutMs by remember { mutableStateOf(AppLock.lockoutRemainingMs(context)) }
    val biometricAvailable = allowBiometrics && isBiometricAvailable(context)

    LaunchedEffect(lockoutMs) {
        while (lockoutMs > 0) {
            delay(500)
            lockoutMs = AppLock.lockoutRemainingMs(context)
        }
    }

    var biometricSignal by remember { mutableStateOf<android.os.CancellationSignal?>(null) }
    DisposableEffect(allowBiometrics) {
        onDispose { biometricSignal?.cancel(); biometricSignal = null }
    }

    fun submit() {
        if (pin.length < 4 || checking) return
        error = null
        when {
            setup && firstPin == null -> {
                firstPin = pin
                pin = ""
            }
            setup -> {
                if (pin != firstPin) {
                    error = t(
                        "The confirmation PIN doesn't match. Start over.",
                        "PIN konfirmasi tidak sama. Ulangi dari awal.",
                    )
                    firstPin = null
                    pin = ""
                } else {
                    checking = true
                    scope.launch {
                        val saved = runCatching {
                            withContext(Dispatchers.IO) {
                                AppLock.setPin(context, pin)
                            }
                        }.getOrDefault(false)
                        checking = false
                        if (saved) {
                            onUnlocked()
                        } else {
                            error = t(
                                "Couldn't save the PIN. Try again.",
                                "PIN gagal disimpan. Coba lagi.",
                            )
                            firstPin = null
                            pin = ""
                        }
                    }
                }
            }
            else -> {
                checking = true
                scope.launch {
                    val ok = runCatching {
                        withContext(Dispatchers.IO) {
                            AppLock.verifyPin(context, pin)
                        }
                    }.getOrDefault(false)
                    checking = false
                    if (ok) {
                        onUnlocked()
                    } else {
                        pin = ""
                        lockoutMs = AppLock.lockoutRemainingMs(context)
                        error = if (lockoutMs > 0) {
                            t(
                                "Too many wrong PINs. Try again in ",
                                "Terlalu banyak PIN salah. Coba lagi dalam ",
                            ) + I18n.count(
                                (lockoutMs / 1000).coerceAtLeast(1).toInt(),
                                "second",
                                "seconds",
                                "detik",
                            ) + "."
                        } else {
                            t("Wrong PIN.", "PIN salah.")
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding()) {
        val split = maxWidth >= 480.dp && maxHeight < 460.dp
        val compact = maxHeight < 600.dp
        val keySize = if (compact) 50.dp else 60.dp
        val keyGap = if (compact) 6.dp else 12.dp

        val intro: @Composable () -> Unit = {
            if (!split) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Box(Modifier.size(if (compact) 40.dp else 52.dp), contentAlignment = Alignment.Center) {
                        RayaIcon(R.drawable.ic_raya_lock_key_light, null,
                            Modifier.size(if (compact) 22.dp else 26.dp), MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Text(
                when {
                    setup && firstPin == null -> t("Create a Vault PIN", "Buat PIN Brankas")
                    setup -> t("Repeat the Vault PIN", "Ulangi PIN Brankas")
                    else -> t("Vault locked", "Brankas terkunci")
                },
                modifier = Modifier.semantics { heading() },
                style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                when {
                    setup && firstPin == null -> t(
                        "Choose a 4–8 digit PIN. Vault items stay encrypted on this device.",
                        "Pilih PIN 4–8 angka. Isi Brankas tetap dienkripsi di perangkat ini.",
                    )
                    setup -> t("Enter the same PIN again.", "Masukkan PIN yang sama sekali lagi.")
                    else -> t("Enter your PIN to open the vault.", "Masukkan PIN untuk membuka Brankas.")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            // Visual dots only; never put entered digits in accessibility semantics.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(8) { index ->
                    Box(Modifier.size(10.dp).clip(CircleShape)
                        .background(if (index < pin.length) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                }
            }
            if (checking || error != null || (!setup && lockoutMs > 0L)) {
                Box(
                    Modifier.widthIn(max = 360.dp).heightIn(min = 18.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        checking -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        lockoutMs > 0 && !setup -> Text(
                            t("Locked for now, try again in ", "Terkunci sementara, coba lagi dalam ") +
                                I18n.count((lockoutMs / 1000).coerceAtLeast(1).toInt(), "second", "seconds", "detik") + ".",
                            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                        error != null -> Text(error!!, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    }
                }
            }
        }

        val controls: @Composable () -> Unit = {
            Button(
                onClick = { submit() },
                enabled = pin.length >= 4 && !checking && (setup || lockoutMs <= 0),
                modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(when {
                    setup && firstPin == null -> t("Continue", "Lanjut")
                    setup -> t("Save PIN & open vault", "Simpan PIN & buka Brankas")
                    else -> t("Open vault", "Buka Brankas")
                })
            }
            if (!setup && biometricAvailable) {
                OutlinedButton(
                    onClick = {
                        biometricSignal?.cancel()
                        val signal = android.os.CancellationSignal()
                        biometricSignal = signal
                        promptBiometric(
                            context,
                            onSuccess = { if (!signal.isCanceled) onUnlocked() },
                            onError = {
                                if (!signal.isCanceled) error = t(
                                    "Biometrics unavailable. Use your PIN.",
                                    "Biometrik tidak tersedia. Pakai PIN.",
                                )
                            },
                            signal = signal,
                        )
                    },
                    enabled = !checking && lockoutMs <= 0,
                    modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    RayaIcon(R.drawable.ic_verified_user, null, Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(t("Use biometrics", "Pakai biometrik"))
                }
            }
        }

        val keypad: @Composable () -> Unit = {
            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(keyGap),
            ) {
                keys.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(keyGap + 4.dp)) {
                        row.forEach { key ->
                            if (key.isEmpty()) {
                                Spacer(Modifier.size(keySize))
                            } else Box(
                                Modifier.size(keySize)
                                    .clip(RoundedCornerShape(if (compact) 14.dp else 18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable(enabled = !checking && (setup || lockoutMs <= 0), role = Role.Button) {
                                        error = null
                                        pin = when (key) {
                                            "⌫" -> pin.dropLast(1)
                                            else -> if (pin.length < 8) pin + key else pin
                                        }
                                    }
                                    .semantics {
                                        contentDescription = if (key == "⌫") t("Delete digit", "Hapus angka")
                                            else t("Digit $key", "Angka $key")
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(key, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        }

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = if (compact) 16.dp else 28.dp, vertical = if (compact) 4.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    RayaIcon(R.drawable.ic_arrow_back, t("Back", "Kembali"))
                }
                Spacer(Modifier.weight(1f))
            }
            if (split) {
                // Landscape keeps both the protected PIN prompts and all keypad
                // controls in view. The whole route remains scrollable for large type.
                Row(
                    Modifier.widthIn(max = 860.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        intro()
                        controls()
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        keypad()
                    }
                }
            } else {
                intro()
                keypad()
                controls()
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun isBiometricAvailable(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(BiometricManager::class.java)
        ?: return false
    manager.canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_STRONG,
    ) == BiometricManager.BIOMETRIC_SUCCESS
}.getOrDefault(false)

/**
 * Prompt biometrik platform (tanpa androidx.biometric). Kegagalan apa pun
 * — termasuk izin USE_BIOMETRIC yang belum ada di manifest — jatuh ke PIN.
 */
private fun promptBiometric(
    context: Context,
    onSuccess: () -> Unit,
    onError: () -> Unit,
    onCancel: () -> Unit = {},
    signal: android.os.CancellationSignal = android.os.CancellationSignal(),
) {
    runCatching {
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt.Builder(context)
            .setTitle(t("Open Vault", "Buka Brankas"))
            .setSubtitle(
                t(
                    "Verify it's you to open the vault",
                    "Verifikasi biometrik untuk membuka Brankas",
                ),
            )
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG,
            )
            .setNegativeButton(t("Use PIN", "Pakai PIN"), executor) { _, _ -> onCancel() }
            .build()
        prompt.authenticate(
            signal,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult?,
                ) {
                    onSuccess()
                }

                override fun onAuthenticationError(
                    errorCode: Int,
                    errString: CharSequence?,
                ) {
                    // Pengguna memilih PIN / membatalkan: bukan error keras.
                    if (errorCode != 13 /* ERROR_NEGATIVE_BUTTON */ &&
                        errorCode != 10 /* USER_CANCELED */ &&
                        errorCode != 5 /* CANCELED */
                    ) {
                        onError()
                    } else onCancel()
                }
            },
        )
    }.onFailure { onError() }
}

// ---------------------------------------------------------------------------
// Grid vault + empty state
// ---------------------------------------------------------------------------

@Composable
private fun VaultEmptyState(onAdd: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        RayaIcon(
            R.drawable.ic_raya_lock_key_light, null, Modifier.size(40.dp),
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            t("Vault is empty", "Brankas kosong"),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            t(
                "Add photos or videos to keep an encrypted copy here.",
                "Tambahkan foto atau video untuk menyimpan salinan terenkripsi di sini.",
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onAdd) {
            RayaIcon(
                R.drawable.ic_photo_album,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.size(8.dp))
            Text(t("Choose media", "Pilih media"))
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun VaultCell(
    item: VaultItem,
    cache: MutableMap<String, Bitmap>,
    failed: MutableSet<String>,
    selectedNow: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onMark: () -> Unit,
) {
    val context = LocalContext.current
    val thumb by produceState<Bitmap?>(initialValue = cache[item.id], key1 = item.id) {
        // Negative cache: item rusak tidak didekripsi ulang tiap
        // sel masuk layar lagi.
        if (value == null && item.id !in failed) {
            val bitmap = withContext(Dispatchers.IO) {
                VaultStore.thumbnail(context, item)
            }
            if (bitmap == null) {
                failed.add(item.id)
            } else {
                // Evict tertua, bukan clear semua (thrash dekripsi ulang).
                while (cache.size >= 90) {
                    val oldest = cache.keys.firstOrNull() ?: break
                    cache.remove(oldest)
                }
                cache[item.id] = bitmap
                value = bitmap
            }
        }
    }
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(enabled = enabled, role = Role.Button, onClick = onClick, onLongClick = onMark,
                onLongClickLabel = t("Select item", "Pilih item"))
            .semantics { selected = selectedNow },
    ) {
        val bitmap = thumb
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = item.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            RayaIcon(
                if (item.isVideo) R.drawable.ic_movie else R.drawable.ic_photo,
                contentDescription = item.name,
                modifier = Modifier
                    .size(34.dp)
                    .align(Alignment.Center),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (selectedNow) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(25.dp)
                    .clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                RayaIcon(R.drawable.ic_check, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
        if (item.isVideo) {
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RayaIcon(
                    R.drawable.ic_play_arrow,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = Color.White,
                )
                Text(
                    formatDuration(item.durationMs),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        if (item.originalRemaining) {
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RayaIcon(
                    R.drawable.ic_info,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
                Spacer(Modifier.size(3.dp))
                Text(
                    t("Original still here", "Asli masih ada"),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Picker tambah ke vault
// ---------------------------------------------------------------------------

@Composable
private fun VaultAlbumRow(
    title: String,
    count: Int,
    expanded: Boolean?,
    onRestore: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                if (expanded != null) stateDescription =
                    if (expanded) t("Expanded", "Terbuka") else t("Collapsed", "Tertutup")
            }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RayaIcon(R.drawable.ic_photo_album, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                I18n.count(count, "item", "items", "item"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onRestore != null) {
            IconButton(onClick = onRestore) {
                RayaIcon(R.drawable.ic_restore_from_trash, t("Restore album", "Keluarkan album"))
            }
        }
        RayaIcon(
            when (expanded) {
                null -> R.drawable.ic_native_chevron_right
                true -> R.drawable.ic_native_expand_less
                false -> R.drawable.ic_keyboard_arrow_down
            },
            when (expanded) {
                null -> null
                true -> t("Collapse album", "Tutup album")
                false -> t("Expand album", "Buka album")
            },
        )
    }
}

@Composable
private fun VaultPicker(
    items: List<MediaItem>,
    alreadyInVaultKeys: Set<String> = emptySet(),
    busy: Boolean,
    onClose: () -> Unit,
    onAlbumSelected: (VaultAlbumImport) -> Unit,
    onConfirm: (List<MediaItem>) -> Unit,
) {
    var pickAlbums by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showConfirm by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                RayaIcon(
                    R.drawable.ic_close,
                    t("Close picker", "Tutup pilihan"),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    t("Add to Vault", "Tambah ke Brankas"),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (pickAlbums) {
                        t("Copy a whole album; keep originals", "Salin seluruh album; file asli tetap ada")
                    } else if (selected.isEmpty()) {
                        t(
                            "Choose photos or videos",
                            "Pilih foto atau video",
                        )
                    } else {
                        t(
                            "${selected.size} selected",
                            "${selected.size} terpilih",
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(false, true).forEach { albums ->
                val isActive = albums == pickAlbums
                val label = if (albums) t("Albums", "Album") else t("Photos & videos", "Foto & video")
                Surface(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .selectable(selected = isActive, enabled = !busy, role = Role.Tab) { pickAlbums = albums },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isActive) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    contentColor = if (isActive) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        if (pickAlbums) {
            val localAlbums = remember(items) {
                visibleVaultAlbumMedia(items).groupBy { it.bucketId }.values
                    .sortedBy { it.first().bucketName.lowercase() }
            }
            if (localAlbums.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(t("No local albums", "Tidak ada album lokal"))
                }
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(localAlbums, key = { it.first().bucketId }) { album ->
                        val label = album.first().bucketName.ifBlank { t("Unnamed album", "Album tanpa nama") }
                        VaultAlbumRow(title = label, count = album.size, expanded = null, onClick = {
                            onAlbumSelected(VaultAlbumImport(label, album.toList()))
                        })
                    }
                }
            }
        } else if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    t(
                        "The library is empty, nothing to add.",
                        "Library kosong, tidak ada yang bisa dimasukkan.",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val count = (maxWidth.value / 108f).toInt().coerceIn(3, 7)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(count),
                    modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(items, key = { it.key }) { media ->
                        val alreadyInVault = media.key in alreadyInVaultKeys
                        val isSelected = media.key in selected
                        Box(
                            Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .toggleable(value = isSelected, enabled = !busy && !alreadyInVault, role = Role.Checkbox) { checked ->
                                    selected = if (!checked) {
                                        selected - media.key
                                    } else {
                                        selected + media.key
                                    }
                                },
                        ) {
                            MediaThumb(media, Modifier.fillMaxSize())
                            if (alreadyInVault) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        t("In Vault", "Di Brankas"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (isSelected) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(
                                            MaterialTheme.colorScheme.primary
                                                .copy(alpha = 0.28f),
                                        )
                                        .border(
                                            3.dp,
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(4.dp),
                                        ),
                                )
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    RayaIcon(
                                        R.drawable.ic_check,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!pickAlbums) Button(
            onClick = { showConfirm = true },
            enabled = selected.isNotEmpty() && !busy,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(52.dp),
        ) {
            RayaIcon(
                R.drawable.ic_shield,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.size(8.dp))
            Text(
                if (selected.isEmpty()) {
                    t("Add to Vault", "Tambahkan ke Brankas")
                } else {
                    t(
                        "Add ${selected.size} to Vault",
                        "Tambahkan ${selected.size} ke Brankas",
                    )
                },
            )
        }
    }

    if (showConfirm) {
        RayaAlertDialog(
            onDismissRequest = { showConfirm = false },
            icon = {
                RayaIcon(
                    R.drawable.ic_shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = {
                Text(
                    t("Move ", "Masukkan ") + I18n.count(
                        selected.size,
                        "item",
                        "items",
                        "item",
                    ) + t(" into the Vault?", " ke Brankas?"),
                )
            },
            text = {
                Text(
                    t(
                        "Items are encrypted and verified first. Then the " +
                            "originals are deleted from the device — Android " +
                            "will ask you to confirm the deletion once " +
                            "more.\n\nIf you cancel the deletion, the " +
                            "encrypted copies stay in the vault and the " +
                            "originals stay in the library (marked as such).",
                        "Item akan dienkripsi dan diverifikasi dulu. Sesudah " +
                            "itu file asli dihapus dari perangkat — Android " +
                            "akan meminta konfirmasi hapus sekali lagi.\n\n" +
                            "Kalau penghapusan dibatalkan, salinan " +
                            "terenkripsi tetap ada di Brankas dan file asli " +
                            "tetap di library (ditandai apa adanya).",
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirm = false
                        onConfirm(items.filter { it.key in selected })
                    },
                ) { Text(t("Encrypt & delete originals", "Enkripsi & hapus asli")) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text(t("Cancel", "Batal")) }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Viewer item vault
// ---------------------------------------------------------------------------

@Composable
private fun VaultViewer(
    item: VaultItem,
    busy: Boolean,
    onClose: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    var moreActions by remember { mutableStateOf(false) }
    var videoTemp by remember(item.id) { mutableStateOf<File?>(null) }
    var loadFailed by remember(item.id) { mutableStateOf(false) }

    val photo by produceState<Bitmap?>(initialValue = null, key1 = item.id) {
        if (!item.isVideo) {
            value = withContext(Dispatchers.IO) {
                VaultStore.fullPhoto(context, item)
            }
            if (value == null) loadFailed = true
        }
    }

    LaunchedEffect(item.id) {
        if (item.isVideo) {
            // Video diputar dari temp privat hasil dekripsi; dihapus saat
            // viewer ditutup (lihat DisposableEffect di bawah).
            // Cancellation may discard the result of withContext after IO
            // has completed. Track ownership inside IO so that abandoned
            // plaintext is removed even when leaving before the result arrives.
            var created: File? = null
            var transferred = false
            try {
                withContext(Dispatchers.IO) {
                    created = VaultStore.decryptToTemp(context, item)
                }
                videoTemp = created
                transferred = true
                if (videoTemp == null) loadFailed = true
            } finally {
                if (!transferred) created?.delete()
            }
        }
    }
    DisposableEffect(item.id) {
        onDispose {
            videoTemp?.delete()
            videoTemp = null
        }
    }
    var videoView by remember(item.id) { mutableStateOf<VideoView?>(null) }
    val viewerLifecycle = LocalLifecycleOwner.current
    DisposableEffect(viewerLifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                videoView?.takeIf { it.isPlaying }?.pause()
            }
        }
        viewerLifecycle.lifecycle.addObserver(observer)
        onDispose { viewerLifecycle.lifecycle.removeObserver(observer) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when {
            loadFailed -> Column(
                Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RayaIcon(
                    R.drawable.ic_info,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = Color.White,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    t(
                        "This item can't be decrypted. The vault file may " +
                            "be damaged, or the device key has changed.",
                        "Item ini tidak bisa didekripsi. Berkas Brankas " +
                            "mungkin rusak atau kunci perangkat sudah berubah.",
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            }
            item.isVideo -> {
                val temp = videoTemp
                if (temp == null) {
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center),
                        color = Color.White,
                    )
                } else {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                videoView = this
                                setVideoPath(temp.absolutePath)
                                setMediaController(
                                    MediaController(ctx).also { it.setAnchorView(this) },
                                )
                                setOnPreparedListener { it.start() }
                                setOnErrorListener { _, _, _ ->
                                    loadFailed = true
                                    true
                                }
                            }
                        },
                        onRelease = { view ->
                            view.stopPlayback()
                            view.setMediaController(null)
                            if (videoView === view) videoView = null
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            photo != null -> Image(
                bitmap = photo!!.asImageBitmap(),
                contentDescription = item.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
            else -> CircularProgressIndicator(
                Modifier.align(Alignment.Center),
                color = Color.White,
            )
        }

        // Bilah atas viewer
        Row(
            Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(enabled = !busy, onClick = onClose) {
                RayaIcon(
                    R.drawable.ic_arrow_back,
                    t("Back to vault", "Kembali ke Brankas"),
                    tint = Color.White,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    item.name,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildString {
                        append(formatSize(item.sizeBytes))
                        if (item.dateMs > 0) append(" · ${fullDateLabel(item.dateMs)}")
                        if (item.isVideo) append(" · ${formatDuration(item.durationMs)}")
                        if (item.width > 0 && item.height > 0) {
                            append(" · ${item.width}×${item.height}")
                        }
                    },
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Aksi bawah viewer
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            if (item.originalRemaining) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RayaIcon(
                        R.drawable.ic_info,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.errorContainer,
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        t(
                            "This item's original is still in the library.",
                            "File asli item ini masih ada di library.",
                        ),
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onRestore,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) {
                    RayaIcon(
                        R.drawable.ic_restore_from_trash,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.size(7.dp))
                    Text(t("Restore", "Keluarkan"))
                }
                Box {
                    IconButton(enabled = !busy, onClick = { moreActions = true }) {
                        RayaIcon(R.drawable.ic_raya_dots_three_light, t("More actions", "Aksi lain"), tint = Color.White)
                    }
                    RayaDropdownMenu(expanded = moreActions, onDismissRequest = { moreActions = false }) {
                        RayaDropdownMenuItem(
                            text = { Text(t("Delete permanently", "Hapus permanen")) },
                            onClick = { moreActions = false; confirmDelete = true },
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        RayaAlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = {
                RayaIcon(
                    R.drawable.ic_delete_forever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text(t("Delete permanently from Vault?", "Hapus permanen dari Brankas?")) },
            text = {
                Text(
                    t(
                        "The encrypted copy of \"${item.name}\" is deleted " +
                            "for good and can't be recovered",
                        "Salinan terenkripsi \"${item.name}\" dihapus " +
                            "selamanya dan tidak bisa dipulihkan",
                    ) + if (item.originalRemaining) {
                        t(
                            ". The original in the library stays untouched.",
                            ". File asli di library tidak ikut terhapus.",
                        )
                    } else {
                        t(
                            ", including from exports you make later.",
                            ", termasuk dari ekspor lama yang belum dibuat.",
                        )
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) { Text(t("Delete permanently", "Hapus permanen")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(t("Cancel", "Batal")) }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Dialog kata sandi ekspor/impor + ganti PIN
// ---------------------------------------------------------------------------

@Composable
private fun ExportPasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = password.length >= 8 && password == confirm
    RayaAlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            RayaIcon(
                R.drawable.ic_shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(t("Export Vault", "Ekspor Brankas")) },
        text = {
            Column {
                Text(
                    t(
                        "The whole vault is re-encrypted into one " +
                            ".rayavault file with this password, so it can " +
                            "be imported on another device. The password " +
                            "isn't stored anywhere — forget it and the file " +
                            "can never be opened.",
                        "Seluruh Brankas dienkripsi ulang ke satu berkas " +
                            ".rayavault dengan kata sandi ini, supaya bisa " +
                            "diimpor di perangkat lain. Kata sandi tidak " +
                            "disimpan di mana pun — lupa berarti berkas tidak " +
                            "bisa dibuka selamanya.",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(t("Export password (min. 8 characters)", "Kata sandi ekspor (min. 8 karakter)")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text(t("Repeat password", "Ulangi kata sandi")) },
                    singleLine = true,
                    isError = confirm.isNotEmpty() && confirm != password,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password) },
                enabled = valid,
            ) { Text(t("Choose location & export", "Pilih lokasi & ekspor")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) }
        },
    )
}

@Composable
private fun ImportPasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    RayaAlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            RayaIcon(
                R.drawable.ic_verified_user,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(t("Import Vault", "Impor Brankas")) },
        text = {
            Column {
                Text(
                    t(
                        "Enter the password used when this .rayavault " +
                            "file was exported. Items already in this " +
                            "vault are skipped.",
                        "Masukkan kata sandi yang dipakai saat berkas " +
                            ".rayavault ini diekspor. Item yang sudah ada di " +
                            "vault ini akan dilewati.",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(t("Export password", "Kata sandi ekspor")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password) },
                enabled = password.isNotEmpty(),
            ) { Text(t("Import", "Impor")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) }
        },
    )
}

@Composable
private fun ChangePinDialog(
    onDismiss: () -> Unit,
    onDone: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    val valid = oldPin.length >= 4 && newPin.length in 4..8 &&
        newPin == confirmPin && !checking

    RayaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Change Vault PIN", "Ganti PIN Brankas")) },
        text = {
            Column {
                OutlinedTextField(
                    value = oldPin,
                    onValueChange = { oldPin = it.filter(Char::isDigit).take(8) },
                    label = { Text(t("Current PIN", "PIN lama")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter(Char::isDigit).take(8) },
                    label = { Text(t("New PIN (4–8 digits)", "PIN baru (4–8 angka)")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter(Char::isDigit).take(8) },
                    label = { Text(t("Repeat new PIN", "Ulangi PIN baru")) },
                    singleLine = true,
                    isError = confirmPin.isNotEmpty() && confirmPin != newPin,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = {
                    checking = true
                    error = null
                    scope.launch {
                        val ok = runCatching {
                            withContext(Dispatchers.IO) {
                                if (AppLock.verifyPin(context, oldPin)) {
                                    AppLock.setPin(context, newPin)
                                } else {
                                    false
                                }
                            }
                        }.getOrDefault(false)
                        checking = false
                        if (ok) {
                            onDone(
                                t(
                                    "Vault PIN changed.",
                                    "PIN Brankas sudah diganti.",
                                ),
                            )
                        } else {
                            val lockout = AppLock.lockoutRemainingMs(context)
                            error = if (lockout > 0) {
                                t(
                                    "Too many wrong PINs. Try again in ",
                                    "Terlalu banyak PIN salah. Coba lagi dalam ",
                                ) + I18n.count(
                                    (lockout / 1000).coerceAtLeast(1).toInt(),
                                    "second",
                                    "seconds",
                                    "detik",
                                ) + "."
                            } else {
                                t("Current PIN is wrong.", "PIN lama salah.")
                            }
                        }
                    }
                },
            ) { Text(t("Change PIN", "Ganti PIN")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) }
        },
    )
}
