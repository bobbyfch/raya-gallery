package com.limaraya.raya.ui.components

import android.content.Context
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.DeleteBehavior
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaSettings
import com.limaraya.raya.data.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REQUEST_CHUNK = 256

internal fun frameworkCanManageMedia(item: MediaItem): Boolean =
    item.uri.scheme == "content" &&
        item.uri.authority == MediaStore.AUTHORITY &&
        item.uri.lastPathSegment?.toLongOrNull() != null

private fun allTrashed(context: Context, items: List<MediaItem>): Boolean {
    val args = Bundle().apply {
        putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
    }
    return items.all { item ->
        runCatching {
            context.contentResolver.query(
                item.uri, arrayOf(MediaStore.MediaColumns.IS_TRASHED), args, null,
            )?.use { it.moveToFirst() && it.getInt(0) == 1 } == true
        }.getOrDefault(false)
    }
}

private data class DeleteProgress(
    val items: List<MediaItem>,
    val permanent: Boolean,
    val verifyTrash: Boolean,
    val index: Int = 0,
)

private data class DeleteResult(val complete: Boolean, val attempted: Boolean)

@Composable
private fun rememberDeletionRunner(
    authorize: (List<MediaItem>) -> Boolean = { true },
    onFinish: (DeleteResult) -> Unit,
): (List<MediaItem>, Boolean, Boolean) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val finish by rememberUpdatedState(onFinish)
    val allowed by rememberUpdatedState(authorize)
    var active by remember { mutableStateOf<DeleteProgress?>(null) }
    val send = remember { arrayOfNulls<(DeleteProgress) -> Unit>(1) }
    val launcher = rememberMediaRequestLauncher { ok ->
        val current = active ?: return@rememberMediaRequestLauncher
        if (!ok) {
            active = null
            finish(DeleteResult(complete = false, attempted = current.index > 0))
        } else {
            scope.launch {
                val end = (current.index + REQUEST_CHUNK).coerceAtMost(current.items.size)
                val verified = !current.verifyTrash || withContext(Dispatchers.IO) {
                    allTrashed(context, current.items.subList(current.index, end))
                }
                if (!verified || end == current.items.size) {
                    active = null
                    finish(DeleteResult(complete = verified, attempted = true))
                } else {
                    send[0]?.invoke(current.copy(index = end))
                }
            }
        }
    }
    send[0] = { operation ->
        val next = operation.items.subList(
            operation.index, (operation.index + REQUEST_CHUNK).coerceAtMost(operation.items.size),
        )
        active = operation
        try {
            if (!allowed(next)) throw SecurityException("Media scope changed")
            val request = if (operation.permanent) deleteRequest(context, next)
            else trashRequest(context, next, trash = true)
            checkNotNull(request)
            launcher(request)
        } catch (_: Exception) {
            active = null
            finish(DeleteResult(complete = false, attempted = operation.index > 0))
        }
    }
    return remember {
        { items, permanent, verifyTrash ->
            if (active == null && items.isNotEmpty()) {
                val snapshot = items.distinctBy { it.uri }
                if (snapshot.all(::frameworkCanManageMedia)) {
                    send[0]?.invoke(DeleteProgress(snapshot, permanent, verifyTrash))
                } else {
                    finish(DeleteResult(complete = false, attempted = false))
                }
            }
        }
    }
}

