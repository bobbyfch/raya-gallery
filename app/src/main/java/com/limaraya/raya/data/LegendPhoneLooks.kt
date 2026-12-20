package com.limaraya.raya.data

/**
 * Legend pocket-phone tones (4 / 5s / 6 / 7 era character), authored as
 * simulation core + recipe like every other look: the recipe writes tone,
 * white balance, curves, HSL bands and grain into the editor tools.
 * Original Raya interpretations of each era's rendering character.
 */
internal object LegendPhoneLooks {
    val looks: List<FilmFilter> = listOf(
        // Pocket 4: contrasty small-sensor punch, saturated blue/green,
        // warm skin, highlights clip early, slight magenta in the shadows.
        look("ip-legend-4", "Pocket 4", "Contrasty pocket punch, clipped highlights",
            "Kontras saku tegas, highlight cepat mentok",
            106, -8, 264, 4, -3, 7, -4, recipe = LookRecipe(
                contrast = 0.14f, saturation = 0.12f, warmth = 0.10f, tint = 0.08f,
                highlights = -0.06f, shadows = -0.16f, whites = 0.04f, blacks = -0.12f,
                grain = 0.14f, vignette = 0.12f, sharpness = 0.18f,
                grade = ColorGrade(
                    shadows = GradeWheel(320f, 0.05f),
                    bands = mapOf(
                        GradeBand.Green to BandGrade(8f, -0.10f, 0f),
                        GradeBand.Blue to BandGrade(0f, 0.08f, -0.05f),
                        GradeBand.Red to BandGrade(0f, -0.05f, 0.02f),
                    ),
                    master = GradeCurve(listOf(
                        CurvePoint(0, 0), CurvePoint(64, 52), CurvePoint(128, 130),
                        CurvePoint(192, 206), CurvePoint(255, 255))),
                ),
            )),
        // Pocket 5S: balanced, warm-pleasing skin, moderate contrast,
        // calm greens — the era's "true tone" daylight.
        look("ip-legend-5s", "Pocket 5S", "Balanced warm daylight, pleasing skin",
            "Siang hangat seimbang, kulit enak",
            104, -4, 260, 6, -2, 8, -2, recipe = LookRecipe(
                exposure = 0.03f, contrast = 0.10f, saturation = 0.06f,
                warmth = 0.12f, tint = 0.04f, highlights = -0.10f, shadows = -0.06f,
                whites = 0.04f, blacks = -0.04f, grain = 0.08f, vignette = 0.08f,
                sharpness = 0.10f,
                grade = ColorGrade(
                    highlights = GradeWheel(42f, 0.04f),
                    bands = mapOf(
                        GradeBand.Red to BandGrade(0f, -0.07f, 0.02f),
                        GradeBand.Yellow to BandGrade(0f, -0.05f, 0.01f),
                        GradeBand.Green to BandGrade(7f, -0.13f, 0f),
                    ),
                    master = GradeCurve(listOf(
                        CurvePoint(0, 2), CurvePoint(64, 58), CurvePoint(128, 128),
                        CurvePoint(192, 200), CurvePoint(255, 252))),
                ),
            )),
        // Pocket 6: softer and cooler, lifted shadows, pastel colour,
        // gentler contrast — the big-screen era's airy rendering.
        look("ip-legend-6", "Pocket 6", "Soft cool pastel, lifted shadows",
            "Pastel dingin lembut, bayangan terangkat",
            96, 4, 254, -3, 2, -4, 2, recipe = LookRecipe(
                exposure = 0.05f, contrast = -0.10f, saturation = -0.04f,
                warmth = -0.06f, tint = 0.02f, highlights = -0.14f, shadows = 0.14f,
                whites = -0.04f, blacks = 0.06f, fade = 0.06f,
                grain = 0.06f, vignette = 0.06f, sharpness = 0.04f, glow = 0.06f,
                grade = ColorGrade(
                    shadows = GradeWheel(205f, 0.04f),
                    bands = mapOf(
                        GradeBand.Green to BandGrade(6f, -0.16f, 0.02f),
                        GradeBand.Blue to BandGrade(0f, -0.04f, 0.02f),
                        GradeBand.Red to BandGrade(0f, -0.08f, 0.03f),
                    ),
                    master = GradeCurve(listOf(
                        CurvePoint(0, 8), CurvePoint(64, 66), CurvePoint(128, 130),
                        CurvePoint(192, 194), CurvePoint(255, 248))),
                ),
            )),
        // Pocket 5: simple contrast, soft detail, narrow dynamic range,
        // natural indoor cast — camera-roll nostalgia, no film grain.
        look("ip-legend-5", "Pocket 5", "Soft simple contrast, narrow range",
            "Kontras sederhana lembut, rentang sempit",
            93, 7, 250, 5, -2, 6, -2, recipe = LookRecipe(
                exposure = 0.02f, contrast = 0.09f, saturation = 0.01f,
                warmth = 0.15f, tint = 0.11f, highlights = -0.04f, shadows = -0.14f,
                whites = 0.03f, blacks = -0.05f, fade = 0.09f, grain = 0.12f, vignette = 0.16f,
                glow = 0.14f, sharpness = -0.10f,
                grade = ColorGrade(
                    bands = mapOf(
                        GradeBand.Red to BandGrade(0f, -0.05f, 0.02f),
                        GradeBand.Green to BandGrade(6f, -0.10f, 0f),
                        GradeBand.Blue to BandGrade(0f, 0.04f, -0.03f),
                    ),
                    master = GradeCurve(listOf(
                        CurvePoint(0, 1), CurvePoint(64, 56), CurvePoint(128, 128),
                        CurvePoint(192, 202), CurvePoint(255, 254))),
                ),
            )),
        // Pocket 6S: cleaner than the 6, detail held, understated
        // mid-2010s colour.
        look("ip-legend-6s", "Pocket 6S", "Cleaner detail, understated colour",
            "Detail lebih bersih, warna kalem",
            100, 2, 254, 2, 0, 3, 0, recipe = LookRecipe(
                exposure = 0.03f, contrast = 0.09f, saturation = 0.02f,
                warmth = 0.10f, tint = 0.02f, highlights = -0.10f, shadows = 0.04f,
                whites = 0.02f, blacks = -0.07f, grain = 0.05f, vignette = 0.05f,
                sharpness = 0.02f,
                grade = ColorGrade(
                    highlights = GradeWheel(44f, 0.03f),
                    bands = mapOf(
                        GradeBand.Red to BandGrade(0f, -0.06f, 0.02f),
                        GradeBand.Green to BandGrade(7f, -0.12f, 0f),
                        GradeBand.Blue to BandGrade(0f, -0.02f, -0.01f),
                    ),
                    master = GradeCurve(listOf(
                        CurvePoint(0, 3), CurvePoint(64, 61), CurvePoint(128, 128),
                        CurvePoint(192, 199), CurvePoint(255, 251))),
                ),
            )),
        // Pocket 7: wide-gamut vivid, deeper blacks, saturated reds and
        // greens, firmer contrast — the dual-camera era punch.
        look("ip-legend-7", "Pocket 7", "Wide-gamut vivid, deep blacks",
            "Vivid gamut lebar, hitam dalam",
            108, -10, 262, 2, -2, 4, -2, recipe = LookRecipe(
                contrast = 0.18f, saturation = 0.14f, warmth = 0.04f, tint = 0.02f,
                highlights = -0.08f, shadows = -0.14f, whites = 0.06f, blacks = -0.10f,
                grain = 0.07f, vignette = 0.10f, sharpness = 0.14f,
                grade = ColorGrade(
                    shadows = GradeWheel(215f, 0.04f),
                    bands = mapOf(
                        GradeBand.Red to BandGrade(0f, 0.06f, -0.02f),
                        GradeBand.Green to BandGrade(9f, -0.06f, -0.02f),
                        GradeBand.Blue to BandGrade(0f, 0.07f, -0.05f),
                    ),
                    master = GradeCurve(listOf(
                        CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128),
                        CurvePoint(192, 204), CurvePoint(255, 254))),
                ),
            )),
    )

    val ids: List<String> = looks.map { it.id }

    private fun look(
        id: String, name: String, en: String, local: String,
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
        return FilmFilter(id, name, "iPhone-inspired", en, local, m,
            recipe.grain, recipe.vignette, 0f, recipe)
    }

    private fun tone(m: FloatArray, channel: Int, black: Float, white: Float) {
        val gain = (white - black) / 255f
        for (col in 0..2) m[channel * 5 + col] *= gain
        m[channel * 5 + 4] = black
    }
}
