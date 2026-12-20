package com.limaraya.raya.data

internal const val VAULT_METADATA_NAME = "meta.rayav"

internal enum class VaultInventoryStatus { Empty, NotEmpty, Unverified }

internal enum class VaultAvailabilityChange { Changed, IncorrectPin, NotEmpty, Unverified }

internal fun exactVaultInventory(
    vaultExists: Boolean,
    entries: List<String>?,
    verifyEmptyIndex: () -> Boolean?,
): VaultInventoryStatus {
    if (!vaultExists) return VaultInventoryStatus.Empty
    if (entries == null) return VaultInventoryStatus.Unverified
    if (entries.any { it != VAULT_METADATA_NAME }) return VaultInventoryStatus.NotEmpty
    if (entries.isEmpty()) return VaultInventoryStatus.Empty
    return when (verifyEmptyIndex()) {
        true -> VaultInventoryStatus.Empty
        false -> VaultInventoryStatus.NotEmpty
        null -> VaultInventoryStatus.Unverified
    }
}

/** Refer only to known MediaStore directory names, never arbitrary paths or imported album labels. */
internal enum class VaultRestoreDestination {
    Raya, Camera;

    fun relativePath(video: Boolean): String = when (this) {
        Raya -> if (video) "Movies/Raya" else "Pictures/Raya"
        Camera -> "DCIM/Camera"
    }

    fun acceptsPath(reported: String?, video: Boolean): Boolean =
        reported?.trimEnd('/') == relativePath(video)
}
