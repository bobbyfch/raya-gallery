package com.limaraya.raya.ui.components

import com.limaraya.raya.data.MotionMode
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Logika murni hero mozaik potongan momen, terpisah dari komponen agar
 * bisa diuji unit tanpa stub Android.
 */

/** Fraksi kolaps 0..1: mulai saat judul besar mendekati bar atas. */
internal fun heroCollapseFraction(scrollPx: Float, heroHeightPx: Float): Float {
    if (heroHeightPx <= 0f || scrollPx <= 0f) return 0f
    val start = heroHeightPx * 0.60f
    val end = heroHeightPx * 0.76f
    return ((scrollPx - start) / (end - start)).coerceIn(0f, 1f)
}

/**
 * Geseran parallax satu potongan: bergerak turun relatif wadahnya saat
 * scroll naik (terasa lebih lambat), dibatasi overscan agar tepi potongan
 * tidak pernah membuka celah. Murni transform, tanpa decode per frame.
 */
internal fun heroParallaxTranslationPx(scrollPx: Float, factor: Float, maxPx: Float): Float =
    (scrollPx.coerceAtLeast(0f) * factor).coerceAtMost(maxPx.coerceAtLeast(0f))

/** Ken Burns hanya gerak penuh, diam, dan tidak hemat daya. */
internal fun heroKenBurnsEnabled(
    motion: MotionMode,
    scrolling: Boolean,
    powerSave: Boolean,
    collapsed: Boolean,
): Boolean = motion == MotionMode.Penuh && !scrolling && !powerSave && !collapsed

/**
 * Potongan mozaik: sampul pilihan jadi potongan utama, sisanya isi
 * teratas yang berbeda, maksimal lima. Tanpa sampul pilihan potongan
 * utama dari isi teratas. Pindai berhenti begitu lima terkumpul, jadi
 * biayanya terbatas walau album berisi ribuan item.
 */
internal fun <T> heroPieces(items: List<T>, cover: T?, keyOf: (T) -> String): List<T> {
    val main = cover ?: items.firstOrNull() ?: return emptyList()
    val mainKey = keyOf(main)
    val pieces = ArrayList<T>(5)
    pieces += main
    for (item in items) {
        if (pieces.size >= 5) break
        if (keyOf(item) != mainKey) pieces += item
    }
    return pieces
}

/** Bucket decode potongan: sebatas ukuran tampilnya, langkah 64px. */
internal fun heroPieceDecodePx(widthDp: Float, density: Float): Int {
    val px = widthDp * density
    return (ceil(px / 64f) * 64).toInt().coerceIn(192, 1024)
}

/**
 * Aksen dari piksel thumbnail kecil: rata-rata berbobot kejenuhan agar
 * warna foto yang hidup menang atas abu-abu latar, lalu dilembutkan
 * menuju netral. Mengembalikan ARGB, atau 0 bila tidak ada piksel layak.
 * Sampel dibatasi langkah tetap; dipanggil sekali per sampul, di-cache.
 */
internal fun heroAccentArgb(pixels: IntArray): Int {
    var rSum = 0.0
    var gSum = 0.0
    var bSum = 0.0
    var weightSum = 0.0
    var i = 0
    while (i < pixels.size) {
        val pixel = pixels[i]
        i += 4
        if (((pixel ushr 24) and 0xFF) < 128) continue
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        if (mx < 24 || (mn > 232 && mx - mn < 18)) continue
        val saturation = if (mx == 0) 0f else (mx - mn).toFloat() / mx
        val weight = 0.25 + saturation * saturation * 2.0
        rSum += r * weight
        gSum += g * weight
        bSum += b * weight
        weightSum += weight
    }
    if (weightSum <= 0.0) return 0
    // Lembutkan: tarik 35% ke abu-abu nilai yang sama agar aksen
    // permukaan tidak berteriak di samping foto.
    fun soften(sum: Double): Int {
        val mean = sum / weightSum
        val gray = (rSum + gSum + bSum) / (3.0 * weightSum)
        return (mean + (gray - mean) * 0.35).roundToInt().coerceIn(0, 255)
    }
    return (0xFF shl 24) or (soften(rSum) shl 16) or (soften(gSum) shl 8) or soften(bSum)
}


/**
 * Tinggi kartu hero inset dari lebar kartu: 0,74×, dibatasi 220–340dp,
 * lalu dibatasi 55% tinggi viewport (lantai 190dp untuk judul/meta).
 * Tanpa batas viewport, landscape 844×390 menghasilkan kartu 340dp +
 * margin 24dp = 93% tinggi layar: grid di bawahnya tidak terlihat sama
 * sekali. Banner galeri lebar (Google/Apple Photos) selalu menyisakan
 * intipan baris grid pertama; 55% menyisakan ±140dp di 390dp.
 */
internal fun heroCardHeightDp(
    cardWidthDp: Float,
    viewportHeightDp: Float = Float.MAX_VALUE,
): Float {
    val byWidth = (cardWidthDp * 0.74f).coerceIn(220f, 340f)
    if (!viewportHeightDp.isFinite() || viewportHeightDp <= 0f) return byWidth
    return minOf(byWidth, maxOf(190f, viewportHeightDp * 0.55f))
}

/**
 * Di banner sangat lebar-pendek (rasio >2,8, mis. 728×214 di landscape)
 * potongan ke-4/5 mozaik jadi serpihan <60dp. Tiga potongan menjaga
 * sel terkecil tetap terbaca dan target ketuknya layak.
 */
internal fun heroShownPieceCount(pieceCount: Int, cardWidthDp: Float, cardHeightDp: Float): Int =
    if (cardHeightDp > 0f && cardWidthDp / cardHeightDp > 2.8f) minOf(pieceCount, 3) else pieceCount
