package com.limaraya.raya.data

import java.util.Locale

internal enum class AiCollectionAction { Generated, Edited, Uncertain }

internal data class AiCollectionGroup(val action: AiCollectionAction, val provider: String?)

internal fun aiCollectionGroup(provenance: AiProvenance): AiCollectionGroup = when (provenance.action) {
    AiMediaAction.Generated -> if (provenance.provider == null && provenance.softwareHint != null) {
        AiCollectionGroup(AiCollectionAction.Uncertain, provenance.softwareHint)
    } else AiCollectionGroup(AiCollectionAction.Generated, provenance.provider)
    AiMediaAction.Edited -> if (provenance.provider == null && provenance.softwareHint != null) {
        AiCollectionGroup(AiCollectionAction.Uncertain, provenance.softwareHint)
    } else AiCollectionGroup(AiCollectionAction.Edited, provenance.provider)
    AiMediaAction.Labeled -> AiCollectionGroup(AiCollectionAction.Uncertain, provenance.provider)
    AiMediaAction.Possible -> AiCollectionGroup(AiCollectionAction.Uncertain, provenance.provider.takeIf {
        provenance.evidence == "Header"
    })
    AiMediaAction.Credentials -> AiCollectionGroup(AiCollectionAction.Uncertain, null)
}

/**
 * Satu sumber AI gabungan semua aksi: daftar sumber menampilkan satu
 * baris per provider (OpenAI dihasilkan + tidak pasti tidak dobel),
 * aksi menjadi filter di dalam detail. [items] urutan aslinya,
 * [byAction] hanya aksi yang ada, urutan enum.
 */
internal data class AiSourceGroup<T>(
    val provider: String?,
    val items: List<T>,
    val byAction: Map<AiCollectionAction, List<T>>,
    /** Kunci stabil provider (huruf kecil, "" = tak diketahui), dihitung sekali. */
    val key: String = provider?.trim()?.lowercase(Locale.ROOT).orEmpty(),
) {
    val total: Int get() = items.size
    val cover: T? get() = AiCollectionAction.entries.firstNotNullOfOrNull { byAction[it]?.firstOrNull() }
        ?: items.firstOrNull()
}

/**
 * Hasil indeks Sumber AI satu jalan: grup per provider plus semua hitungan
 * yang dibutuhkan kartu/sheet, tanpa pass count/sum terpisah per render.
 */
internal data class AiIndex<T>(
    val groups: List<AiSourceGroup<T>>,
    val total: Int,
    val scanned: Int,
    val unreadable: Int,
    val labelled: Int,
)

/**
 * Builder satu pass O(n): tiap item disentuh sekali untuk grup, daftar per
 * aksi (chip filter tinggal menunjuk daftar jadi, O(1)), nama tampil, dan
 * hitungan. Versi lama mem-pass daftar yang sama belasan kali (groupBy,
 * groupingBy nama, map items, filter+map per aksi, count x2, sumOf) di
 * main thread tiap sheet dibuka / tiap checkpoint pemindaian.
 */
internal class AiIndexBuilder<T> {
    private class Bucket<T>(val key: String) {
        val items = ArrayList<T>()
        val byAction = arrayOfNulls<ArrayList<T>>(AiCollectionAction.entries.size)
        // Urutan jumpa dipertahankan: seri nama tampil dimenangkan varian
        // pertama, sama seperti groupingBy+eachCount+maxByOrNull lama.
        val nameCounts = LinkedHashMap<String, Int>()
    }

    private val buckets = HashMap<String, Bucket<T>>()
    private var total = 0
    private var scanned = 0
    private var unreadable = 0
    private var labelled = 0

    fun add(label: ObservedAiLabel?, item: T) {
        total++
        if (label == null) return
        if (label.unreadable) {
            unreadable++
            return
        }
        scanned++
        val group = label.group ?: return
        labelled++
        // Provider beda kapital/spasi adalah sumber yang sama; provider
        // kosong/null satu baris tak diketahui. Jalur cepat tanpa alokasi
        // untuk nama yang sudah rapi (kasus umum dari cache).
        val raw = group.provider
        var trimmed: String? = null
        var key = ""
        if (raw != null) {
            var start = 0
            var end = raw.length
            while (start < end && raw[start].isWhitespace()) start++
            while (end > start && raw[end - 1].isWhitespace()) end--
            if (end > start) {
                trimmed = if (start == 0 && end == raw.length) raw else raw.substring(start, end)
                key = if (trimmed.any { it.isUpperCase() }) trimmed.lowercase(Locale.ROOT) else trimmed
            }
        }
        val bucket = buckets.getOrPut(key) { Bucket(key) }
        bucket.items.add(item)
        val actionItems = bucket.byAction[group.action.ordinal]
            ?: ArrayList<T>().also { bucket.byAction[group.action.ordinal] = it }
        actionItems.add(item)
        if (trimmed != null) bucket.nameCounts[trimmed] = (bucket.nameCounts[trimmed] ?: 0) + 1
    }

