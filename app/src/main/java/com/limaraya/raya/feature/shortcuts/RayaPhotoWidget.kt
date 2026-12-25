package com.limaraya.raya.feature.shortcuts

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AtomicFile
import android.view.View
import android.widget.RemoteViews
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

internal fun MediaItem.isWidgetPhotoEligible(): Boolean = canExportWidgetPhoto(
    id, key, dateAddedSec, mimeType, trashed, isVideo, isAnimated, needsExternalDecoder, rawFormat != null,
)

/** Decode only an explicitly selected still; never enumerate/query the library. */
internal fun decodeWidgetPhoto(context: Context, item: MediaItem): Bitmap? = runCatching {
    if (!item.isWidgetPhotoEligible()) return@runCatching null
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, item.uri)) { decoder, info, _ ->
        require(!info.isAnimated)
        val size = photoWidgetDecodeSize(info.size.width, info.size.height) ?: error("Invalid photo dimensions")
        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
        decoder.setMemorySizePolicy(ImageDecoder.MEMORY_POLICY_LOW_RAM)
        decoder.setTargetSize(size.first, size.second)
    }.takeIf { it.width in 1..PHOTO_WIDGET_MAX_EDGE && it.height in 1..PHOTO_WIDGET_MAX_EDGE }
}.getOrNull()

internal data class PhotoWidgetSlot(val id: Int, val style: PhotoWidgetStyle, val hasPhoto: Boolean)

/**
 * Every placed widget has its own explicitly exported, metadata-free still.
 * Pending pin photos stay in RAM, never written until the host accepts.
 * The home-screen export remains visible outside Raya and launcher caches
 * may outlive the app's local copy.
 */
internal object RayaPhotoWidgetStore {
    private val lock = Any()
    private fun component(context: Context) = ComponentName(context, RayaPhotoWidget::class.java)
    private fun manager(context: Context) = AppWidgetManager.getInstance(context)
    private fun ids(context: Context): IntArray? = runCatching {
        manager(context).getAppWidgetIds(component(context))
    }.getOrNull()
    private fun legacy(context: Context) = AtomicFile(File(context.noBackupFilesDir, "raya_widget_photo.jpg"))
    private fun file(context: Context, id: Int, style: PhotoWidgetStyle) =
        AtomicFile(File(context.noBackupFilesDir, "raya_widget_${id}_${style.storageKey}.jpg"))

    // Only one pending photo; a new request supersedes the previous request.
    private data class Pin(val token: String, val bitmap: Bitmap, val style: PhotoWidgetStyle,
                           val expires: Long, val stillAuthorized: () -> Boolean)
    private var pendingPin: Pin? = null
    private const val PIN_TTL = 120_000L
    internal const val PIN_ACTION = "com.limaraya.raya.action.WIDGET_PINNED"
    private val handler = Handler(Looper.getMainLooper())

    fun canPin(context: Context): Boolean = runCatching { manager(context).isRequestPinAppWidgetSupported }.getOrDefault(false)

    /** True only means the launcher received the request. It can still decline silently. */
    fun requestPin(context: Context, bitmap: Bitmap?, style: PhotoWidgetStyle,
                   pinValidation: (() -> Boolean)? = null, authorized: () -> Boolean): Boolean {
        if (!canPin(context) || !authorized()) return false
        if (bitmap != null && (bitmap.isRecycled || bitmap.width !in 1..PHOTO_WIDGET_MAX_EDGE ||
                bitmap.height !in 1..PHOTO_WIDGET_MAX_EDGE)) return false
        val token = UUID.randomUUID().toString()
        synchronized(lock) {
            pendingPin?.bitmap?.recycle()
            pendingPin = bitmap?.let { Pin(token, it, style, SystemClock.elapsedRealtime() + PIN_TTL,
                pinValidation ?: authorized) }
        }
        val callback = try {
            bitmap?.let {
                val intent = Intent(context, RayaPhotoWidget::class.java)
                    .setAction(PIN_ACTION).setData(Uri.parse("raya-widget://pin/$token"))
                PendingIntent.getBroadcast(context, 7339, intent,
                    PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_MUTABLE)
            }
        } catch (_: Exception) {
            synchronized(lock) { if (pendingPin?.token == token) pendingPin = null }
            return false
        }
        val requested = runCatching {
            manager(context).requestPinAppWidget(component(context), null, callback)
        }.getOrDefault(false)
        if (!requested) {
            callback?.cancel()
            synchronized(lock) { if (pendingPin?.token == token) pendingPin = null }
        } else if (bitmap != null) {
            handler.postDelayed({
                synchronized(lock) {
                    if (pendingPin?.token == token) {
                        pendingPin?.bitmap?.recycle()
                        pendingPin = null
                    }
                }
            }, PIN_TTL)
        }
        return requested
    }