/** Shared single/batch deletion UX, independent of the viewer or grid that requested it. */
@Composable
internal fun rememberGalleryDeletion(
    settings: RayaSettings,
    onChanged: (Boolean) -> Unit,
    forcePermanent: Boolean = false,
    authorize: (List<MediaItem>) -> Boolean = { true },
): (List<MediaItem>) -> Unit {
    val context = LocalContext.current
    val permanent = forcePermanent || settings.deleteBehavior == DeleteBehavior.Permanent
    val ask = settings.deleteBehavior.requiresGalleryConfirmation(settings.confirmMoveToTrash, forcePermanent)
    var pending by remember(permanent, ask) { mutableStateOf<Pair<List<MediaItem>, Boolean>?>(null) }
    val run = rememberDeletionRunner(authorize = authorize) { result ->
        if (result.attempted) onChanged(result.complete)
        if (!result.complete && result.attempted) {
            Toast.makeText(context, t("Some items may not have changed.", "Sebagian item mungkin belum diproses."), Toast.LENGTH_SHORT).show()
        }
    }
    pending?.let { (items, permanent) ->
        RayaAlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(if (permanent) t("Delete permanently?", "Hapus permanen?") else t("Move to Trash?", "Pindahkan ke Sampah?")) },
            text = {
                Text(
                    if (permanent) t(
                        "${items.size} items will be deleted and cannot be restored.",
                        "${items.size} item akan dihapus dan tidak bisa dipulihkan.",
                    ) else t(
                        "${items.size} items can be restored from Android Trash.",
                        "${items.size} item bisa dipulihkan dari Sampah Android.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { pending = null; run(items, permanent, false) }) {
                    Text(if (permanent) t("Delete permanently", "Hapus permanen") else t("Move to Trash", "Pindahkan ke Sampah"))
                }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(t("Cancel", "Batal")) } },
        )
    }
    return remember(context, ask, permanent, run) {
        { items ->
            if (items.isNotEmpty()) {
                if (items.any { !frameworkCanManageMedia(it) }) {
                    Toast.makeText(
                        context,
                        t("Raya cannot delete this selection from its provider.", "Raya tidak bisa menghapus pilihan ini dari penyedianya."),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else if (ask || items.any(MediaItem::trashed)) pending = items.toList() to permanent
                else run(items, false, false)
            }
        }
    }
}

/** Exact reviewed revisions, not merely URI keys. The whole review must
 * match before first confirmation; subsequent chunks require their own rows. */
internal fun <T, K> trashReviewMatches(
    reviewed: List<T>, current: List<T>, fullAccess: Boolean, exact: Boolean = true,
    key: (T) -> K,
): Boolean {
    if (!fullAccess || reviewed.isEmpty() || exact && reviewed.size != current.size) return false
    val currentByKey = current.associateBy(key)
    return reviewed.all { currentByKey[key(it)] == it }
}

@Composable
internal fun CollectionDeleteDialog(
    name: String,
    items: List<MediaItem>,
    allowTrashContents: Boolean,
    accessesEntireLibrary: Boolean,
    onDismiss: () -> Unit,
    onDeleteCollection: () -> Unit,
    onMediaChanged: () -> Unit,
) {
    // Freeze the exact reviewed URIs only when the current library is ready.
    // Recomposition (permission changes, source updates) cannot add members.
    var reviewed by remember(name) { mutableStateOf<List<MediaItem>?>(null) }
    val candidates = remember(items) { items.filterNot(MediaItem::trashed).distinctBy { it.uri } }
    val snapshot = reviewed.orEmpty()
    val eligible = allowTrashContents && accessesEntireLibrary && candidates.isNotEmpty() &&
        candidates.all(::frameworkCanManageMedia)
    var running by remember(name) { mutableStateOf(false) }
    var incomplete by remember(name) { mutableStateOf(false) }
    var invalidated by remember(name) { mutableStateOf(false) }
    val fullAccess = allowTrashContents && accessesEntireLibrary
    val reviewCurrent = remember(snapshot, candidates, fullAccess) {
        trashReviewMatches(snapshot, candidates, fullAccess, key = MediaItem::key)
    }
    val review = reviewed != null && (running || reviewCurrent)
    // Immediately suppress stale names/actions; the effect also discards the
    // reviewed snapshot, so restoring access never revives old approval.
    LaunchedEffect(reviewed, reviewCurrent, running) {
        if (!running && reviewed != null && !reviewCurrent) {
            reviewed = null
            invalidated = true
        }
    }
    val run = rememberDeletionRunner(authorize = { chunk ->
        trashReviewMatches(chunk, candidates, fullAccess, exact = false, key = MediaItem::key)
    }) { result ->
        running = false
        if (result.attempted) onMediaChanged()
        if (result.complete) onDeleteCollection()
        else {
            incomplete = true
            reviewed = null
        }
    }
    RayaAlertDialog(
        onDismissRequest = { if (!running) onDismiss() },
        title = {
            Text(if (review) t("Review items for Trash", "Tinjau isi untuk Sampah") else t("Delete collection?", "Hapus koleksi?"))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when {
                        running -> t("Waiting for Android confirmation…", "Menunggu konfirmasi Android…")
                        review -> t(
                            "${snapshot.size} items will move to Android Trash, including items also used by other collections.",
                            "${snapshot.size} item masuk Sampah Android, termasuk yang juga dipakai koleksi lain.",
                        )
                        reviewed != null && !reviewCurrent || invalidated -> t(
                            "Access or collection contents changed. Review again before moving any media.",
                            "Akses atau isi koleksi berubah. Tinjau kembali sebelum memindahkan media.",
                        )
                        incomplete -> t(
                            "The collection was kept. Check Trash for items that already moved before trying again.",
                            "Koleksi tetap ada. Cek Sampah untuk item yang sudah pindah sebelum mencoba lagi.",
                        )
                        else -> t(
                            "Delete “$name” without changing any original files.",
                            "Hapus “$name” tanpa mengubah file asli.",
                        )
                    },
                )
                if (review && reviewCurrent && !running) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 200.dp)) {
                        items(snapshot, key = { it.key }) { Text(it.name, style = MaterialTheme.typography.bodyMedium) }
                    }
                } else if (!incomplete && !running && !accessesEntireLibrary) {
                    Text(
                        t("Contents cannot be moved with limited media access.", "Isi tidak bisa dipindahkan saat akses foto terbatas."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!review && !incomplete && eligible) {
                    TextButton(onClick = { invalidated = false; reviewed = candidates.toList() }) { Text(t("Review collection contents", "Tinjau isi koleksi")) }
                }
            }
        },
        confirmButton = {
            if (!running && !incomplete) {
                TextButton(
                    enabled = reviewed == null || reviewCurrent,
                    onClick = {
                        if (reviewed != null) {
                            if (reviewCurrent) {
                                running = true
                                run(snapshot, false, true)
                            }
                        } else onDeleteCollection()
                    },
                ) {
                    Text(
                        if (review) t("Move to Trash", "Pindahkan ke Sampah")
                        else t("Delete collection only", "Hapus koleksi saja"),
                    )
                }
            }
        },
        dismissButton = {
            if (!running) {
                TextButton(onClick = { if (review) reviewed = null else onDismiss() }) {
                    Text(if (review) t("Back", "Kembali") else t("Cancel", "Batal"))
                }
            }
        },
    )
}
