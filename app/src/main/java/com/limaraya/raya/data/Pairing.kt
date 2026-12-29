package com.limaraya.raya.data

import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

/**
 * Pairing dua HP Raya lewat QR + jaringan lokal, tanpa akun/cloud.
 *
 * QR berisi alamat LAN penerima, port, token acak 256-bit sekali pakai
 * (umur 10 menit), dan nama perangkat. Token tidak pernah dikirim lewat
 * jaringan: kedua sisi membuktikan kepemilikannya dengan HMAC atas nonce,
 * lalu semua frame dienkripsi AES-256-GCM dengan kunci turunan token.
 * Kode konfirmasi 6 digit dari sidik jari token ditampilkan di kedua HP.
 * Vault/album tersembunyi tidak pernah ikut: pengirim memilih foto dari
 * library yang terlihat, penerima menyetujui daftar berkas dulu.
 */
internal data class PairingPayload(
    val host: String,
    val port: Int,
    val token: ByteArray,
    val deviceName: String,
    val expiresAtMs: Long,
) {
    val confirmCode: String get() = pairingConfirmCode(token)
}

internal fun newPairingToken(): ByteArray = ByteArray(32).also(SecureRandom()::nextBytes)

internal fun pairingConfirmCode(token: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(token)
    val value = ((digest[0].toInt() and 0xFF) shl 16) or
        ((digest[1].toInt() and 0xFF) shl 8) or (digest[2].toInt() and 0xFF)
    return "%06d".format(value % 1_000_000)
}

internal fun encodePairingPayload(payload: PairingPayload): String {
    val json = JSONObject().apply {
        put("v", 1)
        put("host", payload.host)
        put("port", payload.port)
        put("token", Base64.getUrlEncoder().withoutPadding().encodeToString(payload.token))
        put("name", payload.deviceName.take(60))
        put("exp", payload.expiresAtMs)
    }.toString()
    return "raya-pair:" + Base64.getUrlEncoder().withoutPadding()
        .encodeToString(json.toByteArray(Charsets.UTF_8))
}

internal fun decodePairingPayload(text: String, nowMs: Long): PairingPayload? {
    if (text.length > 4096 || !text.startsWith("raya-pair:")) return null
    return runCatching {
        val json = JSONObject(String(
            Base64.getUrlDecoder().decode(text.removePrefix("raya-pair:")), Charsets.UTF_8))
        require(json.optInt("v") == 1)
        val host = json.getString("host")
        require(isPairingAddress(host))
        val port = json.getInt("port")
        require(port in 1024..65535)
        val token = Base64.getUrlDecoder().decode(json.getString("token"))
        require(token.size == 32)
        val expires = json.getLong("exp")
        require(expires > nowMs && expires - nowMs <= 15 * 60_000L)
        PairingPayload(host, port, token, pairingLabel(json.optString("name"), 60).ifBlank { "Raya" }, expires)
    }.getOrNull()
}

/** Alamat IPv4 LAN pertama (Wi-Fi/hotspot), null bila tidak ada jaringan lokal. */
internal fun localLanAddress(): String? = runCatching {
    NetworkInterface.getNetworkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.toList() }
        .filterIsInstance<Inet4Address>()
        .firstOrNull { it.isSiteLocalAddress }
        ?.hostAddress
}.getOrNull()

private fun pairingKey(token: ByteArray): SecretKeySpec {
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update("raya-pairing-v1".toByteArray(Charsets.UTF_8))
    return SecretKeySpec(digest.digest(token), "AES")
}

private fun hmac(token: ByteArray, data: ByteArray): ByteArray =
    Mac.getInstance("HmacSHA256").apply {
        init(SecretKeySpec(token, "HmacSHA256"))
    }.doFinal(data)

/** Saluran frame terenkripsi di atas socket lokal. */
internal class PairingChannel(
    private val input: DataInputStream,
    private val output: DataOutputStream,
    private val token: ByteArray,
) {
    private var sendCounter = 0L
    private var receiveCounter = 0L

    /** Bukti kepemilikan token dua arah; token tidak pernah melintasi jaringan. */
    fun handshake(isReceiver: Boolean): Boolean {
        val random = SecureRandom()
        return if (isReceiver) {
            val nonce = ByteArray(16).also(random::nextBytes)
            output.write(nonce); output.flush()
            val proof = ByteArray(32).also(input::readFully)
            if (!MessageDigest.isEqual(proof, hmac(token, nonce))) return false
            output.write(hmac(token, nonce.reversedArray())); output.flush()
            true
        } else {
            val nonce = ByteArray(16).also(input::readFully)
            output.write(hmac(token, nonce)); output.flush()
            val proof = ByteArray(32).also(input::readFully)
            MessageDigest.isEqual(proof, hmac(token, nonce.reversedArray()))
        }
    }

    fun send(plain: ByteArray) {
        require(plain.size <= MAX_FRAME_BYTES)
        val iv = ByteArray(12).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, pairingKey(token), GCMParameterSpec(128, iv))
        cipher.updateAAD(longBytes(sendCounter++))
        val body = cipher.doFinal(plain)
        output.writeInt(iv.size + body.size)
        output.write(iv)
        output.write(body)
        output.flush()
    }

    fun receive(): ByteArray {
        val length = input.readInt()
        require(length in 13..MAX_FRAME_BYTES + 64) { "frame too large" }
        val frame = ByteArray(length).also(input::readFully)
        val iv = frame.copyOfRange(0, 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, pairingKey(token), GCMParameterSpec(128, iv))
        cipher.updateAAD(longBytes(receiveCounter++))
        return cipher.doFinal(frame.copyOfRange(12, frame.size))
    }

    private fun longBytes(value: Long): ByteArray =
        java.nio.ByteBuffer.allocate(8).putLong(value).array()

    companion object { const val MAX_FRAME_BYTES = 256 * 1024 }
}
