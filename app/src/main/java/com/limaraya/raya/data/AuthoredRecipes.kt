package com.limaraya.raya.data

/**
 * Every look ships a recipe. Looks authored with one keep it; older
 * matrix-only looks get a recipe in their family's character — the part a
 * matrix cannot express (tone curve, HSL bands, wheels, grain, glow,
 * sharpness) — so selecting any look writes real values into the editor
 * tools instead of hiding everything inside the filter.
 */
internal object AuthoredRecipes {

    fun withRecipe(filter: FilmFilter): FilmFilter =
        if (filter.recipe != null) filter else filter.copy(recipe = forFamily(filter))

    private fun curve(points: List<Pair<Int, Int>>) =
        GradeCurve(points.map { CurvePoint(it.first, it.second) })

    private val softS = curve(listOf(0 to 3, 64 to 61, 128 to 128, 192 to 196, 255 to 252))
    private val strongS = curve(listOf(0 to 1, 64 to 56, 128 to 128, 192 to 202, 255 to 254))
    private val matte = curve(listOf(0 to 10, 64 to 69, 128 to 129, 192 to 192, 255 to 247))
    private val highkey = curve(listOf(0 to 7, 64 to 70, 128 to 134, 192 to 200, 255 to 252))
    private val flat = curve(listOf(0 to 8, 64 to 70, 128 to 128, 192 to 188, 255 to 246))

    private fun bands(vararg b: Pair<GradeBand, BandGrade>) = mapOf(*b)

