package com.limaraya.raya.data

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream
import java.util.Base64
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanImageContainerTest {
    @Test fun jpegRejectsExifAndTrailingPayload() {
        val frameAndScan = hex("ffc0000300ffda0003000000ff00ffd9")
        val head = hex("ffd8ffe000104a46494600010100000100010000")
        val clean = head + frameAndScan
        assertTrue(checked(clean, "image/jpeg"))
        assertFalse(checked(head + hex("ffe1000645786966") + frameAndScan, "image/jpeg"))
        assertFalse(checked(clean + hex("41"), "image/jpeg"))
        assertFalse(checked(clean.dropLast(2).toByteArray(), "image/jpeg"))
    }

    @Test fun pngRejectsTextExifAndLeftovers() {
        val magic = hex("89504e470d0a1a0a")
        val ihdr = chunk("IHDR", ByteArray(13))
        val idat = chunk("IDAT", byteArrayOf(0))
        val iend = chunk("IEND", byteArrayOf())
        assertTrue(checked(magic + ihdr + idat + iend, "image/png"))
        for (name in listOf("eXIf", "iTXt", "tEXt", "iCCP", "caBX")) {
            assertFalse(checked(magic + ihdr + chunk(name, byteArrayOf(1)) + idat + iend, "image/png"))
        }
        assertFalse(checked(magic + ihdr + idat + iend + byteArrayOf(1), "image/png"))
    }

    @Test fun webpRejectsMetadataAndAnimationFlags() {
        val pixels = hex("5650384c020000000000")
        assertTrue(checked(webp(pixels), "image/webp"))
        assertFalse(checked(webp(pixels + hex("4558494600000000")), "image/webp"))
        assertFalse(checked(webp(hex("565038580a00000002000000000000000000") + pixels), "image/webp"))
        assertFalse(checked(webp(pixels).dropLast(1).toByteArray(), "image/webp"))
    }

    @Test fun ordinaryStillEncodesAreAccepted() {
        // Actual 24 x 20 SDR images, embedded to keep Android unit tests free of desktop AWT.
        for ((mime, base64) in encodedFixtures()) {
            assertTrue(mime, checked(Base64.getDecoder().decode(base64), mime))
        }
    }

    private fun encodedFixtures() = listOf(
            "image/jpeg" to
                "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAAUABgDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDgKKKXI2kYGc9fSvsDyRKKKKACiiigAooooA//2Q==",
            "image/png" to
                "iVBORw0KGgoAAAANSUhEUgAAABgAAAAUCAIAAAAY12rUAAAALElEQVR4nGOUc1jAQA3ARBVTRg0aNYieBp0QzaWOQRavJ1PHIGLAqEEj2iAAvbsEJjiAgMsAAAAASUVORK5CYII=",
            "image/webp" to
                "UklGRloAAABXRUJQVlA4IE4AAABwAwCdASoYABQAPm0ylUekIqIhKAgAgA2JYwB2AABhIN9pT1AA/vaAoEDNmMyu7//5mj9JvpN1Ohu6jNoz/+N5vNaUgAE31r55m8AAAAA=",
        )

    @Test fun freshJpegRemovesEncoderIccAndPrivateSegmentsWithoutChangingPixels() {
        val original = fixture("image/jpeg")
        val metadata = jpegSegment(0xe2, "ICC_PROFILE\u0000".toByteArray() + byteArrayOf(1, 1) + srgbProfile()) +
            jpegSegment(0xe1, "Exif\u0000\u0000camera and GPS".toByteArray()) +
            jpegSegment(0xe1, "http://ns.adobe.com/xap/1.0/\u0000AI marker".toByteArray()) +
            jpegSegment(0xeb, "C2PA JUMBF".toByteArray()) +
            jpegSegment(0xfe, "private comment".toByteArray())
        val dirty = original.copyOfRange(0, 2) + metadata + original.copyOfRange(2, original.size)
        assertFalse(checked(dirty, "image/jpeg"))
        withTempPhoto(dirty) { f ->
            assertTrue(sanitizeFreshEncodedImage(f, "image/jpeg"))
            assertArrayEquals(original, f.readBytes())
            assertTrue(checked(f.readBytes(), "image/jpeg"))
        }
        assertFalse(checked(dirty, "image/jpeg")) // source bytes unchanged
    }

    @Test fun freshPngRemovesIccTextExifAndAiChunksWithActualCrcs() {
        val original = fixture("image/png")
        val compressed = ByteArrayOutputStream().apply {
            DeflaterOutputStream(this).use { it.write(srgbProfile()) }
        }.toByteArray()
        val metadata = pngChunk("iCCP", "sRGB\u0000".toByteArray() + byteArrayOf(0) + compressed) +
            pngChunk("eXIf", "GPS and camera".toByteArray()) +
            pngChunk("tEXt", "Comment\u0000private".toByteArray()) +
            pngChunk("iTXt", "XML:com.adobe.xmp\u0000".toByteArray()) +
            pngChunk("caBX", "AI provenance".toByteArray())
        // PNG signature (8) + IHDR length/type/data/CRC (25).
        val dirty = original.copyOfRange(0, 33) + metadata + original.copyOfRange(33, original.size)
        assertFalse(checked(dirty, "image/png"))
        withTempPhoto(dirty) { f ->
            assertTrue(sanitizeFreshEncodedImage(f, "image/png"))
            assertArrayEquals(original, f.readBytes())
            assertTrue(checked(f.readBytes(), "image/png"))
        }
    }

    @Test fun freshWebpDropsIccExifXmpAndClearsMatchingFlagsAndRiffSize() {
        val original = fixture("image/webp")
        val pixels = original.copyOfRange(12, original.size)
        val dimensions = byteArrayOf(0, 0, 0, 23, 0, 0, 19, 0, 0)
        val dirty = webp(
            webpChunk("VP8X", byteArrayOf(0x2c) + dimensions) +
                webpChunk("ICCP", srgbProfile()) + pixels +
                webpChunk("EXIF", "GPS".toByteArray()) + webpChunk("XMP ", "AI marker".toByteArray())
        )
        val expected = webp(webpChunk("VP8X", byteArrayOf(0) + dimensions) + pixels)
        assertFalse(checked(dirty, "image/webp"))
        withTempPhoto(dirty) { f ->
            assertTrue(sanitizeFreshEncodedImage(f, "image/webp"))
            assertArrayEquals(expected, f.readBytes())
            assertTrue(checked(f.readBytes(), "image/webp"))
        }
    }

    @Test fun malformedUnknownAndAnimatedContainersNeverReplaceTheEncodedFile() {
        val jpeg = fixture("image/jpeg")
        val png = fixture("image/png")
        val web = fixture("image/webp")
        val pixels = web.copyOfRange(12, web.size)
        val malformed = listOf(
            "image/jpeg" to (jpeg.copyOfRange(0, 2) + hex("ffe200fe494343")),
            "image/jpeg" to (jpeg + byteArrayOf(1)),
            "image/jpeg" to (jpeg.copyOfRange(0, 2) + hex("ffcc000300") + jpeg.copyOfRange(2, jpeg.size)),
            "image/png" to (png.copyOfRange(0, 33) + hex("000000306943435001")),
            "image/png" to (png.copyOfRange(0, 33) + pngChunk("acTL", ByteArray(8)) + png.copyOfRange(33, png.size)),
            "image/png" to (png + byteArrayOf(1)),
            "image/webp" to webp(webpChunk("VP8X", byteArrayOf(2) + ByteArray(9)) + pixels),
            "image/webp" to webp(pixels + webpChunk("ZZZZ", byteArrayOf(1))),
            "image/webp" to webp(pixels + hex("455849460300000001")),
        )
        for ((mime, bytes) in malformed) withTempPhoto(bytes) { f ->
            assertFalse(mime, sanitizeFreshEncodedImage(f, mime))
            assertArrayEquals(mime, bytes, f.readBytes())
        }
    }

    private fun fixture(mime: String) = Base64.getDecoder().decode(encodedFixtures().first { it.first == mime }.second)
    private fun srgbProfile() = Base64.getDecoder().decode(
        "AAACTGxjbXMEQAAAbW50clJHQiBYWVogB+oADAAYAAMAGgAIYWNzcEFQUEwAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAPbWAAEAAAAA0y1sY21zAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAALZGVzYwAAAQgAAAA2Y3BydAAAAUAAAABMd3RwdAAAAYwAAAAUY2hhZAAAAaAAAAAsclhZWgAAAcwAAAAUYlhZWgAAAeAAAAAUZ1hZWgAAAfQAAAAUclRSQwAAAggAAAAgZ1RSQwAAAggAAAAgYlRSQwAAAggAAAAgY2hybQAAAigAAAAkbWx1YwAAAAAAAAABAAAADGVuVVMAAAAaAAAAHABzAFIARwBCACAAYgB1AGkAbAB0AC0AaQBuAABtbHVjAAAAAAAAAAEAAAAMZW5VUwAAADAAAAAcAE4AbwAgAGMAbwBwAHkAcgBpAGcAaAB0ACwAIAB1AHMAZQAgAGYAcgBlAGUAbAB5WFlaIAAAAAAAAPbWAAEAAAAA0y1zZjMyAAAAAAABDEIAAAXe///zJQAAB5MAAP2Q///7of///aIAAAPcAADAblhZWiAAAAAAAABvoAAAOPUAAAOQWFlaIAAAAAAAACSfAAAPhAAAtsNYWVogAAAAAAAAYpcAALeHAAAY2XBhcmEAAAAAAAMAAAACZmYAAPKnAAANWQAAE9AAAApbY2hybQAAAAAAAwAAAACj1wAAVHsAAEzNAACZmgAAJmYAAA9c"
    )
    private fun withTempPhoto(bytes: ByteArray, block: (File) -> Unit) {
        val file = File.createTempFile("void_test_", ".encoded")
        try {
            file.writeBytes(bytes)
            block(file)
        } finally {
            file.delete()
        }
    }
    private fun jpegSegment(marker: Int, payload: ByteArray) = ByteArrayOutputStream().apply {
        DataOutputStream(this).apply { writeShort(0xff00 or marker); writeShort(payload.size + 2); write(payload) }
    }.toByteArray()
    private fun pngChunk(kind: String, payload: ByteArray) = ByteArrayOutputStream().apply {
        val type = kind.toByteArray(Charsets.US_ASCII)
        val crc = CRC32().apply { update(type); update(payload) }
        DataOutputStream(this).apply { writeInt(payload.size); write(type); write(payload); writeInt(crc.value.toInt()) }
    }.toByteArray()
    private fun webpChunk(kind: String, payload: ByteArray) = ByteArrayOutputStream().apply {
        DataOutputStream(this).apply {
            writeBytes(kind); writeInt(Integer.reverseBytes(payload.size)); write(payload)
            if (payload.size % 2 == 1) writeByte(0)
        }
    }.toByteArray()

    private fun hex(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun checked(bytes: ByteArray, mime: String) = isCleanImageContainer(bytes.inputStream(), mime)
    private fun chunk(type: String, payload: ByteArray) = ByteArrayOutputStream().apply {
        DataOutputStream(this).apply { writeInt(payload.size); writeBytes(type); write(payload); writeInt(0) }
    }.toByteArray()
    private fun webp(payload: ByteArray) = ByteArrayOutputStream().apply {
        DataOutputStream(this).apply {
            writeBytes("RIFF"); writeInt(Integer.reverseBytes(payload.size + 4)); writeBytes("WEBP"); write(payload)
        }
    }.toByteArray()
}
