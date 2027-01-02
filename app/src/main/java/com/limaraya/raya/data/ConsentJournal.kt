package com.limaraya.raya.data

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject

/**
 * Process-death journal for broker consent operations (wave 4). Written
 * before a consent launches, cleared when the consumer finishes below
 * auth. If the process dies mid-consent, the next start below auth
 * reconciles from MediaStore truth (trashed / restored / gone / name /
 * path / date) and reports an explicit partial receipt; consent is never
 * replayed automatically.
 *
 * The payload holds media URIs, so it is AES-GCM encrypted with an
 * AndroidKeyStore key in noBackup storage, like the Vault delete journal.
 * One slot: the broker allows one pending consent globally, and a new
 * operation overwrites a journal whose receipt was already deposited.
 */
internal enum class ConsentCheckKind { Trashed, Restored, Gone, Name, Path, Date }

internal data class ConsentCheck(val uri: String, val kind: ConsentCheckKind, val expected: String = "")

internal data class ConsentJournalEntry(
    val owner: String,
    val doneBefore: Int,
    val total: Int,
    val checks: List<ConsentCheck>,
)

internal data class ConsentReconcileResult(
    val entry: ConsentJournalEntry,
    val matched: Int,
    val unmatched: Int,
    val unknown: Int,
) {
    val notAttempted: Int
        get() = (entry.total - entry.doneBefore - entry.checks.size).coerceAtLeast(0)
    val verifiedDone: Int get() = entry.doneBefore + matched
    val failedOrUnverified: Int get() = unmatched + unknown
}

internal fun encodeConsentJournal(entry: ConsentJournalEntry): String = JSONObject()
    .put("v", 1)
    .put("owner", entry.owner)
    .put("doneBefore", entry.doneBefore)
    .put("total", entry.total)
    .put("checks", JSONArray().apply {
        entry.checks.forEach { check ->
            put(JSONObject().put("uri", check.uri).put("kind", check.kind.name)
                .put("expected", check.expected))
        }
    })
    .toString()

internal fun decodeConsentJournal(text: String): ConsentJournalEntry? = runCatching {
    val json = JSONObject(text)
    require(json.getInt("v") == 1)
    val owner = json.getString("owner")
    require(owner.isNotBlank() && owner.length <= 80)
    val doneBefore = json.getInt("doneBefore")
    val total = json.getInt("total")
    require(total in 1..100_000 && doneBefore in 0..total)
    val array = json.getJSONArray("checks")
    require(array.length() <= 2_000 && array.length() <= total - doneBefore)
    val checks = List(array.length()) { index ->
        val item = array.getJSONObject(index)
        val uri = item.getString("uri")
        require(uri.startsWith("content://") && uri.length <= 512)
        ConsentCheck(uri, ConsentCheckKind.valueOf(item.getString("kind")),
            item.optString("expected").take(512))
    }
    ConsentJournalEntry(owner, doneBefore, total, checks)
}.getOrNull()

/** Pure reconcile counting; [probe] returns true=matched, false=not, null=unknown. */
internal fun reconcileConsentJournal(
    entry: ConsentJournalEntry,
    probe: (ConsentCheck) -> Boolean?,
): ConsentReconcileResult {
    var matched = 0
    var unmatched = 0
    var unknown = 0
    for (check in entry.checks) {
        when (probe(check)) {
            true -> matched++
            false -> unmatched++
            null -> unknown++
        }
    }
    return ConsentReconcileResult(entry, matched, unmatched, unknown)
}

internal object ConsentJournal {
    private const val FILE_NAME = "consent_journal.rayav"
    private const val KEY_ALIAS = "raya_consent_journal"
    private const val IV_BYTES = 12
    private const val MAX_JOURNAL_BYTES = 1_048_576L
    private val lock = Any()
    @Volatile private var reconciledThisProcess = false