    private fun forFamily(f: FilmFilter): LookRecipe {
        if (f.id == "fujiyama-soft") {
            return LookRecipe(
                warmth = 0.14f, tint = 0.06f, saturation = -0.06f, fade = f.fade,
                grain = f.grain, vignette = f.vignette, glow = 0.10f, sharpness = 0.0f,
                grade = ColorGrade(
                    shadows = GradeWheel(200f, 0.05f),
                    highlights = GradeWheel(44f, 0.05f),
                    bands = bands(
                        GradeBand.Green to BandGrade(6f, -0.11f, 0f),
                        GradeBand.Red to BandGrade(-2.4f, -0.05f, 0.02f),
                    ),
                    master = highkey,
                ),
            )
        }
        if (f.id == "saku-sore") {
            return LookRecipe(
                warmth = 0.01f, tint = 0.02f, saturation = -0.12f, fade = f.fade,
                grain = f.grain, vignette = f.vignette, glow = 0.06f, sharpness = 0.05f,
                grade = ColorGrade(
                    shadows = GradeWheel(218f, 0.06f),
                    bands = bands(GradeBand.Green to BandGrade(4.2f, -0.08f, 0f)),
                    master = softS,
                ),
            )
        }
        if (f.id == "fj-6") {
            return LookRecipe(
                warmth = 0.13f, tint = 0.05f, saturation = 0.02f, fade = f.fade,
                grain = f.grain, vignette = f.vignette, sharpness = 0.06f,
                grade = ColorGrade(
                    shadows = GradeWheel(210f, 0.05f),
                    highlights = GradeWheel(44f, 0.05f),
                    bands = bands(
                        GradeBand.Green to BandGrade(6f, -0.11f, 0f),
                        GradeBand.Red to BandGrade(-2.4f, -0.05f, 0.01f),
                    ),
                    master = softS,
                ),
            )
        }
        if (f.id == "angin-meja") {
            return LookRecipe(
                warmth = 0.11f, saturation = 0.03f, fade = f.fade,
                grain = f.grain, vignette = f.vignette, glow = 0.08f, sharpness = 0.04f,
                grade = ColorGrade(
                    highlights = GradeWheel(44f, 0.05f),
                    bands = bands(GradeBand.Green to BandGrade(4.2f, -0.07f, 0f)),
                    master = softS,
                ),
            )
        }
        if (f.id == "fj-9") {
            return LookRecipe(
                warmth = -0.10f, tint = -0.04f, saturation = 0.04f, fade = f.fade,
                grain = f.grain, vignette = f.vignette, sharpness = 0.07f,
                grade = ColorGrade(
                    shadows = GradeWheel(205f, 0.07f),
                    highlights = GradeWheel(190f, 0.03f),
                    bands = bands(
                        GradeBand.Green to BandGrade(6f, -0.11f, -0.01f),
                        GradeBand.Blue to BandGrade(0f, 0.03f, -0.03f),
                    ),
                    master = softS,
                ),
            )
        }
        if (f.id == "r35-cine-matte") {
            return LookRecipe(
                warmth = -0.09f, tint = 0.05f, saturation = -0.08f, fade = f.fade,
                grain = f.grain, vignette = f.vignette, halation = 0.14f, sharpness = 0.03f,
                grade = ColorGrade(
                    shadows = GradeWheel(230f, 0.07f),
                    highlights = GradeWheel(200f, 0.03f),
                    bands = bands(GradeBand.Green to BandGrade(4.2f, -0.09f, 0f)),
                    master = matte,
                ),
            )
        }
        if (f.id == "cetakan-lokal") {
            return LookRecipe(
                warmth = 0.12f, saturation = 0.05f, fade = f.fade,
                grain = f.grain, vignette = f.vignette, halation = 0.10f, sharpness = 0.03f,
                grade = ColorGrade(
                    shadows = GradeWheel(215f, 0.05f),
                    highlights = GradeWheel(42f, 0.05f),
                    bands = bands(
                        GradeBand.Green to BandGrade(4.8f, -0.09f, 0f),
                        GradeBand.Yellow to BandGrade(-2.4f, -0.03f, 0f),
                    ),
                    master = matte,
                ),
            )
        }
        val base = LookRecipe(
            fade = f.fade, grain = f.grain, vignette = f.vignette,
            grainSize = if (f.grain > 0.22f) 0.62f else 0.45f,
            grainRoughness = if (f.grain > 0.22f) 0.6f else 0.45f,
        )
        return when (f.family) {
            "iPhone-inspired" -> base.copy(
                contrast = 0.03f, sharpness = 0.10f, glow = 0.04f,
                grade = ColorGrade(
                    shadows = GradeWheel(210f, 0.03f),
                    bands = bands(
                        GradeBand.Green to BandGrade(4.2f, -0.078f, 0.000f),
                        GradeBand.Red to BandGrade(0.0f, -0.030f, 0.012f),
                    ),
                    master = softS,
                ),
            )
            "Fuji-inspired", "Fujiyama" -> base.copy(
                contrast = 0.02f, sharpness = 0.06f,
                grade = ColorGrade(
                    shadows = GradeWheel(195f, 0.05f),
                    highlights = GradeWheel(45f, 0.03f),
                    bands = bands(
                        GradeBand.Green to BandGrade(6.0f, -0.108f, -0.012f),
                        GradeBand.Red to BandGrade(-2.4f, -0.048f, 0.000f),
                        GradeBand.Blue to BandGrade(0.0f, -0.024f, -0.018f),
                    ),
                    master = softS,
                ),
            )
            "Kodak-inspired", "Kodok" -> base.copy(
                warmth = 0.05f, sharpness = 0.05f, halation = 0.08f,
                grade = ColorGrade(
                    shadows = GradeWheel(220f, 0.04f),
                    highlights = GradeWheel(40f, 0.05f),
                    bands = bands(
                        GradeBand.Red to BandGrade(0.0f, -0.024f, 0.006f),
                        GradeBand.Yellow to BandGrade(-3.0f, -0.036f, 0.000f),
                        GradeBand.Green to BandGrade(4.8f, -0.084f, 0.000f),
                    ),
                    master = softS,
                ),
            )
            "Pocket CCD" -> base.copy(
                contrast = 0.01f, sharpness = 0.16f, glow = 0.05f,
                grade = ColorGrade(
                    shadows = GradeWheel(200f, 0.04f),
                    bands = bands(
                        GradeBand.Cyan to BandGrade(0.0f, 0.030f, -0.012f),
                        GradeBand.Green to BandGrade(3.6f, -0.060f, 0.000f),
                    ),
                    master = strongS,
                ),
            )
            "Instant & Flash", "Polaris" -> base.copy(
                contrast = 0.02f, glow = 0.12f, halation = 0.10f, sharpness = 0.02f,
                grade = ColorGrade(
                    highlights = GradeWheel(45f, 0.04f),
                    bands = bands(GradeBand.Red to BandGrade(0.0f, -0.036f, 0.012f)),
                    master = highkey,
                ),
            )
            "Portrait" -> base.copy(
                contrast = -0.05f, glow = 0.10f, sharpness = -0.04f,
                grade = ColorGrade(
                    bands = bands(
                        GradeBand.Red to BandGrade(0.0f, -0.054f, 0.018f),
                        GradeBand.Yellow to BandGrade(0.0f, -0.042f, 0.012f),
                        GradeBand.Green to BandGrade(3.6f, -0.090f, 0.000f),
                    ),
                    master = highkey,
                ),
            )
            "Monochrome", "Leika" -> base.copy(
                contrast = 0.04f, sharpness = 0.08f,
                grade = ColorGrade(master = strongS),
            )
            "Night", "Sinestill" -> base.copy(
                contrast = 0.03f, halation = 0.18f, glow = 0.08f, sharpness = 0.06f,
                grade = ColorGrade(
                    shadows = GradeWheel(225f, 0.05f),
                    highlights = GradeWheel(35f, 0.04f),
                    bands = bands(
                        GradeBand.Blue to BandGrade(0.0f, 0.024f, -0.024f),
                        GradeBand.Red to BandGrade(0.0f, 0.018f, 0.000f),
                    ),
                    master = strongS,
                ),
            )
            "Print & Negative", "Agpa", "Ilpord" -> base.copy(
                contrast = -0.04f, halation = 0.06f, sharpness = 0.03f,
                grade = ColorGrade(
                    shadows = GradeWheel(210f, 0.04f),
                    bands = bands(
                        GradeBand.Green to BandGrade(4.8f, -0.090f, 0.000f),
                        GradeBand.Yellow to BandGrade(-2.4f, -0.030f, 0.000f),
                    ),
                    master = matte,
                ),
            )
            "Slide" -> base.copy(
                contrast = 0.05f, saturation = 0.04f, sharpness = 0.10f,
                grade = ColorGrade(
                    bands = bands(
                        GradeBand.Green to BandGrade(5.4f, -0.048f, -0.012f),
                        GradeBand.Blue to BandGrade(0.0f, 0.030f, -0.024f),
                    ),
                    master = strongS,
                ),
            )
            "Editorial", "Documentary" -> base.copy(
                contrast = 0.02f, sharpness = 0.08f,
                grade = ColorGrade(
                    shadows = GradeWheel(205f, 0.03f),
                    bands = bands(GradeBand.Green to BandGrade(4.2f, -0.072f, 0.000f)),
                    master = softS,
                ),
            )
            "Available Light" -> base.copy(
                warmth = 0.04f, glow = 0.10f, halation = 0.08f, sharpness = 0.02f,
                grade = ColorGrade(
                    highlights = GradeWheel(42f, 0.04f),
                    bands = bands(GradeBand.Red to BandGrade(0.0f, -0.036f, 0.012f)),
                    master = softS,
                ),
            )
            "Roll 35" -> base.copy(
                warmth = 0.06f, halation = 0.12f, sharpness = 0.04f,
                grade = ColorGrade(
                    shadows = GradeWheel(222f, 0.05f),
                    highlights = GradeWheel(40f, 0.04f),
                    bands = bands(
                        GradeBand.Green to BandGrade(4.2f, -0.07f, 0f),
                        GradeBand.Red to BandGrade(0f, -0.03f, 0.01f),
                    ),
                    master = if (f.fade > 0.12f) matte else softS,
                ),
            )
            else -> base.copy(
                contrast = 0.0f, sharpness = 0.06f, glow = 0.04f,
                grade = ColorGrade(
                    bands = bands(
                        GradeBand.Green to BandGrade(4.2f, -0.072f, 0.000f),
                        GradeBand.Red to BandGrade(0.0f, -0.030f, 0.006f),
                    ),
                    master = if (f.fade > 0.12f) matte else softS,
                ),
            )
        }
    }
}
