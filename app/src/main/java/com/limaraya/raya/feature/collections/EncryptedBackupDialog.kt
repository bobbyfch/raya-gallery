package com.limaraya.raya.feature.collections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.limaraya.raya.data.AlbumCoverStore
import com.limaraya.raya.data.BackupPayload
import com.limaraya.raya.data.MAX_ENCRYPTED_BACKUP_BYTES
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.OrganizeStore
import com.limaraya.raya.data.ProfileStore
import com.limaraya.raya.data.RayaCollection
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.SmartAlbum
import com.limaraya.raya.data.buildCollectionBackup
import com.limaraya.raya.data.coverIdentity
import com.limaraya.raya.data.decodeAlbumCovers
import com.limaraya.raya.data.encodeAlbumCovers
import com.limaraya.raya.data.decodeCollectionBackup
import com.limaraya.raya.data.decryptBackup
import com.limaraya.raya.data.encodeCollectionBackup
import com.limaraya.raya.data.encryptBackup
import com.limaraya.raya.data.reconcileCollectionBackup
import com.limaraya.raya.data.t
import com.limaraya.raya.data.validatedRestoredFolderCovers
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.RayaDialog
import com.limaraya.raya.ui.components.RayaDialogPrimary
import com.limaraya.raya.ui.components.RayaDialogSecondary
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaDocumentValue
import com.limaraya.raya.ui.components.consumeRayaDocument
import com.limaraya.raya.ui.components.uri
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val OWNER = "encrypted-backup"

/**
 * Cadangan lokal terenkripsi kata sandi: koleksi (referensi+hash), album
 * pintar, nama profil. Tanpa berkas foto,
 * tanpa cloud. Impor selalu pratinjau dulu, tidak menimpa tanpa konfirmasi.
 */
