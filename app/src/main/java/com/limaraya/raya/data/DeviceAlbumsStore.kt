package com.limaraya.raya.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.MediaStore
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal const val DEVICE_ALBUM_AUTHORITY = "com.android.externalstorage.documents"
private val createAlbumMutex = Mutex()
private val Context.deviceAlbumsPrefs by preferencesDataStore(name = "raya_device_albums", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() })
private val folderRecordsKey = stringSetPreferencesKey("device_album_folders_v1")
private val fatReservedNames = Regex("(?:CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])", RegexOption.IGNORE_CASE)

internal fun validDeviceAlbumName(raw: String): String? {
    if (raw.any { it.isISOControl() }) return null
    val name = Normalizer.normalize(raw.trim(), Normalizer.Form.NFC)
    if (name.isEmpty() || Character.codePointCount(name, 0, name.length) > 60 ||
        name.startsWith('.') || name.endsWith('.') ||
        name.any { it.isISOControl() || it in "\\/:*?\"<>|" } ||
        fatReservedNames.matches(name.substringBefore('.').trimEnd())
    ) return null
    return name
}

internal data class DeviceAlbumLocation(val volume: String, val path: String)

internal fun deviceAlbumLocation(documentId: String, mounted: Set<String>): DeviceAlbumLocation? {
    val separator = documentId.indexOf(':')
    if (separator <= 0) return null
    val root = documentId.substring(0, separator)
    val volume = when {
        root.equals("primary", ignoreCase = true) -> "external_primary"
        root.matches(Regex("[A-Za-z0-9-]{4,64}")) -> root.lowercase(Locale.ROOT)
        else -> return null
    }
    val actualVolume = mounted.firstOrNull { it.equals(volume, ignoreCase = true) } ?: return null
    if (actualVolume.equals("external", true) || actualVolume.equals("internal", true)) return null
    val path = selectionFolderPath(documentId.substring(separator + 1)) ?: return null
    val parts = path.trimEnd('/').split('/')
    // Both MediaStore image and video destinations support these collections.
    if (parts.first().lowercase(Locale.ROOT) !in setOf("dcim", "pictures") ||
        parts.any { it.startsWith('.') }
    ) return null
    return DeviceAlbumLocation(actualVolume, path)
}

internal data class DeviceAlbumParent(
    val tree: Uri,
    val documentId: String,
    val location: DeviceAlbumLocation,
)

internal sealed interface DeviceAlbumCreation {
    data class Created(val folder: SelectionFolder) : DeviceAlbumCreation
    data object InvalidName : DeviceAlbumCreation
    data object InvalidParent : DeviceAlbumCreation
    data object Duplicate : DeviceAlbumCreation
    data object Failed : DeviceAlbumCreation
    /** A provider already created something; do not delete an unknown/non-empty tree. */
    data object CreatedWithoutListing : DeviceAlbumCreation
    data class ProviderRenamed(val actualName: String) : DeviceAlbumCreation
}

