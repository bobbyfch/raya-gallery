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
    @Test fun remoteLabelsAndTypesStayInsideTheMediaOffer() {
        assertEquals("A_B_C_.jpg", pairingLabel("A/B\nC\u202E.jpg", 200))
        assertEquals("é", pairingLabel("é🌿", 2))
        assertEquals("", pairingLabel(" .. ", 60))
        assertEquals("image/x-adobe-dng", pairingMediaType("IMAGE/X-ADOBE-DNG"))
        assertEquals("video/mp4", pairingMediaType("video/mp4"))
        for (bad in listOf("application/octet-stream", "image/", "image/*", "video/../a", "image/jpeg\n")) {
            assertTrue(runCatching { pairingMediaType(bad) }.isFailure)
        }
    }

    @Test fun onlyCanonicalPrivateIpv4AddressesAreAccepted() {
        val payload = PairingPayload("10.0.0.2", 43210, newPairingToken(), "Raya", 90_000L)
        for (host in listOf("10.0.0.2", "172.16.0.1", "172.31.254.1", "192.168.43.2")) {
            assertEquals(host, decodePairingPayload(encodePairingPayload(payload.copy(host = host)), 0)?.host)
        }
        for (host in listOf("192.168.1.256", "10.01.0.1", "127.0.0.1", "172.32.0.1", "172.15.0.1",
            "8.8.8.8", "192.0.2.1", "10.0.1", "localhost", "0.0.0.0")) {
            assertNull(host, decodePairingPayload(encodePairingPayload(payload.copy(host = host)), 0))
        }
    }

    @Test fun stopClosesListeningAndConnectedSocketsAndRejectsLateRegistration() {
        val session = PairingSession()
        val listener = session.own(ServerSocket(0, 1, InetAddress.getLoopbackAddress()))
        Socket(InetAddress.getLoopbackAddress(), listener.localPort).use {
            val connected = session.own(listener.accept())
            session.close()
            session.close()
            assertTrue(connected.isClosed)
            assertTrue(listener.isClosed)
            val late = Socket()
            assertTrue(runCatching { session.own(late) }.exceptionOrNull() is java.util.concurrent.CancellationException)
            assertTrue(late.isClosed)
        }
    }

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
