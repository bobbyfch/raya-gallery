package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.ServerSocket
import java.net.Socket
import java.net.InetSocketAddress
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

internal data class PairingFileMeta(val name: String, val size: Long, val mime: String)
internal data class PairingOffer(
    val deviceName: String,
    val files: List<PairingFileMeta>,
    val confirmCode: String,
) {
    val totalBytes: Long get() = files.sumOf { it.size }
}

private const val FRAME_HELLO: Byte = 1
private const val FRAME_ACCEPT: Byte = 2
private const val FRAME_REJECT: Byte = 3
private const val FRAME_CHUNK: Byte = 4
private const val FRAME_FILE_END: Byte = 5
private const val FRAME_DONE: Byte = 6
private const val FRAME_ACK: Byte = 7
private const val CHUNK_BYTES = 192 * 1024
internal const val MAX_PAIRING_FILES = 200
internal const val MAX_PAIRING_FILE_BYTES = 2L * 1024 * 1024 * 1024

private fun frame(type: Byte, body: ByteArray = ByteArray(0)): ByteArray =
    byteArrayOf(type) + body

/**
 * Penerima: dengarkan satu koneksi, buktikan token, minta persetujuan
 * pengguna atas daftar berkas, terima ke album "Raya Masuk".
 * Mengembalikan jumlah berkas diterima.
 */
internal suspend fun receivePairingTransfer(
    session: PairingSession,
    context: Context,
    server: ServerSocket,
    token: ByteArray,
    deviceName: String,
    confirm: suspend (PairingOffer) -> Boolean,
    onProgress: (receivedBytes: Long, totalBytes: Long) -> Unit,
): Int {
    server.soTimeout = 10 * 60_000
    session.own(server.accept()).use { socket ->
        socket.soTimeout = 120_000
        val channel = PairingChannel(
            DataInputStream(socket.getInputStream()),
            DataOutputStream(socket.getOutputStream()), token)
        require(channel.handshake(isReceiver = true)) { "pairing proof failed" }
        val hello = channel.receive()
        require(hello.isNotEmpty() && hello[0] == FRAME_HELLO)
        val json = JSONObject(String(hello, 1, hello.size - 1, Charsets.UTF_8))
        val filesJson = json.getJSONArray("files")
        require(filesJson.length() in 1..MAX_PAIRING_FILES)
        val files = (0 until filesJson.length()).map { i ->
            val o = filesJson.getJSONObject(i)
            val size = o.getLong("size")
            require(size in 1..MAX_PAIRING_FILE_BYTES)
            PairingFileMeta(
                name = pairingLabel(o.getString("name"), 200)
                    .ifBlank { "raya-file" },
                size = size,
                mime = pairingMediaType(o.getString("mime")),
            )
        }
        val offer = PairingOffer(
            pairingLabel(json.optString("name"), 60).ifBlank { deviceName },
            files, pairingConfirmCode(token))
        if (!confirm(offer)) {
            channel.send(frame(FRAME_REJECT))
            return 0
        }
        channel.send(frame(FRAME_ACCEPT))
        var receivedTotal = 0L
        val total = offer.totalBytes
        var accepted = 0
        for (meta in files) {
            currentCoroutineContext().ensureActive()
            val tmp = File.createTempFile("pairing-", ".tmp", context.cacheDir)
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                var received = 0L
                tmp.outputStream().use { out ->
                    while (received < meta.size) {
                        val chunk = channel.receive()
                        val count = chunk.size - 1
                        require(count in 1..CHUNK_BYTES && chunk[0] == FRAME_CHUNK)
                        require(count <= meta.size - received)
                        out.write(chunk, 1, count)
                        digest.update(chunk, 1, count)
                        received += count
                        onProgress(receivedTotal + received, total)
                    }
                }
                val end = channel.receive()
                require(end.isNotEmpty() && end[0] == FRAME_FILE_END)
                val expectedSha = String(end, 1, end.size - 1, Charsets.UTF_8)
                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                require(expectedSha == actualSha) { "sha256 mismatch" }
                insertReceivedMedia(context, tmp, meta)
                accepted++
                receivedTotal += meta.size
            } finally {
                tmp.delete()
            }
        }
        val done = channel.receive()
        require(done.isNotEmpty() && done[0] == FRAME_DONE)
        channel.send(frame(FRAME_ACK,
            JSONObject().put("accepted", accepted).toString().toByteArray(Charsets.UTF_8)))
        return accepted
    }
}

