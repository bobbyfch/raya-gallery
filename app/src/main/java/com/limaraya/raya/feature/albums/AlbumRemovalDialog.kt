package com.limaraya.raya.feature.albums

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.*
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.RayaActionCancel
import com.limaraya.raya.ui.components.RayaActionGroup
import com.limaraya.raya.ui.components.RayaActionRow
import com.limaraya.raya.ui.components.RayaDialog
import com.limaraya.raya.ui.components.RayaDialogPrimary
import com.limaraya.raya.ui.components.rayaDisplayPath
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
    // Action-sheet language: grouped compact rows + a separate Batal card,
    // never stacked pills with a lone floating Close.
    RayaDialog(
        title = title,
        onDismissRequest = { if (!busy && !selectingTree) closeDialog() },
        message = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    busy && deletingFolder -> {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(t("Checking empty folder…", "Memeriksa folder kosong…"))
                    }
                    busy -> {
                        LinearProgressIndicator(
                            progress = { progress.toFloat() / target.items.size.coerceAtLeast(1) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(t("$progress of ${target.items.size} checked",
                            "$progress dari ${target.items.size} diperiksa"))
                        Text(
                            t("The folder will not be removed automatically.",
                                "Folder tidak dihapus otomatis."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (moveGate.awaitingTap || trashGate.awaitingTap) Text(t(
                            "Partly done. Continue with the next batch? Android will ask again.",
                            "Sebagian selesai. Lanjutkan batch berikutnya? Android akan meminta izin lagi.",
                        ))
                    }
                    step == AlbumRemovalStep.Options -> {
                        Text(
                            t("${target.items.size} media", "${target.items.size} media") +
                                " · " + rayaDisplayPath(target.folder.path),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (!full) Text(
                            t("Full photo and video access is required to move or delete an entire album.",
                                "Perlu akses penuh foto dan video untuk memindah atau menghapus isi album."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    step == AlbumRemovalStep.Destinations -> {
                        RayaActionGroup {
                            RayaActionRow(
                                title = t("Create destination album", "Buat album tujuan"),
                                iconRes = R.drawable.ic_raya_folder_simple_plus_light,
                                onClick = { creating = true },
                            )
                            destinations.forEach { folder ->
                                RayaActionRow(
                                    title = folder.label,
                                    subtitle = rayaDisplayPath(folder.path),
                                    iconRes = R.drawable.ic_raya_folder_light,
                                    showDivider = true,
                                    onClick = { destination = folder; step = AlbumRemovalStep.ConfirmMove },
                                )
                            }
                        }
                        if (destinations.isEmpty()) Text(
                            t("No other album on this storage.", "Tidak ada album lain di penyimpanan ini."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    step == AlbumRemovalStep.ConfirmMove -> {
                        Text(t("Move ${target.items.size} files to ${destination?.label.orEmpty()}?",
                            "Pindahkan ${target.items.size} file ke ${destination?.label.orEmpty()}?"))
                        Text(
                            rayaDisplayPath(destination?.path.orEmpty()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            t("Files stay on this storage. Name conflicts are skipped.",
                                "File tetap di penyimpanan ini. Nama yang sama dilewati."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    step == AlbumRemovalStep.ConfirmTrash -> {
                        Text(t("Move exactly ${target.items.size} photos and videos to Android Trash?",
                            "Pindahkan ${target.items.size} foto dan video ke Sampah Android?"))
                        Text(
                            t("You can restore them before Android removes them. Other files and the folder stay.",
                                "Foto dapat dipulihkan sebelum Android menghapusnya. File lain dan folder tetap ada."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    step == AlbumRemovalStep.ConfirmEmpty -> {
                        Text(
                            rayaDisplayPath(target.folder.path),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(t("Choose this exact folder in Android. Raya removes only a verified empty directory.",
                            "Pilih folder ini di Android. Raya hanya menghapus folder yang dipastikan benar-benar kosong."))
                    }
                    step == AlbumRemovalStep.Result -> Text(result.orEmpty())
                }
            }
        },
        actions = {
            when {
                busy && deletingFolder -> Unit
                busy -> {
                    if (moveGate.awaitingTap || trashGate.awaitingTap) RayaDialogPrimary(
                        t("Continue", "Lanjutkan"),
                        onClick = { moveGate.continueTapped(); trashGate.continueTapped() },
                    )
                    RayaActionCancel(t("Stop", "Berhenti"), onClick = {
                        stop.set(true); moveGate.stopTapped(); trashGate.stopTapped()
                    })
                }
                step == AlbumRemovalStep.Options -> {
                    RayaActionGroup {
                        var divider = false
                        if (target.items.isNotEmpty()) {
                            RayaActionRow(
                                title = t("Move contents", "Pindahkan isi"),
                                subtitle = t("To another album", "Ke album lain"),
                                iconRes = R.drawable.ic_native_move,
                                enabled = full,
                                chevron = true,
                                onClick = { step = AlbumRemovalStep.Destinations },
                            )
                            divider = true
                            RayaActionRow(
                                title = t("Move contents to Trash", "Pindahkan isi ke Sampah"),
                                subtitle = t("Folder stays for restore", "Folder tetap ada untuk pemulihan"),
                                iconRes = R.drawable.ic_raya_trash_regular,
                                danger = true,
                                enabled = full,
                                showDivider = divider,
                                onClick = { step = AlbumRemovalStep.ConfirmTrash },
                            )
                        } else {
                            RayaActionRow(
                                title = t("Remove empty folder", "Hapus folder kosong"),
                                subtitle = t("Only if truly empty", "Hanya jika benar-benar kosong"),
                                iconRes = R.drawable.ic_raya_trash_regular,
                                danger = true,
                                enabled = full && removableAlbumFolder(target.identity),
                                onClick = { step = AlbumRemovalStep.ConfirmEmpty },
                            )
                            divider = true
                        }
                        onHide?.let { hide ->
                            RayaActionRow(
                                title = t("Hide from Moments", "Sembunyikan dari Momen"),
                                subtitle = t("Files and album stay", "File dan album tetap ada"),
                                iconRes = R.drawable.ic_visibility_off,
                                showDivider = divider,
                                onClick = { hide(); closeDialog() },
                            )
                        }
                    }
                    RayaActionCancel(t("Cancel", "Batal"), onClick = ::closeDialog)
                }
                step == AlbumRemovalStep.Destinations ->
                    RayaActionCancel(t("Back", "Kembali"), onClick = { step = AlbumRemovalStep.Options })
                step == AlbumRemovalStep.ConfirmMove -> {
                    RayaDialogPrimary(t("Move files", "Pindahkan file"), onClick = ::move, enabled = full)
                    RayaActionCancel(t("Back", "Kembali"), onClick = { step = AlbumRemovalStep.Options })
                }
                step == AlbumRemovalStep.ConfirmTrash -> {
                    RayaDialogPrimary(
                        t("Move to Trash", "Ke Sampah"), onClick = ::trash,
                        enabled = full, danger = true,
                    )
                    RayaActionCancel(t("Back", "Kembali"), onClick = { step = AlbumRemovalStep.Options })
                }
                step == AlbumRemovalStep.ConfirmEmpty -> {
                    RayaDialogPrimary(
                        t("Choose folder", "Pilih folder"), onClick = ::chooseExactFolder,
                        enabled = full && !selectingTree,
                    )
                    RayaActionCancel(t("Back", "Kembali"), onClick = { step = AlbumRemovalStep.Options })
                }
                step == AlbumRemovalStep.Result -> {
                    if (offerCleanup) RayaDialogPrimary(
                        t("Check empty folder", "Periksa folder kosong"),
                        onClick = { step = AlbumRemovalStep.ConfirmEmpty }, enabled = full,
                    )
                    RayaActionCancel(t("Done", "Selesai"), onClick = ::closeDialog)
                }
            }
        },
    )
}
