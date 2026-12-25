package com.limaraya.raya.data

import java.util.Base64
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONArray
import org.json.JSONObject

/**
 * Cadangan terenkripsi kata sandi pengguna (.rayabak).
 *
 * Format: magic "RAYABKP1" + panjang header (4 byte BE) + header JSON
 * {kdf, iterasi, salt, iv} + ciphertext AES-256-GCM dengan header sebagai
 * AAD. Kunci dari PBKDF2-HMAC-SHA256 600.000 iterasi (acuan OWASP bila
 * Argon2 tidak tersedia di platform; nol dependensi tambahan). Isi:
 * cadangan koleksi (referensi+hash, tanpa berkas foto), album pintar,
 * nama profil, dan — hanya bila pengguna memilih — nama/centroid orang.
 * Tidak ada cloud; berkas dipilih pengguna sendiri.
 */
internal const val BACKUP_PBKDF2_ITERATIONS = 600_000
private const val BACKUP_MAGIC = "RAYABKP1"
internal const val MAX_ENCRYPTED_BACKUP_BYTES = 16 * 1024 * 1024

internal data class BackupPayload(
    val createdAtMs: Long,
    val profileName: String,
    val collectionsBackupJson: String,
    val smartAlbums: List<SmartAlbum>,
    val peopleMeta: Map<String, PersonMeta>,
)

private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
    val spec = PBEKeySpec(password, salt, iterations, 256)
    try {
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    } finally {
        spec.clearPassword()
    }
}

internal fun encryptBackup(payload: BackupPayload, password: CharArray): ByteArray {
    val random = SecureRandom()
    val salt = ByteArray(16).also(random::nextBytes)
    val iv = ByteArray(12).also(random::nextBytes)
    val header = JSONObject().apply {
        put("format", "raya-encrypted-backup")
        put("version", 1)
        put("kdf", "PBKDF2WithHmacSHA256")
        put("iterations", BACKUP_PBKDF2_ITERATIONS)
        put("salt", Base64.getEncoder().encodeToString(salt))
        put("iv", Base64.getEncoder().encodeToString(iv))
    }.toString().toByteArray(Charsets.UTF_8)
    val plain = encodePayload(payload).toByteArray(Charsets.UTF_8)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt, BACKUP_PBKDF2_ITERATIONS),
        GCMParameterSpec(128, iv))
    cipher.updateAAD(header)
    val body = cipher.doFinal(plain)
    val out = ByteBuffer.allocate(BACKUP_MAGIC.length + 4 + header.size + body.size)
    out.put(BACKUP_MAGIC.toByteArray(Charsets.US_ASCII))
    out.putInt(header.size)
    out.put(header)
    out.put(body)
    return out.array()
}

/** Null bila berkas bukan cadangan Raya, rusak, atau kata sandi salah. */
internal fun decryptBackup(bytes: ByteArray, password: CharArray): BackupPayload? {
    if (bytes.size > MAX_ENCRYPTED_BACKUP_BYTES || bytes.size < BACKUP_MAGIC.length + 4) return null
    return runCatching {
        val buffer = ByteBuffer.wrap(bytes)
        val magic = ByteArray(BACKUP_MAGIC.length).also(buffer::get)
        require(String(magic, Charsets.US_ASCII) == BACKUP_MAGIC)
        val headerSize = buffer.int
        require(headerSize in 1..4096 && buffer.remaining() > headerSize)
        val header = ByteArray(headerSize).also(buffer::get)
        val json = JSONObject(String(header, Charsets.UTF_8))
        require(json.optString("format") == "raya-encrypted-backup" && json.optInt("version") == 1)
        require(json.optString("kdf") == "PBKDF2WithHmacSHA256")
        val iterations = json.optInt("iterations")
        require(iterations in 100_000..2_000_000)
        val salt = Base64.getDecoder().decode(json.getString("salt"))
        val iv = Base64.getDecoder().decode(json.getString("iv"))
        require(salt.size in 8..64 && iv.size == 12)
        val body = ByteArray(buffer.remaining()).also(buffer::get)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt, iterations),
            GCMParameterSpec(128, iv))
        cipher.updateAAD(header)
        decodePayload(String(cipher.doFinal(body), Charsets.UTF_8))
    }.getOrNull()
}

private fun encodePayload(payload: BackupPayload): String = JSONObject().apply {
    put("version", 1)
    put("createdAtMs", payload.createdAtMs)
    put("profileName", payload.profileName)
    put("collectionsBackup", payload.collectionsBackupJson)
    put("smartAlbums", JSONArray().apply {
        payload.smartAlbums.forEach { album ->
            put(JSONObject().apply {
                put("id", album.id); put("name", album.name)
                put("query", album.query); put("pinned", album.pinned)
            })
        }
    })
    put("peopleMeta", JSONObject().apply {
        payload.peopleMeta.forEach { (id, meta) ->
            put(id, JSONObject().apply {
                put("name", meta.name); put("hidden", meta.hidden)
                meta.mergedInto?.let { put("mergedInto", it) }
                if (meta.centroid.isNotEmpty()) {
                    val buf = ByteBuffer.allocate(meta.centroid.size * 4)
                    meta.centroid.forEach { buf.putFloat(it) }
                    put("centroid", Base64.getEncoder().encodeToString(buf.array()))
                }
            })
        }
    })
}.toString()

private fun decodePayload(text: String): BackupPayload {
    val root = JSONObject(text)
    require(root.optInt("version") == 1)
    val smart = root.optJSONArray("smartAlbums")?.let { arr ->
        require(arr.length() <= 512)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SmartAlbum(
                id = o.getString("id").take(128),
                name = o.getString("name").take(200),
                query = o.getString("query").take(4000),
                pinned = o.optBoolean("pinned"),
            )
        }
    } ?: emptyList()
    val people = mutableMapOf<String, PersonMeta>()
    root.optJSONObject("peopleMeta")?.let { obj ->
        require(obj.length() <= 2048)
        obj.keys().forEach { id ->
            val o = obj.getJSONObject(id)
            people[id.take(128)] = PersonMeta(
                name = o.optString("name").take(200),
                hidden = o.optBoolean("hidden"),
                mergedInto = o.optString("mergedInto").ifEmpty { null },
                centroid = o.optString("centroid").takeIf { it.isNotEmpty() }?.let { encoded ->
                    val bytes = Base64.getDecoder().decode(encoded)
                    require(bytes.size % 4 == 0 && bytes.size <= 4096)
                    val buf = ByteBuffer.wrap(bytes)
                    FloatArray(bytes.size / 4) { buf.getFloat(it * 4) }
                } ?: FloatArray(0),
            )
        }
    }
    return BackupPayload(
        createdAtMs = root.optLong("createdAtMs"),
        profileName = root.optString("profileName").take(60),
        collectionsBackupJson = root.optString("collectionsBackup"),
        smartAlbums = smart,
        peopleMeta = people,
    )
}