internal suspend fun inspectDeviceAlbumParent(context: Context, uri: Uri): DeviceAlbumParent? =
    withContext(Dispatchers.IO) {
        try {
            writableParent(context.applicationContext, uri)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

private fun writableParent(context: Context, tree: Uri): DeviceAlbumParent? {
    val id = localDeviceTreeId(tree) ?: return null
    val location = deviceAlbumLocation(id, MediaStore.getExternalVolumeNames(context)) ?: return null
    val access = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    if (context.checkUriPermission(tree, Process.myPid(), Process.myUid(), access) !=
        android.content.pm.PackageManager.PERMISSION_GRANTED) return null
    val resolver = context.contentResolver
    val info = resolver.queryLocalFolder(DocumentsContract.buildDocumentUriUsingTree(tree, id)) ?: return null
    if (info.flags and Document.FLAG_DIR_SUPPORTS_CREATE == 0) return null
    return DeviceAlbumParent(tree, id, location)
}

private fun localDeviceTreeId(uri: Uri): String? =
    if (uri.scheme == ContentResolver.SCHEME_CONTENT && uri.authority == DEVICE_ALBUM_AUTHORITY &&
        DocumentsContract.isTreeUri(uri)
    ) DocumentsContract.getTreeDocumentId(uri) else null

private data class LocalFolderInfo(val name: String, val flags: Int)

private fun ContentResolver.queryLocalFolder(uri: Uri): LocalFolderInfo? =
    query(uri, arrayOf(Document.COLUMN_MIME_TYPE, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_FLAGS),
        null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst() || cursor.getString(0) != Document.MIME_TYPE_DIR) return@use null
        LocalFolderInfo(cursor.getString(1).orEmpty(), cursor.getInt(2))
    }

private fun ContentResolver.hasAlbumChild(parent: DeviceAlbumParent, name: String): Boolean? =
    query(
        DocumentsContract.buildChildDocumentsUriUsingTree(parent.tree, parent.documentId),
        arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null,
    )?.use { cursor ->
        while (cursor.moveToNext()) {
            val value = cursor.getString(0) ?: continue
            if (Normalizer.normalize(value, Normalizer.Form.NFC).equals(name, ignoreCase = true)) return@use true
        }
        false
    }

private data class DeviceAlbumRecord(
    val tree: Uri,
    val documentId: String,
) {
    // SAF identifiers store the verified path; user-visible labels come from it.
    val documentUri: Uri get() = DocumentsContract.buildDocumentUriUsingTree(tree, documentId)
    fun encode(): String = "$tree\n$documentId"
}

private fun decodeDeviceAlbumRecord(raw: String): DeviceAlbumRecord? {
    val fields = raw.split('\n')
    if (fields.size != 2 || fields[1].isEmpty()) return null
    val tree = Uri.parse(fields[0])
    val parentId = try { localDeviceTreeId(tree) } catch (_: IllegalArgumentException) { null } ?: return null
    val prefix = parentId.trimEnd('/') + "/"
    val childName = fields[1].removePrefix(prefix)
    return if (childName != fields[1] && validDeviceAlbumName(childName) == childName) {
        DeviceAlbumRecord(tree, fields[1])
    } else null
}

@OptIn(ExperimentalCoroutinesApi::class)
internal class DeviceAlbumsStore(context: Context) {
    private val app = context.applicationContext
    private val store = app.deviceAlbumsPrefs

    val folders: Flow<List<SelectionFolder>> = store.data
        .map { saved -> saved[folderRecordsKey].orEmpty().mapNotNull(::decodeDeviceAlbumRecord) }
        .distinctUntilChanged()
        .flatMapLatest { records ->
            if (records.isEmpty()) flowOf(emptyList())
            else observeDeviceAlbumChanges(app, records).map { readVerifiedFolders(records) }
        }
        .distinctUntilChanged()
        .catch { if (it is kotlinx.coroutines.CancellationException) throw it else emit(emptyList()) }
        .flowOn(Dispatchers.IO)

    private fun readVerifiedFolders(records: List<DeviceAlbumRecord>): List<SelectionFolder> {
        val mounted = MediaStore.getExternalVolumeNames(app)
        val resolver = app.contentResolver
        val readable = resolver.persistedUriPermissions.filter { it.isReadPermission }.mapTo(HashSet()) { it.uri }
        return records.mapNotNull { record ->
            if (record.tree !in readable) return@mapNotNull null
            val location = deviceAlbumLocation(record.documentId, mounted) ?: return@mapNotNull null
            try {
                val info = resolver.queryLocalFolder(record.documentUri) ?: return@mapNotNull null
                val label = location.path.trimEnd('/').substringAfterLast('/')
                if (info.name != label) return@mapNotNull null
                SelectionFolder(location.volume, location.path, label)
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: IllegalStateException) {
                null
            }
        }.distinctBy { it.volume to it.path }.sortedBy { it.label.lowercase(Locale.ROOT) }
    }

    /** Called only after atomic empty directory removal succeeded. Retain shared tree grants. */
    suspend fun forgetDeletedFolder(folder: SelectionFolder) {
        val mounted = MediaStore.getExternalVolumeNames(app)
        store.edit { prefs ->
            prefs[folderRecordsKey] = prefs[folderRecordsKey].orEmpty().filterNot { raw ->
                val record = decodeDeviceAlbumRecord(raw) ?: return@filterNot false
                val location = deviceAlbumLocation(record.documentId, mounted) ?: return@filterNot false
                location.volume == folder.volume && location.path == folder.path
            }.toSet()
        }
    }

    suspend fun create(tree: Uri, rawName: String): DeviceAlbumCreation {
        val name = validDeviceAlbumName(rawName) ?: return DeviceAlbumCreation.InvalidName
        return createAlbumMutex.withLock {
            withContext(Dispatchers.IO) {
                val resolver = app.contentResolver
                var created: Uri? = null
                try {
                    val parent = writableParent(app, tree) ?: return@withContext DeviceAlbumCreation.InvalidParent
                    when (resolver.hasAlbumChild(parent, name)) {
                        true -> return@withContext DeviceAlbumCreation.Duplicate
                        false -> Unit
                        null -> return@withContext DeviceAlbumCreation.Failed
                    }
                    val parentUri = DocumentsContract.buildDocumentUriUsingTree(tree, parent.documentId)
                    val child = DocumentsContract.createDocument(resolver, parentUri, Document.MIME_TYPE_DIR, name)
                        ?: return@withContext DeviceAlbumCreation.Failed
                    created = child
                    if (child.authority != DEVICE_ALBUM_AUTHORITY ||
                        DocumentsContract.getTreeDocumentId(child) != parent.documentId
                    ) return@withContext DeviceAlbumCreation.CreatedWithoutListing
                    val childId = DocumentsContract.getDocumentId(child)
                    val location = deviceAlbumLocation(childId, MediaStore.getExternalVolumeNames(app))
                        ?: return@withContext DeviceAlbumCreation.CreatedWithoutListing
                    val info = resolver.queryLocalFolder(child) ?: return@withContext DeviceAlbumCreation.CreatedWithoutListing
                    if (info.name != name) return@withContext DeviceAlbumCreation.ProviderRenamed(info.name)
                    if (location.volume != parent.location.volume || location.path != "${parent.location.path}$name/") {
                        return@withContext DeviceAlbumCreation.CreatedWithoutListing
                    }

                    // A retained read grant lets us verify an empty album still exists
                    // after restart. Future writes always require a newly authorized grant.
                    val wasReadable = resolver.persistedUriPermissions.any { it.uri == tree && it.isReadPermission }
                    if (!wasReadable) resolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    try {
                        val record = DeviceAlbumRecord(tree, childId)
                        store.edit { prefs ->
                            prefs[folderRecordsKey] = prefs[folderRecordsKey].orEmpty().filterNot { raw ->
                                val other = decodeDeviceAlbumRecord(raw)
                                other?.documentId?.equals(childId, ignoreCase = true) == true
                            }.toSet() + record.encode()
                        }
                    } catch (e: Exception) {
                        if (!wasReadable) runCatching {
                            resolver.releasePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        throw e
                    }
                    DeviceAlbumCreation.Created(SelectionFolder(location.volume, location.path, name))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (created == null) DeviceAlbumCreation.Failed else DeviceAlbumCreation.CreatedWithoutListing
                }
            }
        }
    }
}

private fun observeDeviceAlbumChanges(app: Context, records: List<DeviceAlbumRecord>): Flow<Unit> = callbackFlow {
    val resolver = app.contentResolver
    val handler = Handler(Looper.getMainLooper())
    val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) { trySend(Unit) }
    }
    records.map { it.documentUri }.distinct().forEach { uri ->
        runCatching { resolver.registerContentObserver(uri, false, observer) }
    }
    val storage = app.getSystemService(StorageManager::class.java)
    val listener = object : StorageManager.StorageVolumeCallback() {
        override fun onStateChanged(volume: StorageVolume) { trySend(Unit) }
    }
    if (storage != null) runCatching { storage.registerStorageVolumeCallback(app.mainExecutor, listener) }
    trySend(Unit)
    awaitClose {
        runCatching { resolver.unregisterContentObserver(observer) }
        if (storage != null) runCatching { storage.unregisterStorageVolumeCallback(listener) }
    }
}.conflate()
