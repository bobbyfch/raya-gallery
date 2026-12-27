package com.limaraya.raya.feature.memories

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val postcardRenderWorker = Dispatchers.IO.limitedParallelism(1)

internal fun MediaItem.postcardEligible(): Boolean = uri.scheme == "content" && !trashed && !isVideo &&
    !isAnimated && rawFormat == null && !needsExternalDecoder &&
    mimeType.lowercase() in setOf("image/jpeg", "image/png", "image/heic", "image/heif")

internal fun canCreateMemoryPostcard(items: List<MediaItem>): Boolean = items.any { it.postcardEligible() }

internal data class PostcardSpec(
    val photos: List<MediaItem>,
    val ratio: MemoryPostcardRatio,
    val text: MemoryPostcardText,
    val palette: MemoryPostcardPalette,
    val fit: Boolean,
)

private data class PostcardPreview(val spec: PostcardSpec, val bitmap: Bitmap?, val failed: Boolean = false)

private data class PostcardTextLine(val layout: StaticLayout, val gap: Float)

/** Text is laid out as real Unicode text (not drawn one character at a time); reduce the scale to
 * accommodate long words or multiple languages. Preview and export use identical geometry. */
private fun drawPostcardText(context: Context, canvas: Canvas, geometry: MemoryPostcardGeometry, text: MemoryPostcardText, palette: MemoryPostcardPalette) {
    val width = geometry.width - geometry.padding * 2
    val y = geometry.noteTop
    val available = geometry.height - geometry.padding - y
    val edge = minOf(geometry.width, geometry.height)
    val ink = palette.ink
    val accent = palette.accent
    fun line(value: String, relativeSize: Float, face: Typeface, color: Int, scale: Float, gap: Float): PostcardTextLine {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = edge * relativeSize * scale
            typeface = face
            this.color = color
        }
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()
        return PostcardTextLine(layout, edge * gap * scale)
    }
    val styled = palette.style != MemoryLetterStyle.Classic
    val regular = if (styled) androidx.core.content.res.ResourcesCompat.getFont(context, com.limaraya.raya.R.font.dm_sans_regular)
        ?: Typeface.create("sans-serif", Typeface.NORMAL) else Typeface.create("sans-serif", Typeface.NORMAL)
    val titleFace = if (styled) androidx.core.content.res.ResourcesCompat.getFont(context, com.limaraya.raya.R.font.newsreader_italic_medium)
        ?: Typeface.create("serif", Typeface.ITALIC) else Typeface.create("sans-serif-medium", Typeface.NORMAL)
    fun lines(scale: Float): List<PostcardTextLine> = buildList {
        if (text.title.isNotBlank()) add(line(text.title.trim(), if (styled) .056f else .052f, titleFace, ink, scale, .013f))
        if (text.message.isNotBlank()) add(line(text.message.trim(), .028f, regular, ink, scale, .014f))
        if (text.date.isNotBlank()) add(line(text.date.trim(), .022f, titleFace, accent, scale, 0f))
    }
    fun height(rows: List<PostcardTextLine>) = rows.sumOf { (it.layout.height + it.gap).toDouble() }.toFloat()
    var rows = lines(1f)
    if (height(rows) > available) {
        var scale = .9f
        while (scale > .25f) {
            rows = lines(scale)
            if (height(rows) <= available) break
            scale *= .86f
        }
    }
    // Never publish a truncated note. The UI shows a preview error and asks the user to shorten it.
    check(height(rows) <= available) { "Postcard text does not fit" }
    var top = y
    rows.forEach { row ->
        canvas.save()
        canvas.translate(geometry.padding.toFloat(), top)
        row.layout.draw(canvas)
        canvas.restore()
        top += row.layout.height + row.gap
    }
}

internal suspend fun renderPostcard(context: Context, spec: PostcardSpec, longEdge: Int,
    stillAvailable: suspend () -> Boolean = { true }): Bitmap {
    val geometry = requireNotNull(postcardGeometry(spec.ratio, spec.photos.size, longEdge, spec.palette.style))
    val result = Bitmap.createBitmap(geometry.width, geometry.height, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(result)
        drawLetterPaper(canvas, geometry, spec.palette)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        spec.photos.forEachIndexed { index, photo ->
            coroutineContext.ensureActive()
            if (!photo.postcardEligible() || !stillAvailable()) throw SecurityException("Photo is no longer visible")
            val region = geometry.cells[index]
            // Use the same existing editor/collage decode, crop/fit and color pipeline.
            val rendered = renderCollageCell(context, photo.uri, region.right - region.left,
                region.bottom - region.top, spec.fit, lookId = null)
            try {
                val dest = rendered.destination
                canvas.drawBitmap(rendered.bitmap, (region.left + dest.left).toFloat(),
                    (region.top + dest.top).toFloat(), paint)
            } finally {
                rendered.bitmap.recycle()
            }
        }
        coroutineContext.ensureActive()
        drawPostcardText(context, canvas, geometry, spec.text, spec.palette)
        return result
    } catch (error: Throwable) {
        result.recycle()
        throw error
    }
}

