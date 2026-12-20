package com.limaraya.raya.data

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/** Local third-party sRGB color tables. File provenance is in assets/film-stock/NOTICE.md. */
internal object FilmStockLuts {
    private val names = (1..6).associate { n ->
        val suffix = "0$n"
        "camera100-fl-$suffix" to "film-stock/fl-$suffix.rgb"
    }
    private val cached = ConcurrentHashMap<String, FilmStockLut>()
    @Volatile private var readAsset: ((String) -> ByteArray)? = null

    fun install(read: (String) -> ByteArray) { readAsset = read }
    fun has(id: String?) = id != null && id in names
    fun forId(id: String?): FilmStockLut? {
        val file = id?.let(names::get) ?: return null
        val read = readAsset ?: return null
        return cached.computeIfAbsent(file) { FilmStockLut(read(it)) }
    }
}

/** 17³ packed samples: R changes fastest, followed by G then B. Alpha is preserved. */
internal class FilmStockLut(rgb: ByteArray) {
    init { require(rgb.size == SIDE * SIDE * SIDE * 3) }
    private val values = IntArray(rgb.size / 3) { i ->
        val p = i * 3
        ((rgb[p].toInt() and 255) shl 16) or
            ((rgb[p + 1].toInt() and 255) shl 8) or (rgb[p + 2].toInt() and 255)
    }

    fun applyRow(row: IntArray, width: Int, strength: Float) {
        val mix = weight(strength)
        if (mix == 0) return
        for (i in 0 until width) row[i] = apply(row[i], mix)
    }

    fun applyArgb(argb: Int, strength: Float) = apply(argb, weight(strength))

    private fun apply(argb: Int, mix: Int): Int {
        val alpha = argb and 0xff000000.toInt()
        if (alpha == 0 || mix == 0) return argb
        val r = argb ushr 16 and 255
        val g = argb ushr 8 and 255
        val b = argb and 255
        val offset = x0[r] + SIDE * x0[g] + SLICE * x0[b]
        val p000 = values[offset]; val p100 = values[offset + 1]
        val p010 = values[offset + SIDE]; val p110 = values[offset + SIDE + 1]
        val p001 = values[offset + SLICE]; val p101 = values[offset + SLICE + 1]
        val p011 = values[offset + SLICE + SIDE]; val p111 = values[offset + SLICE + SIDE + 1]
        val rx = t[r]; val gy = t[g]; val bz = t[b]
        fun channel(s: Int, original: Int): Int {
            val a = lerp(p000 ushr s and 255, p100 ushr s and 255, rx)
            val d = lerp(p010 ushr s and 255, p110 ushr s and 255, rx)
            val e = lerp(p001 ushr s and 255, p101 ushr s and 255, rx)
            val f = lerp(p011 ushr s and 255, p111 ushr s and 255, rx)
            return lerp(original, lerp(lerp(a, d, gy), lerp(e, f, gy), bz), mix)
        }
        return alpha or (channel(16, r) shl 16) or (channel(8, g) shl 8) or channel(0, b)
    }

    private fun weight(s: Float): Int =
        ((s.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f) * 256f).roundToInt()

    private companion object {
        const val SIDE = 17
        const val SLICE = SIDE * SIDE
        val x0 = IntArray(256) { (it * (SIDE - 1) / 255).coerceAtMost(SIDE - 2) }
        val t = IntArray(256) { ((it * (SIDE - 1) - x0[it] * 255) * 256 + 127) / 255 }
        fun lerp(a: Int, b: Int, weight: Int) = (a * (256 - weight) + b * weight + 128) shr 8
    }
}