    /** The explicit one-shot callback gets the ID supplied by Android's launcher host. */
    fun acceptPin(context: Context, token: String?, id: Int) {
        synchronized(lock) {
            val pin = pendingPin ?: return
            if (pin.token != token) return
            pendingPin = null
            try {
                if (!acceptPhotoWidgetPin(pin.token, token, SystemClock.elapsedRealtime(), pin.expires,
                        id, validId(context, id))) return
                if (!runCatching(pin.stillAuthorized).getOrDefault(false)) return
                publish(context, id, pin.bitmap, pin.style, pin.stillAuthorized)
            } finally { pin.bitmap.recycle() }
        }
    }

    private fun validId(context: Context, id: Int): Boolean = runCatching {
        id in (ids(context) ?: return@runCatching false) &&
            manager(context).getAppWidgetInfo(id)?.provider == component(context)
    }.getOrDefault(false)

    fun slots(context: Context): List<PhotoWidgetSlot>? = synchronized(lock) {
        val installed = ids(context) ?: return@synchronized null
        if (!migrateLocked(context, installed)) return@synchronized null
        installed.sorted().map { id ->
            val current = currentFile(context, id)
            PhotoWidgetSlot(id, current?.first ?: PhotoWidgetStyle.Rounded, current != null)
        }
    }

    private fun currentFile(context: Context, id: Int): Pair<PhotoWidgetStyle, AtomicFile>? =
        PhotoWidgetStyle.entries.map { it to file(context, id, it) }
            .filter { (_, f) -> f.baseFile.isFile && f.baseFile.length() in 1..PHOTO_WIDGET_MAX_FILE_BYTES.toLong() }
            .maxByOrNull { (_, f) -> f.baseFile.lastModified() }

    /** Previous versions intentionally showed the same copy on all placed widgets. */
    private fun migrateLocked(context: Context, installed: IntArray): Boolean {
        val old = legacy(context)
        if (!old.baseFile.isFile) return true
        val bitmap = readLocked(old)
        if (bitmap == null || installed.isEmpty()) {
            return runCatching { old.delete(); !old.baseFile.exists() }.getOrDefault(false)
        }
        val migrated = try {
            installed.map { id ->
                currentFile(context, id) != null || writeLocked(file(context, id, PhotoWidgetStyle.Rounded), bitmap) { true }
            }.all { it }
        } finally { bitmap.recycle() }
        // Do not clear or replace an individual copy until the old shared file
        // is gone, otherwise migration could recreate the removed photo.
        return migrated && runCatching { old.delete(); !old.baseFile.exists() }.getOrDefault(false)
    }