private fun drawLetterPaper(canvas: Canvas, geometry: MemoryPostcardGeometry, palette: MemoryPostcardPalette) {
    canvas.drawColor(palette.paper)
    if (palette.style == MemoryLetterStyle.Classic) return
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    if (geometry.mat > 0) {
        paint.color = 0xFFFFFDFC.toInt()
        canvas.drawRect((geometry.photoLeft - geometry.mat).toFloat(),
            (geometry.photoTop - geometry.mat).toFloat(),
            (geometry.photoRight + geometry.mat).toFloat(),
            (geometry.photoBottom + geometry.mat).toFloat(), paint)
    }
    paint.color = palette.accent
    paint.alpha = 105
    paint.strokeWidth = (minOf(geometry.width, geometry.height) * .0016f).coerceAtLeast(1f)
    val edge = geometry.photoBottom + geometry.mat
    val y = edge + (geometry.noteTop - edge) * .48f
    canvas.drawLine(geometry.padding.toFloat(), y, (geometry.width - geometry.padding).toFloat(), y, paint)
}

@Composable
internal fun LittleLettersPalettePicker(selected: MemoryPostcardPalette, onSelect: (MemoryPostcardPalette) -> Unit) {
    Text(t("Paper", "Kertas"), style = MaterialTheme.typography.labelLarge)
    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(MemoryPostcardPalette.entries.toList(), key = { it.name }) { option ->
            FilterChip(selected = selected == option, onClick = { onSelect(option) },
                leadingIcon = { Box(Modifier.size(16.dp).background(Color(option.paper), CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)) },
                label = { Text(t(option.english, option.indonesian)) })
        }
    }
}

