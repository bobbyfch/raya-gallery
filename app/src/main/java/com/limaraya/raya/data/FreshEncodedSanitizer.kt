package com.limaraya.raya.data

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.zip.CRC32

private const val MAX_ENCODED_CHUNK = 80 * 1024 * 1024

/**
 * Android's image encoder may add a color profile or other container metadata
 * even when its input is freshly decoded sRGB pixels. Rebuild the container on
 * that private, freshly encoded still image only; never call this on a source
 * photo. The existing independent verifier is unchanged and must accept the
 * final bytes before they replace the temporary encoder output.
 */
internal fun sanitizeFreshEncodedImage(file: File, mime: String): Boolean {
    if (file.inputStream().use { isCleanImageContainer(it, mime) }) return true
    val clean = File.createTempFile("void_clean_", ".tmp", file.parentFile)
    return try {
        val rebuilt = file.inputStream().buffered().use { source ->
            clean.outputStream().buffered().use { target ->
                val input = DataInputStream(source)
                val output = DataOutputStream(target)
                when (mime) {
                    "image/jpeg" -> rebuildJpeg(input, output)
                    "image/png" -> rebuildPng(input, output)
                    "image/webp" -> rebuildWebp(input, output)
                    else -> false
                }
            }
        }
        if (!rebuilt) return false
        if (mime == "image/webp") {
            val size = clean.length() - 8
            if (size !in 4L..MAX_ENCODED_CHUNK.toLong() || size % 2L != 0L) return false
            RandomAccessFile(clean, "rw").use {
                it.seek(4)
                it.writeInt(Integer.reverseBytes(size.toInt()))
            }
        }
        clean.inputStream().use { isCleanImageContainer(it, mime) } && clean.renameTo(file)
    } catch (_: IOException) {
        false
    } finally {
        clean.delete()
    }
}

private fun DataInputStream.transferExact(
    count: Int,
    output: DataOutputStream?,
    buffer: ByteArray,
    crc: CRC32? = null,
) {
    if (count !in 0..(MAX_ENCODED_CHUNK + 4)) throw IOException("Invalid chunk")
    var remaining = count
    while (remaining > 0) {
        val n = minOf(buffer.size, remaining)
        readFully(buffer, 0, n)
        output?.write(buffer, 0, n)
        crc?.update(buffer, 0, n)
        remaining -= n
    }
}

/** Drop APP/COM segments; preserve structural and entropy-coded bytes. */
private fun rebuildJpeg(input: DataInputStream, output: DataOutputStream): Boolean {
    if (input.readUnsignedShort() != 0xffd8) return false
    output.writeShort(0xffd8)
    val buffer = ByteArray(16 * 1024)
    var scan = false
    var jfif = false
    while (true) {
        if (scan) {
            while (true) {
                val value = input.readUnsignedByte()
                if (value == 0xff) break
                output.writeByte(value)
            }
        } else if (input.readUnsignedByte() != 0xff) return false
        var marker: Int
        do { marker = input.readUnsignedByte() } while (marker == 0xff)
        if (scan && (marker == 0 || marker in 0xd0..0xd7)) {
            output.writeShort(0xff00 or marker)
            continue
        }
        scan = false
        if (marker == 0xd9) {
            output.writeShort(0xffd9)
            return input.read() == -1
        }
        if (marker !in 0xe0..0xef && marker !in setOf(0xfe, 0xc0, 0xc1, 0xc2, 0xc4, 0xdb, 0xdd, 0xda)) {
            return false
        }
        val length = input.readUnsignedShort()
        if (length < 2) return false
        val size = length - 2
        when {
            marker == 0xe0 && size == 14 -> {
                val payload = ByteArray(14)
                input.readFully(payload)
                // Retain one thumbnail-free JFIF header; no other APP0 is copied.
                if (!jfif && payload.copyOfRange(0, 5).contentEquals(byteArrayOf(74, 70, 73, 70, 0)) &&
                    payload[12] == 0.toByte() && payload[13] == 0.toByte()
                ) {
                    output.writeShort(0xffe0)
                    output.writeShort(length)
                    output.write(payload)
                    jfif = true
                }
            }
            marker in 0xe0..0xef || marker == 0xfe -> input.transferExact(size, null, buffer)
            else -> {
                output.writeShort(0xff00 or marker)
                output.writeShort(length)
                input.transferExact(size, output, buffer)
            }
        }
        scan = marker == 0xda
    }
}