    private fun writeLocked(output: AtomicFile, bitmap: Bitmap, authorized: () -> Boolean): Boolean = runCatching {
        val stream = output.startWrite()
        try {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 84, stream)) error("Photo encode failed")
            if (stream.channel.size() !in 1..PHOTO_WIDGET_MAX_FILE_BYTES.toLong()) error("Photo copy is too large")
            if (!authorized()) error("Photo access changed")
            output.finishWrite(stream)
        } catch (e: Exception) {
            output.failWrite(stream)
            throw e
        }
        output.baseFile.length() in 1..PHOTO_WIDGET_MAX_FILE_BYTES.toLong()
    }.getOrDefault(false)

    /** Caller rechecks current gallery authorization before and during export. */
    fun publish(context: Context, id: Int, bitmap: Bitmap, style: PhotoWidgetStyle, authorized: () -> Boolean): Boolean = synchronized(lock) {
        if (!authorized() || !validId(context, id) || bitmap.isRecycled ||
            bitmap.width !in 1..PHOTO_WIDGET_MAX_EDGE || bitmap.height !in 1..PHOTO_WIDGET_MAX_EDGE) return@synchronized false
        val installed = ids(context) ?: return@synchronized false
        if (!migrateLocked(context, installed)) return@synchronized false
        val output = file(context, id, style)
        val previous = currentFile(context, id)
        val previousImage = previous?.second?.let(::readLocked)
        if (!writeLocked(output, bitmap) { authorized() && validId(context, id) }) {
            previousImage?.recycle()
            return@synchronized false
        }
        val delivered = runCatching {
            if (!authorized() || !validId(context, id)) error("Widget or photo access changed")
            updateLocked(context, id, bitmap, style)
            PhotoWidgetStyle.entries.filter { it != style }.forEach {
                val old = file(context, id, it)
                old.delete()
                if (old.baseFile.exists()) error("Previous widget copy could not be removed")
            }
            true
        }.getOrDefault(false)
        if (!delivered) {
            // Restore the previous independently authorised copy, or go neutral.
            deleteLocked(context, id)
            val restored = previous != null && previousImage != null && validId(context, id) &&
                writeLocked(file(context, id, previous.first), previousImage) { validId(context, id) }
            runCatching { updateLocked(context, id, if (restored) previousImage else null,
                previous?.first ?: PhotoWidgetStyle.Rounded) }
        }
        previousImage?.recycle()
        delivered
    }

    fun readLegacyCopy(context: Context, id: Int): Pair<PhotoWidgetStyle, Bitmap>? = synchronized(lock) {
        val installed = ids(context) ?: return@synchronized null
        if (id !in installed || !migrateLocked(context, installed)) return@synchronized null
        val old = currentFile(context, id) ?: return@synchronized null
        readLocked(old.second)?.let { old.first to it }
    }

    fun discardLegacy(context: Context, id: Int): Boolean = synchronized(lock) {
        val installed = ids(context) ?: return@synchronized false
        if (!migrateLocked(context, installed)) return@synchronized false
        deleteLocked(context, id)
    }

    fun restyle(context: Context, id: Int, style: PhotoWidgetStyle): Boolean = synchronized(lock) {
        val selected = currentFile(context, id) ?: return@synchronized false
        val bitmap = readLocked(selected.second) ?: return@synchronized false
        // Already exported by this user, no gallery access required.
        try { publish(context, id, bitmap, style) { true } }
        finally { bitmap.recycle() }
    }

    fun clear(context: Context, id: Int): Boolean = synchronized(lock) {
        if (!validId(context, id)) return@synchronized false
        val installed = ids(context) ?: return@synchronized false
        if (!migrateLocked(context, installed)) return@synchronized false
        val removed = deleteLocked(context, id)
        val delivered = runCatching { updateLocked(context, id, null, PhotoWidgetStyle.Rounded); true }.getOrDefault(false)
        removed && delivered
    }

    private fun deleteLocked(context: Context, id: Int): Boolean =
        PhotoWidgetStyle.entries.map { style ->
            val output = file(context, id, style)
            runCatching { output.delete(); !output.baseFile.exists() }.getOrDefault(false)
        }.all { it }

    fun deleted(context: Context, removed: IntArray) = synchronized(lock) {
        removed.forEach { deleteLocked(context, it) }
        refresh(context)
    }

    fun refresh(context: Context, auto: Boolean = false) = synchronized(lock) {
        val installed = ids(context) ?: return@synchronized
        if (!migrateLocked(context, installed)) return@synchronized
        // Reconcile abandoned copies even if a launcher skipped onDeleted.
        val regex = Regex("^raya_widget_(\\d+)_(rounded|bloom|circle|print|star|heart|oval)\\.jpg(?:\\.bak|\\.new)?$")
        context.noBackupFilesDir.listFiles()?.mapNotNull { regex.matchEntire(it.name)?.groupValues?.get(1)?.toIntOrNull() }
            ?.distinct()?.filter { it !in installed }?.forEach { deleteLocked(context, it) }
        PhotoWidgetStudioStore.reconcile(context, installed)
        installed.forEach { id ->
            if (PhotoWidgetStudioStore.hasArchive(context, id)) {
                runCatching { PhotoWidgetStudioStore.refresh(context, id, auto) }
                return@forEach
            }
            val selected = currentFile(context, id)
            val image = selected?.second?.let(::readLocked)
            try { runCatching { updateLocked(context, id, image, selected?.first ?: PhotoWidgetStyle.Rounded) } }
            finally { image?.recycle() }
        }
    }

    private fun readLocked(output: AtomicFile): Bitmap? {
        val base = output.baseFile
        if (!base.isFile || base.length() !in 1..PHOTO_WIDGET_MAX_FILE_BYTES.toLong()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(base.path, bounds)
        if (bounds.outWidth !in 1..PHOTO_WIDGET_MAX_EDGE || bounds.outHeight !in 1..PHOTO_WIDGET_MAX_EDGE) return null
        return BitmapFactory.decodeFile(base.path)
    }

    private fun updateLocked(context: Context, id: Int, image: Bitmap?, style: PhotoWidgetStyle) {
        val manager = manager(context)
        val opts = manager.getAppWidgetOptions(id)
        val views = RemoteViews(context.packageName, R.layout.raya_photo_widget)
        views.setViewVisibility(R.id.raya_photo_widget_image, if (image != null) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.raya_photo_widget_empty, if (image == null) View.VISIBLE else View.GONE)
        val render = image?.let {
            renderWidgetPhoto(it, style, opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
                opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT))
        }
        if (render != null) views.setImageViewBitmap(R.id.raya_photo_widget_image, render)
        else views.setImageViewResource(R.id.raya_photo_widget_image, android.R.color.transparent)
        views.setViewVisibility(R.id.raya_photo_widget_next, View.GONE)
        val open = PendingIntent.getActivity(context, id, PhotoWidgetStudioActivity.editIntent(context, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.raya_photo_widget_root, open)
        try { manager.updateAppWidget(id, views) }
        finally { render?.recycle() }
    }
}

