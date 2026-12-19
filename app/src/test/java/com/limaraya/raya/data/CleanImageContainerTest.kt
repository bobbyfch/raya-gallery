package com.limaraya.raya.data

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.Base64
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
        val encoded = listOf(
            "image/jpeg" to
                "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAAUABgDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDgKKKXI2kYGc9fSvsDyRKKKKACiiigAooooA//2Q==",
            "image/png" to
                "iVBORw0KGgoAAAANSUhEUgAAABgAAAAUCAIAAAAY12rUAAAALElEQVR4nGOUc1jAQA3ARBVTRg0aNYieBp0QzaWOQRavJ1PHIGLAqEEj2iAAvbsEJjiAgMsAAAAASUVORK5CYII=",
            "image/webp" to
                "UklGRloAAABXRUJQVlA4IE4AAABwAwCdASoYABQAPm0ylUekIqIhKAgAgA2JYwB2AABhIN9pT1AA/vaAoEDNmMyu7//5mj9JvpN1Ohu6jNoz/+N5vNaUgAE31r55m8AAAAA=",
        )
        for ((mime, base64) in encoded) {
            assertTrue(mime, checked(Base64.getDecoder().decode(base64), mime))
        }
    }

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
