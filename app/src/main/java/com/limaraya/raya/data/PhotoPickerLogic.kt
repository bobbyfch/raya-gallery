package com.limaraya.raya.data

/** Identity is scoped to this MediaStore row, not just a reusable content URI. */
internal fun photoPickerRevisionIdentity(key: String, volume: String, added: Long, generation: Long, modified: Long, size: Long): String =
    "$key\u001f$volume\u001f$added\u001f$generation\u001f$modified\u001f$size"

internal fun MediaItem.photoPickerIdentity(): String =
    photoPickerRevisionIdentity(key, volumeName, dateAddedSec, generationModified, dateModifiedSec, sizeBytes)

internal suspend fun pickerSourcesCurrent(context: android.content.Context, expected: List<MediaItem>): Boolean {
    if (expected.isEmpty() || expected.any { it.id < 0 }) return false
    val actual = MediaRepository.loadActiveRows(context, expected.map { it.id })
        .mapTo(hashSetOf()) { it.photoPickerIdentity() }
    return expected.all { it.photoPickerIdentity() in actual }
}

internal fun pickerSelection(draft: List<String>, available: Set<String>, maximum: Int): List<String> =
    draft.asSequence().filter { it in available }.distinct().take(maximum.coerceAtLeast(0)).toList()

internal fun togglePickerSelection(draft: List<String>, key: String, available: Set<String>, maximum: Int): List<String> {
    val safe = pickerSelection(draft, available, maximum)
    return when {
        key in safe -> safe - key
        key in available && safe.size < maximum -> safe + key
        else -> safe
    }
}

internal fun MediaItem.photoPickerAlbumIdentity(): String =
    "$volumeName\u001f$bucketId\u001f$relativePath"

/** Picker scope is explicit so video-only tools cannot accept a photo (or vice versa). */
internal enum class PickerMediaType {
    Photos, Videos, All;

    fun accepts(item: MediaItem): Boolean = accepts(item.isVideo, item.trashed)

    fun accepts(isVideo: Boolean, trashed: Boolean): Boolean = !trashed && when (this) {
        Photos -> !isVideo
        Videos -> isVideo
        All -> true
    }
}

internal fun pickerAddSelection(
    draft: List<String>,
    additions: Iterable<String>,
    available: Set<String>,
    maximum: Int,
): List<String> = (draft.asSequence() + additions.asSequence())
    .filter { it in available }.distinct().take(maximum.coerceAtLeast(0)).toList()

/** Add the current stroke range to its starting selection; reverse motion shrinks
 * just the stroke, not selections from other albums or earlier gestures. */
internal fun pickerRangeSelection(
    initial: List<String>,
    displayed: List<String>,
    anchor: Int,
    target: Int,
    available: Set<String>,
    maximum: Int,
): List<String> {
    if (anchor !in displayed.indices || target !in displayed.indices) {
        return pickerSelection(initial, available, maximum)
    }
    val range = if (anchor <= target) anchor..target else anchor downTo target
    return pickerAddSelection(initial, range.asSequence().map(displayed::get).asIterable(), available, maximum)
}

internal fun pickerMatches(name: String, album: String, path: String, query: String): Boolean {
    val term = query.trim()
    return term.isEmpty() || name.contains(term, true) || album.contains(term, true) || path.contains(term, true)
}

/** Persist a bounded local row reference alongside every URI selected in Raya.
 * The system picker grants an independent URI; only those selections lack a
 * local reference. Never reconstruct a reference from a later gallery snapshot. */
internal fun MediaItem.pickerLocalReference(): String =
    "$id\u001f${photoPickerIdentity()}"

internal fun pickerLocalReferenceIdentity(reference: String): String? {
    val row = reference.substringBefore('\u001f', "")
    val identity = reference.substringAfter('\u001f', "")
    return identity.takeIf { row.toLongOrNull()?.let { it >= 0 } == true && it.isNotEmpty() }
}

internal suspend fun pickerInputCurrent(
    context: android.content.Context,
    uri: android.net.Uri,
    reference: String?,
): Boolean {
    // Explicitly selected external document or Android Photo Picker URI.
    if (reference == null) return true
    val expected = pickerLocalReferenceIdentity(reference) ?: return false
    // A saved reference is bound both to the row revision and its URI.
    if (!expected.startsWith(uri.toString() + "\u001f")) return false
    val id = reference.substringBefore('\u001f').toLongOrNull() ?: return false
    return try {
        MediaRepository.loadActiveRows(context.applicationContext, listOf(id)).any {
            !it.trashed && it.id == id && it.photoPickerIdentity() == expected
        }
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }
}
