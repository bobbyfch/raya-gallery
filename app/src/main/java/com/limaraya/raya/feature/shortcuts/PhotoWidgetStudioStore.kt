package com.limaraya.raya.feature.shortcuts

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AtomicFile
import android.view.View
import android.widget.RemoteViews
import com.limaraya.raya.R
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

internal data class StudioWidget(val id: Int, val spec: WidgetPhotoSpec, val count: Int)
internal data class StudioCopies(val spec: WidgetPhotoSpec, val photos: List<Bitmap>)

/**
 * User-approved snapshot copies only. No sources, paths, names or original
 * metadata are persisted. Photos selected later in the source album never
 * become visible automatically. One atomic archive per placed widget.
 */
internal object PhotoWidgetStudioStore {
    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private const val PIN_TTL_MS = 120_000L
    const val PIN_ACTION = "com.limaraya.raya.action.WIDGET_STUDIO_PINNED"
    const val NEXT_ACTION = "com.limaraya.raya.action.WIDGET_STUDIO_NEXT"
    private data class Pending(val token: String, val copies: StudioCopies, val expires: Long, val authorized: () -> Boolean)
    private var pending: Pending? = null
    private fun manager(context: Context) = AppWidgetManager.getInstance(context)
    private fun component(context: Context) = ComponentName(context, RayaPhotoWidget::class.java)
    private fun archive(context: Context, id: Int) = AtomicFile(File(context.noBackupFilesDir, "raya_widget_studio_$id.zip"))
    private fun state(context: Context) = context.getSharedPreferences("raya_widget_rotation", Context.MODE_PRIVATE)
    private fun ids(context: Context): IntArray? = runCatching { manager(context).getAppWidgetIds(component(context)) }.getOrNull()
    fun isBound(context: Context, id: Int): Boolean = runCatching {
        id > 0 && id in (ids(context) ?: return@runCatching false) && manager(context).getAppWidgetInfo(id)?.provider == component(context)
    }.getOrDefault(false)
    fun hasArchive(context: Context, id: Int): Boolean = archive(context, id).baseFile.isFile

    /** Restore antar-perangkat memberi ID baru; arsip lama dipindah, bukan hilang diam-diam. */
    fun restore(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) = synchronized(lock) {
        oldWidgetIds.zip(newWidgetIds.toList()).forEach { (oldId, newId) ->
            if (oldId == newId) return@forEach
            val from = archive(context, oldId).baseFile
            val to = archive(context, newId).baseFile
            if (from.isFile && !to.isFile) runCatching { from.renameTo(to) }
        }
    }
    private fun readMeta(zip: ZipFile): Pair<WidgetPhotoSpec, Int>? = runCatching {
        val entry = zip.getEntry("meta") ?: return@runCatching null
        val lines = zip.getInputStream(entry).use { boundedRead(it, 512) }.decodeToString().lines()
        val style = PhotoWidgetStyle.entries.firstOrNull { it.storageKey == lines.getOrNull(0) } ?: return@runCatching null
        val mode = WidgetPhotoMode.entries.firstOrNull { it.name == lines.getOrNull(1) } ?: return@runCatching null
        val interval = lines.getOrNull(2)?.toIntOrNull() ?: return@runCatching null
        val count = lines.getOrNull(3)?.toIntOrNull() ?: return@runCatching null
        val spec = WidgetPhotoSpec(style, mode, interval)
        (spec to count).takeIf { spec.validFor(count) }
    }.getOrNull()

