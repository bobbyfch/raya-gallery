package com.limaraya.raya.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal fun MediaItem.manualStackIdentity(): StackPhotoIdentity? =
    if (id < 0L || isVideo || isAnimated || trashed) null
    else StackPhotoIdentity(key, volumeName, dateAddedSec).takeIf { it.valid() }

/** Small, bounded, local data. A compare-and-set write prevents stale selection
 * or another mounted Timeline from silently overwriting a recent group.
 * No file is renamed, copied, uploaded or removed by this store. */
internal class ManualPhotoStackStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("raya_manual_photo_stacks", Context.MODE_PRIVATE)

    suspend fun read(): ManualPhotoStackState? = withContext(Dispatchers.IO) {
        synchronized(lock) { readLocked() }
    }

    suspend fun replace(expected: ManualPhotoStackState, next: ManualPhotoStackState): Boolean =
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                if (!next.valid() || readLocked() != expected) return@synchronized false
                runCatching {
                    val encoded = encode(next)
                    encoded.length <= MAX_ENCODED && prefs.edit().putString(KEY, encoded).commit()
                }.getOrDefault(false)
            }
        }

    private fun readLocked(): ManualPhotoStackState? = try {
        val raw = prefs.getString(KEY, null)
        when {
            raw == null -> ManualPhotoStackState()
            raw.length > MAX_ENCODED -> null
            else -> decode(raw).takeIf { it.valid() }
        }
    } catch (_: Exception) { null }

    private companion object {
        val lock = Any()
        const val KEY = "state_v1"
        const val MAX_ENCODED = 2_000_000

        fun identityJson(identity: StackPhotoIdentity) = JSONObject()
            .put("key", identity.key).put("volume", identity.volume).put("added", identity.dateAddedSec)
        fun identity(json: JSONObject) = StackPhotoIdentity(json.getString("key"), json.getString("volume"), json.getLong("added"))
        fun identities(array: JSONArray, max: Int): List<StackPhotoIdentity> {
            require(array.length() <= max)
            return List(array.length()) { identity(array.getJSONObject(it)) }
        }
        fun identityArray(values: Iterable<StackPhotoIdentity>) = JSONArray().also { array ->
            values.forEach { array.put(identityJson(it)) }
        }
        fun encode(state: ManualPhotoStackState): String = JSONObject().apply {
            put("schema", 1)
            put("stacks", JSONArray().also { array ->
                state.stacks.forEach { stack ->
                    array.put(JSONObject().put("id", stack.id)
                        .put("members", identityArray(stack.members)).put("cover", identityJson(stack.cover)))
                }
            })
            put("suppressed", identityArray(state.suppressed))
        }.toString()
        fun decode(raw: String): ManualPhotoStackState {
            val json = JSONObject(raw)
            require(json.getInt("schema") == 1)
            val stacks = json.getJSONArray("stacks")
            require(stacks.length() <= MAX_MANUAL_STACKS)
            return ManualPhotoStackState(
                stacks = List(stacks.length()) { index ->
                    val stack = stacks.getJSONObject(index)
                    ManualPhotoStack(stack.getString("id"), identities(stack.getJSONArray("members"), MAX_STACK_MEMBERS),
                        identity(stack.getJSONObject("cover")))
                },
                suppressed = identities(json.getJSONArray("suppressed"), MAX_STACK_SUPPRESSIONS).toSet(),
            )
        }
    }
}
