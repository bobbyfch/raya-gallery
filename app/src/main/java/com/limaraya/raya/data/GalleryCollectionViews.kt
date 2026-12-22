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
