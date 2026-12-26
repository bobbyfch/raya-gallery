package com.limaraya.raya.feature.editor

import android.net.Uri
import com.limaraya.raya.data.MediaItem
import java.io.File
import java.io.OutputStream

/**
 * Hasil edit satu sel kolase tinggal di cache privat aplikasi, bukan
 * MediaStore: tidak muncul di album, tidak masuk Pictures/Raya, tidak
 * dicatat sebagai versi foto. Ekspor yang terlihat pengguna tetap
 * kolase finalnya; berkas ini hanya bahan internal sel sampai kolase
 * disimpan, dan sistem boleh membersihkan cache kapan pun.
 */
internal const val COLLAGE_CELL_DIR = "collage-cells"

/** Berkas sel yang lebih tua dari ini dibersihkan saat menulis yang baru. */
internal const val COLLAGE_CELL_MAX_AGE_MS = 3L * 24 * 60 * 60 * 1000

internal fun collageCellEditDir(cacheDir: File): File = File(cacheDir, COLLAGE_CELL_DIR)

/** True hanya untuk berkas internal sel kolase, bukan URI MediaStore. */
internal fun isCollageCellEditUri(uri: String): Boolean =
    uri.startsWith("file:") && uri.contains("/$COLLAGE_CELL_DIR/")

/**
 * Pisahkan kunci sel internal dari kunci foto perpustakaan. Ekspor
 * kolase memeriksa foto perpustakaan ke MediaStore, sedangkan sel
 * internal cukup diperiksa berkasnya masih ada.
 */
internal fun partitionCollageCellKeys(keys: List<String>): Pair<List<String>, List<String>> =
    keys.partition(::isCollageCellEditUri)

/**
 * Tulis hasil render sel secara atomik (temp lalu rename) ke cache
 * privat. [encode] menulis JPEG ke stream dan mengembalikan sukses.
 * Kegagalan tidak meninggalkan berkas setengah jadi.
 */
internal fun writeCollageCellEdit(
    cacheDir: File,
    nowMs: Long,
    id: String,
    encode: (OutputStream) -> Boolean,
): File {
    val dir = collageCellEditDir(cacheDir)
    check(dir.isDirectory || dir.mkdirs()) { "Collage cell cache unavailable" }
    val target = File(dir, "cell-$nowMs-$id.jpg")
    val temp = File(dir, target.name + ".tmp")
    try {
        val ok = temp.outputStream().buffered().use(encode)
        check(ok && temp.length() > 0) { "Collage cell encode failed" }
        check(temp.renameTo(target)) { "Collage cell cache write failed" }
    } catch (error: Throwable) {
        temp.delete()
        target.delete()
        throw error
    }
    pruneCollageCellEdits(dir, nowMs, keep = target)
    return target
}

/** Hapus berkas sel lama; berkas yang baru ditulis tidak pernah disentuh. */
internal fun pruneCollageCellEdits(dir: File, nowMs: Long, keep: File) {
    try {
        dir.listFiles().orEmpty()
            .filter { it != keep && it.isFile && nowMs - it.lastModified() > COLLAGE_CELL_MAX_AGE_MS }
            .forEach { it.delete() }
    } catch (_: Exception) {
        // Pembersihan cache tidak boleh menggagalkan penerapan sel.
    }
}

/**
 * Item sintetis untuk sel hasil edit. id negatif menandai bukan baris
 * MediaStore; identitas picker-nya unik per berkas sehingga sel bisa
 * diganti tanpa mengubah urutan dan jumlah kolase.
 */
internal fun collageCellMediaItem(
    file: File,
    name: String,
    width: Int,
    height: Int,
    nowMs: Long,
): MediaItem = MediaItem(
    id = -1L,
    uri = Uri.fromFile(file),
    name = name,
    dateAddedSec = nowMs / 1000,
    dateTakenMs = nowMs,
    sizeBytes = file.length(),
    width = width,
    height = height,
    durationMs = 0L,
    bucketId = -1L,
    bucketName = "",
    mimeType = "image/jpeg",
    isVideo = false,
)
