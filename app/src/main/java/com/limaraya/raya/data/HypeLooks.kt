package com.limaraya.raya.data

/**
 * 2026 hype wave, authored from current film-like / everyday-natural
 * character research: highlight rolloff first, greens muted and shifted,
 * skin protected in the red/yellow bands, small dense grain, thin glow.
 * Original Raya recipes; no app preset or vendor profile is copied.
 */
internal object HypeLooks {
    private fun curve(vararg pts: Pair<Int, Int>) =
        GradeCurve(pts.map { CurvePoint(it.first, it.second) })

    private val softS = curve(0 to 4, 64 to 60, 128 to 128, 192 to 198, 255 to 250)
    private val highkey = curve(0 to 10, 64 to 72, 128 to 136, 192 to 204, 255 to 252)
    private val matte = curve(0 to 14, 64 to 68, 128 to 130, 192 to 196, 255 to 244)

    val looks: List<FilmFilter> = listOf(
        look("hy-clean-neutral", "Clean Neutral", "Everyday",
            "No-filter clean, protected skin", "Bersih tanpa filter, kulit dijaga",
            106, -3, 255, 2, 0, 3, 0, LookRecipe(
                exposure = 0.11f, contrast = -0.13f, saturation = 0.07f,
                warmth = -0.09f, highlights = -0.20f, shadows = 0.12f,
                whites = 0.04f, blacks = -0.11f, grain = 0.03f, glow = 0.03f,
                sharpness = 0.06f,
                grade = ColorGrade(
                    highlights = GradeWheel(45f, 0.03f),
                    bands = mapOf(
                        GradeBand.Red to BandGrade(0f, -0.07f, 0.03f),
                        GradeBand.Green to BandGrade(6f, -0.16f, 0f),
                        GradeBand.Blue to BandGrade(0f, -0.10f, 0.01f),
                    ), master = softS))),
        look("hy-airy-clean", "Airy Clean", "Everyday",
            "Bright airy clean-girl light", "Terang lapang, cahaya bersih",
            96, 8, 250, 3, 1, 4, 0, LookRecipe(
                exposure = 0.14f, contrast = -0.16f, saturation = -0.04f,
                warmth = 0.04f, tint = 0.02f, highlights = -0.20f, shadows = 0.18f,
                whites = -0.08f, blacks = 0.14f, fade = 0.04f, grain = 0.02f,
                glow = 0.10f, sharpness = -0.10f,
                grade = ColorGrade(
                    bands = mapOf(
                        GradeBand.Yellow to BandGrade(0f, -0.06f, 0.08f),
                        GradeBand.Green to BandGrade(6f, -0.20f, 0.02f),
                        GradeBand.Blue to BandGrade(0f, -0.14f, 0.03f),
                    ), master = highkey))),
        look("hy-clean-beige", "Clean Beige", "Everyday",
            "Warm beige, greens and blues removed", "Beige hangat, hijau biru diredam",
            92, 6, 248, 6, 0, 7, -1, LookRecipe(
                exposure = 0.08f, contrast = -0.08f, saturation = -0.12f,
                warmth = 0.10f, tint = 0.04f, highlights = -0.24f, shadows = 0.14f,
                blacks = 0.06f, fade = 0.05f, grain = 0.04f, glow = 0.05f,
                grade = ColorGrade(
                    highlights = GradeWheel(45f, 0.05f),
                    bands = mapOf(
                        GradeBand.Green to BandGrade(12f, -0.30f, 0.02f),
                        GradeBand.Blue to BandGrade(0f, -0.26f, 0.02f),
                        GradeBand.Yellow to BandGrade(0f, -0.14f, 0.03f),
                        GradeBand.Red to BandGrade(0f, -0.06f, 0.03f),
                    ), master = softS))),
        look("hy-quiet-muted", "Quiet Muted", "Everyday",
            "Old-money muted, whites stay white", "Redam tenang, putih tetap putih",
            90, 8, 246, 0, 1, 0, 1, LookRecipe(
                exposure = 0.11f, contrast = -0.14f, saturation = -0.07f,
                warmth = -0.05f, highlights = -0.18f, shadows = 0.10f,
                whites = -0.10f, blacks = 0.10f, fade = 0.06f, grain = 0.08f,
                sharpness = -0.06f,
                grade = ColorGrade(
                    shadows = GradeWheel(215f, 0.03f),
                    highlights = GradeWheel(45f, 0.03f),
                    bands = mapOf(
                        GradeBand.Green to BandGrade(6f, -0.20f, 0f),
                        GradeBand.Yellow to BandGrade(0f, -0.12f, 0.02f),
                        GradeBand.Red to BandGrade(0f, -0.08f, 0.02f),
                        GradeBand.Blue to BandGrade(0f, -0.14f, 0f),
                    ), master = matte))),
        look("hy-bright-clean", "Bright Clean", "Everyday",
            "Bright clean daylight, open shadows", "Siang terang bersih, bayangan terbuka",
            100, 4, 254, 2, 0, 3, 0, LookRecipe(
                exposure = 0.12f, contrast = -0.04f, saturation = 0.01f,
                warmth = 0.03f, tint = 0.01f, highlights = -0.22f, shadows = 0.14f,
                whites = 0.06f, blacks = 0.04f, fade = 0.03f, grain = 0.02f,
                glow = 0.06f, sharpness = 0.05f,
                grade = ColorGrade(
                    highlights = GradeWheel(45f, 0.03f),
                    bands = mapOf(
                        GradeBand.Green to BandGrade(6f, -0.14f, 0.01f),
                        GradeBand.Blue to BandGrade(0f, -0.08f, 0.03f),
                        GradeBand.Red to BandGrade(0f, -0.06f, 0.04f),
                    ), master = highkey))),
        look("hy-analog-everyday", "Analog Everyday", "Everyday",
            "Everyday analog, small dense grain", "Analog harian, grain kecil rapat",
            97, 5, 249, 5, -1, 5, 0, LookRecipe(
                exposure = 0.06f, contrast = 0.10f, saturation = -0.04f,
                warmth = 0.21f, tint = 0.03f, highlights = -0.20f, shadows = 0.09f,
                blacks = 0.03f, fade = 0.21f, grain = 0.12f, vignette = 0.08f,
                glow = 0.04f, sharpness = -0.03f,
                grade = ColorGrade(
                    shadows = GradeWheel(200f, 0.04f),
                    highlights = GradeWheel(42f, 0.04f),
                    bands = mapOf(
                        GradeBand.Green to BandGrade(8f, -0.14f, 0f),
                        GradeBand.Red to BandGrade(0f, -0.07f, 0.02f),
                        GradeBand.Blue to BandGrade(0f, -0.08f, -0.01f),
                    ), master = softS))),
        look("hy-luminous-rose", "Luminous Rose", "Portrait",
            "Luminous rose-gold skin glow", "Kulit bercahaya rose-gold",
            97, 7, 250, 5, 0, 6, 0, LookRecipe(
                exposure = 0.10f, contrast = -0.09f, saturation = -0.05f,
                warmth = 0.07f, tint = 0.08f, highlights = -0.20f, shadows = 0.13f,
                blacks = 0.08f, fade = 0.05f, grain = 0.03f, glow = 0.14f,
                sharpness = -0.06f,
                grade = ColorGrade(
                    highlights = GradeWheel(340f, 0.05f),
                    bands = mapOf(
                        GradeBand.Red to BandGrade(0f, -0.05f, 0.05f),
                        GradeBand.Magenta to BandGrade(0f, 0.06f, 0.02f),
                        GradeBand.Green to BandGrade(6f, -0.20f, 0.01f),
                    ), master = highkey))),
        look("hy-coquette-soft", "Coquette Soft", "Portrait",
            "Soft pink coquette glow", "Pink lembut, glow manis",
            94, 9, 249, 4, 0, 5, 0, LookRecipe(
                exposure = 0.12f, contrast = -0.11f, saturation = -0.10f,
                warmth = 0.05f, tint = 0.12f, highlights = -0.20f, shadows = 0.13f,
                blacks = 0.10f, fade = 0.08f, grain = 0.05f, glow = 0.16f,
                sharpness = -0.08f,
                grade = ColorGrade(
                    highlights = GradeWheel(340f, 0.06f),
                    shadows = GradeWheel(320f, 0.03f),
                    bands = mapOf(
                        GradeBand.Magenta to BandGrade(0f, 0.08f, 0.02f),
                        GradeBand.Red to BandGrade(-4f, -0.04f, 0.04f),
                        GradeBand.Green to BandGrade(6f, -0.24f, 0.02f),
                        GradeBand.Blue to BandGrade(-6f, -0.12f, 0.02f),
                    ), master = matte))),
        look("hy-cocoa-glow", "Cocoa Glow", "Portrait",
            "Glowy cocoa film feed look", "Film cokelat bercahaya",
            103, 0, 253, 7, -1, 7, 0, LookRecipe(
                exposure = -0.07f, contrast = -0.07f, saturation = -0.04f,
                warmth = 0.21f, tint = 0.11f, highlights = -0.16f, shadows = 0.08f,
                fade = 0.13f, grain = 0.16f, vignette = 0.18f, glow = 0.20f,
                halation = 0.08f, sharpness = -0.08f,
                grade = ColorGrade(
                    highlights = GradeWheel(38f, 0.05f),
                    bands = mapOf(
                        GradeBand.Red to BandGrade(0f, -0.09f, 0.03f),
                        GradeBand.Yellow to BandGrade(0f, -0.09f, 0.03f),
                        GradeBand.Green to BandGrade(8f, -0.15f, 0f),
                    ), master = matte))),
        look("hy-quiet-editorial", "Quiet Editorial", "Editorial",
            "Muted quiet editorial, lifted shadows", "Editorial tenang, bayangan terangkat",
            91, 9, 246, 3, 0, 3, 0, LookRecipe(
                exposure = 0.06f, contrast = -0.12f, saturation = -0.24f,
                warmth = -0.06f, tint = 0.02f, highlights = -0.20f, shadows = 0.16f,
                whites = -0.07f, blacks = 0.17f, fade = 0.15f, grain = 0.05f,
                glow = 0.04f, sharpness = -0.04f,
                grade = ColorGrade(
                    midtones = GradeWheel(35f, 0.03f),
                    bands = mapOf(
                        GradeBand.Green to BandGrade(6f, -0.22f, 0.01f),
                        GradeBand.Blue to BandGrade(0f, -0.17f, 0.01f),
                        GradeBand.Red to BandGrade(0f, -0.08f, 0.03f),
                    ), master = matte))),
        look("hy-pale-ethereal", "Pale Ethereal", "Editorial",
            "Pale blue airy editorial", "Biru pucat lapang",
            93, 9, 248, -4, 1, -4, 1, LookRecipe(
                exposure = 0.10f, contrast = -0.13f, saturation = -0.12f,
                warmth = -0.08f, tint = 0.03f, highlights = -0.22f, shadows = 0.17f,
                blacks = 0.11f, fade = 0.09f, grain = 0.04f, glow = 0.12f,
                sharpness = -0.06f,
                grade = ColorGrade(
                    shadows = GradeWheel(210f, 0.05f),
                    highlights = GradeWheel(200f, 0.03f),
                    bands = mapOf(
                        GradeBand.Blue to BandGrade(-5f, -0.13f, 0.04f),
                        GradeBand.Green to BandGrade(6f, -0.20f, 0.01f),
                        GradeBand.Red to BandGrade(0f, -0.06f, 0.04f),
                    ), master = highkey))),
        look("hy-cozy-warm", "Cozy Warm", "Editorial",
            "Cozy amber, deepened blues", "Amber hangat, biru diperdalam",
            99, 4, 250, 7, -1, 6, 0, LookRecipe(
                exposure = 0.07f, contrast = -0.05f, saturation = 0.05f,
                warmth = 0.12f, tint = 0.04f, highlights = -0.20f, shadows = 0.11f,
                blacks = 0.04f, fade = 0.04f, grain = 0.06f, vignette = 0.08f,
                glow = 0.08f,
                grade = ColorGrade(
                    highlights = GradeWheel(40f, 0.05f),
                    shadows = GradeWheel(30f, 0.03f),
                    bands = mapOf(
                        GradeBand.Red to BandGrade(0f, 0.04f, 0.02f),
                        GradeBand.Blue to BandGrade(0f, -0.16f, -0.04f),
                        GradeBand.Yellow to BandGrade(0f, -0.10f, -0.02f),
                        GradeBand.Green to BandGrade(7f, -0.14f, 0f),
                    ), master = softS))),
        look("hy-flash-clean", "Flash Clean", "App Camera",
            "Clean direct-flash digicam", "Flash langsung bersih ala digicam",
            103, 2, 254, 4, -1, 4, 0, LookRecipe(
                exposure = 0.08f, contrast = 0.10f, saturation = 0.03f,
                warmth = 0.01f, tint = 0.10f, highlights = -0.18f, shadows = -0.08f,
                whites = 0.08f, blacks = -0.10f, grain = 0.04f, vignette = 0.20f,
                glow = 0.08f, halation = 0.06f, sharpness = 0.12f,
                grade = ColorGrade(
                    highlights = GradeWheel(42f, 0.03f),
                    bands = mapOf(
                        GradeBand.Red to BandGrade(0f, -0.06f, 0.03f),
                        GradeBand.Green to BandGrade(7f, -0.12f, 0f),
                        GradeBand.Blue to BandGrade(0f, 0.03f, -0.02f),
                    ), master = softS))),
        look("hy-flash-party", "Flash Party", "App Camera",
            "Party flash, black background falloff", "Flash pesta, latar jatuh hitam",
            105, 0, 255, 4, -1, 3, 0, LookRecipe(
                exposure = 0.06f, contrast = 0.16f, saturation = 0.05f,
                warmth = -0.02f, tint = 0.10f, highlights = -0.12f, shadows = -0.18f,
                whites = 0.08f, blacks = -0.18f, grain = 0.14f, vignette = 0.34f,
                glow = 0.06f, halation = 0.10f, sharpness = 0.14f,
                grade = ColorGrade(
                    shadows = GradeWheel(260f, 0.03f),
                    bands = mapOf(
                        GradeBand.Red to BandGrade(0f, -0.05f, 0.03f),
                        GradeBand.Green to BandGrade(7f, -0.12f, -0.01f),
                        GradeBand.Blue to BandGrade(0f, 0.05f, -0.04f),
                    ), master = softS))),
        look("hy-portra-mist", "Portra Mist", "Fuji-inspired",
            "Creamy portrait negative, mist glow", "Negatif portrait creamy, glow kabut",
            93, 10, 243, 6, -1, 5, 0, LookRecipe(
                exposure = 0.10f, contrast = -0.04f, saturation = -0.02f,
                warmth = 0.06f, tint = -0.05f, highlights = -0.18f, shadows = 0.07f,
                whites = -0.04f, blacks = 0.03f, fade = 0.10f, grain = 0.10f,
                vignette = 0.06f, glow = 0.10f, sharpness = -0.06f,
                grade = ColorGrade(
                    shadows = GradeWheel(200f, 0.04f),
                    highlights = GradeWheel(42f, 0.04f),
                    bands = mapOf(
                        GradeBand.Green to BandGrade(10f, -0.18f, 0f),
                        GradeBand.Red to BandGrade(0f, -0.08f, 0.02f),
                        GradeBand.Yellow to BandGrade(0f, -0.08f, 0.01f),
                        GradeBand.Blue to BandGrade(0f, -0.05f, -0.02f),
                    ), master = matte))),
        look("hy-chrome-street", "Chrome Street", "Fuji-inspired",
            "Muted chrome street, deep colour", "Chrome jalanan redam, warna dalam",
            94, 3, 247, 1, 1, 1, 1, LookRecipe(
                exposure = 0.02f, contrast = 0.08f, saturation = -0.08f,
                warmth = 0.02f, tint = -0.02f, highlights = -0.16f, shadows = -0.04f,
                blacks = -0.06f, grain = 0.10f, vignette = 0.12f,
                sharpness = 0.04f,
                grade = ColorGrade(
                    shadows = GradeWheel(205f, 0.05f),
                    bands = mapOf(
                        GradeBand.Green to BandGrade(9f, -0.20f, -0.02f),
                        GradeBand.Blue to BandGrade(0f, -0.02f, -0.05f),
                        GradeBand.Red to BandGrade(0f, -0.06f, 0.01f),
                        GradeBand.Yellow to BandGrade(0f, -0.12f, -0.01f),
                    ), master = softS))),
    )

