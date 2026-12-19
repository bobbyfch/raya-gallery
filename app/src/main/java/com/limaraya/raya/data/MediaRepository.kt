package com.limaraya.raya.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.os.Bundle
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaRepository {

    /** Hasil satu pemindaian MediaStore: library aktif + sampah sistem. */
    class Library(val items: List<MediaItem>, val trashed: List<MediaItem>)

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
    private const val EXTRA_MIMES =
        "'image/jxl','image/tiff','image/svg+xml','image/x-adobe-dng'," +
            "'image/x-canon-cr2','image/x-nikon-nef','image/x-sony-arw'," +
            "'video/x-matroska','video/webm','video/quicktime'"
    private const val selection =
        "(${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?, ?) OR " +
            "${MediaStore.Files.FileColumns.MIME_TYPE} IN (" + EXTRA_MIMES + "))"

    private val selectionArgs = arrayOf(
        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
    )

    /**
     * Satu query untuk library + sampah (MATCH_INCLUDE lalu dipartisi dari
     * IS_TRASHED), bukan dua pemindaian cursor berurutan seperti sebelumnya.
     * Sort dilakukan provider; urutan akhir sortTimeMs menurun.
     *
     * Sengaja query tunggal, bukan bertahap/chunk: biaya yang terukur dari
     * kode ada di hilir (combine main-thread, decode thumbnail, recompose),
     * dan mempublikasikan chunk parsial memaksa grid/album dibangun dua kali
     * plus animasi sisipan massal. Bila di POCO F6 query ini terbukti lama,
     * chunk pertama bisa ditambah di sini tanpa mengubah pemanggil.
     */
    suspend fun loadLibrary(context: Context): Library = withContext(Dispatchers.IO) {
        val all = query(context, MediaStore.MATCH_INCLUDE)
        if (all != null) {
            val items = ArrayList<MediaItem>(all.size)
            val trashed = ArrayList<MediaItem>()
            for (item in all) {
                if (item.trashed) trashed += item else items += item
            }
            Library(items, trashed)
        } else {
            // Provider menolak MATCH_INCLUDE di perangkat ini: jalur lama.
            Library(
                query(context, MediaStore.MATCH_EXCLUDE).orEmpty(),
                query(context, MediaStore.MATCH_ONLY).orEmpty().asTrashed(),
            )
        }
    }

    suspend fun loadAll(context: Context): List<MediaItem> = withContext(Dispatchers.IO) {
        query(context, MediaStore.MATCH_EXCLUDE).orEmpty()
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
    private fun query(context: Context, matchTrashed: Int): List<MediaItem>? {
        val collection = MediaStore.Files.getContentUri("external")
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
            putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                arrayOf(
                    MediaStore.Files.FileColumns.DATE_TAKEN,
                    MediaStore.Files.FileColumns.DATE_ADDED,
                ),
            )
            putInt(
                ContentResolver.QUERY_ARG_SORT_DIRECTION,
                ContentResolver.QUERY_SORT_DIRECTION_DESCENDING,
            )
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, matchTrashed)
            putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_EXCLUDE)
        }
        fun read(columns: Array<String>): List<MediaItem> =
            context.contentResolver.query(collection, columns, args, null)?.use(::readCursor) ?: emptyList()
        return try {
            read(projection)
        } catch (_: IllegalArgumentException) {
            // Some vendor MediaProviders omit generation data or volume names.
            // Do not guess a volume or persist a versioned check for such rows.
            runCatching { read(volumeProjection) }.recoverCatching { read(legacyProjection) }.getOrNull()
        } catch (_: Exception) {
            null
        }
    }

    private fun readCursor(c: Cursor): List<MediaItem> {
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
        while (c.moveToNext()) {
            val id = c.longAt(iId)
            val mime = c.stringAt(iMime, "")
            val isVideo = c.intAt(iType) ==
                MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO ||
                mime.startsWith("video/")
            val base = when {
                c.intAt(iType) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO ->
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                c.intAt(iType) == MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE ->
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                else -> MediaStore.Files.getContentUri("external")
            }
            result += MediaItem(
                id = id,
                uri = ContentUris.withAppendedId(base, id),
                name = c.stringAt(iName, t("Untitled", "Tanpa nama")),
                dateAddedSec = c.longAt(iAdded),
                dateTakenMs = c.longAt(iTaken),
                sizeBytes = c.longAt(iSize),
                width = c.intAt(iWidth),
                height = c.intAt(iHeight),
                durationMs = c.longAt(iDuration),
                bucketId = c.longAt(iBucketId),
                bucketName = intern(c.stringAt(iBucketName, t("Other", "Lainnya"))),
                mimeType = intern(
                    c.stringAt(iMime, if (isVideo) "video/*" else "image/*"),
                ),
                isVideo = isVideo,
                relativePath = intern(c.stringAt(iPath, "")),
                trashed = c.intAt(iTrashed) != 0,
                trashExpiresSec = c.longAt(iExpires),
                volumeName = intern(c.stringAt(iVolume, "")),
                generationModified = c.longAt(iGeneration),
                dateModifiedSec = c.longAt(iModified),
            )
        }
        // Provider mengurutkan DATE_TAKEN lalu DATE_ADDED; item tanpa
        // DATE_TAKEN memakai DATE_ADDED sebagai sortTimeMs sehingga bisa
        // keluar urutan. Sort ulang hanya bila memang belum monoton.
        var monotonic = true
        for (i in 1 until result.size) {
            if (result[i].sortTimeMs > result[i - 1].sortTimeMs) {
                monotonic = false
                break
            }
        }
        if (!monotonic) result.sortByDescending { it.sortTimeMs }
        return result
    }
}
