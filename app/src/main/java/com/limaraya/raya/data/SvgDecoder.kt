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
        val width = (options.size.width as? Dimension.Pixels)?.px?.coerceIn(16, 4096) ?: 1024
        val height = (options.size.height as? Dimension.Pixels)?.px?.coerceIn(16, 4096) ?: width
        val svg = source.source().inputStream().use { SVG.getFromInputStream(it) }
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
            val peek = result.source.source().peek()
            val head = peek.readByteArray(512).decodeToString().lowercase()
            return if ("<svg" in head) SvgDecoder(result.source, options) else null
        }
    }
}
