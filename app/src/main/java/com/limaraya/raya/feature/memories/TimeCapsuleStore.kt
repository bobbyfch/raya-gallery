package com.limaraya.raya.feature.memories

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.io.ByteArrayOutputStream
import com.limaraya.raya.data.MediaItem
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

internal const val MAX_CAPSULES = 24
internal const val MAX_CAPSULE_REFS = 24
internal const val MAX_CAPSULE_TITLE = 80
internal const val MAX_CAPSULE_MESSAGE = 500
private const val MAX_CAPSULE_JSON = 300_000

/** Existing MediaStore identity, not a copy of the media or a permanent grant. */
internal data class CapsuleMediaRef(val key: String, val volume: String, val id: Long, val addedSec: Long) {
    fun isValid(): Boolean = key.startsWith("content://media/") && key.length <= 512 &&
        volume.isNotBlank() && volume.length <= 128 && id >= 0 && addedSec > 0
}

internal fun MediaItem.capsuleRef(): CapsuleMediaRef? =
    CapsuleMediaRef(key, volumeName, id, dateAddedSec).takeIf { !trashed && it.isValid() }

internal data class TimeCapsule(
    val id: String,
    val title: String,
    val message: String,
    val openDate: LocalDate,
    val refs: List<CapsuleMediaRef>,
) {
    fun isDue(today: LocalDate): Boolean = !today.isBefore(openDate)
    fun isValid(): Boolean = id.length in 1..80 && title.isNotBlank() &&
        title.length <= MAX_CAPSULE_TITLE && message.length <= MAX_CAPSULE_MESSAGE &&
        openDate.year in 1970..9999 && refs.size in 1..MAX_CAPSULE_REFS &&
        refs.all { it.isValid() } && refs.distinctBy { it.key }.size == refs.size
}

internal fun newTimeCapsule(title: String, message: String, date: LocalDate,
                            refs: List<CapsuleMediaRef>, today: LocalDate): TimeCapsule? {
    if (!date.isAfter(today)) return null
    return TimeCapsule(UUID.randomUUID().toString(), title.trim(), message.trim(), date, refs.toList())
        .takeIf { it.isValid() }
}

internal fun encodeTimeCapsules(capsules: List<TimeCapsule>): String {
    require(capsules.size <= MAX_CAPSULES && capsules.all { it.isValid() })
    require(capsules.distinctBy { it.id }.size == capsules.size)
    return JSONObject().put("version", 1).put("capsules", JSONArray().apply {
        capsules.forEach { capsule ->
            put(JSONObject().put("id", capsule.id).put("title", capsule.title)
                .put("message", capsule.message).put("date", capsule.openDate.toString())
                .put("refs", JSONArray().apply {
                    capsule.refs.forEach { ref ->
                        put(JSONObject().put("key", ref.key).put("volume", ref.volume)
                            .put("id", ref.id).put("added", ref.addedSec))
                    }
                }))
        }
    }).toString().also { require(it.length <= MAX_CAPSULE_JSON) }
}

/** null means unreadable, never silently replace corrupt or unknown-version data. */
internal fun decodeTimeCapsules(encoded: String?): List<TimeCapsule>? {
    if (encoded == null) return emptyList()
    if (encoded.length > MAX_CAPSULE_JSON) return null
    return runCatching {
        val obj = JSONObject(encoded)
        require(obj.getInt("version") == 1)
        val array = obj.getJSONArray("capsules")
        require(array.length() <= MAX_CAPSULES)
        List(array.length()) { i ->
            val entry = array.getJSONObject(i)
            val refs = entry.getJSONArray("refs")
            require(refs.length() in 1..MAX_CAPSULE_REFS)
            TimeCapsule(entry.getString("id"), entry.getString("title"), entry.getString("message"),
                LocalDate.parse(entry.getString("date")), List(refs.length()) { j ->
                    val ref = refs.getJSONObject(j)
                    CapsuleMediaRef(ref.getString("key"), ref.getString("volume"), ref.getLong("id"), ref.getLong("added"))
                })
        }.also { require(it.all(TimeCapsule::isValid) && it.distinctBy(TimeCapsule::id).size == it.size) }
    }.getOrNull()
}

/** Bounded resolver: copies only selected references, O(library) scan on demand. */
internal fun <T> resolveCapsuleMedia(
    refs: List<CapsuleMediaRef>,
    source: List<T>,
    keyOf: (T) -> String,
    identityOf: (T) -> CapsuleMediaRef?,
    checkCancelled: () -> Unit = {},
): List<T> {
    if (refs.isEmpty() || refs.size > MAX_CAPSULE_REFS || refs.any { !it.isValid() }) return emptyList()
    val wanted = refs.associateBy { it.key }
    val found = HashMap<String, T>(wanted.size)
    for (i in source.indices) {
        if (i % 256 == 0) checkCancelled()
        val item = source[i]
        val key = keyOf(item)
        val target = wanted[key] ?: continue
        if (identityOf(item) == target) found[key] = item
        if (found.size == wanted.size) break
    }
    return refs.distinctBy { it.key }.mapNotNull { found[it.key] }
}

/** Local nonportable identities, excluded from Android Auto Backup. Call from IO. */
internal class TimeCapsuleStore(context: Context) {
    private val base = File(context.applicationContext.noBackupFilesDir, "raya_time_capsules_v1.json")
    private val file = AtomicFile(base)

    fun load(): List<TimeCapsule>? = synchronized(lock) { loadLocked() }

    private fun loadLocked(): List<TimeCapsule>? = try {
        file.openRead().use { input ->
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                if (bytes.size() + n > MAX_CAPSULE_JSON * 4) return@use null
                bytes.write(buffer, 0, n)
            }
            decodeTimeCapsules(bytes.toString(Charsets.UTF_8.name()))
        }
    } catch (_: FileNotFoundException) {
        // Initial empty store is different from an unreadable/corrupt file.
        if (base.exists() || File(base.path + ".bak").exists() || File(base.path + ".new").exists()) null
        else emptyList()
    } catch (_: Exception) { null }

    fun add(capsule: TimeCapsule, today: LocalDate): List<TimeCapsule>? = synchronized(lock) {
        val current = loadLocked() ?: return@synchronized null
        if (!capsule.openDate.isAfter(today) || !capsule.isValid() || current.size >= MAX_CAPSULES ||
            current.any { it.id == capsule.id }) return@synchronized null
        saveLocked((current + capsule).sortedWith(compareBy(TimeCapsule::openDate, TimeCapsule::id)))
    }

    /** Never touches a referenced file, MediaStore, Vault or trash. */
    fun remove(id: String): List<TimeCapsule>? = synchronized(lock) {
        val current = loadLocked() ?: return@synchronized null
        saveLocked(current.filterNot { it.id == id })
    }

    private fun saveLocked(value: List<TimeCapsule>): List<TimeCapsule>? = runCatching {
        val encoded = encodeTimeCapsules(value)
        if (decodeTimeCapsules(encoded) != value) return@runCatching null
        val stream = file.startWrite()
        try {
            stream.write(encoded.toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
            // AtomicFile finishWrite may log I/O failure instead of throwing;
            // read back the committed state before telling the UI it saved.
            if (loadLocked() == value) value else null
        } catch (error: Exception) {
            file.failWrite(stream)
            null
        }
    }.getOrNull()

    private companion object { val lock = Any() }
}
