package com.limaraya.raya.data

import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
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

    @Test fun handshakeAndEncryptedFramesOverLoopbackSocket() {
        val token = newPairingToken()
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        var receiverOk = false
        var received = ""
        val thread = Thread {
            server.accept().use { socket ->
                val receiver = PairingChannel(
                    DataInputStream(socket.getInputStream()),
                    DataOutputStream(socket.getOutputStream()), token)
                receiverOk = receiver.handshake(isReceiver = true)
                received = String(receiver.receive(), Charsets.UTF_8)
                receiver.send("siap".toByteArray(Charsets.UTF_8))
            }
        }
        thread.start()
        Socket(InetAddress.getLoopbackAddress(), server.localPort).use { socket ->
            val sender = PairingChannel(
                DataInputStream(socket.getInputStream()),
                DataOutputStream(socket.getOutputStream()), token)
            assertTrue(sender.handshake(isReceiver = false))
            sender.send("halo raya".toByteArray(Charsets.UTF_8))
            assertEquals("siap", String(sender.receive(), Charsets.UTF_8))
        }
        thread.join(5_000)
        server.close()
        assertTrue(receiverOk)
        assertEquals("halo raya", received)
    }

    @Test fun wrongTokenFailsHandshake() {
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        var receiverOk = true
        val thread = Thread {
            runCatching {
                server.accept().use { socket ->
                    val receiver = PairingChannel(
                        DataInputStream(socket.getInputStream()),
                        DataOutputStream(socket.getOutputStream()), newPairingToken())
                    receiverOk = receiver.handshake(isReceiver = true)
                }
            }
        }
        thread.start()
        val senderOk = runCatching {
            Socket(InetAddress.getLoopbackAddress(), server.localPort).use { socket ->
                val sender = PairingChannel(
                    DataInputStream(socket.getInputStream()),
                    DataOutputStream(socket.getOutputStream()), newPairingToken())
                sender.handshake(isReceiver = false)
            }
        }.getOrDefault(false)
        thread.join(5_000)
        server.close()
        assertTrue(!receiverOk || !senderOk)
    }
}
