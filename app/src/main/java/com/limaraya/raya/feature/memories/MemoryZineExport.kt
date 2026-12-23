package com.limaraya.raya.feature.memories

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaDialog
import com.limaraya.raya.ui.components.RayaDialogPrimary
import com.limaraya.raya.ui.components.RayaDialogSecondary
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun canCreateMemoryZine(items: List<MediaItem>): Boolean =
    items.asSequence().filter { it.postcardEligible() }.distinctBy { it.key }.take(2).count() == 2

private data class ZineSpec(
    val pages: List<List<MediaItem>>,
    val title: String,
    val caption: String,
    val palette: MemoryPostcardPalette,
) {
    fun postcard(index: Int) = PostcardSpec(
        photos = pages[index],
        ratio = MemoryPostcardRatio.Portrait,
        text = MemoryPostcardText(title, caption, "${index + 1} / ${pages.size}"),
        palette = palette,
        fit = true,
    )
}

private data class ZinePreview(val page: PostcardSpec, val bitmap: Bitmap?)

/** Stream one rendered page at a time into a private pending Downloads row. A failed
 * or cancelled export removes the incomplete row; nothing touches original images. */
private suspend fun publishZine(
    context: Context,
    spec: ZineSpec,
    available: suspend () -> Boolean,
    onProgress: suspend (Int) -> Unit,
): Uri {
    require(spec.pages.size in 2..MEMORY_ZINE_MAX_PAGES)
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "Raya-Zine-${System.currentTimeMillis()}.zip")
        put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
        put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Raya")
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    coroutineContext.ensureActive()
    if (!available()) throw SecurityException("A photo is no longer visible")
    val uri = checkNotNull(resolver.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values))
    var published = false
    try {
        val output = checkNotNull(resolver.openOutputStream(uri, "w"))
        ZipOutputStream(output.buffered()).use { zip ->
            // JPEG is already compressed. Avoid unnecessary CPU/battery expenditure.
            zip.setLevel(Deflater.NO_COMPRESSION)
            spec.pages.indices.forEach { index ->
                coroutineContext.ensureActive()
                if (!available()) throw SecurityException("A photo is no longer visible")
                val page = renderPostcard(context, spec.postcard(index), 1800, available)
                try {
                    coroutineContext.ensureActive()
                    zip.putNextEntry(ZipEntry(String.format(Locale.ROOT, "page-%02d.jpg", index + 1)))
                    check(page.compress(Bitmap.CompressFormat.JPEG, 92, zip))
                    zip.closeEntry()
                } finally {
                    page.recycle()
                }
                onProgress(index + 1)
            }
            zip.finish()
        }
        coroutineContext.ensureActive()
        if (!available()) throw SecurityException("A photo is no longer visible")
        published = resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) == 1
        check(published) { "Could not publish zine" }
        return uri
    } finally {
        if (!published) runCatching { resolver.delete(uri, null, null) }
    }
}