    val byFamily: Map<String, List<FilmFilter>> = looks.groupBy { it.family }
    val ids: List<String> = looks.map { it.id }

    private fun look(
        id: String, name: String, family: String, en: String, local: String,
        saturation: Int, black: Int, white: Int,
        warmBlack: Int, greenBlack: Int, warmWhite: Int, greenWhite: Int,
        recipe: LookRecipe,
    ): FilmFilter {
        val sat = saturation / 100f
        val baseR = 0.2126f * (1f - sat)
        val baseG = 0.7152f * (1f - sat)
        val baseB = 0.0722f * (1f - sat)
        val m = floatArrayOf(
            baseR + sat, baseG, baseB, 0f, 0f,
            baseR, baseG + sat, baseB, 0f, 0f,
            baseR, baseG, baseB + sat, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
        tone(m, 0, black + warmBlack * 0.55f, white + warmWhite * 0.55f)
        tone(m, 1, black + greenBlack * 0.65f, white + greenWhite * 0.65f)
        tone(m, 2, black - warmBlack * 0.55f, white - warmWhite * 0.55f)
        return FilmFilter(id, name, family, en, local, m,
            recipe.grain, recipe.vignette, 0f, recipe)
    }

    private fun tone(m: FloatArray, channel: Int, black: Float, white: Float) {
        val gain = (white - black) / 255f
        for (col in 0..2) m[channel * 5 + col] *= gain
        m[channel * 5 + 4] = black
    }
}
