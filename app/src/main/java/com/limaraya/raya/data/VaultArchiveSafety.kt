package com.limaraya.raya.data

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/** Strict canonical filename, not UUID.fromString's acceptance of abbreviated UUIDs. */
internal fun isCanonicalVaultId(value: String): Boolean =
    runCatching { UUID.fromString(value).toString() == value }.getOrDefault(false)

/**
 * Bound decompressed bytes before ever writing them. The extra byte is read only
 * to distinguish exact-limit EOF from overflow, and is never written.
 */
internal fun copyVaultEntryBounded(
    input: InputStream,
    output: OutputStream,
    maxBytes: Long,
): Long {
    require(maxBytes >= 0)
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val remaining = maxBytes - total
        val requested = if (remaining >= buffer.size) buffer.size else (remaining + 1).toInt()
        val count = input.read(buffer, 0, requested)
        if (count < 0) return total
        if (count == 0) throw IOException("Vault entry returned no data")
        if (count > remaining) throw IOException("Vault entry exceeds safe size")
        output.write(buffer, 0, count)
        total += count
    }
}
