package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal data class RedactSource(
    val bitmap: Bitmap, val originalWidth: Int, val originalHeight: Int,
) {
    val resized: Boolean get() = bitmap.width != originalWidth || bitmap.height != originalHeight
}

internal class RedactUnsupported : IOException()
internal class RedactStopped : IOException()
internal class RedactStorage : IOException()

internal data class RedactSnapshot(val file: File, val originalWidth: Int, val originalHeight: Int)
internal data class RedactLoaded(val source: RedactSource, val snapshot: RedactSnapshot)
internal data class RedactPrepared(val file: File, val digest: String, val bytes: Long)

/** Private cache only. No original snapshot is published or handed to a share provider. */
internal class RedactWorkspace(context: Context) {
    val directory = File(context.cacheDir, "redact/${UUID.randomUUID()}")
    private var closed = false
    @Synchronized fun createFile(): File {
        if (closed) throw RedactStopped()
        if (!directory.exists() && !directory.mkdirs()) throw RedactStorage()
        if (directory.usableSpace < 64L * 1024 * 1024 ||
            directory.listFiles().orEmpty().sumOf { it.length() } >= 256L * 1024 * 1024) throw RedactStorage()
        return File.createTempFile("raya_", ".png", directory)
    }
    @Synchronized fun requireSpace() {
        if (closed) throw RedactStopped()
        if (directory.usableSpace < 64L * 1024 * 1024 ||
            directory.listFiles().orEmpty().sumOf { it.length() } > 256L * 1024 * 1024) throw RedactStorage()
    }
    @Synchronized fun close() {
        closed = true
        directory.deleteRecursively()
    }
}

/** Delete orphaned redact workspaces (process death left plaintext
 * snapshots in private cache). [keep] is the live draft workspace, if any;
 * callers must skip the sweep while another draft session is held. */
internal fun sweepRedactWorkspaces(context: Context, keep: File? = null) {
    val root = File(context.cacheDir, "redact")
    root.listFiles()?.forEach { child ->
        if (keep == null || child.canonicalPath != keep.canonicalPath) child.deleteRecursively()
    }
}

internal object RedactMedia {
    private val worker = Dispatchers.IO.limitedParallelism(1)

    private suspend fun checkRunning(stopRequested: () -> Boolean = { false }) {
        coroutineContext.ensureActive()
        if (stopRequested()) throw RedactStopped()
    }