    private fun file(context: Context) = File(context.noBackupFilesDir, FILE_NAME)

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    /** Blocking IO; call from Dispatchers.IO. False = do not launch consent. */
    fun write(context: Context, entry: ConsentJournalEntry): Boolean = synchronized(lock) {
        runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val body = cipher.doFinal(encodeConsentJournal(entry).toByteArray(Charsets.UTF_8))
            require(cipher.iv.size.toLong() + body.size <= MAX_JOURNAL_BYTES)
            val target = file(context)
            val tmp = File(context.noBackupFilesDir, "$FILE_NAME.tmp")
            tmp.outputStream().use { out ->
                out.write(cipher.iv)
                out.write(body)
            }
            check(tmp.renameTo(target) || run {
                target.delete()
                tmp.renameTo(target)
            })
            true
        }.getOrDefault(false)
    }

    fun clear(context: Context, owner: String? = null) {
        synchronized(lock) {
            if (owner != null) {
                val existing = readLocked(context)
                if (existing != null && existing.owner != owner) return
            }
            runCatching { file(context).delete() }
        }
    }

    private fun readLocked(context: Context): ConsentJournalEntry? = runCatching {
        // Bounded read: a corrupt/restored oversized journal must not
        // OOM (an Error runCatching cannot catch) at app start.
        val bytes = file(context).takeIf { it.isFile && it.length() in 1..MAX_JOURNAL_BYTES }
            ?.readBytes() ?: return null
        if (bytes.size <= IV_BYTES) return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE, key(),
            GCMParameterSpec(128, bytes.copyOfRange(0, IV_BYTES)),
        )
        decodeConsentJournal(
            String(cipher.doFinal(bytes.copyOfRange(IV_BYTES, bytes.size)), Charsets.UTF_8),
        )
    }.getOrNull()

    /**
     * Reconcile once per process, below auth at app start. Returns null
     * when there is nothing to report. A journal that cannot be verified
     * at all (no full media access / every probe unknown) is kept for a
     * later start instead of being guessed away; a corrupt journal is
     * dropped and reported as unverifiable.
     */
    fun reconcileAtStart(context: Context): ConsentReconcileResult? {
        if (reconciledThisProcess) return null
        reconciledThisProcess = true
        val entry = synchronized(lock) {
            val target = file(context)
            if (!target.isFile) return null
            val decoded = readLocked(context)
            if (decoded == null) {
                // Corrupt/unreadable: drop it, report counts as unknown.
                runCatching { target.delete() }
                return ConsentReconcileResult(
                    ConsentJournalEntry("unknown", 0, 1, emptyList()), 0, 0, 1,
                )
            }
            decoded
        }
        if (!albumFullMediaAccess(context)) {
            // Cannot verify truth with limited access; keep the journal.
            reconciledThisProcess = false
            return null
        }
        val result = reconcileConsentJournal(entry) { check -> probe(context, check) }
        if (result.unknown == entry.checks.size && entry.checks.isNotEmpty()) {
            reconciledThisProcess = false
            return null
        }
        clear(context, entry.owner)
        return result
    }

    private fun probe(context: Context, check: ConsentCheck): Boolean? {
        val uri = runCatching { Uri.parse(check.uri) }.getOrNull() ?: return null
        if (uri.scheme != "content" || uri.authority != MediaStore.AUTHORITY) return null
        val args = Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
            putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
        }
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(
                    MediaStore.MediaColumns.IS_TRASHED,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    MediaStore.MediaColumns.DATE_TAKEN,
                ),
                args, null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) {
                    check.kind == ConsentCheckKind.Gone
                } else when (check.kind) {
                    ConsentCheckKind.Gone -> false
                    ConsentCheckKind.Trashed -> cursor.getInt(0) == 1
                    ConsentCheckKind.Restored -> cursor.getInt(0) == 0
                    ConsentCheckKind.Name -> cursor.getString(1) == check.expected
                    ConsentCheckKind.Path ->
                        selectionFolderPath(cursor.getString(2).orEmpty()) ==
                            selectionFolderPath(check.expected)
                    ConsentCheckKind.Date ->
                        !cursor.isNull(3) && cursor.getLong(3).toString() == check.expected
                }
            }
        }.getOrNull()
    }
}
