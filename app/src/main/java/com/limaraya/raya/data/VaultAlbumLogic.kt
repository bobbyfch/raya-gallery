package com.limaraya.raya.data

import java.util.UUID

private const val VAULT_ALBUM_LABEL_MAX = 100
internal const val VAULT_ALBUM_CHECKPOINT = 64

internal data class VaultAlbumGroup(val id: String, val label: String) {
    companion object {
        /** A group is optional in older metadata/backup files. */
        fun fromStored(id: String, label: String): VaultAlbumGroup? {
            val uuid = runCatching { UUID.fromString(id) }.getOrNull()?.toString()
                ?.takeIf { it.equals(id, ignoreCase = true) } ?: return null
            val safe = cleanVaultAlbumLabel(label)
            return if (safe.isEmpty()) null else VaultAlbumGroup(uuid, safe)
        }
    }
}

internal fun cleanVaultAlbumLabel(name: String): String = buildString(minOf(name.length, VAULT_ALBUM_LABEL_MAX)) {
    for (ch in name.trim()) {
        if (length >= VAULT_ALBUM_LABEL_MAX) break
        if (ch.isISOControl() || ch in '\u202A'..'\u202E' || ch in '\u2066'..'\u2069') continue
        append(ch)
    }
}.trim().let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }

internal data class VaultAlbumCopyProgress(
    val total: Int,
    val attempted: Int = 0,
    val copied: Int = 0,
    val failed: Int = 0,
    /** Sudah ada di vault, sengaja tidak disalin ulang. */
    val skipped: Int = 0,
) {
    val remaining get() = (total - attempted - skipped).coerceAtLeast(0)
}

internal fun <T> vaultAlbumSnapshot(
    items: List<T>,
    key: (T) -> String,
    include: (T) -> Boolean,
): List<T> {
    val seen = HashSet<String>()
    return buildList {
        for (item in items) {
            if (include(item)) {
                val id = key(item)
                if (id.isNotBlank() && seen.add(id)) add(item)
            }
        }
    }
}

private val localVaultMediaUri = Regex("""content://media/[^/?#]+/(images|video)/media/[0-9]+""")

internal fun isLocalVaultAlbumSource(key: String, mime: String, trashed: Boolean): Boolean =
    !trashed && localVaultMediaUri.matches(key) &&
        (mime.startsWith("image/", ignoreCase = true) || mime.startsWith("video/", ignoreCase = true))

/** A verified copy is counted only when its entire checkpoint is registered. */
internal fun <Source, Verified> runVaultAlbumCopy(
    input: List<Source>,
    stopRequested: () -> Boolean,
    stage: (Source) -> Verified?,
    persist: (List<Verified>) -> Boolean,
    rollback: (Verified) -> Unit,
    onProgress: (VaultAlbumCopyProgress) -> Unit,
): VaultAlbumCopyProgress {
    var result = VaultAlbumCopyProgress(total = input.size)
    val pending = ArrayList<Verified>(VAULT_ALBUM_CHECKPOINT)

    fun checkpoint(): Boolean {
        if (pending.isEmpty()) return true
        val size = pending.size
        val committed = persist(pending)
        if (!committed) pending.forEach(rollback)
        pending.clear()
        result = if (committed) result.copy(copied = result.copied + size)
        else result.copy(failed = result.failed + size)
        return committed
    }

    try {
        for (item in input) {
            if (stopRequested()) break
            val verified = stage(item)
            result = result.copy(
                attempted = result.attempted + 1,
                failed = result.failed + if (verified == null) 1 else 0,
            )
            if (verified != null) pending += verified
            if (pending.size >= VAULT_ALBUM_CHECKPOINT && !checkpoint()) break
            onProgress(result)
        }
        checkpoint()
        onProgress(result)
        return result
    } finally {
        // Never leave unregistered copies when a stage or callback is interrupted.
        pending.forEach(rollback)
    }
}