    private fun boundedRead(input: InputStream, max: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            require(output.size() + n <= max)
            output.write(buffer, 0, n)
        }
        return output.toByteArray()
    }

    private fun readPhoto(zip: ZipFile, index: Int): Bitmap? = runCatching {
        val entry = zip.getEntry("p$index.jpg") ?: return@runCatching null
        val bytes = zip.getInputStream(entry).use { boundedRead(it, PHOTO_WIDGET_MAX_FILE_BYTES) }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth !in 1..PHOTO_WIDGET_MAX_EDGE || bounds.outHeight !in 1..PHOTO_WIDGET_MAX_EDGE) return@runCatching null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()

    fun records(context: Context): List<StudioWidget>? {
        // Legacy store may acquire its own lock, so call it before our lock.
        val old = RayaPhotoWidgetStore.slots(context) ?: return null
        return synchronized(lock) {
            old.map { slot ->
                val meta = runCatching { ZipFile(archive(context, slot.id).baseFile).use(::readMeta) }.getOrNull()
                if (meta != null) StudioWidget(slot.id, meta.first, meta.second)
                else if (!hasArchive(context, slot.id)) StudioWidget(slot.id, WidgetPhotoSpec(slot.style), if (slot.hasPhoto) 1 else 0)
                else StudioWidget(slot.id, WidgetPhotoSpec(), 0)
            }
        }
    }

    fun copies(context: Context, id: Int): StudioCopies? {
        val current = synchronized(lock) {
            if (!hasArchive(context, id)) null else runCatching {
                ZipFile(archive(context, id).baseFile).use { zip ->
                    val (spec, count) = readMeta(zip) ?: return@use null
                    val photos = ArrayList<Bitmap>(count)
                    repeat(count) { i ->
                        val photo = readPhoto(zip, i)
                        if (photo == null) { photos.forEach(Bitmap::recycle); return@use null }
                        photos.add(photo)
                    }
                    StudioCopies(spec, photos)
                }
            }.getOrNull()
        }
        if (current != null || hasArchive(context, id)) return current
        return RayaPhotoWidgetStore.readLegacyCopy(context, id)?.let { (style, bitmap) ->
            StudioCopies(WidgetPhotoSpec(style), listOf(bitmap))
        }
    }

    fun preview(context: Context, id: Int): Bitmap? {
        if (!hasArchive(context, id)) return RayaPhotoWidgetStore.readLegacyCopy(context, id)?.let { (style, photo) ->
            try { renderWidgetPhoto(photo, style, 1, 1) } finally { photo.recycle() }
        }
        return synchronized(lock) { readRendered(context, id, 1, 1, auto = false, step = false)?.first }
    }

    private fun validCopies(copies: StudioCopies) = copies.spec.validFor(copies.photos.size) &&
        copies.photos.all { !it.isRecycled && it.width in 1..PHOTO_WIDGET_MAX_EDGE && it.height in 1..PHOTO_WIDGET_MAX_EDGE }

    private fun write(context: Context, id: Int, copies: StudioCopies, authorized: () -> Boolean): Boolean {
        if (!validCopies(copies) || !authorized() || !isBound(context, id)) return false
        val output = archive(context, id)
        return runCatching {
            val stream = output.startWrite()
            try {
                // Zip's close must finish/flush but leave AtomicFile's stream available for fsync.
                val wrapper = object : FilterOutputStream(stream) { override fun close() = flush() }
                ZipOutputStream(wrapper).use { zip ->
                    zip.putNextEntry(ZipEntry("meta"))
                    val spec = copies.spec
                    zip.write("${spec.style.storageKey}\n${spec.mode.name}\n${spec.intervalMinutes}\n${copies.photos.size}".encodeToByteArray())
                    zip.closeEntry()
                    copies.photos.forEachIndexed { index, bitmap ->
                        val bytes = ByteArrayOutputStream()
                        require(bitmap.compress(Bitmap.CompressFormat.JPEG, 84, bytes))
                        require(bytes.size() in 1..PHOTO_WIDGET_MAX_FILE_BYTES)
                        zip.putNextEntry(ZipEntry("p$index.jpg"))
                        bytes.writeTo(zip)
                        zip.closeEntry()
                    }
                }
                require(authorized() && isBound(context, id))
                output.finishWrite(stream)
                state(context).edit().putInt("index_$id", 0).putLong("time_$id", System.currentTimeMillis()).apply()
                true
            } catch (e: Exception) {
                output.failWrite(stream)
                throw e
            }
        }.getOrDefault(false)
    }

    fun publish(context: Context, id: Int, copies: StudioCopies, authorized: () -> Boolean): Boolean {
        val saved = synchronized(lock) { write(context, id, copies, authorized) }
        if (!saved) return false
        // Superseded exported copies are not needed. If removal fails, the archive
        // always wins; explicit clear tries both. Avoid reverse lock acquisition.
        RayaPhotoWidgetStore.discardLegacy(context, id)
        return runCatching { refresh(context, id); true }.getOrDefault(false)
    }

    fun clear(context: Context, id: Int): Boolean {
        if (!isBound(context, id)) return false
        val old = RayaPhotoWidgetStore.discardLegacy(context, id)
        val removed = synchronized(lock) { delete(context, id) }
        val sent = runCatching { updateViews(context, id, null, false); true }.getOrDefault(false)
        return old && removed && sent
    }

    fun delete(context: Context, id: Int): Boolean = synchronized(lock) {
        val removed = runCatching {
            archive(context, id).delete()
            !archive(context, id).baseFile.exists()
        }.getOrDefault(false)
        state(context).edit().remove("index_$id").remove("time_$id").apply()
        removed
    }

    fun reconcile(context: Context, installed: IntArray) = synchronized(lock) {
        val regex = Regex("^raya_widget_studio_(\\d+)\\.zip(?:\\.new|\\.bak)?$")
        context.noBackupFilesDir.listFiles()?.mapNotNull { regex.matchEntire(it.name)?.groupValues?.get(1)?.toIntOrNull() }
            ?.distinct()?.filter { it !in installed }?.forEach { delete(context, it) }
    }

    fun requestPin(context: Context, copies: StudioCopies, authorized: () -> Boolean): Boolean {
        if (!validCopies(copies) || !RayaPhotoWidgetStore.canPin(context)) return false
        val token = UUID.randomUUID().toString()
        val pi = runCatching {
            PendingIntent.getBroadcast(context, 7350,
                Intent(context, RayaPhotoWidget::class.java).setAction(PIN_ACTION)
                    .setData(Uri.parse("raya-widget://studio-pin/$token")),
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_MUTABLE)
        }.getOrNull() ?: return false
        synchronized(lock) {
            pending?.copies?.photos?.forEach(Bitmap::recycle)
            pending = Pending(token, copies, SystemClock.elapsedRealtime() + PIN_TTL_MS, authorized)
        }
        val requested = runCatching { manager(context).requestPinAppWidget(component(context), null, pi) }.getOrDefault(false)
        if (!requested) {
            pi.cancel()
            synchronized(lock) { if (pending?.token == token) pending = null }
        } else mainHandler.postDelayed({
            synchronized(lock) {
                if (pending?.token == token) {
                    pending?.copies?.photos?.forEach(Bitmap::recycle)
                    pending = null
                }
            }
        }, PIN_TTL_MS)
        return requested
    }

    fun acceptPin(context: Context, token: String?, id: Int) {
        val request = synchronized(lock) {
            val candidate = pending ?: return
            if (candidate.token != token) return
            pending = null
            candidate
        }
        try {
            if (!acceptPhotoWidgetPin(request.token, token, SystemClock.elapsedRealtime(), request.expires, id, isBound(context, id))) return
            if (request.authorized()) publish(context, id, request.copies, request.authorized)
        } finally { request.copies.photos.forEach(Bitmap::recycle) }
    }

    fun refresh(context: Context, id: Int, auto: Boolean = false, step: Boolean = false) = synchronized(lock) {
        if (!isBound(context, id) || !hasArchive(context, id)) return@synchronized
        val opts = manager(context).getAppWidgetOptions(id)
        val rendered = readRendered(context, id, opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
            opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT), auto, step)
        try { updateViews(context, id, rendered?.first, rendered?.second == true) }
        finally { rendered?.first?.recycle() }
    }

    private fun readRendered(context: Context, id: Int, w: Int, h: Int, auto: Boolean, step: Boolean): Pair<Bitmap, Boolean>? =
        runCatching {
            ZipFile(archive(context, id).baseFile).use { zip ->
                val (spec, count) = readMeta(zip) ?: return@use null
                val sequence = spec.mode == WidgetPhotoMode.Sequence
                val state = state(context)
                val now = System.currentTimeMillis()
                val before = state.getLong("time_$id", now)
                val due = sequence && spec.intervalMinutes > 0 && auto && now >= before &&
                    now - before >= spec.intervalMinutes.toLong() * 60_000L
                val position = widgetSequencePosition(state.getInt("index_$id", 0), count, sequence && (step || due))
                val indices = if (spec.mode == WidgetPhotoMode.Collage) (0 until count).toList() else listOf(position)
                val photos = ArrayList<Bitmap>(indices.size)
                try {
                    for (i in indices) photos.add(readPhoto(zip, i) ?: return@use null)
                    val image = if (spec.mode == WidgetPhotoMode.Collage) renderStudioPhoto(photos, spec, 0, w, h)
                        else renderWidgetPhoto(photos.first(), spec.style, w, h)
                    if (step || due || now < before) state.edit().putInt("index_$id", position).putLong("time_$id", now).apply()
                    image to sequence
                } finally { photos.forEach(Bitmap::recycle) }
            }
        }.getOrNull()

    private fun updateViews(context: Context, id: Int, image: Bitmap?, showNext: Boolean) {
        val views = RemoteViews(context.packageName, R.layout.raya_photo_widget)
        views.setViewVisibility(R.id.raya_photo_widget_image, if (image == null) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.raya_photo_widget_empty, if (image == null) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.raya_photo_widget_next, if (image != null && showNext) View.VISIBLE else View.GONE)
        if (image == null) views.setImageViewResource(R.id.raya_photo_widget_image, android.R.color.transparent)
        else views.setImageViewBitmap(R.id.raya_photo_widget_image, image)
        val open = PendingIntent.getActivity(context, id, PhotoWidgetStudioActivity.editIntent(context, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.raya_photo_widget_root, open)
        val next = PendingIntent.getBroadcast(context, id,
            Intent(context, RayaPhotoWidget::class.java).setAction(NEXT_ACTION)
                .setData(Uri.parse("raya-widget://studio-next/$id")),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.raya_photo_widget_next, next)
        manager(context).updateAppWidget(id, views)
    }
}