    fun build(): AiIndex<T> {
        val groups = buckets.values.map { bucket ->
            AiSourceGroup(
                provider = bucket.nameCounts.maxByOrNull { it.value }?.key,
                items = bucket.items,
                byAction = buildMap {
                    AiCollectionAction.entries.forEach { action ->
                        bucket.byAction[action.ordinal]?.let { put(action, it) }
                    }
                },
                key = bucket.key,
            )
        }.sortedWith(
            compareByDescending<AiSourceGroup<T>> { it.total }
                .thenBy { it.provider == null }
                .thenBy { it.key },
        )
        return AiIndex(groups, total, scanned, unreadable, labelled)
    }
}

internal fun <T> aiSourceGroups(labelled: List<Pair<AiCollectionGroup, T>>): List<AiSourceGroup<T>> {
    val builder = AiIndexBuilder<T>()
    labelled.forEach { (group, item) -> builder.add(ObservedAiLabel(group), item) }
    return builder.build().groups
}

internal enum class GalleryInboxKind { Screenshot, Download, Received }

private val receivedFolders = setOf("received", "bluetooth", "shareme", "whatsapp images", "whatsapp video",
    "telegram images", "telegram video", "signal", "messenger")
private val downloadFolders = setOf("download", "downloads")

internal fun galleryInboxKind(screenshot: Boolean, relativePath: String, bucket: String): GalleryInboxKind? {
    if (screenshot) return GalleryInboxKind.Screenshot
    val parts = relativePath.split('/').filter { it.isNotBlank() }.map { it.trim().lowercase(Locale.ROOT) }
    val folder = bucket.trim().lowercase(Locale.ROOT)
    if (parts.any { it in receivedFolders } || folder in receivedFolders) return GalleryInboxKind.Received
    if (parts.firstOrNull() in downloadFolders || folder in downloadFolders) {
        return GalleryInboxKind.Download
    }
    return null
}

internal const val GALLERY_INBOX_DAYS = 30
internal const val GALLERY_INBOX_LIMIT = 500
internal const val GALLERY_INBOX_REVIEW_LIMIT = 4_000

internal fun galleryInboxRecent(addedSeconds: Long, captureMillis: Long, nowMillis: Long): Boolean {
    val hours = GALLERY_INBOX_DAYS * 24L
    val cutoff = nowMillis - hours * 3_600_000L
    return if (addedSeconds > 0) addedSeconds in (cutoff / 1000)..(nowMillis / 1000)
    else captureMillis > 0 && captureMillis in cutoff..nowMillis
}

internal fun inboxReviewKey(uriKey: String, addedSec: Long, sizeBytes: Long): String =
    "$addedSec|$sizeBytes|$uriKey"

internal fun trimInboxReviewed(current: Set<String>, newKeys: List<String>): Set<String> =
    (current + newKeys).sortedWith(
        compareByDescending<String> { it.substringBefore('|').toLongOrNull() ?: 0L }.thenBy { it },
    ).take(GALLERY_INBOX_REVIEW_LIMIT).toSet()

/** Undo only this review delta, preserving any unrelated newer review records. */
internal data class InboxReviewDelta(
    val updated: Set<String>,
    val added: Set<String>,
    val evicted: Set<String>,
)
internal fun applyInboxReview(current: Set<String>, requested: Set<String>): InboxReviewDelta {
    val updated = trimInboxReviewed(current, requested.toList())
    return InboxReviewDelta(updated, updated - current, current - updated)
}
internal fun undoInboxReview(current: Set<String>, delta: InboxReviewDelta): Set<String> =
    trimInboxReviewed(current - delta.added, delta.evicted.toList())
