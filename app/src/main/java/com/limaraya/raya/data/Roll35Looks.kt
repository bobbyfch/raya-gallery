package com.limaraya.raya.data

/** Original Raya affine color interpretations. No manufacturer's stock calibration or imported LUT. */
internal const val ROLL35_FAMILY = "Roll 35"

internal enum class Roll35Section { Negative, Slide, Mono, Cinema, Experimental }

internal fun roll35Section(id: String): Roll35Section? {
    val suffix = id.removePrefix("r35-")
    if (suffix == id) return null
    return when (suffix.substringBefore('-')) {
        "neg" -> Roll35Section.Negative
        "slide" -> Roll35Section.Slide
        "mono" -> Roll35Section.Mono
        "cine" -> Roll35Section.Cinema
        "exp" -> Roll35Section.Experimental
        else -> null
    }
}

internal val roll35FeaturedIds = listOf(
    "r35-neg-paper", "r35-slide-bay", "r35-mono-silver", "r35-cine-glass", "r35-exp-cherry",
)

internal fun roll35Looks(): List<FilmFilter> = listOf(
    color("neg-paper", "Paper Window", "Neutral skin, soft paper whites", "Warna kulit netral, putih lembut",
        0.93f, rgb(9, 10, 12), rgb(246, 246, 247), grain = 0.075f, fade = 0.035f),
    color("neg-courtyard", "Courtyard", "Leaf green, cool daylight", "Hijau daun, siang sejuk",
        1.03f, rgb(5, 9, 16), rgb(245, 253, 247), rg = -0.035f, gb = -0.09f, br = 0.03f,
        grain = 0.085f, vignette = 0.055f, fade = 0.03f),
    color("neg-flash", "Front Light", "Direct-flash color, pink mids", "Warna flash langsung, rona merah muda",
        1.09f, rgb(0, -3, 5), rgb(262, 250, 258), rg = -0.057f, gb = -0.025f, br = 0.045f,
        grain = 0.11f, vignette = 0.12f),
    color("slide-bay", "Blue Bay", "Clear blues, dense blacks", "Biru jernih, hitam pekat",
        1.23f, rgb(-8, -5, 2), rgb(252, 260, 267), rg = 0.052f, gb = 0.026f, br = -0.035f,
        grain = 0.045f, vignette = 0.045f),
    color("slide-vermilion", "Vermilion Light", "Bold reds, colder white", "Merah kuat, putih lebih dingin",
        1.24f, rgb(-3, -11, 4), rgb(266, 250, 258), rg = -0.10f, gb = 0.035f, br = -0.065f,
        grain = 0.055f, vignette = 0.065f, fade = 0.012f),
    color("slide-ricefield", "After Rain", "Vivid foliage, cooler shadows", "Hijau daun pekat, bayang dingin",
        1.27f, rgb(-11, -2, 11), rgb(249, 269, 255), rg = -0.03f, gb = -0.11f, br = 0.07f,
        grain = 0.052f, vignette = 0.075f),
    mono("mono-silver", "Fine Silver", "Fine grain, open midtones", "Grain halus, nada tengah terang",
        rgb(31, 58, 11), 12f, 246f, grain = 0.09f, fade = 0.025f),
    mono("mono-red", "Red Glass", "Dark sky, brighter skin", "Langit gelap, kulit lebih terang",
        rgb(63, 31, 6), -5f, 263f, grain = 0.13f, vignette = 0.11f),
    mono("mono-blue", "Ink Contact", "Pale blues, deep reds", "Biru pucat, merah pekat",
        rgb(15, 45, 40), -14f, 253f, grain = 0.24f, vignette = 0.09f, fade = 0.015f),
    color("cine-glass", "Platform Glass", "Slate shadows, muted warm light", "Bayang kelabu biru, cahaya hangat redup",
        0.76f, rgb(-7, 10, 21), rgb(250, 249, 240), rg = -0.028f, gb = 0.065f, br = -0.075f,
        grain = 0.105f, vignette = 0.09f, fade = 0.025f),
    color("cine-matte", "Spare Reel", "Muted color, dense charcoal", "Warna redup, hitam arang",
        0.52f, rgb(-16, -14, -8), rgb(265, 266, 262), rg = -0.015f, gb = 0.01f, br = 0.025f,
        grain = 0.18f, vignette = 0.085f),
    color("cine-porch", "Porch Signal", "Soft amber light, blue shadows", "Cahaya ambar lembut, bayang biru",
        0.90f, rgb(4, 8, 30), rgb(260, 248, 233), rg = -0.026f, gb = -0.023f, br = -0.12f,
        grain = 0.135f, vignette = 0.14f, fade = 0.04f),
    color("exp-cherry", "Cherry Socket", "Cherry reds, violet shade", "Merah ceri, bayang violet",
        1.25f, rgb(13, -17, 21), rgb(267, 243, 264), rg = -0.09f, gb = 0.034f, br = 0.125f,
        grain = 0.145f, vignette = 0.11f, fade = 0.02f),
    color("exp-frost", "Frosted Mint", "Mint shadows, powdery whites", "Bayang mint, putih lembut",
        0.67f, rgb(4, 24, 29), rgb(239, 260, 241), rg = 0.115f, gb = -0.08f, br = -0.025f,
        grain = 0.115f, fade = 0.14f),
    color("exp-broken", "Broken Flash", "Blue cast, abrupt flash contrast", "Rona biru, kontras flash tajam",
        1.30f, rgb(-19, 4, 27), rgb(237, 257, 273), rg = 0.06f, gb = 0.09f, br = -0.15f,
        grain = 0.165f, vignette = 0.16f, fade = 0.015f),
)

private fun rgb(r: Int, g: Int, b: Int): FloatArray = floatArrayOf(r.toFloat(), g.toFloat(), b.toFloat())

private fun color(
    id: String, name: String, en: String, indonesian: String, saturation: Float,
    black: FloatArray, white: FloatArray, rg: Float = 0f, gb: Float = 0f, br: Float = 0f,
    grain: Float = 0f, vignette: Float = 0f, fade: Float = 0f,
): FilmFilter {
    val luminance = floatArrayOf(0.2126f, 0.7152f, 0.0722f)
    val crossChroma = arrayOf(
        floatArrayOf(-rg, rg, 0f),
        floatArrayOf(0f, -gb, gb),
        floatArrayOf(br, 0f, -br),
    )
    val matrix = FloatArray(20)
    for (out in 0..2) {
        val gain = (white[out] - black[out]) / 255f
        for (channel in 0..2) {
            val primary = if (out == channel) saturation else 0f
            matrix[out * 5 + channel] = gain * (primary + (1f - saturation) * luminance[channel]) +
                crossChroma[out][channel]
        }
        matrix[out * 5 + 4] = black[out]
    }
    matrix[18] = 1f
    return FilmFilter("r35-$id", name, ROLL35_FAMILY, en, indonesian, matrix, grain, vignette, fade)
}

private fun mono(
    id: String, name: String, en: String, indonesian: String, mix: FloatArray,
    black: Float, white: Float, grain: Float, vignette: Float = 0f, fade: Float = 0f,
): FilmFilter {
    val gain = (white - black) / 255f
    val matrix = FloatArray(20)
    for (out in 0..2) {
        for (channel in 0..2) matrix[out * 5 + channel] = gain * mix[channel] / 100f
        matrix[out * 5 + 4] = black
    }
    matrix[18] = 1f
    return FilmFilter("r35-$id", name, ROLL35_FAMILY, en, indonesian, matrix, grain, vignette, fade)
}
