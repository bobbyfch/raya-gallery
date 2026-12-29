package com.limaraya.raya.data

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.os.Bundle
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlinx.coroutines.withContext

object MediaRepository {

    /** Hasil satu pemindaian MediaStore: library aktif + sampah sistem. */
    class Library(val items: List<MediaItem>, val trashed: List<MediaItem>) {
        // In-memory checkpoint only; never persist media scope across sessions.
        internal var checkpoint: LibraryCheckpoint? = null
        /** Query provider gagal total; beda dari library yang memang kosong. */
        internal var loadFailed: Boolean = false
    }

    internal data class LibraryCheckpoint(val volume: String, val version: String, val generation: Long)

    private data class ScanInventory(val checkpoint: LibraryCheckpoint,
        val items: java.lang.ref.WeakReference<List<MediaItem>>,
        val trashed: java.lang.ref.WeakReference<List<MediaItem>>)
    @Volatile private var scanInventory: ScanInventory? = null

    private fun rememberInventory(library: Library): Library {
        library.checkpoint?.let { stamp ->
            scanInventory = ScanInventory(stamp, java.lang.ref.WeakReference(library.items),
                java.lang.ref.WeakReference(library.trashed))
        }
        return library
    }

    /** Reuse the exact already-loaded full-access library when MediaStore
     * has not changed. Weak references impose no extra gallery retention;
     * partial grants, provider resets, multiple volumes and failures fall back. */
    suspend fun loadScanLibrary(context: Context): Library = withContext(Dispatchers.IO) {
        val cached = scanInventory
        val now = checkpoint(context)
        val items = cached?.items?.get()
        val trashed = cached?.trashed?.get()
        if (cached != null && now != null && now == cached.checkpoint && items != null && trashed != null)
            Library(items, trashed).apply { checkpoint = now }
        else loadLibrary(context)
    }

