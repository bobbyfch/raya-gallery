package com.limaraya.raya.data

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OnnxValue
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.nio.FloatBuffer
import java.security.DigestInputStream
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal enum class SensitiveAssessment { Clear, Sensitive, Unavailable }

internal data class SensitiveConfig(
    val hasModel: Boolean = false,
    val enabled: Boolean = false,
    val generation: Long = 0,
)

/** Private, on-device only. One interpreter / decode pass at any given time. */
internal object SensitivePreviewStore {
    private const val modelFile = "sensitive-v3-320n.onnx"
    private const val modelBytesLimit = 16L * 1024 * 1024
    private val gate = Mutex()
    private val configuration = MutableStateFlow(SensitiveConfig())
    val config = configuration.asStateFlow()
    private var session: OrtSession? = null
    private var sessionGeneration = -1L
    private val cache = object : LinkedHashMap<String, SensitiveAssessment>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SensitiveAssessment>?): Boolean =
            size > 2_048
    }
    @Volatile private var started = false

    @Synchronized
    fun initialize(context: Context) {
        if (started) return
        val hasModel = context.filesDir.resolve(modelFile).isFile
        val enabled = hasModel && settings(context).getBoolean("enabled", false)
        configuration.value = SensitiveConfig(hasModel, enabled)
        started = true
    }

    private fun settings(context: Context) = context.getSharedPreferences("sensitive_previews", Context.MODE_PRIVATE)

    suspend fun setEnabled(context: Context, enabled: Boolean) = withContext(Dispatchers.IO) {
        gate.withLock {
            val old = configuration.value
            val new = enabled && old.hasModel
            settings(context).edit().putBoolean("enabled", new).apply()
            if (old.enabled != new) {
                session?.close()
                session = null
                cache.clear()
                configuration.value = old.copy(enabled = new, generation = old.generation + 1)
            }
        }
    }

    suspend fun importModel(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        gate.withLock {
            val target = context.filesDir.resolve(modelFile)
            val candidate = File.createTempFile("sensitive-", ".onnx", context.filesDir)
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                val imported = context.contentResolver.openInputStream(uri)?.use { raw ->
                    DigestInputStream(raw, digest).use { stream ->
                        candidate.outputStream().use { output ->
                            val buffer = ByteArray(32 * 1024)
                            var total = 0L
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val n = stream.read(buffer)
                                if (n < 0) break
                                total += n
                                require(total <= modelBytesLimit)
                                output.write(buffer, 0, n)
                            }
                        }
                    }
                    true
                } ?: false
                if (!imported) return@withLock false
                val fingerprint = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
                if (fingerprint !in approvedModels) return@withLock false
                // Require matching shapes and validate the decoder with a synthetic flat image.
                // This also catches unavailable native libraries or invalid weights on import.
                open(candidate).use { engine ->
                    val probe = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
                    try {
                        probe.eraseColor(Color.GRAY)
                        if (predict(engine, probe) != false) return@withLock false
                    } finally {
                        probe.recycle()
                    }
                }
                currentCoroutineContext().ensureActive()
                java.nio.file.Files.move(
                    candidate.toPath(), target.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                )
                session?.close()
                session = null
                cache.clear()
                val old = configuration.value
                configuration.value = old.copy(hasModel = true, generation = old.generation + 1)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            } catch (_: LinkageError) {
                false
            } finally {
                candidate.delete()
            }
        }
    }

    suspend fun forgetModel(context: Context) = withContext(Dispatchers.IO) {
        gate.withLock {
            settings(context).edit().putBoolean("enabled", false).apply()
            session?.close()
            session = null
            cache.clear()
            val file = context.filesDir.resolve(modelFile)
            file.delete()
            configuration.value = SensitiveConfig(hasModel = file.isFile, generation = configuration.value.generation + 1)
        }
    }

    suspend fun analyze(context: Context, item: MediaItem, generation: Long): SensitiveAssessment =
        withContext(Dispatchers.IO) {
            gate.withLock {
                val active = configuration.value
                if (!active.enabled || active.generation != generation) return@withLock SensitiveAssessment.Unavailable
                val key = "${item.key}#${item.sizeBytes}#${item.sortTimeMs}#${item.durationMs}"
                cache[key]?.let { return@withLock it }
                try {
                    val engine = when {
                        session != null && sessionGeneration == generation -> checkNotNull(session)
                        else -> {
                            session?.close()
                            session = null
                            open(context.filesDir.resolve(modelFile)).also {
                                session = it
                                sessionGeneration = generation
                            }
                        }
                    }
                    val prediction = if (item.isVideo) analyzeVideo(context, item, engine) else analyzeImage(context, item, engine)
                    val assessment = when (prediction) {
                        true -> SensitiveAssessment.Sensitive
                        false -> SensitiveAssessment.Clear
                        null -> SensitiveAssessment.Unavailable
                    }
                    if (assessment != SensitiveAssessment.Unavailable) cache[key] = assessment
                    assessment
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    SensitiveAssessment.Unavailable
                } catch (_: LinkageError) {
                    SensitiveAssessment.Unavailable
                }
            }
        }

    private fun open(file: File): OrtSession {
        val env = OrtEnvironment.getEnvironment()
        val engine = OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(1)
            options.setInterOpNumThreads(1)
            env.createSession(file.absolutePath, options)
        }
        try {
            val input = engine.inputInfo.values.single().info as TensorInfo
            val output = engine.outputInfo.values.single().info as TensorInfo
            val side = SensitivePreviewLogic.inputSide.toLong()
            require(input.type == OnnxJavaType.FLOAT && SensitivePreviewLogic.acceptsShape(input.shape, longArrayOf(1, 3, side, side)))
            require(output.type == OnnxJavaType.FLOAT && SensitivePreviewLogic.acceptsShape(
                output.shape, longArrayOf(1, SensitivePreviewLogic.outputs.toLong(), SensitivePreviewLogic.anchors.toLong()),
            ))
            return engine
        } catch (e: Exception) {
            engine.close()
            throw e
        }
    }

    private fun analyzeImage(context: Context, item: MediaItem, engine: OrtSession): Boolean? {
        if (item.isGif || item.needsExternalDecoder) return null
        val decoded = ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.contentResolver, item.uri)) { decoder, info, _ ->
            // Animated WebP, GIF, or HEIF cannot be certified by their first frame.
            if (info.isAnimated) throw IllegalArgumentException("Animated image")
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val size = info.size
            val maxSide = maxOf(size.width, size.height)
            val scale = (SensitivePreviewLogic.inputSide.toFloat() / maxSide).coerceAtMost(1f)
            decoder.setTargetSize((size.width * scale).roundToInt().coerceAtLeast(1), (size.height * scale).roundToInt().coerceAtLeast(1))
        }
        val bitmap = (decoded as? android.graphics.drawable.BitmapDrawable)?.bitmap ?: return null
        return try {
            predict(engine, bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun analyzeVideo(context: Context, item: MediaItem, engine: OrtSession): Boolean? {
        val times = SensitivePreviewLogic.videoSampleUs(item.durationMs)
        if (times.isEmpty()) return null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, item.uri)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
            if (width <= 0 || height <= 0) return null
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val (orientedWidth, orientedHeight) = if (rotation == 90 || rotation == 270) height to width else width to height
            val scale = (SensitivePreviewLogic.inputSide.toFloat() / maxOf(width, height)).coerceAtMost(1f)
            var unknown = false
            for (time in times) {
                currentCoroutineContext().ensureActive()
                val bitmap = retriever.getScaledFrameAtTime(
                    time, MediaMetadataRetriever.OPTION_CLOSEST,
                    (orientedWidth * scale).roundToInt().coerceAtLeast(1),
                    (orientedHeight * scale).roundToInt().coerceAtLeast(1),
                )
                if (bitmap == null) {
                    unknown = true
                    continue
                }
                val result = try { predict(engine, bitmap) } finally { bitmap.recycle() }
                if (result == true) return true
                if (result == null) unknown = true
            }
            return if (unknown) null else false
        } finally {
            retriever.release()
        }
    }

    private fun predict(engine: OrtSession, bitmap: Bitmap): Boolean? {
        val side = SensitivePreviewLogic.inputSide
        val output = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(side * side)
        try {
            val factor = side.toFloat() / maxOf(bitmap.width, bitmap.height)
            Canvas(output).apply {
                drawColor(Color.BLACK)
                drawBitmap(bitmap, null, RectF(0f, 0f, bitmap.width * factor, bitmap.height * factor), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            output.getPixels(pixels, 0, side, 0, 0, side, side)
        } finally {
            output.recycle()
        }
        val values = FloatArray(pixels.size * 3)
        for (index in pixels.indices) {
            val pixel = pixels[index]
            values[index] = Color.red(pixel) / 255f
            values[index + pixels.size] = Color.green(pixel) / 255f
            values[index + pixels.size * 2] = Color.blue(pixel) / 255f
        }
        val inputShape = longArrayOf(1, 3, side.toLong(), side.toLong())
        OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(values), inputShape).use { input ->
            engine.run(mapOf<String, OnnxTensor>(engine.inputNames.single() to input)).use { result ->
                val value: OnnxValue = result[0]
                val batch = value.value as? Array<*> ?: return null
                val rows = batch.singleOrNull() as? Array<*> ?: return null
                return SensitivePreviewLogic.detect(rows.map { it as? FloatArray ?: return null }.toTypedArray())
            }
        }
    }

    // Scoped to the original 320n v3.4 release. No model bytes are redistributed here.
    private val approvedModels = setOf("c15d8273adad2d0a92f014cc69ab2d6c311a06777a55545f2c4eb46f51911f0f")
}
