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