@Composable
internal fun EncryptedBackupDialog(
    collections: List<RayaCollection>,
    smartAlbums: List<SmartAlbum>,
    library: List<MediaItem>,
    onDismiss: () -> Unit,
    onOpenCollectionBackup: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val host = LocalRayaDocumentPicker.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<BackupPayload?>(null) }
    var pendingImportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var showAdvanced by remember { mutableStateOf(false) }

    fun fail(message: String) { status = message; busy = false }

    val returned = host?.result(OWNER)
    LaunchedEffect(returned?.request?.token) {
        val h = host ?: return@LaunchedEffect
        val token = returned?.request?.token ?: return@LaunchedEffect
        val result = consumeRayaDocument(h, OWNER, token, lifecycle) ?: return@LaunchedEffect
        val uri = result.uri ?: return@LaunchedEffect
        when (result.request.kind) {
            RayaDocumentKind.Octet -> {
                val bytes = h.takeDraft<ByteArray>(OWNER, token)
                if (bytes == null) {
                    fail(t("Backup data is no longer available. Export again.",
                        "Data cadangan sudah tidak tersedia. Ekspor kembali."))
                } else {
                    busy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                context.contentResolver.openOutputStream(uri, "wt")?.use {
                                    it.write(bytes); it.flush()
                                } ?: error("Destination unavailable")
                            }
                            status = t("Encrypted backup saved. Keep the password safe; Raya cannot recover it.",
                                "Cadangan terenkripsi tersimpan. Jaga kata sandinya; Raya tidak bisa memulihkannya.")
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) {
                            status = t("Could not write the backup file.",
                                "Berkas cadangan tidak bisa ditulis.")
                        } finally { busy = false }
                    }
                }
            }
            RayaDocumentKind.Open -> {
                busy = true
                scope.launch {
                    try {
                        val bytes = withContext(Dispatchers.IO) {
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                // Baca terbatas: cap harus melindungi
                                // memori sebelum file raksasa termuat.
                                val out = java.io.ByteArrayOutputStream()
                                val buffer = ByteArray(16 * 1024)
                                var total = 0
                                var tooLarge = false
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    total += read
                                    if (total > MAX_ENCRYPTED_BACKUP_BYTES) { tooLarge = true; break }
                                    out.write(buffer, 0, read)
                                }
                                if (tooLarge) null else out.toByteArray()
                            }
                        }
                        if (bytes == null) {
                            fail(t("That file is too large or unreadable.",
                                "Berkas itu terlalu besar atau tidak bisa dibaca."))
                        } else {
                            pendingImportBytes = bytes
                            status = t("Enter the backup password, then open the preview.",
                                "Masukkan kata sandi cadangan, lalu buka pratinjaunya.")
                            busy = false
                        }
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) {
                        fail(t("Could not read that file.", "Berkas itu tidak bisa dibaca."))
                    }
                }
            }
            else -> Unit
        }
    }

    fun export() {
        if (password.length < 8) {
            status = t("Use a password of at least 8 characters.",
                "Pakai kata sandi minimal 8 karakter.")
            return
        }
        if (password != confirm) {
            status = t("Passwords do not match.", "Kata sandi tidak sama.")
            return
        }
        busy = true; status = null
        val pw = password.toCharArray()
        scope.launch {
            try {
                val manifest = buildCollectionBackup(
                    context.contentResolver, collections, library) { _, _ -> }
                val payload = withContext(Dispatchers.IO) {
                    BackupPayload(
                        createdAtMs = System.currentTimeMillis(),
                        profileName = ProfileStore(context.applicationContext).loadName(),
                        collectionsBackupJson = String(
                            encodeCollectionBackup(manifest), Charsets.UTF_8),
                        smartAlbums = smartAlbums,
                        folderCoversJson = encodeAlbumCovers(
                            AlbumCoverStore(context.applicationContext).covers.first()),
                    )
                }
                val bytes = withContext(Dispatchers.Default) { encryptBackup(payload, pw) }
                val launched = host?.launchWithDraft(
                    OWNER, RayaDocumentKind.Octet,
                    name = "Raya-backup.rayabak", draftPayload = bytes,
                ) == true
                if (!launched) fail(t("Document picker unavailable or busy.",
                    "Pemilih berkas tidak tersedia atau sedang digunakan."))
                else busy = false
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                fail(t("Backup failed. Nothing was written.",
                    "Cadangan gagal. Tidak ada yang ditulis."))
            } finally {
                pw.fill('\u0000')
            }
        }
    }

    fun openPreview() {
        val bytes = pendingImportBytes ?: return
        if (password.isEmpty()) {
            status = t("Enter the backup password first.",
                "Masukkan kata sandi cadangan dulu.")
            return
        }
        busy = true; status = null
        val pw = password.toCharArray()
        scope.launch {
            try {
                val payload = withContext(Dispatchers.Default) { decryptBackup(bytes, pw) }
                if (payload == null) {
                    fail(t("Wrong password or this is not a Raya encrypted backup.",
                        "Kata sandi salah atau ini bukan cadangan terenkripsi Raya."))
                } else {
                    preview = payload
                    busy = false
                }
            } finally {
                pw.fill('\u0000')
            }
        }
    }

    fun restore(payload: BackupPayload) {
        busy = true; status = null
        scope.launch {
            try {
                var restoredCollections = 0
                val manifest = decodeCollectionBackup(
                    payload.collectionsBackupJson.toByteArray(Charsets.UTF_8))
                if (manifest != null) {
                    val matches = reconcileCollectionBackup(
                        context.contentResolver, manifest, library) { _, _ -> }
                    val restored = matches.restore(restoreFolders = false)
                    val result = RayaCollectionsStore(context.applicationContext)
                        .importBackup(collections, restored.collections)
                    restoredCollections = result?.added ?: 0
                }
                withContext(Dispatchers.IO) {
                    if (payload.profileName.isNotBlank()) {
                        ProfileStore(context.applicationContext).saveName(payload.profileName)
                    }
                    val organize = OrganizeStore(context.applicationContext)
                    val existing = organize.smartAlbums.first().mapTo(HashSet()) { it.id }
                    payload.smartAlbums.filter { it.id !in existing }
                        .forEach { organize.saveSmartAlbum(it) }
                    val incomingCovers = decodeAlbumCovers(payload.folderCoversJson)
                    if (!incomingCovers.isNullOrEmpty()) {
                        AlbumCoverStore(context.applicationContext).restoreCovers(
                            validatedRestoredFolderCovers(
                                incomingCovers, library.map { it.coverIdentity() }))
                    }
                }
                preview = null
                pendingImportBytes = null
                status = t(
                    "Restored $restoredCollections new collections, smart albums and profile. Existing data was kept.",
                    "$restoredCollections koleksi baru, album pintar, dan profil dipulihkan. Data lama tetap dipertahankan.")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                status = t("Restore failed. Existing data was not replaced.",
                    "Pemulihan gagal. Data lama tidak diganti.")
            } finally { busy = false }
        }
    }

    RayaDialog(
        title = t("Local backup", "Cadangan lokal"),
        onDismissRequest = { if (!busy) onDismiss() },
        message = {
            Column(verticalArrangement = Arrangement.spacedBy(Bloom.step)) {
                Text(t(
                    "One encrypted file with collections, smart albums and your local profile. " +
                        "No photo files, no cloud. Only your password can open it.",
                    "Satu berkas terenkripsi berisi koleksi, album pintar, dan profil lokalmu. " +
                        "Tanpa berkas foto, tanpa cloud. Hanya kata sandimu yang bisa membukanya."))
                if (preview == null) {
                    OutlinedTextField(
                        password, { password = it }, singleLine = true,
                        label = { Text(t("Backup password", "Kata sandi cadangan")) },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        confirm, { confirm = it }, singleLine = true,
                        label = { Text(t("Repeat password (export)", "Ulangi kata sandi (ekspor)")) },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    val payload = preview!!
                    val collectionCount = remember(payload) {
                        decodeCollectionBackup(
                            payload.collectionsBackupJson.toByteArray(Charsets.UTF_8))
                            ?.collections?.size ?: 0
                    }
                    Text(t("Backup preview", "Pratinjau cadangan"),
                        style = MaterialTheme.typography.titleMedium)
                    Text(t(
                        "$collectionCount collections · ${payload.smartAlbums.size} smart albums" +
                            if (payload.profileName.isNotBlank()) " · profile “${payload.profileName}”" else "",
                        "$collectionCount koleksi · ${payload.smartAlbums.size} album pintar" +
                            if (payload.profileName.isNotBlank()) " · profil “${payload.profileName}”" else ""))
                    Text(t("Restoring merges with what you have. Nothing existing is replaced.",
                        "Pemulihan menggabungkan dengan data yang ada. Tidak ada data lama yang diganti."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                status?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        actions = {
            if (preview != null) {
                RayaDialogPrimary(t("Restore backup", "Pulihkan cadangan"),
                    enabled = !busy, onClick = { restore(preview!!) })
                RayaDialogSecondary(t("Discard preview", "Buang pratinjau"),
                    enabled = !busy, onClick = { preview = null; pendingImportBytes = null })
            } else {
                RayaDialogPrimary(t("Export encrypted backup", "Ekspor cadangan terenkripsi"),
                    enabled = !busy, onClick = ::export)
                if (pendingImportBytes != null) {
                    RayaDialogPrimary(t("Open preview", "Buka pratinjau"),
                        enabled = !busy, onClick = ::openPreview)
                } else {
                    RayaDialogSecondary(t("Import backup", "Impor cadangan"),
                        enabled = !busy, onClick = {
                            if (host?.launch(OWNER, RayaDocumentKind.Open,
                                    mimeTypes = arrayOf("application/octet-stream", "*/*")) != true) {
                                status = t("Document picker unavailable or busy.",
                                    "Pemilih berkas tidak tersedia atau sedang digunakan.")
                            }
                        })
                }
                // Jalur JSON lama bukan pilihan setara: tersembunyi di
                // Lanjutan supaya dialog utama tetap satu jalan jelas.
                RayaDialogSecondary(
                    if (showAdvanced) t("Hide advanced", "Sembunyikan lanjutan")
                    else t("Advanced", "Lanjutan"),
                    enabled = !busy, onClick = { showAdvanced = !showAdvanced })
                if (showAdvanced) {
                    RayaDialogSecondary(
                        t("Collection backup only (JSON, legacy)",
                            "Cadangan koleksi saja (JSON, lama)"),
                        enabled = !busy, onClick = onOpenCollectionBackup)
                }
            }
            RayaDialogSecondary(t("Close", "Tutup"), enabled = !busy, onClick = onDismiss)
        },
    )
}
