package com.limaraya.raya.data

import java.io.InputStream

/**
 * Conservative preflight for Android's JPEG/R decoder. A complete ordinary JPEG
 * header can skip the extra bitmap decode; every unknown, malformed, or
 * potentially gain-map-bearing header still reaches the platform decoder.
 * Never reads entropy-coded pixels or more than [maxHeaderBytes].
 */
internal fun jpegMayContainGainMap(input: InputStream, maxHeaderBytes: Int = 512 * 1024): Boolean {
    var remaining = maxHeaderBytes
    fun readByte(): Int {
        if (remaining <= 0) return -1
        remaining--
        return input.read()
    }
    val scratch = ByteArray(4096)
    fun skipBytes(count: Int): Boolean {
        if (count < 0 || count > remaining) return false
        var left = count
        while (left > 0) {
            val read = input.read(scratch, 0, minOf(left, scratch.size))
            if (read < 0) return false
            if (read == 0) {
                if (readByte() < 0) return false
                left--
            } else {
                remaining -= read
                left -= read
            }
        }
        return true
    }
    fun knownApp(marker: Int, length: Int): Boolean {
        val prefixes = when (marker) {
            0xe0 -> listOf("JFIF\u0000", "JFXX\u0000")
            0xe1 -> listOf("Exif\u0000\u0000")
            0xe2 -> listOf("ICC_PROFILE\u0000")
            0xee -> listOf("Adobe")
            else -> return false
        }
        val size = prefixes.maxOf(String::length)
        if (length < size) return false
        val prefix = ByteArray(size)
        for (i in prefix.indices) {
            val byte = readByte()
            if (byte < 0) return false
            prefix[i] = byte.toByte()
        }
        return prefixes.any { prefix.decodeToString().startsWith(it) } && skipBytes(length - size)
    }
    if (readByte() != 0xff || readByte() != 0xd8) return true
    var sawFrame = false
    while (remaining > 0) {
        if (readByte() != 0xff) return true
        var marker = readByte()
        while (marker == 0xff) marker = readByte()
        if (marker < 0) return true
        val high = readByte()
        val low = readByte()
        if (high < 0 || low < 0) return true
        val payload = (high shl 8 or low) - 2
        if (payload < 0) return true
        when {
            marker == 0xda -> return !sawFrame || payload < 6 || !skipBytes(payload)
            marker in 0xe0..0xef -> if (!knownApp(marker, payload)) return true
            marker in 0xc0..0xc3 || marker in 0xc5..0xc7 ||
                marker in 0xc9..0xcb || marker in 0xcd..0xcf -> {
                if (payload < 9 || !skipBytes(payload)) return true
                sawFrame = true
            }
            marker == 0xc4 || marker == 0xdb || marker == 0xdd || marker == 0xfe ->
                if (!skipBytes(payload)) return true
            else -> return true
        }
    }
    return true
}