    /** Decode one oriented still to a neutral opaque sRGB raster. */
    private fun loadOriginal(context: Context, uri: Uri): RedactSource {
        if (uri.scheme != "content") throw RedactUnsupported()
        var originalWidth = 0
        var originalHeight = 0
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)
        if (mime != null && !mime.startsWith("image/")) throw RedactUnsupported()
        val decoded = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            if (info.isAnimated) throw RedactUnsupported()
            originalWidth = info.size.width
            originalHeight = info.size.height
            val (width, height) = redactDecodeSize(originalWidth, originalHeight)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            decoder.setTargetSize(width, height)
        }
        try {
            if (Build.VERSION.SDK_INT >= 34) decoded.setGainmap(null)
            if (decoded.width.toLong() * decoded.height > REDACT_MAX_PIXELS ||
                decoded.width > REDACT_MAX_EDGE || decoded.height > REDACT_MAX_EDGE ||
                decoded.allocationByteCount > REDACT_MAX_PIXELS * 4) throw RedactUnsupported()
            val flat = Bitmap.createBitmap(decoded.width, decoded.height, Bitmap.Config.ARGB_8888)
            try {
                flat.eraseColor(Color.WHITE)
                Canvas(flat).drawBitmap(decoded, null, Rect(0, 0, flat.width, flat.height),
                    Paint().apply { isFilterBitmap = false })
                flat.setHasAlpha(false)
                return RedactSource(flat, originalWidth, originalHeight)
            } catch (error: Throwable) {
                flat.recycle()
                throw error
            }
        } finally {
            decoded.recycle()
        }
    }

    /** Snapshot selected bytes once, so later switching cannot silently change the image. */
    suspend fun open(context: Context, uri: Uri, workspace: RedactWorkspace): RedactLoaded =
        withContext(worker) {
            val source = loadOriginal(context, uri)
            var file: File? = null
            var success = false
            try {
                checkRunning()
                val target = workspace.createFile()
                file = target
                if (!target.outputStream().buffered().use { source.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) })
                    throw IOException("Cannot keep photo snapshot")
                workspace.requireSpace()
                checkRunning()
                success = true
                RedactLoaded(source, RedactSnapshot(target, source.originalWidth, source.originalHeight))
            } finally {
                if (!success) {
                    source.bitmap.recycle()
                    file?.delete()
                }
            }
        }

    suspend fun reopen(snapshot: RedactSnapshot): RedactSource = withContext(worker) {
        // Bounds dulu: snapshot terganti/rusak berdimensi raksasa harus
        // ditolak sebelum alokasi piksel, bukan sesudahnya.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(snapshot.file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 ||
            bounds.outWidth.toLong() * bounds.outHeight > REDACT_MAX_PIXELS) {
            throw RedactUnsupported()
        }
        val bitmap = BitmapFactory.decodeFile(snapshot.file.path, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: throw RedactUnsupported()
        if (bitmap.width.toLong() * bitmap.height > REDACT_MAX_PIXELS ||
            bitmap.allocationByteCount > REDACT_MAX_PIXELS * 4) {
            bitmap.recycle()
            throw RedactUnsupported()
        }
        RedactSource(bitmap, snapshot.originalWidth, snapshot.originalHeight)
    }

    /** One renderer for the actual preview and the prepared, exported bytes. */
    suspend fun render(source: RedactSource, regions: List<RedactRegion>): Bitmap = withContext(worker) {
        require(regions.size <= REDACT_MAX_BOXES)
        if (regions.isEmpty()) return@withContext source.bitmap
        val input = source.bitmap
        val width = input.width
        val height = input.height
        val output = input.copy(Bitmap.Config.ARGB_8888, true) ?: throw RedactStorage()
        var success = false
        try {
            output.setHasAlpha(false)
            val canvas = Canvas(output)
            for (region in redactRenderOrder(regions)) {
                checkRunning()
                val mask = filledMask(region, width, height)
                if (region.effect == RedactEffect.Solid) {
                    // Source replacement, not a transparent overlay. No antialiased edge pixels.
                    canvas.drawPath(mask, Paint().apply {
                        color = Color.BLACK
                        isAntiAlias = false
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
                    })
                } else {
                    val bounds = region.box.pixelBounds(width, height)
                    val crop = Rect(bounds.left, bounds.top, bounds.right, bounds.bottom)
                    val (sampleWidth, sampleHeight) = redactEffectGrid(crop.width(), crop.height(), region.strength)
                    val sample = Bitmap.createBitmap(sampleWidth, sampleHeight, Bitmap.Config.ARGB_8888)
                    try {
                        // Downsample from the flattened original. Smooth or block upsampling
                        // is identical in the preview and the exported image.
                        Canvas(sample).drawBitmap(input, crop, Rect(0, 0, sampleWidth, sampleHeight),
                            Paint().apply { isFilterBitmap = true })
                        val saved = canvas.save()
                        try {
                            canvas.clipPath(mask)
                            canvas.drawBitmap(sample, null, crop, Paint().apply {
                                isFilterBitmap = region.effect == RedactEffect.Blur
                                isAntiAlias = false
                            })
                        } finally {
                            canvas.restoreToCount(saved)
                        }
                    } finally { sample.recycle() }
                }
            }
            checkRunning()
            success = true
            output
        } finally { if (!success) output.recycle() }
    }

    private fun filledMask(region: RedactRegion, width: Int, height: Int): Path {
        val bounds = region.box.pixelBounds(width, height)
        val rect = RectF(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat())
        return Path().apply {
            when (region.shape) {
                RedactShape.Rectangle -> addRect(rect, Path.Direction.CW)
                RedactShape.Oval -> addOval(rect, Path.Direction.CW)
                RedactShape.Brush -> {
                    val points = region.brushPoints.map(region::brushPoint)
                    val diameter = (region.brushRatio * min(
                        (region.box.right - region.box.left) * width,
                        (region.box.bottom - region.box.top) * height,
                    ) + 2f).coerceAtLeast(2f)
                    if (points.size == 1) addCircle(points[0].x * width, points[0].y * height,
                        diameter / 2f, Path.Direction.CW)
                    else {
                        val line = Path().apply {
                            moveTo(points[0].x * width, points[0].y * height)
                            for (point in points.drop(1)) lineTo(point.x * width, point.y * height)
                        }
                        Paint().apply {
                            style = Paint.Style.STROKE
                            strokeWidth = diameter
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                            isAntiAlias = false
                        }.getFillPath(line, this)
                    }
                }
            }
        }
    }

    /** Stage the exact reviewed raster, sanitize the new PNG, and record its digest. */
    suspend fun prepare(rendered: Bitmap, workspace: RedactWorkspace, stopRequested: () -> Boolean): RedactPrepared =
        withContext(worker) {
            val file = workspace.createFile()
            var success = false
            try {
                checkRunning(stopRequested)
                if (!file.outputStream().buffered().use { rendered.compress(Bitmap.CompressFormat.PNG, 100, it) } ||
                    !sanitizeFreshEncodedImage(file, "image/png")) throw IOException("Privacy check failed")
                workspace.requireSpace()
                checkRunning(stopRequested)
                val digest = digest(file)
                success = true
                RedactPrepared(file, digest, file.length())
            } finally { if (!success) file.delete() }
        }

    /** Publish only byte-identical reviewed PNG, with pending-provider checksum readback. */
    suspend fun publish(context: Context, prepared: RedactPrepared, stopRequested: () -> Boolean): Uri =
        withContext(worker) {
            checkRunning(stopRequested)
            if (prepared.bytes <= 0 || prepared.file.length() != prepared.bytes ||
                digest(prepared.file) != prepared.digest ||
                !prepared.file.inputStream().use { isCleanImageContainer(it, "image/png") })
                throw IOException("Reviewed copy is missing or changed")
            val resolver = context.contentResolver
            var destination: Uri? = null
            var published = false
            try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "Raya-Redacted-${UUID.randomUUID().toString().take(12)}.png")
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Raya")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                    ?: throw IOException("Cannot create redacted copy")
                destination = uri
                val writtenHash = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(64 * 1024)
                var bytes = 0L
                resolver.openOutputStream(uri, "w")?.use { stream ->
                    prepared.file.inputStream().use { input ->
                        while (true) {
                            checkRunning(stopRequested)
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            stream.write(buffer, 0, count)
                            writtenHash.update(buffer, 0, count)
                            bytes += count
                            if (bytes > prepared.bytes) throw IOException("Copy changed")
                        }
                    }
                } ?: throw IOException("Cannot write copy")
                if (bytes != prepared.bytes || writtenHash.digest().toHex() != prepared.digest)
                    throw IOException("Copy changed")
                val actualHash = MessageDigest.getInstance("SHA-256")
                bytes = 0
                resolver.openInputStream(uri)?.use { input ->
                    while (true) {
                        checkRunning(stopRequested)
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        actualHash.update(buffer, 0, count)
                        bytes += count
                        if (bytes > prepared.bytes) throw IOException("Readback changed")
                    }
                } ?: throw IOException("Cannot verify saved copy")
                if (bytes != prepared.bytes || actualHash.digest().toHex() != prepared.digest)
                    throw IOException("Readback changed")
                checkRunning(stopRequested)
                if (resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                        null, null) != 1) throw IOException("Cannot publish copy")
                published = true
                uri
            } finally {
                if (!published) destination?.let { pending ->
                    withContext(NonCancellable) { runCatching { resolver.delete(pending, null, null) } }
                }
            }
        }

    private suspend fun digest(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        file.inputStream().use { input ->
            while (true) {
                checkRunning()
                val count = input.read(buffer)
                if (count < 0) break
                if (count > 0) digest.update(buffer, 0, count)
            }
        }
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
