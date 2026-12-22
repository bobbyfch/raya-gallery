package com.limaraya.raya.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class BatchRenamePattern { Sequence, Date, Album, Original }
internal enum class RenameDisposition { Ready, Unchanged, Conflict, Unsupported }

internal data class RenameCandidate(
    val key: String,
    val volume: String,
    val path: String,
    val name: String,
    val album: String,
    val timeMs: Long,
)

internal data class RenameDraft(val candidate: RenameCandidate, val name: String?, val status: RenameDisposition)

private fun isUnsafe(c: Char): Boolean =
    c.isISOControl() || c in "/\\:\"*?<>|" || c in '\u202A'..'\u202E' || c in '\u2066'..'\u2069'

private fun cleanDerivedStem(value: String): String =
    value.map { if (isUnsafe(it)) '_' else it }.joinToString("").trim(' ', '.')

internal fun validRenameTarget(original: String, name: String): Boolean {
    val extension = original.substringAfterLast('.', "")
    return original.contains('.') && original.substringBeforeLast('.').isNotBlank() &&
        Regex("[A-Za-z0-9]{1,12}").matches(extension) &&
        name.endsWith(".$extension") && name.substringBeforeLast('.').trim(' ', '.').isNotEmpty() &&
        !name.startsWith('.') && !name.any(::isUnsafe) && name.toByteArray(Charsets.UTF_8).size <= 240
}

internal fun batchRenameName(
    candidate: RenameCandidate,
    pattern: BatchRenamePattern,
    prefix: String,
    ordinal: Int,
    zone: ZoneId = ZoneId.systemDefault(),
): String? {
    if (ordinal !in 1..MAX_BATCH_FILE_ITEMS) return null
    val stem = when (pattern) {
        BatchRenamePattern.Sequence -> prefix.trim().takeIf { it.isNotEmpty() && it.length <= 64 && !it.startsWith('.') && !it.any(::isUnsafe) }
            ?: return null
        BatchRenamePattern.Date -> if (candidate.timeMs <= 0) "undated" else
            runCatching { Instant.ofEpochMilli(candidate.timeMs).atZone(zone).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE) }
                .getOrDefault("undated")
        BatchRenamePattern.Album -> cleanDerivedStem(candidate.album).ifEmpty { "Album" }
        BatchRenamePattern.Original -> cleanDerivedStem(candidate.name.substringBeforeLast('.'))
    }
    if (stem.isEmpty()) return null
    val extension = candidate.name.substringAfterLast('.', "")
    val result = "$stem-${String.format(Locale.ROOT, "%03d", ordinal)}.$extension"
    return result.takeIf { validRenameTarget(candidate.name, it) }
}

/** Never free/reuse another selected file's existing name or silently swap names. */
internal fun batchRenameDrafts(
    selected: List<RenameCandidate>,
    occupied: Set<String>,
    pattern: BatchRenamePattern,
    prefix: String,
    zone: ZoneId = ZoneId.systemDefault(),
): List<RenameDraft> {
    if (selected.size !in 1..MAX_BATCH_FILE_ITEMS || selected.distinctBy { it.key }.size != selected.size) return emptyList()
    val proposals = selected.mapIndexed { index, candidate -> batchRenameName(candidate, pattern, prefix, index + 1, zone) }
    val targets = proposals.mapIndexed { index, name ->
        name?.let { batchFileConflictKey(selected[index].volume, selected[index].path, it) }
    }
    val duplicates = targets.filterNotNull().groupingBy { it }.eachCount()
    val originalKeys = selected.mapTo(HashSet()) { batchFileConflictKey(it.volume, it.path, it.name) }
    return selected.mapIndexed { index, candidate ->
        val name = proposals[index]
        val key = targets[index]
        RenameDraft(candidate, name, when {
            name == null || key == null -> RenameDisposition.Unsupported
            name == candidate.name -> RenameDisposition.Unchanged
            key in originalKeys || key in occupied || (duplicates[key] ?: 0) > 1 -> RenameDisposition.Conflict
            else -> RenameDisposition.Ready
        })
    }
}
