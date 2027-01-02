package com.limaraya.raya.data

import org.json.JSONException
import org.json.JSONObject

/**
 * Sampul pilihan hanya untuk album folder dan koleksi manual.
 * Album pintar dan Sumber AI dinamis: isinya berubah mengikuti aturan/
 * metadata, jadi sampulnya selalu otomatis mewakili isi saat itu dan
 * tidak pernah ditawari aksi pilih sampul. Album tertaut adalah folder
 * nyata, jadi memakai skema album folder yang sama persis (kunci
 * volume+path), sehingga kartu tertaut, hero folder tertaut, kartu
 * album, dan hero album menampilkan sampul yang sama.
 *
 * Pilihan menyimpan id + uri + revision. Revision memuat dateAdded
 * (jangkar identitas: mengedit foto tidak mereset sampul, tetapi id
 * MediaStore yang dipakai ulang foto lain terdeteksi) plus
 * generationModified/dateModified saat dipilih sebagai provenance.
 * refKey adalah kunci referensi koleksi (volume+uri) dan folder adalah
 * folder asal saat dipilih, supaya keanggotaan bisa divalidasi ulang
 * walau fotonya sedang tidak tampil.
 *
 * Pilihan lama (sebelum skema ini) hanya punya refKey: mediaId -1,
 * uri/revision kosong. Ia tetap divalidasi lewat keanggotaan sampai
 * pengguna memilih sampul baru yang meng-upgrade-nya.
 */
internal data class CoverChoice(
    val mediaId: Long,
    val uri: String,
    val revision: String,
    val refKey: String,
    val folder: CollectionFolderKey? = null,
) {
    val isLegacy: Boolean get() = mediaId < 0L

    /** dateAdded dari revision; 0 bila tidak diketahui. */
    val addedSec: Long
        get() = revision.split(';').firstNotNullOfOrNull { part ->
            part.removePrefix("a=").takeIf { part.startsWith("a=") }?.toLongOrNull()
        } ?: 0L

    fun valid(): Boolean {
        if (refKey.isBlank() || refKey.length > 512 || refKey.any(Char::isISOControl)) return false
        if (folder != null && collectionFolderKey(folder.volume, folder.relativePath) != folder) return false
        if (isLegacy) return uri.isEmpty() && revision.isEmpty() && legacyRefKeySafe(refKey)
        return uri.startsWith("content://media/") && uri.length <= 512 &&
            uri.none(Char::isISOControl) && addedSec > 0L &&
            revision.length <= 96 && revision.none(Char::isISOControl)
    }

    /** Uri efektif; pilihan lama menyimpannya sebagai ekor refKey. */
    fun effectiveUri(): String = uri.ifEmpty {
        val separator = refKey.indexOf(':')
        val volumeLength = refKey.substring(0, separator.coerceAtLeast(0)).toIntOrNull()
        if (separator < 0 || volumeLength == null || volumeLength < 0 ||
            volumeLength > refKey.length - separator - 1) ""
        else refKey.substring(separator + 1 + volumeLength).takeIf {
            it.startsWith("content://")
        }.orEmpty()
    }

    fun matches(identity: CoverIdentity): Boolean =
        if (isLegacy) refKey == identity.refKey
        else mediaId == identity.mediaId && uri == identity.uri &&
            addedSec > 0L && addedSec == identity.dateAddedSec

    companion object {
        fun legacy(refKey: String, folder: CollectionFolderKey? = null): CoverChoice =
            CoverChoice(-1L, "", "", refKey, folder)
    }
}

/** Identitas satu baris media untuk validasi sampul tanpa MediaItem. */
internal data class CoverIdentity(
    val mediaId: Long,
    val uri: String,
    val dateAddedSec: Long,
    val refKey: String,
    val folder: CollectionFolderKey?,
    val trashed: Boolean = false,
    val archived: Boolean = false,
)

internal fun MediaItem.coverIdentity(archived: Boolean = false): CoverIdentity = CoverIdentity(
    mediaId = id,
    uri = key,
    dateAddedSec = dateAddedSec,
    refKey = collectionMediaRef(this).key,
    folder = collectionFolderKey(this),
    trashed = trashed,
    archived = archived,
)

/** Pilihan dari item nyata; identitas tak lengkap jatuh ke pilihan lama. */
internal fun MediaItem.coverChoice(): CoverChoice? {
    if (trashed) return null
    val identity = coverIdentity()
    return if (id >= 0L && dateAddedSec > 0L && key.startsWith("content://media/")) {
        CoverChoice(
            mediaId = id,
            uri = key,
            revision = "a=$dateAddedSec;g=$generationModified;m=$dateModifiedSec",
            refKey = identity.refKey,
            folder = identity.folder,
        )
    } else {
        CoverChoice.legacy(identity.refKey, identity.folder)
    }
}

/**
 * Sampul yang dirender: pilihan hanya bila masih anggota, tidak di
 * sampah, dan tidak diarsipkan. Selain itu sampul bawaan otomatis:
 * anggota tampil pertama (arsip/sampah dilewati), atau anggota pertama
 * bila semuanya arsip agar album yang memang hanya berisi arsip tetap
 * punya sampul seperti sebelumnya.
 */