/** Caller supplies current visible media, not a persistent copy of a former selection. */
@Composable
internal fun MemoryZineDialog(items: List<MediaItem>, onDismiss: () -> Unit, onSaved: (Uri) -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val eligible = remember(items) { items.filter { it.postcardEligible() }.distinctBy { it.key } }
    val live by rememberUpdatedState(remember(eligible) { eligible.associateBy { it.key } })
    val latestSaved by rememberUpdatedState(onSaved)
    var density by rememberSaveable { mutableStateOf(2) }
    var pageCap by rememberSaveable { mutableStateOf(8) }
    var pageIndex by rememberSaveable { mutableStateOf(0) }
    var title by rememberSaveable { mutableStateOf("") }
    var caption by rememberSaveable { mutableStateOf("") }
    var dark by rememberSaveable { mutableStateOf(false) }
    val actualDensity = if (eligible.size > density) density else 1
    val pages = remember(eligible, actualDensity, pageCap) { memoryZinePages(eligible, actualDensity, pageCap) }
    val spec = remember(pages, title, caption, dark) {
        ZineSpec(pages, title, caption, if (dark) MemoryPostcardPalette.Ink else MemoryPostcardPalette.White)
    }
    val currentIndex = pageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val page = if (pages.isNotEmpty()) spec.postcard(currentIndex) else null
    var running by remember { mutableStateOf<ZineSpec?>(null) }
    var progress by remember { mutableStateOf(0) }
    var job by remember { mutableStateOf<Job?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    fun available(snapshot: ZineSpec) = snapshot.pages.all { photos -> photos.all { live[it.key] == it } }

    LaunchedEffect(eligible, running) {
        if (running?.let(::available) == false) job?.cancel()
    }
    val preview by produceState<ZinePreview?>(null, page, running) {
        value = null
        if (page == null || running != null) return@produceState
        delay(200)
        value = try {
            ZinePreview(page, withContext(postcardRenderWorker) { renderPostcard(context, page, 520) })
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: OutOfMemoryError) {
            ZinePreview(page, null)
        } catch (_: Exception) {
            ZinePreview(page, null)
        }
    }
    val matching = preview?.takeIf { it.page == page }

    RayaDialog(
        title = t("Photo zine", "Buku foto"),
        contextLabel = t("Local JPG pages · ZIP", "Halaman JPG lokal · ZIP"),
        onDismissRequest = { if (running == null) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = running == null, dismissOnClickOutside = running == null),
        message = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val active = running
                if (active != null) {
                    LinearProgressIndicator(progress = { progress.toFloat() / active.pages.size }, modifier = Modifier.fillMaxWidth())
                    Text(t("Creating page ${(progress + 1).coerceAtMost(active.pages.size)} of ${active.pages.size}",
                        "Membuat halaman ${(progress + 1).coerceAtMost(active.pages.size)} dari ${active.pages.size}"))
                } else if (pages.isEmpty()) {
                    Text(t("Select at least two accessible JPG, PNG or HEIF still photos.",
                        "Pilih minimal dua foto JPG, PNG atau HEIF yang dapat diakses."))
                } else {
                    val bitmap = matching?.bitmap
                    if (bitmap != null) {
                        Image(bitmap.asImageBitmap(), t("Page ${currentIndex + 1} preview", "Pratinjau halaman ${currentIndex + 1}"),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 230.dp).aspectRatio(4f / 5f),
                            contentScale = ContentScale.Fit)
                    } else if (matching != null) {
                        Text(t("Preview unavailable. Shorten the caption or change the selection.",
                            "Pratinjau belum tersedia. Pendekkan keterangan atau ubah pilihan foto."),
                            color = MaterialTheme.colorScheme.error)
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(enabled = currentIndex > 0, onClick = { pageIndex = currentIndex - 1 }) { Text(t("Previous", "Sebelumnya")) }
                        Text("${currentIndex + 1} / ${pages.size}", style = MaterialTheme.typography.labelLarge)
                        TextButton(enabled = currentIndex < pages.lastIndex, onClick = { pageIndex = currentIndex + 1 }) { Text(t("Next", "Berikutnya")) }
                    }
                    val used = pages.sumOf { it.size }
                    Text(t("${pages.size} pages · $used of ${eligible.size} supported photos",
                        "${pages.size} halaman · $used dari ${eligible.size} foto didukung"),
                        style = MaterialTheme.typography.bodySmall)
                    if (used < eligible.size) Text(t("Photos are sampled evenly in their current order.",
                        "Foto dipilih merata sesuai urutan saat ini."), style = MaterialTheme.typography.bodySmall)
                    Text(t("Photos per page", "Foto per halaman"), style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MEMORY_ZINE_DENSITIES.filter { it < eligible.size }.forEach { option ->
                            FilterChip(selected = actualDensity == option, onClick = { density = option; pageIndex = 0 },
                                modifier = Modifier.weight(1f), label = { Text("$option") })
                        }
                    }
                    Text(t("Maximum pages", "Maksimum halaman"), style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2, 4, 8).forEach { option ->
                            FilterChip(selected = pageCap == option, onClick = { pageCap = option; pageIndex = 0 },
                                modifier = Modifier.weight(1f), label = { Text("$option") })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!dark, { dark = false }, { Text(t("White", "Putih")) }, modifier = Modifier.weight(1f))
                        FilterChip(dark, { dark = true }, { Text(t("Ink blue", "Biru tinta")) }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(title, { title = postcardInput(it, MEMORY_POSTCARD_TITLE_LIMIT) }, Modifier.fillMaxWidth(),
                        singleLine = true, label = { Text(t("Title", "Judul")) })
                    OutlinedTextField(caption, { caption = postcardInput(it, MEMORY_POSTCARD_MESSAGE_LIMIT, multiline = true) }, Modifier.fillMaxWidth(),
                        minLines = 2, maxLines = 4, label = { Text(t("Caption on every page", "Keterangan setiap halaman")) })
                    Text(t("1800 px JPG pages, saved in one ZIP in Downloads/Raya.", "Halaman JPG 1800 px, disimpan dalam satu ZIP di Download/Raya."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        },
        actions = {
            if (running != null) {
                RayaDialogSecondary(t("Cancel export", "Batalkan ekspor"), onClick = { job?.cancel() })
            } else {
                RayaDialogPrimary(t("Save ZIP", "Simpan ZIP"), enabled = matching?.bitmap != null && pages.size >= 2, onClick = {
                    val snapshot = spec
                    running = snapshot
                    progress = 0
                    status = null
                    job = scope.launch {
                        try {
                            val result = withContext(postcardRenderWorker) {
                                publishZine(context, snapshot,
                                    available = { withContext(Dispatchers.Main.immediate) { available(snapshot) } },
                                    onProgress = { done -> withContext(Dispatchers.Main.immediate) { progress = done } })
                            }
                            status = t("Saved in Downloads/Raya.", "Tersimpan di Download/Raya.")
                            latestSaved(result)
                        } catch (cancel: CancellationException) {
                            status = t("Export cancelled.", "Ekspor dibatalkan.")
                            throw cancel
                        } catch (_: SecurityException) {
                            status = t("A photo is no longer accessible.", "Foto tidak lagi bisa diakses.")
                        } catch (_: OutOfMemoryError) {
                            status = t("Not enough memory to create this zine.", "Memori tidak cukup untuk membuat buku foto.")
                        } catch (_: Exception) {
                            status = t("Could not save the zine. Check photos, captions and storage.",
                                "Buku foto gagal disimpan. Periksa foto, keterangan dan penyimpanan.")
                        } finally {
                            running = null
                            job = null
                        }
                    }
                })
                RayaDialogSecondary(t("Close", "Tutup"), onClick = onDismiss)
            }
        },
    )
}
