package com.limaraya.raya.data

import android.net.Uri
import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val externalDecoderExtensions = setOf("JXL", "TIFF", "TIF", "SVG")

/**
 * @Immutable: semua field val dan tidak pernah berubah sesudah dibuat, jadi
 * Compose boleh melewati recompose sel grid/album yang itemnya sama.
 * (Uri sendiri tidak ditandai stabil oleh compiler Compose.)
 */
@Immutable
data class MediaItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val dateAddedSec: Long,
    val dateTakenMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val bucketId: Long,
    val bucketName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val relativePath: String = "",
    val trashed: Boolean = false,
    val trashExpiresSec: Long = 0,
    val volumeName: String = "",
    val generationModified: Long = 0,
    val dateModifiedSec: Long = 0,
) {
    // Dihitung sekali saat konstruksi, bukan tiap akses: key dipakai di
    // key grid, set favorit/seleksi/arsip, dan filter timeline (4.808 item).
    val sortTimeMs: Long = if (dateTakenMs > 0) dateTakenMs else dateAddedSec * 1000
    val key: String = uri.toString()
    val isScreenshot: Boolean =
        bucketName.contains("screenshot", ignoreCase = true) ||
            relativePath.contains("screenshot", ignoreCase = true) ||
            name.startsWith("Screenshot", ignoreCase = true)
    val isGif: Boolean = mimeType.equals("image/gif", ignoreCase = true)
    /** Ekstensi huruf besar tanpa titik, mis. JXL, DNG, MKV. */
    val formatExt: String = name.substringAfterLast('.', "").uppercase()
    val isAnimated: Boolean =
        isGif || mimeType.equals("image/webp", ignoreCase = true) ||
            formatExt == "GIF" || formatExt == "WEBP"
    internal val rawFormat: String? = if (isVideo) null else rawImageExtension(name, mimeType)
    /** Formats for which Raya does not attempt a gallery decode. */
    val needsExternalDecoder: Boolean =
        formatExt in externalDecoderExtensions
}

@Immutable
data class Album(
    val bucketId: Long,
    val name: String,
    val items: List<MediaItem>,
    val pinned: Boolean = false,
    val hidden: Boolean = false,
) {
    val cover: MediaItem? get() = items.firstOrNull()
    val count: Int get() = items.size
}

enum class MediaFilter {
    Semua, Foto, Video, Favorit, Screenshot;

    val label: String
        get() = when (this) {
            Semua -> t("All", "Semua")
            Foto -> t("Photos", "Foto")
            Video -> t("Videos", "Video")
            Favorit -> t("Favorites", "Favorit")
            Screenshot -> t("Screenshots", "Screenshot")
        }
}

enum class SortMode {
    TanggalBaru, TanggalLama, Nama, UkuranBesar, UkuranKecil;

    val label: String
        get() = when (this) {
            TanggalBaru -> t("Newest", "Terbaru")
            TanggalLama -> t("Oldest", "Terlama")
            Nama -> t("Name A–Z", "Nama A–Z")
            UkuranBesar -> t("Largest", "Terbesar")
            UkuranKecil -> t("Smallest", "Terkecil")
        }
}

fun List<MediaItem>.sortedByMode(mode: SortMode): List<MediaItem> = when (mode) {
    // Library dari MediaRepository sudah urut sortTimeMs menurun dan filter
    // mempertahankan urutan, jadi mode tanggal biasanya tanpa sort sama
    // sekali (cek monoton O(n) jauh lebih murah dari sort O(n log n)).
    SortMode.TanggalBaru ->
        if (isSortedDescendingByTime()) this else sortedByDescending { it.sortTimeMs }
    SortMode.TanggalLama ->
        if (isSortedDescendingByTime()) asReversed() else sortedBy { it.sortTimeMs }
    // Comparator case-insensitive langsung: sortedBy { name.lowercase() }
    // mengalokasi string baru pada tiap perbandingan.
    SortMode.Nama -> sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    SortMode.UkuranBesar -> sortedByDescending { it.sizeBytes }
    SortMode.UkuranKecil -> sortedBy { it.sizeBytes }
}

private fun List<MediaItem>.isSortedDescendingByTime(): Boolean {
    for (i in 1 until size) {
        if (this[i].sortTimeMs > this[i - 1].sortTimeMs) return false
    }
    return true
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatSize(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> String.format(Locale.US, "%.2f GB", bytes / 1e9)
    bytes >= 1_000_000 -> String.format(Locale.US, "%.1f MB", bytes / 1e6)
    bytes >= 1_000 -> String.format(Locale.US, "%.0f KB", bytes / 1e3)
    else -> "$bytes B"
}

// Locale mengikuti bahasa antarmuka (EN/ID), bukan locale sistem.

/**
 * SimpleDateFormat tidak thread-safe dan mahal dibuat; cache per thread.
 * Sebelumnya dayLabel/monthLabel membuat formatter baru pada tiap panggilan
 * (ribuan kali saat header grid dibangun).
 */
private val formatters = ThreadLocal.withInitial { HashMap<String, SimpleDateFormat>() }

private fun formatter(pattern: String): SimpleDateFormat {
    val locale = I18n.locale
    return formatters.get().getOrPut("$pattern|${locale.language}") {
        SimpleDateFormat(pattern, locale)
    }
}

/**
 * Indeks hari lokal (epoch day) untuk mengelompokkan header grid tanpa
 * membuat Calendar/formatter per item. Offset zona waktu diambil pada
 * waktu item itu sendiri agar batas hari tetap benar.
 */
fun localDayBucket(timeMs: Long): Long {
    val offset = TimeZone.getDefault().getOffset(timeMs)
    return Math.floorDiv(timeMs + offset, 86_400_000L)
}

fun dayLabel(timeMs: Long): String {
    val today = localDayBucket(System.currentTimeMillis())
    val day = localDayBucket(timeMs)
    if (day == today) return t("Today", "Hari ini")
    if (day == today - 1) return t("Yesterday", "Kemarin")
    val cal = Calendar.getInstance().apply { timeInMillis = timeMs }
    val pattern = if (cal.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR)) {
        "EEEE, d MMMM"
    } else {
        "d MMMM yyyy"
    }
    return formatter(pattern).format(Date(timeMs))
}

fun monthLabel(timeMs: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = timeMs }
    val pattern = if (cal.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR)) {
        "MMMM"
    } else {
        "MMMM yyyy"
    }
    return formatter(pattern).format(Date(timeMs))
}

fun fullDateLabel(timeMs: Long): String =
    formatter(
        if (I18n.isIndonesia) "d MMMM yyyy, HH.mm" else "MMMM d, yyyy, h:mm a",
    ).format(Date(timeMs))
