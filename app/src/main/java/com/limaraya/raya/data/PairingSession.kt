package com.limaraya.raya.data

import java.io.Closeable
import java.util.concurrent.CancellationException

/** A blocking accept/connect/read must be closed even when cancellation races registration. */
internal class PairingSession : Closeable {
    private val resources = mutableListOf<Closeable>()
    private var closed = false

    @Synchronized
    fun <T : Closeable> own(resource: T): T {
        if (closed) {
            resource.close()
            throw CancellationException("Pairing stopped")
        }
        resources.add(resource)
        return resource
    }

    override fun close() {
        val pending = synchronized(this) {
            if (closed) return
            closed = true
            resources.toList().also { resources.clear() }
        }
        pending.forEach { runCatching { it.close() } }
    }
}

internal fun isPairingAddress(host: String): Boolean {
    val parts = host.split('.')
    if (parts.size != 4) return false
    val bytes = parts.map {
        val octet = it.toIntOrNull() ?: return false
        if (octet !in 0..255 || octet.toString() != it) return false
        octet
    }
    return when (bytes[0]) {
        10 -> true
        172 -> bytes[1] in 16..31
        192 -> bytes[1] == 168
        else -> false
    }
}

// Remote labels must not inject extra lines, path components or bidi overrides.
internal fun pairingLabel(raw: String, limit: Int): String = buildString {
    for (c in raw) {
        if (length >= limit) break
        append(if (c.isISOControl() || c == '/' || c == '\\' ||
            c in '\u2028'..'\u202E' || c in '\u2066'..'\u2069') '_' else c)
    }
    if (lastOrNull()?.isHighSurrogate() == true) deleteCharAt(lastIndex)
}.trim().trim('.').trim()

private val pairingMime = Regex("""(?:image|video)/[a-z0-9][a-z0-9.+_-]{0,90}""")

internal fun pairingMediaType(raw: String): String =
    raw.lowercase(java.util.Locale.ROOT).also { require(pairingMime.matches(it)) }
