package com.limaraya.raya.data

import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream

/** Accept only structural chunks in newly encoded still images. Unknown or truncated is not clean. */
internal fun isCleanImageContainer(input: InputStream, mime: String): Boolean = try {
    val data = DataInputStream(input.buffered())
    when (mime) {
        "image/jpeg" -> cleanJpeg(data)
        "image/png" -> cleanPng(data)
        "image/webp" -> cleanWebp(data)
        else -> false
    }
} catch (_: IOException) {
    false
}

private const val MaxChunk = 80 * 1024 * 1024

private fun DataInputStream.skipExact(bytes: Int): Boolean {
    if (bytes !in 0..MaxChunk) return false
    // InputStream.skip may pass EOF, so read the final byte explicitly.
    if (bytes == 0) return true
    var remaining = bytes - 1
    while (remaining > 0) {
        val moved = skip(remaining.toLong()).toInt()
        if (moved > 0) remaining -= moved
        else if (read() < 0) return false
        else remaining--
    }
    return read() >= 0
}

private fun cleanJpeg(data: DataInputStream): Boolean {
    if (data.readUnsignedShort() != 0xffd8) return false
    var entropy = false
    var hasScan = false
    var hasFrame = false
    while (true) {
        var marker: Int
        if (entropy) {
            while (data.readUnsignedByte() != 0xff) { /* scan bytes */ }
        } else if (data.readUnsignedByte() != 0xff) return false
        do { marker = data.readUnsignedByte() } while (marker == 0xff)
        if (entropy && (marker == 0 || marker in 0xd0..0xd7)) continue
        entropy = false
        if (marker == 0xd9) return hasScan && hasFrame && data.read() == -1
        if (marker !in setOf(0xe0, 0xc0, 0xc1, 0xc2, 0xc4, 0xdb, 0xdd, 0xda)) return false
        val size = data.readUnsignedShort() - 2
        if (marker == 0xe0) {
            // JFIF wrapper is structural, but a JFIF extension/thumbnail is not.
            if (size != 14 || data.readInt() != 0x4a464946 || data.readUnsignedByte() != 0 ||
                !data.skipExact(7) || data.readUnsignedShort() != 0) return false
        } else if (!data.skipExact(size)) return false
        if (marker in 0xc0..0xc2) hasFrame = true
        if (marker == 0xda) {
            if (!hasFrame) return false
            hasScan = true
            entropy = true
        }
    }
}

private fun cleanPng(data: DataInputStream): Boolean {
    if (data.readLong() != 0x89504e470d0a1a0aUL.toLong()) return false
    var header = false
    var pixels = false
    while (true) {
        val size = data.readInt()
        val kind = data.readInt()
        if (!header && (kind != 0x49484452 || size != 13)) return false // IHDR
        when (kind) {
            0x49484452 -> {
                if (header) return false
                header = true
            }
            0x49444154 -> pixels = pixels || size > 0 // IDAT
            0x49454e44 -> return header && pixels && size == 0 && data.skipExact(4) && data.read() == -1
            0x504c5445, 0x74524e53, 0x73524742, 0x67414d41, 0x6348524d, 0x73424954 -> Unit
            else -> return false
        }
        if (size !in 0..MaxChunk || !data.skipExact(size + 4)) return false
    }
}

private fun cleanWebp(data: DataInputStream): Boolean {
    if (data.readInt() != 0x52494646) return false // RIFF
    var remaining = Integer.reverseBytes(data.readInt())
    if (remaining !in 4..MaxChunk || (remaining and 1) != 0 || data.readInt() != 0x57454250) return false
    remaining -= 4
    var image = false
    while (remaining > 0) {
        if (remaining < 8) return false
        val kind = data.readInt()
        val size = Integer.reverseBytes(data.readInt())
        if (size !in 0..(remaining - 8)) return false
        when (kind) {
            0x56503858 -> { // VP8X: allow alpha, not ICC/animation/EXIF/XMP or reserved flags.
                if (size != 10 || (data.readUnsignedByte() and 0xef) != 0 || !data.skipExact(9)) return false
            }
            0x56503820, 0x5650384c -> { // VP8 or VP8L
                if (image || size == 0 || !data.skipExact(size)) return false
                image = true
            }
            0x414c5048 -> if (!data.skipExact(size)) return false // ALPH
            else -> return false
        }
        val padding = size and 1
        if (padding == 1 && data.readUnsignedByte() != 0) return false
        remaining -= 8 + size + padding
    }
    return image && remaining == 0 && data.read() == -1
}
