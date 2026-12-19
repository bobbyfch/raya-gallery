package com.limaraya.raya.data

import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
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
        for ((codec, mime) in listOf("jpeg" to "image/jpeg", "png" to "image/png")) {
            val image = BufferedImage(24, 20, BufferedImage.TYPE_INT_RGB)
            image.setRGB(12, 10, 0x2255ef)
            val encoded = ByteArrayOutputStream()
            assertTrue(ImageIO.write(image, codec, encoded))
            assertTrue(checked(encoded.toByteArray(), mime))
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