internal fun <T> resolveCover(
    choice: CoverChoice?,
    members: List<T>,
    identityOf: (T) -> CoverIdentity,
): T? {
    if (choice != null && choice.valid()) {
        members.firstOrNull { member ->
            val identity = identityOf(member)
            !identity.trashed && !identity.archived && choice.matches(identity)
        }?.let { return it }
    }
    return members.firstOrNull { member ->
        val identity = identityOf(member)
        !identity.trashed && !identity.archived
    } ?: members.firstOrNull()
}

internal fun resolveMediaCover(
    choice: CoverChoice?,
    members: List<MediaItem>,
    archivedKeys: Set<String> = emptySet(),
): MediaItem? = resolveCover(choice, members) { it.coverIdentity(it.key in archivedKeys) }

/**
 * Reset tersimpan hanya atas bukti definitif. Foto yang sekadar absen
 * (terhapus permanen, masuk brankas, SD belum terpasang, izin terbatas)
 * tidak bisa dibedakan satu sama lain: render sudah jatuh ke sampul
 * bawaan, dan revision mencegah foto lain yang memakai ulang id ikut
 * jadi sampul bila pilihan lama muncul lagi. Bukti definitif:
 * diarsipkan, ada di Sampah, id/uri dipakai ulang foto lain, atau foto
 * masih ada tetapi sudah bukan anggota (pindah folder, dikeluarkan,
 * tautan dilepas).
 */
internal fun coverShouldReset(
    choice: CoverChoice,
    present: CoverIdentity?,
    memberNow: Boolean?,
    archivedKeys: Set<String>,
    inTrash: Boolean = false,
): Boolean {
    if (!choice.valid()) return true
    if (choice.effectiveUri() in archivedKeys) return true
    if (inTrash) return true
    if (present == null) return false
    if (present.trashed || present.archived) return true
    if (!choice.matches(present)) return true
    return memberNow == false
}

/** Kunci pemilik sampul folder: volume+path, sama seperti tautan koleksi. */
internal fun folderCoverOwner(folder: CollectionFolderKey): String =
    "f:${folder.volume.length}:${folder.volume}${folder.relativePath}"

/** Cadangan untuk album tanpa path folder yang bisa dikunci. */
internal fun bucketCoverOwner(bucketId: Long): String = "b:$bucketId"

internal fun albumCoverOwners(album: Album): List<String> =
    (album.items.mapNotNull { collectionFolderKey(it) }.distinct()
        .map(::folderCoverOwner).sorted() + bucketCoverOwner(album.bucketId)).distinct()

/** Kartu album dan hero album memakai resolusi ini, jadi selalu sama. */
internal fun resolveAlbumCover(
    album: Album,
    covers: Map<String, CoverChoice>,
    archivedKeys: Set<String> = emptySet(),
): MediaItem? {
    for (owner in albumCoverOwners(album)) {
        val choice = covers[owner] ?: continue
        val chosen = album.items.firstOrNull { item ->
            item.key !in archivedKeys && !item.trashed &&
                choice.matches(item.coverIdentity())
        }
        if (chosen != null) return chosen
    }
    return resolveMediaCover(null, album.items, archivedKeys)
}

internal fun resolveFolderCover(
    folder: CollectionFolderKey,
    members: List<MediaItem>,
    covers: Map<String, CoverChoice>,
    archivedKeys: Set<String> = emptySet(),
): MediaItem? = resolveMediaCover(covers[folderCoverOwner(folder)], members, archivedKeys)

/**
 * Pasang/hapus sampul folder. Pilihan ditolak (peta utuh) bila fotonya
 * bukan anggota folder itu, di sampah, atau diarsipkan saat dipilih.
 */
internal fun setFolderCover(
    covers: Map<String, CoverChoice>,
    owner: String,
    choice: CoverChoice?,
    members: List<CoverIdentity>,
): Map<String, CoverChoice> {
    if (choice == null) return covers - owner
    if (!choice.valid()) return covers
    val member = members.firstOrNull { choice.matches(it) } ?: return covers
    if (member.trashed || member.archived) return covers
    val memberFolder = member.folder
    if (memberFolder != null && owner != folderCoverOwner(memberFolder) &&
        !owner.startsWith("b:")
    ) return covers
    if (covers.size >= MAX_ALBUM_COVERS && owner !in covers) return covers
    return covers + (owner to choice)
}

internal const val MAX_ALBUM_COVERS = 2048

/**
 * Current legacy refKey is "<volumeLength>:<volume><content-uri>", but
 * older backups carry opaque keys, so valid() stays permissive about
 * shape. The one structurally dangerous form is a negative length
 * prefix ("-5:x"): it once passed valid() and crashed effectiveUri()
 * with a negative substring index on every surface that opened the
 * album. Reject that at decode; effectiveUri() guards it again.
 */
