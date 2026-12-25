package com.limaraya.raya.data

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingTest {
    @Test fun payloadRoundTripAndExpiry() {
        val token = newPairingToken()
        val payload = PairingPayload("192.168.1.5", 43210, token, "POCO F6", 1_000_000L)
        val decoded = decodePairingPayload(encodePairingPayload(payload), nowMs = 500_000L)
        assertEquals("192.168.1.5", decoded?.host)
        assertEquals(43210, decoded?.port)
        assertTrue(decoded!!.token.contentEquals(token))
        assertEquals(payload.confirmCode, decoded.confirmCode)
        assertEquals(6, payload.confirmCode.length)
        assertNull(decodePairingPayload(encodePairingPayload(payload), nowMs = 2_000_000L))
        assertNull(decodePairingPayload("https://example.com", nowMs = 0L))
    }

    @Test fun handshakeAndEncryptedFramesOverPipes() {
        val token = newPairingToken()
        val receiverIn = PipedInputStream(64 * 1024)
        val senderIn = PipedInputStream(64 * 1024)
        val receiver = PairingChannel(
            DataInputStream(receiverIn),
            DataOutputStream(PipedOutputStream(senderIn)), token)
        val sender = PairingChannel(
            DataInputStream(senderIn),
            DataOutputStream(PipedOutputStream(receiverIn)), token)
        var receiverOk = false
        val thread = Thread { receiverOk = receiver.handshake(isReceiver = true) }
        thread.start()
        assertTrue(sender.handshake(isReceiver = false))
        thread.join(5_000)
        assertTrue(receiverOk)
        sender.send("halo raya".toByteArray(Charsets.UTF_8))
        assertEquals("halo raya", String(receiver.receive(), Charsets.UTF_8))
        receiver.send("siap".toByteArray(Charsets.UTF_8))
        assertEquals("siap", String(sender.receive(), Charsets.UTF_8))
    }

    @Test fun wrongTokenFailsHandshake() {
        val receiverIn = PipedInputStream(64 * 1024)
        val senderIn = PipedInputStream(64 * 1024)
        val receiver = PairingChannel(
            DataInputStream(receiverIn),
            DataOutputStream(PipedOutputStream(senderIn)), newPairingToken())
        val sender = PairingChannel(
            DataInputStream(senderIn),
            DataOutputStream(PipedOutputStream(receiverIn)), newPairingToken())
        var receiverOk = true
        val thread = Thread {
            receiverOk = runCatching { receiver.handshake(isReceiver = true) }
                .getOrDefault(false)
        }
        thread.start()
        val senderOk = runCatching { sender.handshake(isReceiver = false) }
            .getOrDefault(false)
        thread.join(5_000)
        assertTrue(!receiverOk || !senderOk)
    }
}
