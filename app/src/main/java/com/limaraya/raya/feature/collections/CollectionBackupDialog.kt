package com.limaraya.raya.feature.collections

import android.net.Uri
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.uri
import com.limaraya.raya.ui.components.RayaDocumentValue
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaDocumentReturned
import com.limaraya.raya.ui.components.consumeRayaDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.limaraya.raya.data.CollectionBackupMatches
import com.limaraya.raya.data.CollectionImportPreview
import com.limaraya.raya.data.CollectionRestore
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaCollection
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.buildCollectionBackup
import com.limaraya.raya.data.decodeCollectionBackup
import com.limaraya.raya.data.encodeCollectionBackup
import com.limaraya.raya.data.mergeCollectionBackup
import com.limaraya.raya.data.readCollectionBackupBytes
import com.limaraya.raya.data.reconcileCollectionBackup
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaDialog
import com.limaraya.raya.ui.components.RayaDialogPrimary
import com.limaraya.raya.ui.components.RayaDialogSecondary
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ReviewedBackup(
    val matches: CollectionBackupMatches,
    val includeFolders: Boolean,
    val expectedCollections: List<RayaCollection>,
    val restore: CollectionRestore,
    val plan: CollectionImportPreview,
)

private data class PendingCollectionExport(
    val bytes: ByteArray,
    val library: List<MediaItem>,
    val collections: List<RayaCollection>,
    val unverified: Int,
)

/** Metadata-only portable backup via Android's system file picker. Explicit user action
 * for every export/import. No persistent media grant or storage-location permission. */