/** One local, non-destructive photo letter composer. Caller supplies current visible media only. */
@Composable
internal fun MemoryPostcardDialog(
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onSaved: (Uri) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val eligible = remember(items) { items.filter { it.postcardEligible() }.distinctBy { it.key } }
    val live = remember(eligible) { eligible.associateBy { it.key } }
    val liveMap by rememberUpdatedState(live)
    var count by rememberSaveable { mutableStateOf(MEMORY_POSTCARD_MAX_PHOTOS) }
    var ratioName by rememberSaveable { mutableStateOf(MemoryPostcardRatio.Portrait.name) }
    var paletteName by rememberSaveable { mutableStateOf(MemoryPostcardPalette.Sky.name) }
    var fit by rememberSaveable { mutableStateOf(true) }
    var title by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }
    val ratio = MemoryPostcardRatio.entries.firstOrNull { it.name == ratioName } ?: MemoryPostcardRatio.Portrait
    val palette = MemoryPostcardPalette.entries.firstOrNull { it.name == paletteName } ?: MemoryPostcardPalette.White
    val photos = remember(eligible, count) { postcardSamples(eligible, count) }
    val text = MemoryPostcardText(title, message, date)
    val spec = remember(photos, ratio, text, palette, fit) { PostcardSpec(photos, ratio, text, palette, fit) }
    var writing by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    var runningSpec by remember { mutableStateOf<PostcardSpec?>(null) }
    val latestSaved by rememberUpdatedState(onSaved)
    fun available(snapshot: PostcardSpec) = snapshot.photos.all { liveMap[it.key] == it }

    LaunchedEffect(eligible, writing) {
        if (writing && runningSpec?.let(::available) == false) job?.cancel()
    }

    val preview by produceState<PostcardPreview?>(null, spec, writing) {
        if (photos.isEmpty() || writing) return@produceState
        value = null
        delay(200)
        value = try {
            PostcardPreview(spec, withContext(postcardRenderWorker) { renderPostcard(context, spec, 520) })
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: OutOfMemoryError) {
            PostcardPreview(spec, null, failed = true)
        } catch (_: Exception) {
            PostcardPreview(spec, null, failed = true)
        }
    }
    // Never show a stale preview after a permission, source, or option change.
    val matching = preview?.takeIf { it.spec == spec }

    RayaDialog(
        title = t("Photo postcard", "Kartu foto"),
        onDismissRequest = { if (!writing) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !writing, dismissOnClickOutside = !writing),
        contextLabel = t("Photo letter · JPG", "Surat foto · JPG"),
        message = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (writing) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(t("Creating and saving postcard…", "Membuat dan menyimpan kartu foto…"))
                } else if (photos.isEmpty()) {
                    Text(t("Select at least one accessible JPG, PNG or HEIF still photo.",
                        "Pilih minimal satu foto JPG, PNG atau HEIF yang dapat diakses."))
                } else {
                    val bitmap = matching?.bitmap
                    if (bitmap != null) {
                        Image(bitmap.asImageBitmap(), contentDescription = t("Postcard preview", "Pratinjau kartu foto"),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)
                                .aspectRatio(ratio.x.toFloat() / ratio.y).clip(RoundedCornerShape(6.dp)),
                            contentScale = ContentScale.Fit)
                    } else if (matching?.failed == true) {
                        Text(t("Preview unavailable. Try shorter text or another photo selection.",
                            "Pratinjau belum tersedia. Coba teks lebih pendek atau pilihan foto lain."),
                            color = MaterialTheme.colorScheme.error)
                    } else {
                        Box(Modifier.fillMaxWidth().heightIn(max = 240.dp).aspectRatio(ratio.x.toFloat() / ratio.y)) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                    Text(t("${photos.size} of ${eligible.size} supported photos · sampled in order",
                        "${photos.size} dari ${eligible.size} foto yang didukung · dipilih sesuai urutan"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (1..minOf(eligible.size, MEMORY_POSTCARD_MAX_PHOTOS)).forEach { amount ->
                            FilterChip(selected = photos.size == amount, onClick = { count = amount },
                                modifier = Modifier.weight(1f), label = { Text("$amount") })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        MemoryPostcardRatio.entries.forEach { option ->
                            FilterChip(selected = ratio == option, onClick = { ratioName = option.name },
                                modifier = Modifier.weight(1f), label = { Text(option.label) })
                        }
                    }
                    LittleLettersPalettePicker(palette) { paletteName = it.name }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = fit, onClick = { fit = true },
                            modifier = Modifier.weight(1f), label = { Text(t("Fit photo", "Muat foto")) })
                        FilterChip(selected = !fit, onClick = { fit = false },
                            modifier = Modifier.weight(1f), label = { Text(t("Fill frame", "Isi bingkai")) })
                    }
                    OutlinedTextField(title, { title = postcardInput(it, MEMORY_POSTCARD_TITLE_LIMIT) },
                        Modifier.fillMaxWidth(), singleLine = true, label = { Text(t("Title", "Judul")) })
                    OutlinedTextField(message, { message = postcardInput(it, MEMORY_POSTCARD_MESSAGE_LIMIT, multiline = true) },
                        Modifier.fillMaxWidth(), minLines = 2, maxLines = 4, label = { Text(t("Message", "Pesan")) })
                    OutlinedTextField(date, { date = postcardInput(it, MEMORY_POSTCARD_DATE_LIMIT) },
                        Modifier.fillMaxWidth(), singleLine = true, label = { Text(t("Date label (optional)", "Label tanggal (opsional)")) })
                    if (!text.hasText) Text(t("Add your own title, message or date to make a postcard.",
                        "Tambahkan judul, pesan atau tanggal agar menjadi kartu foto."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                status?.let { Text(it, color = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        actions = {
            if (writing) {
                RayaDialogSecondary(t("Cancel export", "Batalkan ekspor"), onClick = { job?.cancel() })
            } else {
                RayaDialogPrimary(
                    label = if (saved) t("Save another postcard", "Simpan kartu lain") else t("Save JPG", "Simpan JPG"),
                    enabled = text.hasText && matching?.bitmap != null,
                    onClick = {
                        val snapshot = spec
                        runningSpec = snapshot
                        writing = true
                        saved = false
                        status = null
                        job = scope.launch {
                            try {
                                val uri = withContext(postcardRenderWorker) {
                                    val bitmap = renderPostcard(context, snapshot, 1800) {
                                        withContext(Dispatchers.Main.immediate) { available(snapshot) }
                                    }
                                    try {
                                        ensureActive()
                                        if (!withContext(Dispatchers.Main.immediate) { available(snapshot) }) {
                                            throw SecurityException("Photo is no longer visible")
                                        }
                                        saveToMediaStore(context, bitmap, "Raya-Postcard")
                                    } finally {
                                        bitmap.recycle()
                                    }
                                }
                                saved = true
                                status = t("Saved to Pictures/Raya", "Tersimpan di Pictures/Raya")
                                latestSaved(uri)
                            } catch (cancel: CancellationException) {
                                status = t("Export cancelled.", "Ekspor dibatalkan.")
                                throw cancel
                            } catch (_: SecurityException) {
                                status = t("A photo is no longer accessible.", "Foto tidak lagi bisa diakses.")
                            } catch (_: OutOfMemoryError) {
                                status = t("Not enough memory to create the postcard.", "Memori tidak cukup untuk membuat kartu foto.")
                            } catch (_: Exception) {
                                status = t("Could not save postcard. Check photos and storage.", "Kartu foto gagal disimpan. Periksa foto dan penyimpanan.")
                            } finally {
                                writing = false
                                runningSpec = null
                                job = null
                            }
                        }
                    },
                )
                RayaDialogSecondary(t("Close", "Tutup"), onClick = onDismiss)
            }
        },
    )
}
