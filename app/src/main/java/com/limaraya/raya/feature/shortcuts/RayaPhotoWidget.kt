package com.limaraya.raya.feature.shortcuts

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.util.AtomicFile
import android.view.View
import android.widget.RemoteViews
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import java.io.File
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

/**
 * One deliberately exported, re-encoded still shared by all of this provider's
 * instances. It contains no URI/EXIF/metadata and never accesses MediaStore.
 * Atomic file is excluded from backup. A launcher can cache old RemoteViews;
 * this independent home-screen export is not covered by Raya's app lock.
 */
internal object RayaPhotoWidgetStore {
    private val lock = Any()
    private fun component(context: Context) = ComponentName(context, RayaPhotoWidget::class.java)
    private fun manager(context: Context) = AppWidgetManager.getInstance(context)
    private fun file(context: Context) = AtomicFile(File(context.noBackupFilesDir, "raya_widget_photo.jpg"))

    fun installed(context: Context): Boolean = runCatching {
        manager(context).getAppWidgetIds(component(context)).isNotEmpty()
    }.getOrDefault(false)

    fun pinNeutral(context: Context): Boolean = runCatching {
        val manager = manager(context)
        // No staged photo or private copy when the user may cancel a pin request.
        manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(component(context), null, null)
    }.getOrDefault(false)

    fun canPin(context: Context): Boolean = runCatching { manager(context).isRequestPinAppWidgetSupported }.getOrDefault(false)

    fun hasPhoto(context: Context): Boolean = synchronized(lock) {
        val base = file(context).baseFile
        base.isFile && base.length() in 1..PHOTO_WIDGET_MAX_FILE_BYTES.toLong()
    }

    /** Caller rechecks authorization immediately before invoking this IO operation. */
    fun publish(context: Context, bitmap: Bitmap, authorized: () -> Boolean): Boolean = synchronized(lock) {
        if (!authorized() || !installed(context) || bitmap.isRecycled ||
            bitmap.width !in 1..PHOTO_WIDGET_MAX_EDGE || bitmap.height !in 1..PHOTO_WIDGET_MAX_EDGE) return@synchronized false
        val output = file(context)
        val wrote = runCatching {
            val stream = output.startWrite()
            try {
                // Re-encoding only pixels drops source metadata and history.
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 84, stream)) error("Photo encode failed")
                if (!authorized() || !installed(context)) error("Photo access changed")
                output.finishWrite(stream)
            } catch (e: Exception) {
                output.failWrite(stream)
                throw e
            }
            output.baseFile.length() in 1..PHOTO_WIDGET_MAX_FILE_BYTES.toLong()
        }.getOrDefault(false)
        if (!wrote) return@synchronized false
        val delivered = runCatching {
            if (!authorized() || !installed(context)) error("Widget or photo access changed")
            updateLocked(context, bitmap)
            true
        }.getOrDefault(false)
        if (!delivered) {
            output.delete()
            runCatching { updateLocked(context, null) }
        }
        delivered
    }

    /** Delete local copy, send neutral view. Launcher cache removal is not guaranteed. */
    fun clear(context: Context): Boolean = synchronized(lock) {
        val output = file(context)
        val removed = runCatching { output.delete(); !output.baseFile.exists() }.getOrDefault(false)
        val delivered = runCatching { updateLocked(context, null); true }.getOrDefault(false)
        removed && delivered
    }

    fun refresh(context: Context) = synchronized(lock) {
        if (!installed(context)) {
            // Last widget gone (including launcher restoration/removal).
            runCatching { file(context).delete() }
        } else {
            runCatching { updateLocked(context, readLocked(context)) }
        }
    }

    private fun readLocked(context: Context): Bitmap? {
        val base = file(context).baseFile
        if (!base.isFile || base.length() !in 1..PHOTO_WIDGET_MAX_FILE_BYTES.toLong()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(base.path, bounds)
        if (bounds.outWidth !in 1..PHOTO_WIDGET_MAX_EDGE || bounds.outHeight !in 1..PHOTO_WIDGET_MAX_EDGE) return null
        return BitmapFactory.decodeFile(base.path)
    }

    private fun updateLocked(context: Context, image: Bitmap?) {
        val ids = manager(context).getAppWidgetIds(component(context))
        if (ids.isEmpty()) return
        val views = RemoteViews(context.packageName, R.layout.raya_photo_widget)
        views.setViewVisibility(R.id.raya_photo_widget_image, if (image != null) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.raya_photo_widget_empty, if (image == null) View.VISIBLE else View.GONE)
        if (image != null) views.setImageViewBitmap(R.id.raya_photo_widget_image, image)
        // Explicitly blank the ImageView action when clearing; no URI is handed
        // to the host. The launcher may nevertheless retain old screenshots.
        else views.setImageViewResource(R.id.raya_photo_widget_image, android.R.color.transparent)
        val open = PendingIntent.getActivity(context, 7338, QuickLink.Moments.openIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.raya_photo_widget_root, open)
        manager(context).updateAppWidget(ids, views)
    }
}

/** Separate provider: the existing public shortcut widget remains unchanged. */
class RayaPhotoWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refreshAsync(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        refreshAsync(context)
    }

    override fun onDisabled(context: Context) {
        refreshAsync(context)
    }

    private fun refreshAsync(context: Context) {
        val pending = goAsync()
        executor.execute {
            try { RayaPhotoWidgetStore.refresh(context.applicationContext) }
            finally { pending?.finish() }
        }
    }

    private companion object { val executor = Executors.newSingleThreadExecutor() }
}
