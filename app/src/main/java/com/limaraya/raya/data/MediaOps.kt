package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Operasi file MediaStore: rename, edit tanggal, pindah/salin antar album. */
object MediaOps {

    /** Ganti nama tampilan. Mengembalikan pesan error atau null bila berhasil. */
    suspend fun rename(context: Context, item: MediaItem, newName: String): String? =
        withContext(Dispatchers.IO) {
            val clean = newName.trim().replace("/", "_").replace("\\", "_")
            if (clean.isEmpty() || clean.trim('.').isEmpty()) {
                return@withContext "Nama tidak boleh kosong"
            }
            val ext = item.name.substringAfterLast('.', "")
            val finalName = if (ext.isNotEmpty() && !clean.endsWith(".$ext", true)) {
                "$clean.$ext"
            } else {
                clean
            }
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, finalName)
                }
                val updated = context.contentResolver.update(item.uri, values, null, null)
                if (updated > 0) null else "Android menolak mengganti nama file ini"
            }.getOrElse {
                if (it is CancellationException) throw it
                "Gagal mengganti nama: ${it.message ?: "izin ditolak"}"
            }
        }

    /** Ubah tanggal diambil (DATE_TAKEN + DATE_MODIFIED). */
    suspend fun setDateTaken(context: Context, item: MediaItem, timeMs: Long): String? =
        withContext(Dispatchers.IO) {
            if (timeMs < 0 || timeMs > 4_102_444_800_000L) {
                return@withContext "Tanggal di luar jangkauan wajar"
            }
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DATE_TAKEN, timeMs)
                    put(MediaStore.MediaColumns.DATE_MODIFIED, timeMs / 1000)
                }
                val updated = context.contentResolver.update(item.uri, values, null, null)
                if (updated > 0) null else "Android menolak mengubah tanggal file ini"
            }.getOrElse {
                if (it is CancellationException) throw it
                "Gagal mengubah tanggal: ${it.message ?: "izin ditolak"}"
            }
        }

    /**
     * Salin item ke folder tujuan (relativePath, mis. "Pictures/Keluarga").
     * Folder dibuat otomatis oleh MediaStore. Null = berhasil.
     */
    suspend fun copyToFolder(
        context: Context,
        item: MediaItem,
        relativePath: String,
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val collection = if (item.isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, item.name)
                put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, sanitizeRelativePath(relativePath))
                put(MediaStore.MediaColumns.IS_PENDING, 1)
                if (item.dateTakenMs > 0) {
                    put(MediaStore.MediaColumns.DATE_TAKEN, item.dateTakenMs)
                }
            }
            val dest = resolver.insert(collection, values)
                ?: return@withContext "Tidak bisa membuat file tujuan"
            try {
                // return@withContext di sini dulu melewati catch dan
                // meninggalkan berkas pending yatim; lempar saja.
                val input = resolver.openInputStream(item.uri)
                    ?: throw IllegalStateException("Tidak bisa membaca file asal")
                val output = resolver.openOutputStream(dest)
                    ?: throw IllegalStateException("Tidak bisa menulis file tujuan")
                val copied = input.use { ins ->
                    output.use { outs -> ins.copyTo(outs) }
                }
                if (copied == 0L && item.sizeBytes > 0) {
                    throw IllegalStateException("File asal terbaca kosong")
                }
                val done = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                if (resolver.update(dest, done, null, null) <= 0) {
                    throw IllegalStateException(
                        "MediaStore menolak menerbitkan salinan",
                    )
                }
                null
            } catch (e: Exception) {
                runCatching { resolver.delete(dest, null, null) }
                throw e
            }
        }.getOrElse {
            if (it is CancellationException) throw it
            "Gagal menyalin: ${it.message ?: "izin ditolak"}"
        }
    }

    /**
     * Pindah item ke folder tujuan dengan mengubah RELATIVE_PATH.
     * Untuk file milik app lain Android bisa menolak; pemanggil menawarkan
     * salin + hapus asli sebagai jalan lain. Null = berhasil.
     */
    suspend fun moveToFolder(
        context: Context,
        item: MediaItem,
        relativePath: String,
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.RELATIVE_PATH, sanitizeRelativePath(relativePath))
            }
            val updated = context.contentResolver.update(item.uri, values, null, null)
            if (updated > 0) {
                null
            } else {
                "Android menolak memindahkan file ini langsung; coba Salin lalu hapus asli"
            }
        }.getOrElse {
            if (it is CancellationException) throw it
            "Android menolak memindahkan file ini langsung; coba Salin lalu hapus asli"
        }
    }

    /** Folder tujuan baku untuk album baru dari nama. */
    fun albumPath(name: String): String {
        // ".." / "." sebagai nama album adalah path traversal.
        val clean = name.trim().replace("/", "_").replace("\\", "_")
            .trim('.').trim().ifEmpty { "Album Raya" }
        return "Pictures/$clean"
    }

    /** Buang segmen kosong / "." / ".." dari relative path tujuan. */
    private fun sanitizeRelativePath(path: String): String {
        val clean = path.split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .joinToString("/")
        return clean.ifEmpty { "Pictures/Raya" }
    }

    /** Ukuran folder cache app (untuk pengaturan penyimpanan). */
    fun cacheSizeBytes(context: Context): Long {
        // Iteratif + cap kedalaman: rekursi bisa stack-overflow pada
        // pohon cache dalam / symlink melingkar.
        return runCatching {
            var total = 0L
            val stack = ArrayDeque<Pair<File, Int>>()
            stack.add(context.cacheDir to 0)
            while (stack.isNotEmpty()) {
                val (file, depth) = stack.removeLast()
                if (file.isDirectory) {
                    if (depth < 12) {
                        file.listFiles()?.forEach { stack.add(it to depth + 1) }
                    }
                } else {
                    total += file.length()
                }
            }
            total
        }.getOrDefault(0L)
    }
}