internal fun legacyRefKeySafe(refKey: String): Boolean {
    val separator = refKey.indexOf(':')
    if (separator <= 0) return true
    val volumeLength = refKey.substring(0, separator).toIntOrNull() ?: return true
    return volumeLength >= 0
}

private fun validCoverOwner(owner: String): Boolean {
    if (owner.length > 1152 || owner.any(Char::isISOControl)) return false
    if (owner.startsWith("b:")) return owner.removePrefix("b:").toLongOrNull() != null
    if (!owner.startsWith("f:")) return false
    val rest = owner.removePrefix("f:")
    val separator = rest.indexOf(':')
    val volumeLength = rest.substring(0, separator.coerceAtLeast(0)).toIntOrNull() ?: return false
    if (separator < 0 || volumeLength <= 0 ||
        volumeLength > rest.length - separator - 1) return false
    val volume = rest.substring(separator + 1, separator + 1 + volumeLength)
    val path = rest.substring(separator + 1 + volumeLength)
    return collectionFolderKey(volume, path) != null
}

internal fun CoverChoice.toJson(): JSONObject = JSONObject().apply {
    put("id", mediaId)
    put("uri", uri)
    put("revision", revision)
    put("ref", refKey)
    folder?.let { put("folder", JSONObject().put("volume", it.volume).put("path", it.relativePath)) }
}

internal fun coverChoiceFromJson(obj: JSONObject): CoverChoice? = try {
    if (obj.has("folder") && obj.optJSONObject("folder") == null) return null
    val folder = obj.optJSONObject("folder")?.let {
        collectionFolderKey(it.getString("volume"), it.getString("path")) ?: return null
    }
    CoverChoice(
        mediaId = obj.getLong("id"),
        uri = obj.getString("uri"),
        revision = obj.getString("revision"),
        refKey = obj.getString("ref"),
        folder = folder,
    ).takeIf(CoverChoice::valid)
} catch (_: JSONException) {
    null
}

internal fun encodeAlbumCovers(covers: Map<String, CoverChoice>): String =
    JSONObject().apply {
        put("version", 1)
        put("covers", JSONObject().apply {
            covers.forEach { (owner, choice) -> put(owner, choice.toJson()) }
        })
    }.toString()

/** Null berarti rusak struktural; pemanggil tidak boleh menimpanya. */
internal fun decodeAlbumCovers(raw: String?): Map<String, CoverChoice>? {
    if (raw == null) return emptyMap()
    return try {
        val json = JSONObject(raw)
        if (json.getInt("version") != 1) return null
        val rows = json.getJSONObject("covers")
        if (rows.length() > MAX_ALBUM_COVERS) return null
        buildMap {
            rows.keys().forEach { owner ->
                if (!validCoverOwner(owner)) return null
                val choice = coverChoiceFromJson(rows.getJSONObject(owner)) ?: return null
                put(owner, choice)
            }
        }
    } catch (_: JSONException) {
        null
    }
}

/**
 * Pemilik sampul folder yang terbukti harus direset terhadap snapshot
 * perpustakaan saat ini. Absen saja tidak cukup (lihat coverShouldReset).
 */
internal fun folderCoverResets(
    covers: Map<String, CoverChoice>,
    present: List<CoverIdentity>,
    trashed: List<CoverIdentity>,
    archivedKeys: Set<String>,
): Set<String> {
    if (covers.isEmpty()) return emptySet()
    val byUri = present.associateBy(CoverIdentity::uri)
    val byId = present.filter { it.mediaId >= 0L }.associateBy(CoverIdentity::mediaId)
    val trashByUri = trashed.associateBy(CoverIdentity::uri)
    val trashById = trashed.filter { it.mediaId >= 0L }.associateBy(CoverIdentity::mediaId)
    return covers.entries.mapNotNull { (owner, choice) ->
        val uri = choice.effectiveUri()
        val candidate = byUri[uri] ?: if (choice.isLegacy) null else byId[choice.mediaId]
        val inTrash = (trashByUri[uri] ?: if (choice.isLegacy) null else trashById[choice.mediaId])
            ?.let(choice::matches) == true
        // Pemilik bucket tidak bisa dinilai dari folder saja.
        val memberNow = if (owner.startsWith("b:")) null
            else candidate?.folder?.let { owner == folderCoverOwner(it) }
        owner.takeIf { coverShouldReset(choice, candidate, memberNow, archivedKeys, inTrash) }
    }.toSet()
}

/**
 * Validasi ulang sampul folder dari cadangan: hanya yang fotonya ada,
 * identitasnya persis, masih di folder pemiliknya, dan tidak
 * arsip/sampah yang dibawa. Sisanya kembali sampul bawaan.
 */
internal fun validatedRestoredFolderCovers(
    incoming: Map<String, CoverChoice>,
    present: List<CoverIdentity>,
): Map<String, CoverChoice> {
    val byUri = present.associateBy(CoverIdentity::uri)
    return incoming.filter { (owner, choice) ->
        val identity = byUri[choice.effectiveUri()] ?: return@filter false
        !identity.trashed && !identity.archived && choice.matches(identity) &&
            identity.folder?.let { owner == folderCoverOwner(it) } == true
    }
}