    private fun hasFullAccess(context: Context): Boolean {
        fun granted(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        return if (Build.VERSION.SDK_INT >= 33)
            granted(Manifest.permission.READ_MEDIA_IMAGES) && granted(Manifest.permission.READ_MEDIA_VIDEO)
        else granted(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun checkpoint(context: Context): LibraryCheckpoint? {
        if (!hasFullAccess(context)) return null
        return try {
            // The existing aggregate URI identity is not volume-qualified.
            // Multiple mounted volumes must use the established full path.
            val volume = MediaStore.getExternalVolumeNames(context).singleOrNull() ?: return null
            val version = MediaStore.getVersion(context, volume) ?: return null
            val generation = MediaStore.getGeneration(context, volume)
            if (version.isBlank() || generation < 0) null
            else LibraryCheckpoint(volume, version, generation)
        } catch (_: Exception) {
            null
        }
    }

    private fun MediaItem.stamp() = LibraryRowStamp(id, key, volumeName, generationModified, dateModifiedSec, trashed)

    private fun libraryFrom(all: List<MediaItem>): Library {
        val (items, trashed) = partitionRetainingSource(all) {
            if (it.trashed) GalleryRowGroup.Secondary else GalleryRowGroup.Primary
        }
        return Library(items, trashed)
    }

    // Proyeksi minimal: hanya kolom yang benar-benar dipakai UI/operasi.
    private val legacyProjection = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.DISPLAY_NAME,
        MediaStore.Files.FileColumns.DATE_ADDED,
        MediaStore.Files.FileColumns.DATE_TAKEN,
        MediaStore.Files.FileColumns.SIZE,
        MediaStore.Files.FileColumns.WIDTH,
        MediaStore.Files.FileColumns.HEIGHT,
        MediaStore.Files.FileColumns.DURATION,
        MediaStore.Files.FileColumns.BUCKET_ID,
        MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME,
        MediaStore.Files.FileColumns.MIME_TYPE,
        MediaStore.Files.FileColumns.MEDIA_TYPE,
        MediaStore.Files.FileColumns.RELATIVE_PATH,
        MediaStore.Files.FileColumns.IS_TRASHED,
        MediaStore.Files.FileColumns.DATE_EXPIRES,
    )
    private val volumeProjection = legacyProjection + MediaStore.MediaColumns.VOLUME_NAME
    private val projection = volumeProjection + arrayOf(
        MediaStore.MediaColumns.GENERATION_MODIFIED, MediaStore.MediaColumns.DATE_MODIFIED,
    )

    // Format baru (JXL/TIFF/DNG/SVG/MKV...) sering terindeks MediaStore
    // dengan MEDIA_TYPE_NONE/DOCUMENT, jadi ikut diambil lewat MIME agar
    // tidak hilang diam-diam dari timeline. Yang tidak bisa didecode
    // perangkat ditampilkan jujur sebagai tile format + buka eksternal.
    private val extraMimes = (setOf("image/jxl", "image/tiff", "image/svg+xml",
        "video/x-matroska", "video/webm", "video/quicktime") + rawImageMimes)
        .joinToString(",") { "'$it'" }
    private val selection =
        "(${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?, ?) OR " +
            "${MediaStore.Files.FileColumns.MIME_TYPE} IN ($extraMimes))"

    private val selectionArgs = arrayOf(
        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
    )

    /** Rows published early on a cold load so the grid paints while the
     *  rest of a large library is still being read from the same cursor. */
    internal const val FIRST_CHUNK_ROWS = 360

    /**
     * Satu query untuk library + sampah (MATCH_INCLUDE lalu dipartisi dari
     * IS_TRASHED), bukan dua pemindaian cursor berurutan seperti sebelumnya.
     * Sort dilakukan provider; urutan akhir sortTimeMs menurun.
     *
     * Tetap query tunggal: [onFirstChunk] hanya mempublikasikan salinan
     * baris pertama dari cursor yang sama (tanpa query kedua), supaya grid
     * cold-start terisi sebelum seluruh library terbaca. Pemanggil
     * menggerbang interaksi sampai hasil utuh terbit.
     */
    suspend fun loadLibrary(
        context: Context,
        onFirstChunk: ((List<MediaItem>) -> Unit)? = null,
    ): Library = withContext(Dispatchers.IO) {
        val before = checkpoint(context)
        val all = query(context, MediaStore.MATCH_INCLUDE, onFirstChunk = onFirstChunk)
        if (all != null) {
            libraryFrom(all).apply {
                if (before != null && MediaRepository.checkpoint(context) == before &&
                    all.all { it.volumeName == before.volume && it.generationModified > 0 }) {
                    checkpoint = before
                }
            }.let(::rememberInventory)
        } else {
            // Fallback rows do not establish a trustworthy delta checkpoint.
            val active = query(context, MediaStore.MATCH_EXCLUDE)
            val trashed = query(context, MediaStore.MATCH_ONLY)
            Library(
                filterRetainingSource(active.orEmpty()) { !it.trashed },
                trashed.orEmpty().asTrashed(),
            ).apply { loadFailed = active == null || trashed == null }
        }
    }

    /** Only observer-triggered reloads may use this path. Permission reviews,
     * manual refresh and ambiguous providers always perform the full query. */
    suspend fun loadIncrementalLibrary(context: Context, previous: Library?): Library =
        withContext(Dispatchers.IO) {
            val old = previous?.checkpoint
            val now = checkpoint(context)
            if (previous == null || old == null || now == null ||
                old.volume != now.volume || old.version != now.version || now.generation < old.generation)
                return@withContext loadLibrary(context)

            val inventory = readInventory(context) ?: return@withContext loadLibrary(context)
            val previousRows = if (previous.trashed.isEmpty()) previous.items else previous.items + previous.trashed
            val plan = planLibraryDelta(previousRows.map { it.stamp() }, inventory, now.volume)
                ?: return@withContext loadLibrary(context)
            // Large changes are more efficiently handled by one full query.
            if (plan.changedIds.size > 512 ||
                (plan.changedIds.size > 32 && plan.changedIds.size > inventory.size / 4))
                return@withContext loadLibrary(context)

            val changed = ArrayList<MediaItem>(plan.changedIds.size)
            for (chunk in plan.changedIds.chunked(128)) {
                val rows = query(context, MediaStore.MATCH_INCLUDE, chunk)
                    ?: return@withContext loadLibrary(context)
                changed.addAll(rows)
            }
            // Only changed rows need a second full stamp check: the planner
            // already proved retained rows equal to the inventory. Avoid
            // allocating two more full-library hash sets on ordinary reload.
            val expectedChanged = inventory.asSequence().filter { it.id in plan.changedIds }.toSet()
            if (changed.size != expectedChanged.size ||
                changed.map { it.stamp() }.toSet() != expectedChanged ||
                checkpoint(context) != now)
                return@withContext loadLibrary(context)
            if (changed.isEmpty() && plan.retainedIds.size == previousRows.size) {
                return@withContext rememberInventory(Library(previous.items, previous.trashed).apply { checkpoint = now })
            }
            val next = previousRows.filterTo(ArrayList(inventory.size)) { it.id in plan.retainedIds }
            next.addAll(changed)
            if (next.size != inventory.size) return@withContext loadLibrary(context)
            // Equal timestamps: keep provider-independent deterministic tie
            // order by ID for identical full/delta output.
            next.sortWith(compareByDescending<MediaItem> { it.sortTimeMs }.thenByDescending { it.id })
            rememberInventory(libraryFrom(next).apply { checkpoint = now })
        }

    private suspend fun readInventory(context: Context): List<LibraryRowStamp>? =
        cancellableQuery { signal ->
            try {
                val columns = arrayOf(
                    MediaStore.Files.FileColumns._ID,
                    MediaStore.Files.FileColumns.MEDIA_TYPE,
                    MediaStore.MediaColumns.VOLUME_NAME,
                    MediaStore.MediaColumns.GENERATION_MODIFIED,
                    MediaStore.MediaColumns.DATE_MODIFIED,
                    MediaStore.Files.FileColumns.IS_TRASHED,
                )
                context.contentResolver.query(
                    MediaStore.Files.getContentUri("external"), columns,
                    queryArgs(MediaStore.MATCH_INCLUDE, sort = false), signal,
                )?.use { cursor ->
                    val indices = columns.map { cursor.getColumnIndexOrThrow(it) }
                    val result = ArrayList<LibraryRowStamp>(cursor.count.coerceAtLeast(0))
                    while (cursor.moveToNext()) {
                        if ((result.size and 255) == 0) signal.throwIfCanceled()
                        if (indices.any { cursor.isNull(it) }) return@use null
                        val id = cursor.getLong(indices[0])
                        result += LibraryRowStamp(id, rowUri(cursor.getInt(indices[1]), id).toString(),
                            cursor.getString(indices[2]), cursor.getLong(indices[3]),
                            cursor.getLong(indices[4]), cursor.getInt(indices[5]) != 0)
                    }
                    result
                }
            } catch (cancelled: OperationCanceledException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }

    suspend fun loadAll(context: Context): List<MediaItem> = withContext(Dispatchers.IO) {
        filterRetainingSource(query(context, MediaStore.MATCH_EXCLUDE).orEmpty()) { !it.trashed }
    }

    /** Fresh, bounded selected-row verification for returning from external
     * pickers. An unsupported ID query falls back to the existing full query,
     * still filtering to the requested identities before returning. */
    internal suspend fun loadActiveRows(context: Context, ids: Collection<Long>): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val wanted = ids.filter { it >= 0 }.toHashSet()
            if (wanted.isEmpty()) return@withContext emptyList()
            if (wanted.size > 512) return@withContext loadAll(context).filter { it.id in wanted }
            val rows = ArrayList<MediaItem>(wanted.size)
            for (chunk in wanted.chunked(128)) {
                val result = query(context, MediaStore.MATCH_EXCLUDE, chunk)
                    ?: return@withContext loadAll(context).filter { it.id in wanted }
                val chunkIds = chunk.toHashSet()
                rows.addAll(result.filter { !it.trashed && it.id in chunkIds })
            }
            rows
        }

    /** Item di trash sistem (MediaStore). Android menghapus permanen ±30 hari. */
    suspend fun loadTrashed(context: Context): List<MediaItem> =
        withContext(Dispatchers.IO) {
            query(context, MediaStore.MATCH_ONLY).orEmpty().asTrashed()
        }

    /** Jaga-jaga bila provider tak mengisi IS_TRASHED pada baris MATCH_ONLY. */
    private fun List<MediaItem>.asTrashed(): List<MediaItem> =
        if (all { it.trashed }) this
        else map { if (it.trashed) it else it.copy(trashed = true) }

    /** Null bila query gagal (bukan library kosong yang sah). */
    private suspend fun query(
        context: Context,
        matchTrashed: Int,
        ids: List<Long>? = null,
        onFirstChunk: ((List<MediaItem>) -> Unit)? = null,
    ): List<MediaItem>? =
        cancellableQuery { signal -> queryBlocking(context, matchTrashed, signal, ids, onFirstChunk) }

    private suspend fun <T> cancellableQuery(read: (CancellationSignal) -> T): T =
        suspendCancellableCoroutine { continuation ->
            // A revoked permission scope or superseded reload must stop
            // background MediaStore work, not merely discard its result.
            // Called exclusively from Dispatchers.IO by repository methods.
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { runCatching { signal.cancel() } }
            try {
                signal.throwIfCanceled()
                continuation.resume(read(signal))
            } catch (cancelled: OperationCanceledException) {
                continuation.cancel(CancellationException("MediaStore query cancelled").apply { initCause(cancelled) })
            }
        }

    private fun rowUri(type: Int, id: Long) = ContentUris.withAppendedId(when (type) {
        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        else -> MediaStore.Files.getContentUri("external")
    }, id)

    private fun queryArgs(matchTrashed: Int, ids: List<Long>? = null, sort: Boolean = true) = Bundle().apply {
        val clause = if (ids == null) selection else
            "$selection AND ${MediaStore.Files.FileColumns._ID} IN (${ids.joinToString(",") { "?" }})"
        putString(ContentResolver.QUERY_ARG_SQL_SELECTION, clause)
        putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
            if (ids == null) selectionArgs else selectionArgs + ids.map { it.toString() })
        if (sort) {
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(
                MediaStore.Files.FileColumns.DATE_TAKEN,
                MediaStore.Files.FileColumns.DATE_ADDED,
            ))
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
        }
        putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, matchTrashed)
        putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_EXCLUDE)
    }

    private fun queryBlocking(
        context: Context,
        matchTrashed: Int,
        signal: CancellationSignal,
        ids: List<Long>?,
        onFirstChunk: ((List<MediaItem>) -> Unit)? = null,
    ): List<MediaItem>? {
        val collection = MediaStore.Files.getContentUri("external")
        val args = queryArgs(matchTrashed, ids)
        fun read(
            columns: Array<String>,
            chunk: ((List<MediaItem>) -> Unit)? = null,
        ): List<MediaItem>? {
            signal.throwIfCanceled()
            return context.contentResolver.query(collection, columns, args, signal)
                ?.use { readCursor(it, signal, chunk) }
        }
        return try {
            read(projection, onFirstChunk)
        } catch (cancelled: OperationCanceledException) {
            throw cancelled
        } catch (_: IllegalArgumentException) {
            if (ids != null) return null
            // Some vendor MediaProviders omit generation data or volume names.
            // Do not guess a volume or persist a versioned check for such rows.
            try {
                read(volumeProjection)
            } catch (cancelled: OperationCanceledException) {
                throw cancelled
            } catch (_: Exception) {
                try {
                    read(legacyProjection)
                } catch (cancelled: OperationCanceledException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readCursor(
        c: Cursor,
        signal: CancellationSignal,
        onFirstChunk: ((List<MediaItem>) -> Unit)? = null,
    ): List<MediaItem> {
        // Indeks kolom diselesaikan SEKALI. Sebelumnya getColumnIndex()
        // (scan linear nama kolom) dipanggil ~20x per baris x ribuan baris.
        fun idx(name: String) = c.getColumnIndex(name)
        val iId = idx(MediaStore.Files.FileColumns._ID)
        val iName = idx(MediaStore.Files.FileColumns.DISPLAY_NAME)
        val iAdded = idx(MediaStore.Files.FileColumns.DATE_ADDED)
        val iTaken = idx(MediaStore.Files.FileColumns.DATE_TAKEN)
        val iSize = idx(MediaStore.Files.FileColumns.SIZE)
        val iWidth = idx(MediaStore.Files.FileColumns.WIDTH)
        val iHeight = idx(MediaStore.Files.FileColumns.HEIGHT)
        val iDuration = idx(MediaStore.Files.FileColumns.DURATION)
        val iBucketId = idx(MediaStore.Files.FileColumns.BUCKET_ID)
        val iBucketName = idx(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
        val iMime = idx(MediaStore.Files.FileColumns.MIME_TYPE)
        val iType = idx(MediaStore.Files.FileColumns.MEDIA_TYPE)
        val iPath = idx(MediaStore.Files.FileColumns.RELATIVE_PATH)
        val iTrashed = idx(MediaStore.Files.FileColumns.IS_TRASHED)
        val iExpires = idx(MediaStore.Files.FileColumns.DATE_EXPIRES)
        val iVolume = idx(MediaStore.MediaColumns.VOLUME_NAME)
        val iGeneration = idx(MediaStore.MediaColumns.GENERATION_MODIFIED)
        val iModified = idx(MediaStore.MediaColumns.DATE_MODIFIED)

        fun Cursor.longAt(i: Int): Long = if (i < 0 || isNull(i)) 0 else getLong(i)
        fun Cursor.intAt(i: Int): Int = if (i < 0 || isNull(i)) 0 else getInt(i)
        fun Cursor.stringAt(i: Int, fallback: String): String =
            if (i < 0) fallback else getString(i) ?: fallback

        // Nama bucket/path/mime berulang di ribuan baris: satu instance
        // string per nilai unik menghemat memori dan mempercepat equals.
        val interned = HashMap<String, String>()
        fun intern(s: String): String = interned.getOrPut(s) { s }

        val result = ArrayList<MediaItem>(c.count.coerceAtLeast(0))
        val fallbackName = t("Untitled", "Tanpa nama")
        val fallbackBucket = t("Other", "Lainnya")
        var rows = 0
        // A cursor may be filled in windows after query() returns. Check
        // cancellation while walking the rows as well as in the provider.
        while (true) {
            if ((rows and 255) == 0) signal.throwIfCanceled()
            if (!c.moveToNext()) break
            rows++
            val id = c.longAt(iId)
            val mimeRaw = if (iMime < 0) null else c.getString(iMime)
            val mime = mimeRaw.orEmpty()
            val type = c.intAt(iType)
            val isVideo = type == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO || mime.startsWith("video/")
            result += MediaItem(
                id = id,
                uri = rowUri(type, id),
                name = c.stringAt(iName, fallbackName),
                dateAddedSec = c.longAt(iAdded),
                dateTakenMs = c.longAt(iTaken),
                sizeBytes = c.longAt(iSize),
                width = c.intAt(iWidth),
                height = c.intAt(iHeight),
                durationMs = c.longAt(iDuration),
                bucketId = c.longAt(iBucketId),
                bucketName = intern(c.stringAt(iBucketName, fallbackBucket)),
                mimeType = intern(
                    mimeRaw ?: if (isVideo) "video/*" else "image/*",
                ),
                isVideo = isVideo,
                relativePath = intern(c.stringAt(iPath, "")),
                trashed = c.intAt(iTrashed) != 0,
                trashExpiresSec = c.longAt(iExpires),
                volumeName = intern(c.stringAt(iVolume, "")),
                generationModified = c.longAt(iGeneration),
                dateModifiedSec = c.longAt(iModified),
            )
            if (onFirstChunk != null && rows == FIRST_CHUNK_ROWS && c.count > FIRST_CHUNK_ROWS) {
                // Copy: the cursor keeps filling the live list afterwards.
                // A failing UI callback must never fail the library query.
                runCatching { onFirstChunk(ArrayList(result)) }
            }
        }
        // Provider mengurutkan DATE_TAKEN lalu DATE_ADDED; item tanpa
        // DATE_TAKEN memakai DATE_ADDED sebagai sortTimeMs sehingga bisa
        // keluar urutan. Sort ulang hanya bila memang belum monoton.
        var monotonic = true
        for (i in 1 until result.size) {
            if (result[i].sortTimeMs > result[i - 1].sortTimeMs ||
                (result[i].sortTimeMs == result[i - 1].sortTimeMs && result[i].id > result[i - 1].id)) {
                monotonic = false
                break
            }
        }
        signal.throwIfCanceled()
        if (!monotonic) result.sortWith(compareByDescending<MediaItem> { it.sortTimeMs }.thenByDescending { it.id })
        return result
    }
}