/** Same component as the previous version; existing placed widgets stay installed. */
class RayaPhotoWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == PhotoWidgetStudioStore.PIN_ACTION) {
            async(context) { app ->
                PhotoWidgetStudioStore.acceptPin(app, intent.data?.lastPathSegment,
                    intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID))
            }
            return
        }
        if (intent.action == PhotoWidgetStudioStore.NEXT_ACTION) {
            async(context) { app -> intent.data?.lastPathSegment?.toIntOrNull()?.let {
                PhotoWidgetStudioStore.refresh(app, it, step = true)
            } }
            return
        }
        if (intent.action == RayaPhotoWidgetStore.PIN_ACTION) {
            async(context) { app ->
                RayaPhotoWidgetStore.acceptPin(app, intent.data?.lastPathSegment,
                    intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID))
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) =
        async(context) { RayaPhotoWidgetStore.refresh(it, auto = true) }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) =
        async(context) { RayaPhotoWidgetStore.refresh(it) }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) =
        async(context) { app ->
            appWidgetIds.forEach { PhotoWidgetStudioStore.delete(app, it) }
            RayaPhotoWidgetStore.deleted(app, appWidgetIds)
        }

    override fun onDisabled(context: Context) = async(context) { RayaPhotoWidgetStore.refresh(it) }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) =
        async(context) { app ->
            PhotoWidgetStudioStore.restore(app, oldWidgetIds, newWidgetIds)
            RayaPhotoWidgetStore.refresh(app)
        }

    private fun async(context: Context, work: (Context) -> Unit) {
        val pending = goAsync()
        executor.execute {
            try { runCatching { work(context.applicationContext) } }
            finally { pending?.finish() }
        }
    }

    private companion object { val executor = Executors.newSingleThreadExecutor() }
}
