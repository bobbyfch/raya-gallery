package com.limaraya.raya.data

/** Stable built-in IDs; custom photo URIs are never stored in a recipe. */
internal enum class CollagePattern(val id: String, val english: String, val indonesian: String) {
    BloomBlue("bloom-blue", "Bloom · Blue", "Bloom · Biru Artistik"),
    BloomColor("bloom-color", "Bloom · Color", "Bloom · Warna-warni"),
    BloomLilac("bloom-lilac", "Bloom · Lilac", "Bloom · Lila"),
    BloomPink("bloom-pink", "Bloom · Pink", "Bloom · Merah muda"),
    BloomGreen("bloom-green", "Bloom · Green", "Bloom · Hijau"),
    Washi("washi", "Washi", "Washi"),
    Scallop("scallop", "Scallop", "Renda"),
    Gingham("gingham", "Gingham", "Kotak-kotak"),
    Dots("dots", "Dots", "Titik"),
    Paper("paper", "Paper grain", "Serat kertas"),
    Stripes("stripes", "Stripes", "Garis"),
}

internal enum class CollageRepeat { Grid, Mirror }

internal const val COLLAGE_PATTERN_DEFAULT_SCALE = 1f
internal const val COLLAGE_PATTERN_MIN_SCALE = .5f
internal const val COLLAGE_PATTERN_MAX_SCALE = 2f

internal fun collagePatternTileEdge(width: Float, height: Float, scale: Float): Float =
    minOf(width, height).coerceAtLeast(1f) * .16f *
        (if (scale.isFinite()) scale.coerceIn(COLLAGE_PATTERN_MIN_SCALE, COLLAGE_PATTERN_MAX_SCALE) else COLLAGE_PATTERN_DEFAULT_SCALE)