private suspend fun insertReceivedMedia(context: Context, file: File, meta: PairingFileMeta) {
    val job = currentCoroutineContext()
    job.ensureActive()
    val isVideo = meta.mime.startsWith("video/")
    val collection = if (isVideo) {
        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    } else {
        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    }
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, meta.name)
        put(MediaStore.MediaColumns.MIME_TYPE, meta.mime)
        put(MediaStore.MediaColumns.RELATIVE_PATH,
            if (isVideo) "Movies/Raya Masuk" else "Pictures/Raya Masuk")
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val uri = context.contentResolver.insert(collection, values)
        ?: error("MediaStore insert failed")
    try {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                var copied = 0L
                while (true) {
                    job.ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    copied += n
                }
                check(copied == meta.size)
            }
        } ?: error("MediaStore write failed")
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        job.ensureActive()
        check(context.contentResolver.update(uri, values, null, null) == 1)
    } catch (e: Exception) {
        runCatching { context.contentResolver.delete(uri, null, null) }
        throw e
    }
}

/**
 * Pengirim: sambung ke penerima dari QR, buktikan token, kirim berkas
 * terpilih sesudah penerima menyetujui. Mengembalikan jumlah diterima.
 */
internal suspend fun sendPairingTransfer(
    session: PairingSession,
    context: Context,
    payload: PairingPayload,
    deviceName: String,
    items: List<MediaItem>,
    onProgress: (sentBytes: Long, totalBytes: Long) -> Unit,
): Int {
    require(items.isNotEmpty() && items.size <= MAX_PAIRING_FILES)
    require(items.all { it.sizeBytes in 1..MAX_PAIRING_FILE_BYTES })
    require(isPairingAddress(payload.host) && payload.expiresAtMs > System.currentTimeMillis())
    session.own(Socket()).use { socket ->
        socket.connect(InetSocketAddress(payload.host, payload.port), 15_000)
        socket.soTimeout = 120_000
        val channel = PairingChannel(
            DataInputStream(socket.getInputStream()),
            DataOutputStream(socket.getOutputStream()), payload.token)
        require(channel.handshake(isReceiver = false)) { "pairing proof failed" }
        val hello = JSONObject().apply {
            put("name", deviceName.take(60))
            put("files", JSONArray().apply {
                items.forEach { item ->
                    put(JSONObject().apply {
                        put("name", item.name)
                        put("size", item.sizeBytes)
                        put("mime", pairingMediaType(item.mimeType))
                    })
                }
            })
        }
        channel.send(frame(FRAME_HELLO, hello.toString().toByteArray(Charsets.UTF_8)))
        val answer = channel.receive()
        if (answer.isEmpty() || answer[0] == FRAME_REJECT) return 0
        require(answer[0] == FRAME_ACCEPT)
        val total = items.sumOf { it.sizeBytes }
        var sentTotal = 0L
        for (item in items) {
            val digest = MessageDigest.getInstance("SHA-256")
            var sent = 0L
            val input = context.contentResolver.openInputStream(item.uri)
                ?: error("Cannot read ${item.name}")
            input.use { stream ->
                val buffer = ByteArray(CHUNK_BYTES)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = stream.read(buffer)
                    if (read < 0) break
                    require(read.toLong() <= item.sizeBytes - sent)
                    digest.update(buffer, 0, read)
                    val chunk = ByteArray(1 + read)
                    chunk[0] = FRAME_CHUNK
                    buffer.copyInto(chunk, destinationOffset = 1, endIndex = read)
                    channel.send(chunk)
                    sent += read
                    onProgress(sentTotal + sent, total)
                }
            }
            require(sent == item.sizeBytes) { "file changed during send" }
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            channel.send(frame(FRAME_FILE_END, sha.toByteArray(Charsets.UTF_8)))
            sentTotal += sent
        }
        channel.send(frame(FRAME_DONE))
        val ack = channel.receive()
        require(ack.isNotEmpty() && ack[0] == FRAME_ACK)
        return JSONObject(String(ack, 1, ack.size - 1, Charsets.UTF_8)).getInt("accepted")
            .also { require(it == items.size) }
    }
}