/** Drop ancillary metadata chunks; retain color descriptors and image structure. */
private fun rebuildPng(input: DataInputStream, output: DataOutputStream): Boolean {
    val magic = input.readLong()
    if (magic != 0x89504e470d0a1a0aUL.toLong()) return false
    output.writeLong(magic)
    val buffer = ByteArray(16 * 1024)
    var header = false
    var pixels = false
    var afterPixels = false
    while (true) {
        val size = input.readInt()
        val kind = input.readInt()
        if (size !in 0..MAX_ENCODED_CHUNK) return false
        if (!header && (kind != 0x49484452 || size != 13)) return false
        if (kind == 0x49484452) {
            if (header) return false
            header = true
        }
        if (kind == 0x49444154) {
            if (afterPixels) return false
            pixels = true
        } else if (pixels) afterPixels = true
        val keep = when (kind) {
            // ICC, EXIF, text (including XMP), time and resolution, C2PA.
            0x69434350, 0x65584966, 0x74455874, 0x7a545874, 0x69545874,
            0x74494d45, 0x70485973, 0x63614258 -> false
            0x49484452, 0x49444154, 0x49454e44, 0x504c5445, 0x74524e53,
            0x73524742, 0x67414d41, 0x6348524d, 0x73424954 -> true
            else -> return false // includes animation and unknown structure
        }
        if (keep) {
            output.writeInt(size)
            output.writeInt(kind)
        }
        val crc = CRC32().apply {
            update(kind ushr 24)
            update(kind ushr 16)
            update(kind ushr 8)
            update(kind)
        }
        input.transferExact(size, if (keep) output else null, buffer, crc)
        val storedCrc = input.readInt()
        if (storedCrc != crc.value.toInt()) return false
        if (keep) output.writeInt(storedCrc)
        if (kind == 0x49454e44) return size == 0 && input.read() == -1
    }
}

/** Drop ICCP/EXIF/XMP and clear matching VP8X flags; patch RIFF size afterwards. */
private fun rebuildWebp(input: DataInputStream, output: DataOutputStream): Boolean {
    if (input.readInt() != 0x52494646) return false
    var remaining = Integer.reverseBytes(input.readInt())
    if (remaining !in 4..MAX_ENCODED_CHUNK || remaining % 2 != 0 || input.readInt() != 0x57454250) return false
    output.writeInt(0x52494646)
    output.writeInt(0)
    output.writeInt(0x57454250)
    remaining -= 4
    val buffer = ByteArray(16 * 1024)
    var extended = false
    while (remaining > 0) {
        if (remaining < 8) return false
        val kind = input.readInt()
        val size = Integer.reverseBytes(input.readInt())
        if (size !in 0..(remaining - 8)) return false
        val pad = size and 1
        if (size + pad > remaining - 8) return false
        val keep = when (kind) {
            0x49434350, 0x45584946, 0x584d5020 -> false // ICCP, EXIF, XMP
            0x56503820, 0x5650384c, 0x414c5048, 0x56503858 -> true
            else -> return false
        }
        if (keep) {
            output.writeInt(kind)
            output.writeInt(Integer.reverseBytes(size))
        }
        if (kind == 0x56503858) {
            if (extended || size != 10) return false
            extended = true
            val flags = input.readUnsignedByte()
            // Reject animation and reserved bits. Preserve only alpha.
            if (flags and 0xc3 != 0) return false
            output.writeByte(flags and 0x10)
            val rest = ByteArray(9)
            input.readFully(rest)
            if (rest.take(3).any { it != 0.toByte() }) return false
            output.write(rest)
        } else input.transferExact(size, if (keep) output else null, buffer)
        if (pad == 1) {
            if (input.readUnsignedByte() != 0) return false
            if (keep) output.writeByte(0)
        }
        remaining -= 8 + size + pad
    }
    return input.read() == -1
}
