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
) {
    val total: Int get() = items.size
    val cover: T? get() = AiCollectionAction.entries.firstNotNullOfOrNull { byAction[it]?.firstOrNull() }
        ?: items.firstOrNull()
}

internal fun <T> aiSourceGroups(labelled: List<Pair<AiCollectionGroup, T>>): List<AiSourceGroup<T>> {
    // Provider beda kapital/spasi adalah sumber yang sama; nama tampil
    // varian terbanyak. Provider kosong/null satu baris tak diketahui.
    val byProvider = labelled.groupBy { (group, _) ->
        group.provider?.trim()?.takeIf { it.isNotEmpty() }?.lowercase(Locale.ROOT)
    }
    return byProvider.values.map { entries ->
        val provider = entries.mapNotNull { it.first.provider?.trim()?.takeIf { name -> name.isNotEmpty() } }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        AiSourceGroup(
            provider = provider,
            items = entries.map { it.second },
            byAction = AiCollectionAction.entries.mapNotNull { action ->
                entries.filter { it.first.action == action }.map { it.second }
                    .takeIf { it.isNotEmpty() }?.let { action to it }
            }.toMap(),
        )
    }.sortedWith(
        compareByDescending<AiSourceGroup<T>> { it.total }
            .thenBy { it.provider == null }
            .thenBy { it.provider?.lowercase(Locale.ROOT).orEmpty() },
    )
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
