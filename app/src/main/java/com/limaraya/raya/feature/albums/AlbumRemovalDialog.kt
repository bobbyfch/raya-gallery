package com.limaraya.raya.feature.albums

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.*
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.RayaAlertDialog
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaPickerResultEffect
import com.limaraya.raya.ui.components.activity
import com.limaraya.raya.ui.components.BrokerConsent
import com.limaraya.raya.ui.components.ConsentApproveGate
import com.limaraya.raya.ui.components.approve
import com.limaraya.raya.ui.components.consentReceiptText
import com.limaraya.raya.ui.components.rememberBrokerConsentHandle
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AlbumRemovalStep { Options, Destinations, ConfirmMove, ConfirmTrash, ConfirmEmpty, Result }

internal class AlbumRemovalSession(val target: AlbumRemovalTarget) {
    var receiptText: String? = null
}
private val albumRemovalOwners = listOf("album-removal-move", "album-removal-trash", "album-removal-tree")

@Composable
internal fun AlbumRemovalDialog(
    target: AlbumRemovalTarget,
    library: List<MediaItem>,
    existingFolders: List<SelectionFolder>,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
    onHide: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context.applicationContext) { DeviceAlbumsStore(context.applicationContext) }
    val stop = remember { AtomicBoolean(false) }
    val reviewing = LocalMediaScopeReview.current
    val latestReview by rememberUpdatedState(reviewing)
    val sessionHost = LocalRayaDocumentPicker.current
    val restoredSession = remember {
        albumRemovalOwners.firstNotNullOfOrNull { owner ->
            sessionHost?.peekSessionDraft<AlbumRemovalSession>(owner)
                ?.takeIf { it.target.folder == target.folder }
        }
    }
    fun saveSession(owner: String, receiptText: String? = null) {
        val session = sessionHost?.peekSessionDraft<AlbumRemovalSession>(owner)
            ?: AlbumRemovalSession(target)
        if (receiptText != null) session.receiptText = receiptText
        sessionHost?.putSessionDraft(owner, session)
        sessionHost?.markReopen(owner)
    }
    fun saveReceipt(receiptText: String) {
        // Update whichever operation session is waiting; if none exists
        // yet (tree delete), the caller creates it first.
        albumRemovalOwners.forEach { owner ->
            sessionHost?.peekSessionDraft<AlbumRemovalSession>(owner)?.let {
                it.receiptText = receiptText
                sessionHost.putSessionDraft(owner, it)
                sessionHost.markReopen(owner)
            }
        }
    }
    fun closeDialog() {
        albumRemovalOwners.forEach { sessionHost?.clearSession(it) }
        onDismiss()
    }
    var step by remember(target) { mutableStateOf(
        if (restoredSession?.receiptText != null) AlbumRemovalStep.Result
        else AlbumRemovalStep.Options) }
    var destination by remember(target) { mutableStateOf<SelectionFolder?>(null) }
    var creating by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var deletingFolder by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf(restoredSession?.receiptText) }
    var offerCleanup by remember { mutableStateOf(false) }
    val moveConsent = rememberBrokerConsentHandle("album-removal-move")
    val trashConsent = rememberBrokerConsentHandle("album-removal-trash")
    val moveGate = remember { ConsentApproveGate() }
    val trashGate = remember { ConsentApproveGate() }
    var journalEntry by remember { mutableStateOf<ConsentJournalEntry?>(null) }
    val full = albumFullMediaAccess(context) && !reviewing
    val destinations by produceState(emptyList<SelectionFolder>(), library, existingFolders, target.identity) {
        value = withContext(Dispatchers.Default) {
            (selectionFolders(library) + existingFolders).distinctBy { it.volume to it.path }
                .filter { albumMoveDestination(target.identity, AlbumFolderIdentity(it.volume, it.path)) }
        }
    }
    LaunchedEffect(reviewing) { if (reviewing) stop.set(true) }
    DisposableEffect(Unit) { onDispose { stop.set(true) } }

    // Consent goes through the broker above the lock gate. The first
    // consent launches from the user's start tap; later chunk consents
    // wait for an explicit continue tap. A lock cancelling the operation
    // deposits an explicit partial receipt instead of hanging.
    suspend fun approveWith(
        consent: BrokerConsent, gate: ConsentApproveGate, intent: PendingIntent,
    ): Boolean {
        if (stop.get() || latestReview) return false
        journalEntry?.let { entry ->
            val updated = entry.copy(doneBefore = progress.coerceIn(0, entry.total))
            journalEntry = updated
            withContext(Dispatchers.IO) { ConsentJournal.write(context, updated) }
        }
        val receipt = t(
            "$progress of ${target.items.size} checked; the rest not attempted yet.",
            "$progress dari ${target.items.size} diperiksa; sisanya belum diproses.",
        )
        return consent.approve(gate, intent, receipt) { stop.get() || latestReview }
    }
    suspend fun approveMove(intent: PendingIntent): Boolean =
        approveWith(moveConsent, moveGate, intent)
    suspend fun approveTrash(intent: PendingIntent): Boolean =
        approveWith(trashConsent, trashGate, intent)
    suspend fun journalOrFail(entry: ConsentJournalEntry): Boolean {
        val written = withContext(Dispatchers.IO) { ConsentJournal.write(context, entry) }
        if (written) journalEntry = entry
        return written
    }
    suspend fun clearJournal() {
        val owner = journalEntry?.owner ?: return
        journalEntry = null
        withContext(Dispatchers.IO) { ConsentJournal.clear(context, owner) }
    }
    fun finish(text: String, cleanup: Boolean = false) {
        saveReceipt(text)
        result = text
        offerCleanup = cleanup
        step = AlbumRemovalStep.Result
    }

    val treePickerHost = LocalRayaDocumentPicker.current
    // Selecting state follows the broker so expiry/interruption cannot leave
    // the folder pick stuck; consent requester above stays below the gate.
    val selectingTree = treePickerHost?.hasPendingOrReturned("album-removal-tree") == true
    RayaPickerResultEffect("album-removal-tree") { returned ->
        val response = returned.activity ?: return@RayaPickerResultEffect
        if (response.resultCode != Activity.RESULT_OK) return@RayaPickerResultEffect
        val grant = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val tree = response.uri
        if (tree == null || response.flags and grant != grant || !albumFullMediaAccess(context) || latestReview) {
            finish(t("Folder access was not granted. Nothing removed.", "Izin folder tidak diberikan. Tidak ada yang dihapus."))
            return@RayaPickerResultEffect
        }
        busy = true
        deletingFolder = true
        scope.launch {
            try {
                val outcome = removeVerifiedEmptyAlbum(context.applicationContext, target, tree)
                if (outcome == EmptyAlbumRemoval.Deleted) {
                    runCatching { store.forgetDeletedFolder(target.folder) }
                    onChanged()
                }
                finish(when (outcome) {
                    EmptyAlbumRemoval.Deleted -> t("Empty folder removed. No files were deleted.", "Folder kosong dihapus. Tidak ada file yang dihapus.")
                    EmptyAlbumRemoval.WrongFolder -> t("That is not the selected album folder.", "Folder itu bukan folder album ini. Tidak ada yang dihapus.")
                    EmptyAlbumRemoval.NotEmpty -> t("The folder still contains files or subfolders. Nothing removed.", "Masih ada file atau subfolder. Tidak ada yang dihapus.")
                    EmptyAlbumRemoval.TrashHeld -> t("Keep this folder for photos in Trash.", "Folder dipertahankan agar foto di Sampah dapat dipulihkan.")
                    EmptyAlbumRemoval.AccessLimited -> t("Full photo and video access is needed.", "Perlu akses penuh foto dan video.")
                    EmptyAlbumRemoval.CannotVerify -> t("Couldn't verify an empty folder. Nothing removed.", "Folder kosong tidak bisa dipastikan. Tidak ada yang dihapus.")
                    EmptyAlbumRemoval.Denied -> t("Android cannot safely remove this folder here. Use the system Files app to check it.", "Android tidak mengizinkan penghapusan folder secara aman dari Raya. Periksa di aplikasi File bawaan.")
                }, cleanup = outcome == EmptyAlbumRemoval.WrongFolder && (offerCleanup || target.items.isEmpty()))
            } catch (cancel: CancellationException) {
                val receiptText = t(
                    "Empty-folder check interrupted. Check the folder before trying again.",
                    "Pemeriksaan folder kosong terputus. Periksa folder sebelum mencoba lagi.",
                )
                saveSession("album-removal-tree", receiptText)
                treePickerHost?.depositReceipt(receiptText)
                throw cancel
            }
            catch (_: Exception) { finish(t("Folder not removed.", "Folder tidak dihapus.")) }
            finally { deletingFolder = false; busy = false; onChanged() }
        }
    }
    fun chooseExactFolder() {
        if (!full || busy || selectingTree) return
        saveSession("album-removal-tree")
        val launched = treePickerHost?.launch(
            "album-removal-tree", RayaDocumentKind.Tree,
            treeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        ) == true
        if (!launched) finish(t("Couldn't open the system folder picker.", "Pemilih folder Android gagal dibuka."))
    }

    fun move() {
        val to = destination ?: return
        if (busy || !full || !albumMoveDestination(target.identity, AlbumFolderIdentity(to.volume, to.path))) return
        busy = true; progress = 0; stop.set(false); moveGate.reset()
        saveSession("album-removal-move")
        scope.launch {
            try {
                if (!albumRemovalCurrent(context, target)) {
                    finish(t("Album changed. Reopen it before moving.", "Isi album berubah. Buka ulang sebelum memindahkan."))
                    return@launch
                }
                if (!journalOrFail(ConsentJournalEntry(
                        "album-removal-move", 0, target.items.size,
                        target.items.map {
                            ConsentCheck(it.uri.toString(), ConsentCheckKind.Path, to.path)
                        },
                    ))) {
                    finish(t("Couldn't prepare the move. Nothing was moved.",
                        "Pemindahan tidak bisa disiapkan. Tidak ada file dipindah."))
                    return@launch
                }
                val fileNotice = RayaNotifications.FileOperationSession(
                    context, move = true,
                    onStopRequest = { stop.set(true) },
                )
                val report = try {
                    transferSelectionRoutes(context, target.items.map { SelectionFolderRoute(it, to) },
                        SelectionTransferMode.Move, ::approveMove, { stop.get() || latestReview },
                        {
                            progress = it.processed
                            fileNotice.onProgress(it.processed, it.total)
                        }, skipVisibleNameConflicts = true)
                } catch (cancelled: CancellationException) {
                    fileNotice.interrupted(progress, target.items.size)
                    throw cancelled
                } catch (failure: Exception) {
                    fileNotice.interrupted(progress, target.items.size)
                    throw failure
                }
                fileNotice.finish(
                    report.progress.succeeded, report.progress.failed,
                    report.progress.skipped, report.progress.total, report.stopped)
                val allMoved = !report.stopped && report.progress.succeeded == target.items.size &&
                    !latestReview && albumMoveVerified(context, target, to)
                if (allMoved) finish(t(
                    "${report.progress.succeeded} files moved to ${to.label}. Check the old folder before removing it.",
                    "${report.progress.succeeded} file dipindahkan ke ${to.label}. Periksa folder lama sebelum menghapusnya."
                ), cleanup = removableAlbumFolder(target.identity))
                else finish(t(
                    "${report.progress.succeeded}/${target.items.size} moves completed. " +
                        consentReceiptText(report.progress.succeeded,
                            report.progress.failed + report.progress.skipped,
                            report.progress.remaining, target.items.size) +
                        " The old folder was left untouched.",
                    "${report.progress.succeeded}/${target.items.size} file selesai dipindahkan. " +
                        consentReceiptText(report.progress.succeeded,
                            report.progress.failed + report.progress.skipped,
                            report.progress.remaining, target.items.size) +
                        " Folder lama tidak dihapus."
                ))
                clearJournal()
            } catch (cancel: CancellationException) {
                val receiptText = t(
                    "Album move interrupted. $progress of ${target.items.size} checked; " +
                        "check both albums before trying again.",
                    "Pemindahan album terputus. $progress dari ${target.items.size} diperiksa; " +
                        "cek kedua album sebelum mencoba lagi.",
                )
                saveSession("album-removal-move", receiptText)
                moveConsent.depositReceipt(receiptText)
                withContext(NonCancellable) { onChanged() }
                throw cancel
            }
            catch (_: Exception) {
                finish(t("Move stopped. Check both albums; the old folder was not removed.", "Pemindahan terhenti. Periksa kedua album; folder lama tidak dihapus."))
                clearJournal()
            } finally { busy = false; onChanged() }
        }
    }
    fun trash() {
        if (busy || !full || target.items.isEmpty()) return
        busy = true; progress = 0; stop.set(false); trashGate.reset()
        saveSession("album-removal-trash")
        scope.launch {
            try {
                if (!journalOrFail(ConsentJournalEntry(
                        "album-removal-trash", 0, target.items.size,
                        target.items.map {
                            ConsentCheck(it.uri.toString(), ConsentCheckKind.Trashed)
                        },
                    ))) {
                    finish(t("Couldn't prepare the request. Nothing was moved to Trash.",
                        "Permintaan tidak bisa disiapkan. Tidak ada yang masuk Sampah."))
                    return@launch
                }
                val receipt = trashVerifiedAlbum(context, target, ::approveTrash, { stop.get() || latestReview }) { progress = it }
                finish(if (receipt.stopped) t(
                    "${receipt.verified}/${receipt.total} files verified. Check Trash; the folder stays for restore.",
                    "${receipt.verified}/${receipt.total} file terverifikasi. Cek Sampah; folder tetap ada untuk pemulihan."
                ) else t(
                    "${receipt.verified}/${receipt.total} files moved to Android Trash. The folder stays for restore.",
                    "${receipt.verified}/${receipt.total} file dipindahkan ke Sampah Android. Folder tetap ada untuk pemulihan."
                ))
                clearJournal()
            } catch (cancel: CancellationException) {
                val receiptText = t(
                    "Move to Trash interrupted. $progress of ${target.items.size} verified; " +
                        "check Trash before trying again.",
                    "Pemindahan ke Sampah terputus. $progress dari ${target.items.size} terverifikasi; " +
                        "cek Sampah sebelum mencoba lagi.",
                )
                saveSession("album-removal-trash", receiptText)
                trashConsent.depositReceipt(receiptText)
                withContext(NonCancellable) { onChanged() }
                throw cancel
            }
            catch (_: Exception) {
                finish(t("Couldn't verify all files. Check Trash; the folder was kept.", "Tidak semua file bisa dipastikan. Cek Sampah; folder tetap ada."))
                clearJournal()
            } finally { busy = false; onChanged() }
        }
    }

    if (reviewing && !busy) return
    if (creating) {
        CreateDeviceAlbumSheet(onDismiss = { creating = false }, onCreated = { folder ->
            creating = false
            if (albumMoveDestination(target.identity, AlbumFolderIdentity(folder.volume, folder.path))) {
                destination = folder
                step = AlbumRemovalStep.ConfirmMove
            } else finish(t("Choose a destination on the same storage, outside this album.",
                "Pilih tujuan di penyimpanan yang sama, di luar album ini."))
        })
        return
    }

    val title = when {
        busy -> t("Working…", "Memproses…")
        step == AlbumRemovalStep.Destinations -> t("Move to", "Pindahkan ke")
        step == AlbumRemovalStep.ConfirmMove -> t("Move album contents?", "Pindahkan isi album?")
        step == AlbumRemovalStep.ConfirmTrash -> t("Move to Trash?", "Pindahkan ke Sampah?")
        step == AlbumRemovalStep.ConfirmEmpty -> t("Remove empty folder?", "Hapus folder kosong?")
        step == AlbumRemovalStep.Result -> t("Album", "Album")
        else -> target.folder.label
    }
    RayaAlertDialog(
        onDismissRequest = { if (!busy && !selectingTree) closeDialog() },
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            if (busy) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (deletingFolder) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(t("Checking empty folder…", "Memeriksa folder kosong…"))
                } else {
                    LinearProgressIndicator(progress = { progress.toFloat() / target.items.size.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
                    Text(t("$progress of ${target.items.size} checked", "$progress dari ${target.items.size} diperiksa"))
                    Text(t("The folder will not be removed automatically.", "Folder tidak dihapus otomatis."), style = MaterialTheme.typography.bodySmall)
                    if (moveGate.awaitingTap || trashGate.awaitingTap) {
                        Text(t(
                            "Partly done. Continue with the next batch? Android will ask again.",
                            "Sebagian selesai. Lanjutkan batch berikutnya? Android akan meminta izin lagi.",
                        ))
                        Button(onClick = { moveGate.continueTapped(); trashGate.continueTapped() }) {
                            Text(t("Continue", "Lanjutkan"))
                        }
                    }
                }
            } else if (step == AlbumRemovalStep.Destinations) {
                LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { TextButton(onClick = { creating = true }) { Text(t("Create destination album", "Buat album tujuan")) } }
                    items(destinations, key = { "${it.volume}:${it.path}" }) { folder ->
                        TextButton(onClick = { destination = folder; step = AlbumRemovalStep.ConfirmMove },
                            modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(folder.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(folder.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (destinations.isEmpty()) item { Text(t("No other album on this storage.", "Tidak ada album lain di penyimpanan ini.")) }
                }
            } else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (step) {
                    AlbumRemovalStep.Options -> {
                        Text(target.folder.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(t("${target.items.size} media", "${target.items.size} media"))
                        if (!full) Text(t("Full photo and video access is required to move or delete an entire album.",
                            "Perlu akses penuh foto dan video untuk memindah atau menghapus isi album."))
                        if (target.items.isNotEmpty()) {
                            AlbumRemovalOption(R.drawable.ic_native_move, t("Move contents", "Pindahkan isi"),
                                t("Move to another album; optionally remove the empty folder.", "Pindahkan ke album lain, lalu cek folder kosong."), full) {
                                step = AlbumRemovalStep.Destinations
                            }
                            AlbumRemovalOption(R.drawable.ic_raya_trash_regular, t("Move contents to Trash", "Pindahkan isi ke Sampah"),
                                t("Keep the folder for restore. Android asks for approval.", "Folder tetap ada untuk pemulihan. Android meminta izin."), full) {
                                step = AlbumRemovalStep.ConfirmTrash
                            }
                        } else AlbumRemovalOption(R.drawable.ic_raya_trash_regular, t("Remove empty folder", "Hapus folder kosong"),
                            t("Only if no file or subfolder remains.", "Hanya jika tidak ada file atau subfolder."),
                            full && removableAlbumFolder(target.identity)) { step = AlbumRemovalStep.ConfirmEmpty }
                        onHide?.let { hide -> AlbumRemovalOption(R.drawable.ic_visibility_off, t("Hide from Moments", "Sembunyikan dari Momen"),
                            t("Keep the files and album.", "File dan album tetap ada."), true) { hide(); closeDialog() } }
                    }
                    AlbumRemovalStep.ConfirmMove -> {
                        Text(t("Move ${target.items.size} files to ${destination?.label.orEmpty()}?",
                            "Pindahkan ${target.items.size} file ke ${destination?.label.orEmpty()}?"))
                        Text(destination?.path.orEmpty(), style = MaterialTheme.typography.bodySmall)
                        Text(t("Files stay on this storage. Name conflicts are skipped.",
                            "File tetap di penyimpanan ini. Nama yang sama dilewati."), style = MaterialTheme.typography.bodySmall)
                    }
                    AlbumRemovalStep.ConfirmTrash -> {
                        Text(t("Move exactly ${target.items.size} photos and videos to Android Trash?",
                            "Pindahkan ${target.items.size} foto dan video ke Sampah Android?"))
                        Text(t("You can restore them before Android removes them. Other files and the folder stay.",
                            "Foto dapat dipulihkan sebelum Android menghapusnya. File lain dan folder tetap ada."), style = MaterialTheme.typography.bodySmall)
                    }
                    AlbumRemovalStep.ConfirmEmpty -> {
                        Text(target.folder.path)
                        Text(t("Choose this exact folder in Android. Raya removes only a verified empty directory.",
                            "Pilih folder ini di Android. Raya hanya menghapus folder yang dipastikan benar-benar kosong."))
                    }
                    AlbumRemovalStep.Result -> Text(result.orEmpty())
                    AlbumRemovalStep.Destinations -> Unit
                }
            }
        },
        confirmButton = {
            when {
                busy && deletingFolder -> Unit
                busy -> TextButton(onClick = {
                    stop.set(true); moveGate.stopTapped(); trashGate.stopTapped()
                }) { Text(t("Stop", "Berhenti")) }
                step == AlbumRemovalStep.ConfirmMove -> Button(onClick = ::move, enabled = full) { Text(t("Move files", "Pindahkan file")) }
                step == AlbumRemovalStep.ConfirmTrash -> Button(onClick = ::trash, enabled = full) { Text(t("Move to Trash", "Ke Sampah")) }
                step == AlbumRemovalStep.ConfirmEmpty -> Button(onClick = ::chooseExactFolder, enabled = full && !selectingTree) { Text(t("Choose folder", "Pilih folder")) }
                step == AlbumRemovalStep.Result && offerCleanup -> Button(onClick = { step = AlbumRemovalStep.ConfirmEmpty }, enabled = full) {
                    Text(t("Check empty folder", "Periksa folder kosong"))
                }
                else -> TextButton(onClick = ::closeDialog) { Text(t("Close", "Tutup")) }
            }
        },
        dismissButton = if (!busy && !selectingTree && step != AlbumRemovalStep.Options) ({
            TextButton(onClick = {
                if (step == AlbumRemovalStep.Result) closeDialog() else step = AlbumRemovalStep.Options
            }) { Text(if (step == AlbumRemovalStep.Result) t("Done", "Selesai") else t("Back", "Kembali")) }
        }) else null,
    )
}

@Composable
private fun AlbumRemovalOption(icon: Int, label: String, note: String, enabled: Boolean, action: () -> Unit) {
    OutlinedButton(onClick = action, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RayaIcon(icon, null, Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Text(note, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
