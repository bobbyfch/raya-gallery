package com.limaraya.raya.data

import android.graphics.Bitmap
import android.graphics.Canvas
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.decode.ImageSource
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.size.Dimension
import com.caverock.androidsvg.SVG

/**
 * Render SVG lokal dengan AndroidSVG (Apache-2.0, ±200 KB): vektor
 * dirasterkan pada ukuran permintaan Coil, jadi thumbnail kecil dan
 * viewer besar sama-sama tajam. AndroidSVG tidak menjalankan script
 * dan tidak memuat resource eksternal. Berkas rusak/terlalu besar
 * gagal jujur ke placeholder Coil.
 */
internal class SvgDecoder(private val source: ImageSource, private val options: Options) :
    Decoder {
    override suspend fun decode(): DecodeResult {
        var width = (options.size.width as? Dimension.Pixels)?.px?.coerceIn(16, 4096) ?: 1024
        var height = (options.size.height as? Dimension.Pixels)?.px?.coerceIn(16, 4096) ?: width
        // Cap total piksel, bukan per sumbu: 4096x4096 = 64 MB bitmap.
        val maxPixels = 4_194_304L
        if (width.toLong() * height > maxPixels) {
            val scale = kotlin.math.sqrt(maxPixels.toDouble() / (width.toLong() * height))
            width = (width * scale).toInt().coerceAtLeast(16)
            height = (height * scale).toInt().coerceAtLeast(16)
        }
        // Cap byte sebelum parse: SVG raksasa tidak boleh OOM parser
        // hanya karena ter-scroll melewatinya.
        val bytes = source.source().inputStream().use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > 4 * 1024 * 1024) throw IllegalArgumentException("SVG too large")
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
        val svg = SVG.getFromInputStream(java.io.ByteArrayInputStream(bytes))
            ?: throw IllegalArgumentException("Invalid SVG")
        svg.setDocumentWidth(width.toFloat())
        svg.setDocumentHeight(height.toFloat())
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            svg.renderToCanvas(Canvas(bitmap))
        } catch (error: Exception) {
            bitmap.recycle()
            throw error
        }
        return DecodeResult(bitmap.asImage(), isSampled = false)
    }

    class Factory : Decoder.Factory {
        override fun create(
            result: SourceFetchResult,
            options: Options,
            imageLoader: ImageLoader,
        ): Decoder? {
            val mime = result.mimeType?.lowercase()
            if (mime != null && mime != "image/svg+xml") return null
            // File <512 byte: readByteArray(512) melempar EOF dan
            // menggagalkan request; turunkan ukuran peek sampai dapat.
            val head = listOf(512L, 256L, 128L, 64L, 32L, 16L, 8L, 4L, 2L, 1L)
                .firstNotNullOfOrNull { size ->
                    runCatching {
                        result.source.source().peek().readByteArray(size)
                            .decodeToString().lowercase()
                    }.getOrNull()
                } ?: return null
            return if ("<svg" in head) SvgDecoder(result.source, options) else null
        }
    }
}