@Composable
internal fun CollectionBackupDialog(
    collections: List<RayaCollection>,
    visibleLibrary: List<MediaItem>,
    isLibraryCurrent: () -> Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { RayaCollectionsStore(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val libraryNow by rememberUpdatedState(visibleLibrary)
    val currentScope by rememberUpdatedState(isLibraryCurrent)
    val collectionsNow by rememberUpdatedState(collections)
    var work by remember { mutableStateOf<Job?>(null) }
    var busy by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0 to 0) }
    var status by remember { mutableStateOf<String?>(null) }
    var imported by remember { mutableStateOf<CollectionBackupMatches?>(null) }
    var matchedLibrary by remember { mutableStateOf<List<MediaItem>?>(null) }
    var restoreFolders by remember { mutableStateOf(false) }

    fun progressUpdate(done: Int, total: Int) {
        scope.launch { progress = done to total }
    }
    fun failed() {
        status = t("Couldn’t finish the backup. No collection was overwritten.",
            "Cadangan tidak berhasil diproses. Tidak ada koleksi yang ditimpa.")
    }

    fun exportStillCurrent(pending: PendingCollectionExport): Boolean =
        currentScope() && pending.library === libraryNow && pending.collections == collectionsNow
    fun exportInvalidated() {
        status = t("Library or collections changed. No backup data was written. Export again.",
            "Galeri atau koleksi berubah. Data cadangan tidak ditulis. Ekspor kembali.")
    }
    val documentHost = LocalRayaDocumentPicker.current
    val documentOwner = "collection-backup"
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Disposal (immediate lock) must not cancel the broker request or lose
    // the export payload: both live above the gate until the owner returns.
    // Only an explicit user dismiss cancels a pending/returned request.
    fun dismiss() {
        if (busy) return
        val host = documentHost
        if (host != null && host.hasPendingOrReturned(documentOwner))
            host.cancelOwner(documentOwner)
        onDismiss()
    }
    fun receiveExport(document: RayaDocumentReturned<RayaDocumentValue>) {
        val host = documentHost ?: return
        // Taking first also clears the draft when the picker was cancelled.
        val pending = host.takeDraft<PendingCollectionExport>(documentOwner, document.request.token)
        val uri = document.uri ?: return
        if (pending == null) {
            status = t("Backup data is no longer available, so nothing was written. The chosen file may be empty; export again.",
                "Data cadangan sudah tidak tersedia, jadi tidak ada yang ditulis. Berkas pilihan mungkin kosong; ekspor kembali.")
        } else if (!host.canProcess(document.request)) {
            status = t("Access changed. No backup data was written. Export again.",
                "Akses berubah. Data cadangan tidak ditulis. Ekspor kembali.")
        } else {
            // The system picker can be open for a long time; neither old library
            // scope nor old collection metadata may cross the export boundary.
            if (!exportStillCurrent(pending)) {
                exportInvalidated()
            } else {
                busy = true
                checking = false
                work = scope.launch {
                    try {
                        val written = withContext(Dispatchers.IO) {
                            val stillCurrent = withContext(Dispatchers.Main.immediate) { host.canProcess(document.request) && exportStillCurrent(pending) }
                            if (!stillCurrent) return@withContext false
                            context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
                                stream.write(pending.bytes)
                                stream.flush()
                            } ?: error("Destination unavailable")
                            true
                        }
                        if (!written) exportInvalidated()
                        else status = if (pending.unverified == 0)
                            t("Backup saved. No photo or video bytes were included.", "Cadangan tersimpan tanpa berkas foto atau video.")
                        else t("Backup saved. ${pending.unverified} references could not be verified.",
                            "Cadangan tersimpan. ${pending.unverified} referensi belum dapat diverifikasi.")
                    } catch (error: CancellationException) { throw error }
                    catch (_: Exception) { failed() }
                    finally { busy = false; checking = false }
                }
            }
        }
    }
    fun receiveRestore(document: RayaDocumentReturned<RayaDocumentValue>) {
        val host = documentHost ?: return
        val uri = document.uri
        if (uri != null && (!host.canProcess(document.request) || !currentScope())) {
            status = t("Library access changed. Verify the backup again.", "Akses galeri berubah. Verifikasi cadangan kembali.")
            return
        }
        if (uri != null) {
            busy = true
            checking = true
            status = null
            progress = 0 to 0
            imported = null
            matchedLibrary = null
            restoreFolders = false
            val source = libraryNow
            work = scope.launch {
                try {
                    val manifest = withContext(Dispatchers.IO) {
                        if (!withContext(Dispatchers.Main.immediate) { host.canProcess(document.request) && currentScope() })
                            return@withContext null
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            readCollectionBackupBytes(input)?.let(::decodeCollectionBackup)
                        }
                    }
                    if (manifest == null) {
                        status = t("This file is not a valid Raya collection backup.", "Berkas ini bukan cadangan koleksi Raya yang valid.")
                    } else {
                        val result = reconcileCollectionBackup(context.contentResolver, manifest, source, ::progressUpdate)
                        if (host.canProcess(document.request) && currentScope() && source === libraryNow) {
                            imported = result
                            matchedLibrary = source
                        } else status = t("Library access changed. Verify the backup again.", "Akses galeri berubah. Verifikasi cadangan kembali.")
                    }
                } catch (error: CancellationException) { throw error }
                catch (_: Exception) { failed() }
                finally { busy = false; checking = false }
            }
        }
    }


    val returnedDocument = documentHost?.result(documentOwner)
    LaunchedEffect(returnedDocument?.request?.token) {
        val host = documentHost ?: return@LaunchedEffect
        val token = returnedDocument?.request?.token ?: return@LaunchedEffect
        val result = consumeRayaDocument(host, documentOwner, token, lifecycle) ?: return@LaunchedEffect
        when (result.request.kind) {
            RayaDocumentKind.Json -> receiveExport(result)
            RayaDocumentKind.Open -> receiveRestore(result)
            else -> Unit
        }
    }

    // Toggling the folder policy never re-reads photo data. Build potentially large
    // preview lists off the main thread and never show a result for old input.
    val requested = imported
    val includeFolders = restoreFolders
    val reviewed by produceState<ReviewedBackup?>(null, requested, includeFolders, collections) {
        value = requested?.let { snapshot ->
            withContext(Dispatchers.Default) {
                val result = snapshot.restore(includeFolders)
                ReviewedBackup(snapshot, includeFolders, collections, result, mergeCollectionBackup(collections, result.collections))
            }
        }
    }
    val review = reviewed?.takeIf {
        it.matches === requested && it.includeFolders == includeFolders && it.expectedCollections == collections
    }
    val resolved = review?.restore
    val plan = review?.plan

    RayaDialog(
        title = t("Collection backup", "Cadangan koleksi"),
        onDismissRequest = { dismiss() },
        message = {
            Column(verticalArrangement = Arrangement.spacedBy(Bloom.step)) {
                Text(t("Back up collection names, notes, categories and links. No photos, videos or Vault data.",
                    "Cadangkan nama, cerita, kategori dan tautan koleksi. Tanpa foto, video atau data Brankas."))
                Text(t("Raya checks for exact copies. Keep this backup private: it includes collection names and folder paths.",
                    "Raya mencari salinan yang sama persis. Jaga cadangan ini: ada nama koleksi dan lokasi folder."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (busy) {
                    if (progress.second > 0) {
                        LinearProgressIndicator(progress = { (progress.first.toFloat() / progress.second).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth())
                        Text(t("Checking ${progress.first} of ${progress.second} files", "Memeriksa ${progress.first} dari ${progress.second} berkas"),
                            style = MaterialTheme.typography.bodySmall)
                    } else LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (requested != null && review == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(t("Preparing restore preview", "Menyiapkan pratinjau pemulihan"),
                        style = MaterialTheme.typography.bodySmall)
                }
                if (resolved != null && plan != null) {
                    Text(t("Restore preview", "Pratinjau pemulihan"), style = MaterialTheme.typography.titleMedium)
                    Text(t("${plan.added} new collections · ${plan.unchanged} already present",
                        "${plan.added} koleksi baru · ${plan.unchanged} sudah ada"))
                    if (plan.conflicts > 0) Text(t("${plan.conflicts} ID conflicts kept separate; existing data is not changed.",
                        "${plan.conflicts} ID bertabrakan dipisahkan; data lama tidak diubah."))
                    Text(t("${resolved.matched} verified links · ${resolved.missing} missing or ambiguous",
                        "${resolved.matched} tautan terverifikasi · ${resolved.missing} hilang atau ambigu"))
                    Text(t("Only exact matches are restored. Missing files remain listed in the backup.",
                        "Hanya file yang sama persis dipulihkan. File yang belum ditemukan tetap tercatat di cadangan."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (resolved.folderLinks + resolved.skippedFolderLinks > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(checked = restoreFolders, onCheckedChange = { restoreFolders = it }, enabled = !busy)
                            Text(t("Reconnect exact album paths (includes their current and future contents)",
                                "Tautkan jalur album yang sama (termasuk isi kini dan mendatang)"))
                        }
                        Text(t("${resolved.folderLinks} album links restored · ${resolved.skippedFolderLinks} skipped",
                            "${resolved.folderLinks} tautan album dipulihkan · ${resolved.skippedFolderLinks} dilewati"),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (resolved.missing > 0 || resolved.skippedFolderLinks > 0)
                        Text(t("Some collections may be empty. You can add or relink albums later.",
                            "Sebagian koleksi mungkin kosong. Album dapat ditambah atau ditautkan kembali nanti."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                status?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        actions = {
            if (resolved != null && plan != null) {
                RayaDialogPrimary(
                    label = t("Restore ${plan.added} collections", "Pulihkan ${plan.added} koleksi"),
                    enabled = !busy && plan.added > 0,
                    onClick = {
                        if (!currentScope() || matchedLibrary !== libraryNow) {
                            imported = null
                            status = t("Library access changed. Verify the backup again.", "Akses galeri berubah. Verifikasi cadangan kembali.")
                        } else {
                            val expected = collections
                            busy = true
                            checking = false
                            work = scope.launch {
                                try {
                                    val result = store.importBackup(expected, resolved.collections)
                                    if (result == null) status = t("Collections changed. Review and restore again.",
                                        "Koleksi berubah. Tinjau lalu pulihkan kembali.")
                                    else {
                                        imported = null
                                        status = t("${result.added} collections restored. Originals were not moved.",
                                            "${result.added} koleksi dipulihkan. Berkas asli tidak dipindah.")
                                    }
                                } catch (error: CancellationException) { throw error }
                                catch (_: Exception) { failed() }
                                finally { busy = false }
                            }
                        }
                    },
                )
                RayaDialogSecondary(t("Discard preview", "Buang pratinjau"), enabled = !busy, onClick = { imported = null })
            } else if (requested != null) {
                RayaDialogSecondary(t("Discard preview", "Buang pratinjau"), enabled = !busy, onClick = { imported = null })
            } else {
                RayaDialogPrimary(t("Export metadata", "Ekspor metadata"),
                    enabled = !busy && collections.isNotEmpty() && currentScope(),
                    onClick = {
                        busy = true
                        checking = true
                        progress = 0 to 0
                        status = null
                        val source = libraryNow
                        val selected = collectionsNow
                        work = scope.launch {
                            try {
                                val manifest = buildCollectionBackup(context.contentResolver, selected, source, ::progressUpdate)
                                val bytes = withContext(Dispatchers.Default) { encodeCollectionBackup(manifest) }
                                val keys = selected.flatMapTo(HashSet()) { it.mediaKeys + it.excludedKeys + listOfNotNull(it.preferredCoverKey) }
                                val pending = PendingCollectionExport(bytes, source, selected,
                                    (keys.size - manifest.media.size).coerceAtLeast(0))
                                if (!exportStillCurrent(pending)) exportInvalidated()
                                else if (documentHost?.launchWithDraft(documentOwner, RayaDocumentKind.Json,
                                        name = "Raya-collections.json", draftPayload = pending) != true) {
                                    status = t("Document picker unavailable or busy.", "Pemilih berkas tidak tersedia atau sedang digunakan.")
                                }
                            } catch (error: CancellationException) { throw error }
                            catch (_: Exception) { failed() }
                            finally { busy = false; checking = false }
                        }
                    })
                RayaDialogSecondary(t("Import backup", "Impor cadangan"),
                    enabled = !busy && currentScope(), onClick = {
                        if (documentHost?.launch(documentOwner, RayaDocumentKind.Open,
                                mimeTypes = arrayOf("application/json", "application/octet-stream", "text/plain")) != true)
                            status = t("Document picker unavailable or busy.", "Pemilih berkas tidak tersedia atau sedang digunakan.")
                    })
            }
            if (busy && checking) RayaDialogSecondary(t("Cancel verification", "Batal verifikasi"), onClick = {
                work?.cancel(); status = t("Verification cancelled.", "Verifikasi dibatalkan.")
            })
            RayaDialogSecondary(t("Close", "Tutup"), enabled = !busy, onClick = { dismiss() })
        },
    )
}
