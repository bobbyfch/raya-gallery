package com.limaraya.raya.data

/**
 * Camera Lab: brand-pure shelves (Fuji ya Fuji, Canon ya Canon, dst).
 * Each look = a restrained simulation core (affine matrix: gentle chroma and
 * endpoint anchors only) plus an authored [LookRecipe] — tone, white-balance
 * shift, curves, grading wheels, HSL bands, grain, glow, halation — that is
 * written into the editor tools on selection, the way real camera recipes
 * (film sim + highlight/shadow tone + colour + WB shift + grain + clarity)
 * work. Hue character lives in HSL bands (muted film greens, protected
 * skin, deepened blues), never in heavy endpoint casts.
 * Original Raya recipes inspired by published maker look systems and current
 * app/scene trends. No manufacturer LUT, profile, or extracted asset.
 */
internal object CameraLabLooks {
    private val recipesById: Map<String, LookRecipe> = mapOf(
        "ca-g7x-flash" to LookRecipe(
            exposure = 0.03f, contrast = 0.12f, saturation = 0.10f,
            warmth = 0.10f, tint = 0.06f, highlights = -0.10f, shadows = -0.14f,
            whites = 0.04f, blacks = -0.10f, glow = 0.10f, halation = 0.16f,
            sharpness = 0.10f,
            grade = ColorGrade(
                shadows = GradeWheel(320.00f, 0.05f),
                highlights = GradeWheel(40.00f, 0.04f),
                bands = mapOf(GradeBand.Red to BandGrade(0.00f, -0.06f, 0.02f), GradeBand.Green to BandGrade(8.00f, -0.14f, 0.00f), GradeBand.Blue to BandGrade(0.00f, 0.03f, -0.04f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "ca-ixus-mirror" to LookRecipe(
            exposure = 0.04f, contrast = 0.14f, saturation = 0.06f,
            warmth = 0.02f, tint = 0.02f, highlights = -0.06f, shadows = -0.10f,
            whites = 0.08f, blacks = -0.06f, glow = 0.06f, halation = 0.10f,
            sharpness = 0.14f,
            grade = ColorGrade(
                shadows = GradeWheel(200.00f, 0.05f),
                highlights = GradeWheel(45.00f, 0.03f),
                bands = mapOf(GradeBand.Cyan to BandGrade(0.00f, 0.04f, -0.02f), GradeBand.Green to BandGrade(6.00f, -0.12f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "ca-portrait" to LookRecipe(
            exposure = 0.09f, contrast = -0.12f, saturation = 0.02f,
            warmth = 0.12f, tint = 0.08f, highlights = -0.14f, shadows = 0.16f,
            whites = -0.04f, blacks = 0.04f, glow = 0.14f, halation = 0.00f,
            sharpness = -0.06f,
            grade = ColorGrade(
                shadows = GradeWheel(30.00f, 0.04f),
                highlights = GradeWheel(45.00f, 0.05f),
                bands = mapOf(GradeBand.Red to BandGrade(0.00f, -0.10f, 0.03f), GradeBand.Yellow to BandGrade(0.00f, -0.08f, 0.02f), GradeBand.Green to BandGrade(6.00f, -0.16f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "ca-landscape" to LookRecipe(
            exposure = 0.00f, contrast = 0.12f, saturation = 0.14f,
            warmth = -0.02f, tint = 0.00f, highlights = -0.04f, shadows = -0.08f,
            whites = 0.06f, blacks = -0.06f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.16f,
            grade = ColorGrade(
                shadows = GradeWheel(210.00f, 0.04f),
                highlights = GradeWheel(200.00f, 0.03f),
                bands = mapOf(GradeBand.Green to BandGrade(10.00f, -0.06f, -0.02f), GradeBand.Blue to BandGrade(0.00f, 0.07f, -0.06f), GradeBand.Cyan to BandGrade(-6.00f, 0.05f, -0.04f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "ca-faithful" to LookRecipe(
            exposure = -0.02f, contrast = 0.08f, saturation = -0.06f,
            warmth = 0.08f, tint = 0.00f, highlights = -0.08f, shadows = -0.04f,
            whites = -0.02f, blacks = 0.02f, glow = 0.04f, halation = 0.00f,
            sharpness = 0.06f,
            grade = ColorGrade(
                shadows = GradeWheel(40.00f, 0.02f),
                highlights = GradeWheel(45.00f, 0.02f),
                bands = mapOf(GradeBand.Green to BandGrade(4.00f, -0.10f, 0.00f), GradeBand.Red to BandGrade(0.00f, -0.04f, 0.01f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "ca-neutral" to LookRecipe(
            exposure = 0.03f, contrast = -0.24f, saturation = -0.16f,
            warmth = 0.00f, tint = 0.00f, highlights = -0.16f, shadows = 0.16f,
            whites = -0.12f, blacks = 0.10f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.00f,
            grade = ColorGrade(
                shadows = GradeWheel(0.00f, 0.00f),
                highlights = GradeWheel(0.00f, 0.00f),
                bands = mapOf(GradeBand.Green to BandGrade(0.00f, -0.08f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 14), CurvePoint(64, 70), CurvePoint(128, 128), CurvePoint(192, 186), CurvePoint(255, 240))),
            ),
        ),
        "ca-ccd-school" to LookRecipe(
            exposure = 0.05f, contrast = 0.16f, saturation = 0.12f,
            warmth = -0.04f, tint = -0.04f, highlights = -0.02f, shadows = -0.12f,
            whites = 0.12f, blacks = -0.08f, glow = 0.04f, halation = 0.06f,
            sharpness = 0.18f,
            grade = ColorGrade(
                shadows = GradeWheel(195.00f, 0.06f),
                highlights = GradeWheel(190.00f, 0.04f),
                bands = mapOf(GradeBand.Cyan to BandGrade(-4.00f, 0.07f, -0.02f), GradeBand.Blue to BandGrade(0.00f, 0.05f, -0.04f), GradeBand.Green to BandGrade(10.00f, -0.10f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "ca-charmera" to LookRecipe(
            exposure = 0.10f, contrast = 0.02f, saturation = 0.14f,
            warmth = 0.00f, tint = -0.06f, highlights = -0.12f, shadows = 0.14f,
            whites = -0.08f, blacks = 0.10f, glow = 0.08f, halation = 0.10f,
            sharpness = -0.20f,
            grade = ColorGrade(
                shadows = GradeWheel(35.00f, 0.06f),
                highlights = GradeWheel(45.00f, 0.05f),
                bands = mapOf(GradeBand.Red to BandGrade(0.00f, -0.08f, 0.02f), GradeBand.Green to BandGrade(8.00f, -0.18f, 0.02f), GradeBand.Blue to BandGrade(0.00f, -0.06f, 0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 10), CurvePoint(64, 66), CurvePoint(128, 129), CurvePoint(192, 193), CurvePoint(255, 244))),
            ),
        ),
        "ni-dream" to LookRecipe(
            exposure = 0.12f, contrast = -0.14f, saturation = -0.20f,
            warmth = 0.12f, tint = 0.02f, highlights = -0.18f, shadows = 0.18f,
            whites = -0.10f, blacks = 0.12f, glow = 0.22f, halation = 0.06f,
            sharpness = -0.12f,
            grade = ColorGrade(
                shadows = GradeWheel(35.00f, 0.07f),
                highlights = GradeWheel(45.00f, 0.08f),
                bands = mapOf(GradeBand.Yellow to BandGrade(0.00f, -0.10f, 0.03f), GradeBand.Green to BandGrade(-8.00f, -0.20f, 0.03f), GradeBand.Red to BandGrade(0.00f, -0.08f, 0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 10), CurvePoint(64, 66), CurvePoint(128, 129), CurvePoint(192, 193), CurvePoint(255, 244))),
            ),
        ),
        "ni-morning" to LookRecipe(
            exposure = 0.06f, contrast = 0.06f, saturation = 0.04f,
            warmth = -0.06f, tint = -0.02f, highlights = -0.12f, shadows = 0.10f,
            whites = -0.04f, blacks = 0.06f, glow = 0.12f, halation = 0.00f,
            sharpness = 0.08f,
            grade = ColorGrade(
                shadows = GradeWheel(210.00f, 0.04f),
                highlights = GradeWheel(50.00f, 0.05f),
                bands = mapOf(GradeBand.Blue to BandGrade(0.00f, 0.03f, -0.03f), GradeBand.Green to BandGrade(6.00f, -0.14f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "ni-pop" to LookRecipe(
            exposure = 0.05f, contrast = 0.14f, saturation = 0.20f,
            warmth = 0.08f, tint = 0.06f, highlights = -0.04f, shadows = -0.10f,
            whites = 0.08f, blacks = -0.08f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.18f,
            grade = ColorGrade(
                shadows = GradeWheel(260.00f, 0.04f),
                highlights = GradeWheel(45.00f, 0.03f),
                bands = mapOf(GradeBand.Red to BandGrade(0.00f, 0.10f, -0.02f), GradeBand.Green to BandGrade(8.00f, -0.04f, -0.02f), GradeBand.Blue to BandGrade(0.00f, 0.06f, -0.05f), GradeBand.Yellow to BandGrade(0.00f, 0.08f, -0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "ni-sunday" to LookRecipe(
            exposure = 0.02f, contrast = -0.10f, saturation = -0.08f,
            warmth = 0.02f, tint = -0.06f, highlights = -0.16f, shadows = 0.16f,
            whites = -0.08f, blacks = 0.10f, glow = 0.16f, halation = 0.04f,
            sharpness = -0.08f,
            grade = ColorGrade(
                shadows = GradeWheel(40.00f, 0.06f),
                highlights = GradeWheel(50.00f, 0.06f),
                bands = mapOf(GradeBand.Green to BandGrade(-6.00f, -0.22f, 0.03f), GradeBand.Yellow to BandGrade(0.00f, -0.10f, 0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 10), CurvePoint(64, 66), CurvePoint(128, 129), CurvePoint(192, 193), CurvePoint(255, 244))),
            ),
        ),
        "ni-denim" to LookRecipe(
            exposure = 0.00f, contrast = 0.06f, saturation = -0.06f,
            warmth = -0.10f, tint = 0.02f, highlights = -0.10f, shadows = 0.02f,
            whites = 0.00f, blacks = -0.02f, glow = 0.04f, halation = 0.00f,
            sharpness = 0.10f,
            grade = ColorGrade(
                shadows = GradeWheel(225.00f, 0.09f),
                highlights = GradeWheel(210.00f, 0.04f),
                bands = mapOf(GradeBand.Blue to BandGrade(0.00f, 0.04f, -0.05f), GradeBand.Red to BandGrade(0.00f, -0.16f, 0.02f), GradeBand.Green to BandGrade(8.00f, -0.18f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "ni-toy" to LookRecipe(
            exposure = 0.03f, contrast = 0.10f, saturation = 0.12f,
            warmth = 0.08f, tint = -0.02f, highlights = -0.08f, shadows = -0.04f,
            whites = 0.04f, blacks = -0.04f, glow = 0.06f, halation = 0.08f,
            sharpness = 0.06f,
            grade = ColorGrade(
                shadows = GradeWheel(320.00f, 0.05f),
                highlights = GradeWheel(45.00f, 0.04f),
                bands = mapOf(GradeBand.Green to BandGrade(10.00f, -0.12f, 0.00f), GradeBand.Red to BandGrade(0.00f, 0.04f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "ni-charcoal" to LookRecipe(
            exposure = 0.07f, contrast = 0.02f, saturation = -1.00f,
            warmth = 0.00f, tint = 0.00f, highlights = -0.10f, shadows = 0.14f,
            whites = 0.00f, blacks = -0.04f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.10f,
            grade = ColorGrade(
                shadows = GradeWheel(0.00f, 0.00f),
                highlights = GradeWheel(0.00f, 0.00f),
                bands = mapOf(),
                master = GradeCurve(listOf(CurvePoint(0, 6), CurvePoint(64, 58), CurvePoint(128, 128), CurvePoint(192, 198), CurvePoint(255, 252))),
            ),
        ),
        "ni-graphite" to LookRecipe(
            exposure = 0.00f, contrast = 0.22f, saturation = -1.00f,
            warmth = -0.02f, tint = 0.00f, highlights = -0.04f, shadows = -0.16f,
            whites = 0.10f, blacks = -0.14f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.22f,
            grade = ColorGrade(
                shadows = GradeWheel(220.00f, 0.03f),
                highlights = GradeWheel(0.00f, 0.00f),
                bands = mapOf(),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 48), CurvePoint(128, 128), CurvePoint(192, 208), CurvePoint(255, 255))),
            ),
        ),
        "so-pt" to LookRecipe(
            exposure = 0.08f, contrast = -0.12f, saturation = -0.05f,
            warmth = 0.01f, tint = 0.00f, highlights = -0.16f, shadows = 0.12f,
            whites = -0.06f, blacks = 0.06f, glow = 0.16f, halation = 0.00f,
            sharpness = -0.08f,
            grade = ColorGrade(
                shadows = GradeWheel(30.00f, 0.04f),
                highlights = GradeWheel(45.00f, 0.05f),
                bands = mapOf(GradeBand.Red to BandGrade(0.00f, -0.12f, 0.03f), GradeBand.Yellow to BandGrade(0.00f, -0.10f, 0.02f), GradeBand.Green to BandGrade(6.00f, -0.18f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "so-vv" to LookRecipe(
            exposure = 0.02f, contrast = 0.18f, saturation = 0.22f,
            warmth = -0.06f, tint = 0.00f, highlights = -0.04f, shadows = -0.10f,
            whites = 0.08f, blacks = -0.08f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.18f,
            grade = ColorGrade(
                shadows = GradeWheel(230.00f, 0.04f),
                highlights = GradeWheel(200.00f, 0.03f),
                bands = mapOf(GradeBand.Blue to BandGrade(0.00f, 0.08f, -0.06f), GradeBand.Green to BandGrade(8.00f, -0.02f, -0.02f), GradeBand.Red to BandGrade(0.00f, 0.10f, -0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "so-fl" to LookRecipe(
            exposure = -0.02f, contrast = 0.16f, saturation = -0.12f,
            warmth = 0.02f, tint = 0.02f, highlights = -0.12f, shadows = 0.02f,
            whites = -0.02f, blacks = -0.02f, glow = 0.06f, halation = 0.00f,
            sharpness = 0.14f,
            grade = ColorGrade(
                shadows = GradeWheel(160.00f, 0.06f),
                highlights = GradeWheel(50.00f, 0.04f),
                bands = mapOf(GradeBand.Green to BandGrade(12.00f, -0.26f, -0.02f), GradeBand.Yellow to BandGrade(-6.00f, -0.14f, 0.00f), GradeBand.Red to BandGrade(0.00f, -0.08f, 0.01f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "so-fl2" to LookRecipe(
            exposure = 0.01f, contrast = 0.18f, saturation = -0.16f,
            warmth = 0.08f, tint = 0.02f, highlights = -0.10f, shadows = -0.06f,
            whites = 0.00f, blacks = -0.06f, glow = 0.08f, halation = 0.04f,
            sharpness = 0.12f,
            grade = ColorGrade(
                shadows = GradeWheel(150.00f, 0.07f),
                highlights = GradeWheel(45.00f, 0.05f),
                bands = mapOf(GradeBand.Green to BandGrade(14.00f, -0.30f, -0.02f), GradeBand.Yellow to BandGrade(-8.00f, -0.18f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "so-fl3" to LookRecipe(
            exposure = 0.10f, contrast = -0.10f, saturation = 0.08f,
            warmth = -0.06f, tint = 0.00f, highlights = -0.14f, shadows = 0.08f,
            whites = -0.04f, blacks = 0.04f, glow = 0.08f, halation = 0.00f,
            sharpness = 0.10f,
            grade = ColorGrade(
                shadows = GradeWheel(205.00f, 0.05f),
                highlights = GradeWheel(200.00f, 0.03f),
                bands = mapOf(GradeBand.Blue to BandGrade(0.00f, 0.04f, -0.04f), GradeBand.Green to BandGrade(8.00f, -0.16f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "so-in" to LookRecipe(
            exposure = 0.10f, contrast = -0.16f, saturation = -0.14f,
            warmth = -0.04f, tint = -0.04f, highlights = -0.20f, shadows = 0.20f,
            whites = -0.12f, blacks = 0.14f, glow = 0.14f, halation = 0.02f,
            sharpness = -0.10f,
            grade = ColorGrade(
                shadows = GradeWheel(160.00f, 0.05f),
                highlights = GradeWheel(50.00f, 0.05f),
                bands = mapOf(GradeBand.Green to BandGrade(10.00f, -0.24f, 0.02f), GradeBand.Red to BandGrade(0.00f, -0.10f, 0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 10), CurvePoint(64, 66), CurvePoint(128, 129), CurvePoint(192, 193), CurvePoint(255, 244))),
            ),
        ),
        "so-sh" to LookRecipe(
            exposure = 0.12f, contrast = -0.12f, saturation = -0.02f,
            warmth = -0.04f, tint = -0.04f, highlights = -0.22f, shadows = 0.22f,
            whites = -0.08f, blacks = 0.14f, glow = 0.20f, halation = 0.00f,
            sharpness = -0.10f,
            grade = ColorGrade(
                shadows = GradeWheel(35.00f, 0.04f),
                highlights = GradeWheel(50.00f, 0.06f),
                bands = mapOf(GradeBand.Red to BandGrade(0.00f, -0.10f, 0.03f), GradeBand.Green to BandGrade(6.00f, -0.18f, 0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 16), CurvePoint(64, 78), CurvePoint(128, 140), CurvePoint(192, 202), CurvePoint(255, 248))),
            ),
        ),
        "so-bw" to LookRecipe(
            exposure = -0.02f, contrast = 0.18f, saturation = -1.00f,
            warmth = 0.00f, tint = 0.00f, highlights = -0.08f, shadows = -0.10f,
            whites = 0.04f, blacks = -0.06f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.16f,
            grade = ColorGrade(
                shadows = GradeWheel(0.00f, 0.00f),
                highlights = GradeWheel(0.00f, 0.00f),
                bands = mapOf(),
                master = GradeCurve(listOf(CurvePoint(0, 6), CurvePoint(64, 58), CurvePoint(128, 128), CurvePoint(192, 198), CurvePoint(255, 252))),
            ),
        ),
        "pa-classic" to LookRecipe(
            exposure = 0.04f, contrast = 0.06f, saturation = -0.16f,
            warmth = 0.04f, tint = 0.02f, highlights = -0.12f, shadows = 0.06f,
            whites = -0.04f, blacks = 0.04f, glow = 0.06f, halation = 0.02f,
            sharpness = 0.10f,
            grade = ColorGrade(
                shadows = GradeWheel(170.00f, 0.07f),
                highlights = GradeWheel(55.00f, 0.05f),
                bands = mapOf(GradeBand.Green to BandGrade(14.00f, -0.28f, -0.02f), GradeBand.Yellow to BandGrade(-8.00f, -0.16f, 0.00f), GradeBand.Blue to BandGrade(0.00f, 0.02f, -0.03f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "pa-neo" to LookRecipe(
            exposure = 0.03f, contrast = 0.08f, saturation = 0.02f,
            warmth = -0.10f, tint = 0.00f, highlights = -0.14f, shadows = 0.10f,
            whites = -0.06f, blacks = 0.06f, glow = 0.08f, halation = 0.00f,
            sharpness = 0.08f,
            grade = ColorGrade(
                shadows = GradeWheel(180.00f, 0.06f),
                highlights = GradeWheel(200.00f, 0.03f),
                bands = mapOf(GradeBand.Green to BandGrade(12.00f, -0.22f, 0.00f), GradeBand.Cyan to BandGrade(0.00f, 0.03f, -0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "pa-gold" to LookRecipe(
            exposure = 0.04f, contrast = 0.04f, saturation = -0.02f,
            warmth = 0.12f, tint = 0.02f, highlights = -0.12f, shadows = 0.08f,
            whites = -0.04f, blacks = 0.06f, glow = 0.14f, halation = 0.06f,
            sharpness = 0.06f,
            grade = ColorGrade(
                shadows = GradeWheel(35.00f, 0.07f),
                highlights = GradeWheel(48.00f, 0.09f),
                bands = mapOf(GradeBand.Yellow to BandGrade(0.00f, -0.06f, 0.02f), GradeBand.Green to BandGrade(10.00f, -0.24f, 0.00f), GradeBand.Red to BandGrade(0.00f, -0.06f, 0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "pa-natural" to LookRecipe(
            exposure = 0.02f, contrast = 0.08f, saturation = -0.10f,
            warmth = -0.08f, tint = 0.00f, highlights = -0.14f, shadows = 0.10f,
            whites = -0.05f, blacks = 0.05f, glow = 0.10f, halation = 0.00f,
            sharpness = 0.04f,
            grade = ColorGrade(
                shadows = GradeWheel(170.00f, 0.04f),
                highlights = GradeWheel(50.00f, 0.04f),
                bands = mapOf(GradeBand.Green to BandGrade(10.00f, -0.20f, 0.00f), GradeBand.Red to BandGrade(0.00f, -0.06f, 0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "pa-mono" to LookRecipe(
            exposure = 0.10f, contrast = 0.08f, saturation = -1.00f,
            warmth = 0.00f, tint = 0.00f, highlights = -0.08f, shadows = 0.14f,
            whites = 0.06f, blacks = -0.08f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.18f,
            grade = ColorGrade(
                shadows = GradeWheel(0.00f, 0.00f),
                highlights = GradeWheel(0.00f, 0.00f),
                bands = mapOf(),
                master = GradeCurve(listOf(CurvePoint(0, 6), CurvePoint(64, 58), CurvePoint(128, 128), CurvePoint(192, 198), CurvePoint(255, 252))),
            ),
        ),
        "pa-mono-d" to LookRecipe(
            exposure = 0.00f, contrast = 0.18f, saturation = -1.00f,
            warmth = 0.00f, tint = 0.00f, highlights = -0.02f, shadows = -0.20f,
            whites = 0.06f, blacks = -0.16f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.24f,
            grade = ColorGrade(
                shadows = GradeWheel(0.00f, 0.00f),
                highlights = GradeWheel(0.00f, 0.00f),
                bands = mapOf(),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 48), CurvePoint(128, 128), CurvePoint(192, 208), CurvePoint(255, 255))),
            ),
        ),
        "pa-cinelike" to LookRecipe(
            exposure = 0.01f, contrast = -0.08f, saturation = -0.08f,
            warmth = -0.08f, tint = -0.04f, highlights = -0.16f, shadows = 0.12f,
            whites = -0.08f, blacks = 0.08f, glow = 0.06f, halation = 0.00f,
            sharpness = 0.06f,
            grade = ColorGrade(
                shadows = GradeWheel(185.00f, 0.06f),
                highlights = GradeWheel(45.00f, 0.04f),
                bands = mapOf(GradeBand.Green to BandGrade(12.00f, -0.24f, 0.00f), GradeBand.Blue to BandGrade(0.00f, 0.01f, -0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 14), CurvePoint(64, 70), CurvePoint(128, 128), CurvePoint(192, 186), CurvePoint(255, 240))),
            ),
        ),
        "pa-portrait" to LookRecipe(
            exposure = 0.01f, contrast = 0.02f, saturation = -0.04f,
            warmth = 0.03f, tint = 0.03f, highlights = -0.15f, shadows = 0.02f,
            whites = -0.05f, blacks = 0.05f, glow = 0.15f, halation = 0.00f,
            sharpness = -0.06f,
            grade = ColorGrade(
                shadows = GradeWheel(32.00f, 0.04f),
                highlights = GradeWheel(46.00f, 0.05f),
                bands = mapOf(GradeBand.Red to BandGrade(0.00f, -0.11f, 0.03f), GradeBand.Green to BandGrade(8.00f, -0.18f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "om-pop" to LookRecipe(
            exposure = 0.02f, contrast = 0.16f, saturation = 0.24f,
            warmth = 0.08f, tint = 0.10f, highlights = -0.12f, shadows = -0.12f,
            whites = 0.10f, blacks = -0.10f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.16f,
            grade = ColorGrade(
                shadows = GradeWheel(300.00f, 0.05f),
                highlights = GradeWheel(45.00f, 0.03f),
                bands = mapOf(GradeBand.Red to BandGrade(0.00f, 0.12f, -0.02f), GradeBand.Blue to BandGrade(0.00f, 0.07f, -0.05f), GradeBand.Green to BandGrade(10.00f, -0.06f, -0.02f), GradeBand.Magenta to BandGrade(0.00f, 0.10f, -0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "om-pale" to LookRecipe(
            exposure = 0.14f, contrast = -0.20f, saturation = -0.24f,
            warmth = 0.12f, tint = 0.10f, highlights = -0.22f, shadows = 0.24f,
            whites = -0.12f, blacks = 0.16f, glow = 0.18f, halation = 0.00f,
            sharpness = -0.12f,
            grade = ColorGrade(
                shadows = GradeWheel(40.00f, 0.05f),
                highlights = GradeWheel(50.00f, 0.06f),
                bands = mapOf(GradeBand.Green to BandGrade(6.00f, -0.24f, 0.03f), GradeBand.Red to BandGrade(0.00f, -0.12f, 0.03f)),
                master = GradeCurve(listOf(CurvePoint(0, 16), CurvePoint(64, 78), CurvePoint(128, 140), CurvePoint(192, 202), CurvePoint(255, 248))),
            ),
        ),
        "om-grainy" to LookRecipe(
            exposure = 0.01f, contrast = 0.16f, saturation = -1.00f,
            warmth = 0.02f, tint = 0.00f, highlights = -0.08f, shadows = -0.06f,
            whites = 0.06f, blacks = -0.08f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.12f,
            grade = ColorGrade(
                shadows = GradeWheel(35.00f, 0.03f),
                highlights = GradeWheel(0.00f, 0.00f),
                bands = mapOf(),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 48), CurvePoint(128, 128), CurvePoint(192, 208), CurvePoint(255, 255))),
            ),
        ),
        "om-pinhole" to LookRecipe(
            exposure = 0.01f, contrast = 0.08f, saturation = 0.06f,
            warmth = 0.08f, tint = 0.02f, highlights = -0.12f, shadows = 0.04f,
            whites = -0.02f, blacks = -0.02f, glow = 0.08f, halation = 0.06f,
            sharpness = 0.02f,
            grade = ColorGrade(
                shadows = GradeWheel(35.00f, 0.06f),
                highlights = GradeWheel(45.00f, 0.04f),
                bands = mapOf(GradeBand.Green to BandGrade(8.00f, -0.18f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "om-dramatic" to LookRecipe(
            exposure = -0.02f, contrast = 0.12f, saturation = 0.08f,
            warmth = -0.06f, tint = 0.02f, highlights = -0.12f, shadows = -0.22f,
            whites = 0.02f, blacks = -0.18f, glow = 0.04f, halation = 0.00f,
            sharpness = 0.20f,
            grade = ColorGrade(
                shadows = GradeWheel(225.00f, 0.08f),
                highlights = GradeWheel(205.00f, 0.04f),
                bands = mapOf(GradeBand.Blue to BandGrade(0.00f, 0.05f, -0.07f), GradeBand.Green to BandGrade(10.00f, -0.16f, -0.03f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "om-vintage" to LookRecipe(
            exposure = 0.03f, contrast = -0.16f, saturation = -0.20f,
            warmth = 0.12f, tint = 0.03f, highlights = -0.16f, shadows = 0.16f,
            whites = -0.10f, blacks = 0.12f, glow = 0.12f, halation = 0.06f,
            sharpness = -0.08f,
            grade = ColorGrade(
                shadows = GradeWheel(35.00f, 0.07f),
                highlights = GradeWheel(48.00f, 0.07f),
                bands = mapOf(GradeBand.Green to BandGrade(8.00f, -0.26f, 0.02f), GradeBand.Red to BandGrade(0.00f, -0.10f, 0.02f), GradeBand.Blue to BandGrade(0.00f, -0.10f, 0.03f)),
                master = GradeCurve(listOf(CurvePoint(0, 10), CurvePoint(64, 66), CurvePoint(128, 129), CurvePoint(192, 193), CurvePoint(255, 244))),
            ),
        ),
        "om-bleach" to LookRecipe(
            exposure = 0.01f, contrast = 0.20f, saturation = -0.30f,
            warmth = 0.00f, tint = 0.01f, highlights = -0.06f, shadows = -0.14f,
            whites = 0.10f, blacks = -0.12f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.22f,
            grade = ColorGrade(
                shadows = GradeWheel(200.00f, 0.04f),
                highlights = GradeWheel(45.00f, 0.03f),
                bands = mapOf(GradeBand.Green to BandGrade(8.00f, -0.20f, -0.02f), GradeBand.Red to BandGrade(0.00f, -0.14f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "om-instant" to LookRecipe(
            exposure = 0.08f, contrast = -0.08f, saturation = 0.04f,
            warmth = 0.02f, tint = -0.04f, highlights = -0.18f, shadows = 0.20f,
            whites = -0.10f, blacks = 0.14f, glow = 0.16f, halation = 0.04f,
            sharpness = -0.10f,
            grade = ColorGrade(
                shadows = GradeWheel(38.00f, 0.06f),
                highlights = GradeWheel(50.00f, 0.06f),
                bands = mapOf(GradeBand.Green to BandGrade(8.00f, -0.22f, 0.02f), GradeBand.Red to BandGrade(0.00f, -0.08f, 0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 10), CurvePoint(64, 66), CurvePoint(128, 129), CurvePoint(192, 193), CurvePoint(255, 244))),
            ),
        ),
        "pe-bright" to LookRecipe(
            exposure = 0.04f, contrast = 0.10f, saturation = 0.14f,
            warmth = -0.04f, tint = 0.00f, highlights = -0.04f, shadows = -0.06f,
            whites = 0.08f, blacks = -0.06f, glow = 0.02f, halation = 0.00f,
            sharpness = 0.16f,
            grade = ColorGrade(
                shadows = GradeWheel(210.00f, 0.05f),
                highlights = GradeWheel(200.00f, 0.04f),
                bands = mapOf(GradeBand.Blue to BandGrade(0.00f, 0.08f, -0.06f), GradeBand.Cyan to BandGrade(-4.00f, 0.06f, -0.03f), GradeBand.Green to BandGrade(8.00f, -0.08f, -0.01f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "pe-portrait" to LookRecipe(
            exposure = 0.05f, contrast = -0.06f, saturation = -0.03f,
            warmth = 0.06f, tint = 0.10f, highlights = -0.14f, shadows = 0.10f,
            whites = -0.04f, blacks = 0.04f, glow = 0.14f, halation = 0.00f,
            sharpness = -0.06f,
            grade = ColorGrade(
                shadows = GradeWheel(330.00f, 0.05f),
                highlights = GradeWheel(45.00f, 0.04f),
                bands = mapOf(GradeBand.Red to BandGrade(-4.00f, -0.08f, 0.03f), GradeBand.Magenta to BandGrade(0.00f, 0.06f, 0.01f), GradeBand.Green to BandGrade(8.00f, -0.18f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "pe-vibrant" to LookRecipe(
            exposure = 0.02f, contrast = 0.18f, saturation = 0.22f,
            warmth = -0.04f, tint = -0.02f, highlights = -0.04f, shadows = -0.10f,
            whites = 0.08f, blacks = -0.08f, glow = 0.00f, halation = 0.00f,
            sharpness = 0.18f,
            grade = ColorGrade(
                shadows = GradeWheel(260.00f, 0.04f),
                highlights = GradeWheel(45.00f, 0.03f),
                bands = mapOf(GradeBand.Red to BandGrade(0.00f, 0.12f, -0.02f), GradeBand.Green to BandGrade(8.00f, -0.04f, -0.02f), GradeBand.Blue to BandGrade(0.00f, 0.07f, -0.05f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "pe-muted" to LookRecipe(
            exposure = 0.06f, contrast = -0.06f, saturation = -0.24f,
            warmth = -0.06f, tint = -0.08f, highlights = -0.22f, shadows = 0.24f,
            whites = -0.12f, blacks = 0.16f, glow = 0.16f, halation = 0.00f,
            sharpness = -0.10f,
            grade = ColorGrade(
                shadows = GradeWheel(40.00f, 0.04f),
                highlights = GradeWheel(50.00f, 0.05f),
                bands = mapOf(GradeBand.Green to BandGrade(6.00f, -0.26f, 0.03f), GradeBand.Red to BandGrade(0.00f, -0.12f, 0.03f)),
                master = GradeCurve(listOf(CurvePoint(0, 16), CurvePoint(64, 78), CurvePoint(128, 140), CurvePoint(192, 202), CurvePoint(255, 248))),
            ),
        ),
        "pe-reversal" to LookRecipe(
            exposure = 0.00f, contrast = 0.16f, saturation = 0.16f,
            warmth = 0.00f, tint = -0.02f, highlights = -0.12f, shadows = -0.20f,
            whites = 0.04f, blacks = -0.16f, glow = 0.02f, halation = 0.02f,
            sharpness = 0.20f,
            grade = ColorGrade(
                shadows = GradeWheel(220.00f, 0.06f),
                highlights = GradeWheel(200.00f, 0.03f),
                bands = mapOf(GradeBand.Blue to BandGrade(0.00f, 0.06f, -0.06f), GradeBand.Green to BandGrade(10.00f, -0.12f, -0.03f), GradeBand.Red to BandGrade(0.00f, 0.06f, -0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "pe-cross" to LookRecipe(
            exposure = 0.02f, contrast = 0.12f, saturation = 0.10f,
            warmth = -0.08f, tint = -0.10f, highlights = -0.08f, shadows = -0.08f,
            whites = 0.06f, blacks = -0.06f, glow = 0.04f, halation = 0.04f,
            sharpness = 0.12f,
            grade = ColorGrade(
                shadows = GradeWheel(150.00f, 0.10f),
                highlights = GradeWheel(320.00f, 0.05f),
                bands = mapOf(GradeBand.Green to BandGrade(16.00f, -0.10f, -0.02f), GradeBand.Magenta to BandGrade(0.00f, 0.10f, -0.02f), GradeBand.Blue to BandGrade(0.00f, 0.04f, -0.04f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "si-cinema" to LookRecipe(
            exposure = -0.01f, contrast = 0.08f, saturation = -0.14f,
            warmth = -0.02f, tint = 0.01f, highlights = -0.14f, shadows = 0.04f,
            whites = -0.06f, blacks = 0.00f, glow = 0.06f, halation = 0.02f,
            sharpness = 0.08f,
            grade = ColorGrade(
                shadows = GradeWheel(190.00f, 0.07f),
                highlights = GradeWheel(42.00f, 0.04f),
                bands = mapOf(GradeBand.Green to BandGrade(12.00f, -0.26f, -0.02f), GradeBand.Red to BandGrade(0.00f, -0.08f, 0.01f)),
                master = GradeCurve(listOf(CurvePoint(0, 14), CurvePoint(64, 70), CurvePoint(128, 128), CurvePoint(192, 186), CurvePoint(255, 240))),
            ),
        ),
        "si-teal-orange" to LookRecipe(
            exposure = 0.01f, contrast = 0.14f, saturation = 0.10f,
            warmth = 0.06f, tint = 0.02f, highlights = -0.08f, shadows = -0.12f,
            whites = 0.06f, blacks = -0.10f, glow = 0.06f, halation = 0.04f,
            sharpness = 0.14f,
            grade = ColorGrade(
                shadows = GradeWheel(190.00f, 0.11f),
                highlights = GradeWheel(38.00f, 0.07f),
                bands = mapOf(GradeBand.Cyan to BandGrade(0.00f, 0.06f, -0.04f), GradeBand.Yellow to BandGrade(-10.00f, -0.08f, 0.00f), GradeBand.Green to BandGrade(14.00f, -0.24f, -0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "si-sunset" to LookRecipe(
            exposure = 0.02f, contrast = 0.10f, saturation = 0.12f,
            warmth = 0.12f, tint = 0.04f, highlights = -0.10f, shadows = -0.08f,
            whites = 0.04f, blacks = -0.08f, glow = 0.14f, halation = 0.10f,
            sharpness = 0.08f,
            grade = ColorGrade(
                shadows = GradeWheel(330.00f, 0.06f),
                highlights = GradeWheel(35.00f, 0.10f),
                bands = mapOf(GradeBand.Red to BandGrade(0.00f, 0.08f, -0.01f), GradeBand.Yellow to BandGrade(0.00f, -0.04f, 0.01f), GradeBand.Green to BandGrade(10.00f, -0.22f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "si-forest" to LookRecipe(
            exposure = 0.00f, contrast = 0.10f, saturation = 0.04f,
            warmth = -0.02f, tint = -0.04f, highlights = -0.10f, shadows = -0.10f,
            whites = 0.02f, blacks = -0.10f, glow = 0.04f, halation = 0.00f,
            sharpness = 0.14f,
            grade = ColorGrade(
                shadows = GradeWheel(160.00f, 0.08f),
                highlights = GradeWheel(55.00f, 0.04f),
                bands = mapOf(GradeBand.Green to BandGrade(16.00f, -0.18f, -0.04f), GradeBand.Yellow to BandGrade(-8.00f, -0.14f, -0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "si-fov-blue" to LookRecipe(
            exposure = 0.02f, contrast = 0.04f, saturation = -0.02f,
            warmth = -0.12f, tint = 0.02f, highlights = -0.12f, shadows = 0.06f,
            whites = -0.04f, blacks = 0.04f, glow = 0.06f, halation = 0.00f,
            sharpness = 0.10f,
            grade = ColorGrade(
                shadows = GradeWheel(228.00f, 0.09f),
                highlights = GradeWheel(215.00f, 0.05f),
                bands = mapOf(GradeBand.Blue to BandGrade(0.00f, 0.06f, -0.05f), GradeBand.Red to BandGrade(0.00f, -0.12f, 0.02f), GradeBand.Green to BandGrade(10.00f, -0.20f, 0.00f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "si-fov-yellow" to LookRecipe(
            exposure = 0.04f, contrast = 0.04f, saturation = 0.00f,
            warmth = 0.12f, tint = -0.02f, highlights = -0.12f, shadows = 0.08f,
            whites = -0.04f, blacks = 0.06f, glow = 0.10f, halation = 0.04f,
            sharpness = 0.08f,
            grade = ColorGrade(
                shadows = GradeWheel(45.00f, 0.07f),
                highlights = GradeWheel(50.00f, 0.09f),
                bands = mapOf(GradeBand.Yellow to BandGrade(0.00f, 0.04f, 0.01f), GradeBand.Green to BandGrade(-8.00f, -0.24f, 0.01f), GradeBand.Blue to BandGrade(0.00f, -0.14f, 0.03f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "ap-grd-flash" to LookRecipe(
            exposure = 0.05f, contrast = 0.18f, saturation = 0.12f,
            warmth = -0.03f, tint = 0.03f, highlights = -0.08f, shadows = -0.16f,
            whites = 0.12f, blacks = -0.12f, glow = 0.08f, halation = 0.12f,
            sharpness = 0.16f,
            grade = ColorGrade(
                shadows = GradeWheel(215.00f, 0.07f),
                highlights = GradeWheel(45.00f, 0.03f),
                bands = mapOf(GradeBand.Green to BandGrade(10.00f, -0.18f, -0.02f), GradeBand.Blue to BandGrade(0.00f, 0.04f, -0.04f), GradeBand.Red to BandGrade(0.00f, -0.04f, 0.01f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "ap-ofm-outdoor" to LookRecipe(
            exposure = 0.04f, contrast = 0.08f, saturation = 0.10f,
            warmth = 0.03f, tint = 0.00f, highlights = -0.08f, shadows = -0.06f,
            whites = 0.06f, blacks = -0.06f, glow = 0.04f, halation = 0.00f,
            sharpness = 0.14f,
            grade = ColorGrade(
                shadows = GradeWheel(200.00f, 0.04f),
                highlights = GradeWheel(48.00f, 0.04f),
                bands = mapOf(GradeBand.Green to BandGrade(8.00f, -0.14f, -0.01f), GradeBand.Blue to BandGrade(0.00f, 0.05f, -0.04f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "ap-fxn-temp" to LookRecipe(
            exposure = 0.04f, contrast = -0.06f, saturation = -0.04f,
            warmth = 0.12f, tint = 0.03f, highlights = -0.14f, shadows = 0.10f,
            whites = -0.06f, blacks = 0.06f, glow = 0.12f, halation = 0.06f,
            sharpness = 0.02f,
            grade = ColorGrade(
                shadows = GradeWheel(35.00f, 0.06f),
                highlights = GradeWheel(47.00f, 0.07f),
                bands = mapOf(GradeBand.Green to BandGrade(8.00f, -0.22f, 0.00f), GradeBand.Red to BandGrade(0.00f, -0.08f, 0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 4), CurvePoint(64, 60), CurvePoint(128, 128), CurvePoint(192, 196), CurvePoint(255, 250))),
            ),
        ),
        "ap-cpm35" to LookRecipe(
            exposure = 0.03f, contrast = -0.14f, saturation = -0.12f,
            warmth = 0.10f, tint = 0.02f, highlights = -0.14f, shadows = 0.14f,
            whites = -0.08f, blacks = 0.10f, glow = 0.10f, halation = 0.06f,
            sharpness = -0.04f,
            grade = ColorGrade(
                shadows = GradeWheel(38.00f, 0.06f),
                highlights = GradeWheel(48.00f, 0.06f),
                bands = mapOf(GradeBand.Green to BandGrade(8.00f, -0.24f, 0.01f), GradeBand.Blue to BandGrade(0.00f, -0.08f, 0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 10), CurvePoint(64, 66), CurvePoint(128, 129), CurvePoint(192, 193), CurvePoint(255, 244))),
            ),
        ),
        "ap-ccd-r" to LookRecipe(
            exposure = 0.05f, contrast = 0.18f, saturation = 0.14f,
            warmth = -0.05f, tint = -0.03f, highlights = -0.04f, shadows = -0.14f,
            whites = 0.14f, blacks = -0.10f, glow = 0.05f, halation = 0.08f,
            sharpness = 0.20f,
            grade = ColorGrade(
                shadows = GradeWheel(198.00f, 0.07f),
                highlights = GradeWheel(192.00f, 0.04f),
                bands = mapOf(GradeBand.Cyan to BandGrade(-4.00f, 0.08f, -0.03f), GradeBand.Green to BandGrade(10.00f, -0.12f, -0.01f), GradeBand.Blue to BandGrade(0.00f, 0.05f, -0.04f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "ap-disposable" to LookRecipe(
            exposure = 0.04f, contrast = -0.06f, saturation = 0.02f,
            warmth = 0.12f, tint = 0.04f, highlights = -0.12f, shadows = 0.12f,
            whites = -0.06f, blacks = 0.10f, glow = 0.10f, halation = 0.10f,
            sharpness = -0.08f,
            grade = ColorGrade(
                shadows = GradeWheel(36.00f, 0.07f),
                highlights = GradeWheel(47.00f, 0.06f),
                bands = mapOf(GradeBand.Green to BandGrade(8.00f, -0.24f, 0.01f), GradeBand.Red to BandGrade(0.00f, -0.06f, 0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 10), CurvePoint(64, 66), CurvePoint(128, 129), CurvePoint(192, 193), CurvePoint(255, 244))),
            ),
        ),
        "ap-dark-sunset" to LookRecipe(
            exposure = -0.03f, contrast = 0.10f, saturation = 0.10f,
            warmth = 0.08f, tint = 0.04f, highlights = -0.18f, shadows = -0.18f,
            whites = 0.02f, blacks = -0.16f, glow = 0.12f, halation = 0.14f,
            sharpness = 0.10f,
            grade = ColorGrade(
                shadows = GradeWheel(320.00f, 0.07f),
                highlights = GradeWheel(32.00f, 0.09f),
                bands = mapOf(GradeBand.Red to BandGrade(0.00f, 0.06f, 0.00f), GradeBand.Blue to BandGrade(0.00f, 0.02f, -0.05f), GradeBand.Green to BandGrade(10.00f, -0.22f, -0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
        "ap-red-flash" to LookRecipe(
            exposure = 0.03f, contrast = 0.10f, saturation = 0.14f,
            warmth = 0.12f, tint = 0.06f, highlights = -0.14f, shadows = -0.18f,
            whites = 0.10f, blacks = -0.14f, glow = 0.10f, halation = 0.22f,
            sharpness = 0.12f,
            grade = ColorGrade(
                shadows = GradeWheel(335.00f, 0.10f),
                highlights = GradeWheel(20.00f, 0.06f),
                bands = mapOf(GradeBand.Red to BandGrade(0.00f, 0.10f, -0.01f), GradeBand.Magenta to BandGrade(0.00f, 0.10f, -0.02f), GradeBand.Green to BandGrade(10.00f, -0.20f, -0.02f)),
                master = GradeCurve(listOf(CurvePoint(0, 0), CurvePoint(64, 54), CurvePoint(128, 128), CurvePoint(192, 202), CurvePoint(255, 254))),
            ),
        ),
    )

    val families: Map<String, List<FilmFilter>> = linkedMapOf(
        "Canon-inspired" to canonInspired(),
        "Nikon-inspired" to nikonInspired(),
        "Sony-inspired" to sonyInspired(),
        "Panasonic-inspired" to panasonicInspired(),
        "OM-inspired" to omInspired(),
        "Pentax-inspired" to pentaxInspired(),
        "Sigma-inspired" to sigmaInspired(),
        "App Camera" to appCamera(),
    )

    val ids: List<String> = families.values.flatten().map { it.id }

    private fun canonInspired() = looks("Canon-inspired") { listOf(
        look("ca-g7x-flash", "G7X Party Flash", "Direct flash, pink skin, dense night edges", "Flash langsung, kulit merah muda, tepi malam pekat",
            106, -6, 262, 6, -4, 8, -5, 8, -4, 4, 8, 26, 0),
        look("ca-ixus-mirror", "IXUS Mirror Flash", "Hard mirror flash, cyan greys", "Flash cermin tegas, kelabu sian",
            100, -2, 258, 4, -2, 6, -3, 5, -3, 2, 10, 20, 4),
        look("ca-portrait", "Portrait Skin", "Smooth skin, soft contrast", "Kulit halus, kontras lembut",
            96, 2, 256, 7, -3, 6, -2, 6, -2, 0, 4, 10, 2),
        look("ca-landscape", "Landscape Vivid", "Vivid blue sky and green leaves", "Langit biru dan daun hijau hidup",
            118, -8, 264, 0, 2, -2, 3, -4, 8, -2, 4, 14, 0),
        look("ca-faithful", "Faithful Daylight", "Honest daylight colour, subdued contrast", "Warna siang jujur, kontras diredam",
            98, 0, 254, 3, -1, 2, 0, 2, 0, 0, 2, 6, 0),
        look("ca-neutral", "Neutral Edit Base", "Flat neutral base for grading", "Basis netral datar untuk grading",
            90, 6, 250, 0, 0, 0, 0, 0, 0, 0, 2, 4, 4),
        look("ca-ccd-school", "CCD School Trip", "Sky cyan, hard whites, small-sensor colour", "Langit sian, putih tegas, warna sensor kecil",
            110, -4, 266, 2, -6, 0, -4, -2, -6, 6, 14, 18, 0),
        look("ca-charmera", "Charmera Lo-Fi", "Tiny keychain camera, pixel colour, date-stamp mood", "Kamera gantungan mungil, warna piksel, rasa cap tanggal",
            94, 12, 248, 8, -2, 10, -4, 6, -2, 2, 26, 30, 10),
    ) }

    private fun nikonInspired() = looks("Nikon-inspired") { listOf(
        look("ni-dream", "Dream", "Warm amber softness, bright shadows", "Lembut ambar hangat, bayangan terang",
            88, 18, 246, 4, 2, 6, 2, 2, 2, -2, 10, 16, 14),
        look("ni-morning", "Morning", "Crisp morning air, clean blues", "Udara pagi jernih, biru bersih",
            94, 10, 252, 8, 0, 10, -2, 6, 0, -2, 8, 12, 14),
        look("ni-pop", "Pop", "Colourful hues and clear texture", "Rona warna-warni, tekstur jernih",
            124, -8, 266, 2, 0, 0, -2, -2, 6, 4, 4, 12, 0),
        look("ni-sunday", "Sunday", "Relaxed weekend colour, open midtones", "Warna akhir pekan santai, midtone terbuka",
            92, 14, 248, 6, 4, 4, 4, 0, 4, -4, 12, 18, 12),
        look("ni-denim", "Denim", "Blue denim shadows, faded reds", "Bayangan biru denim, merah pudar",
            96, 4, 252, -8, 0, -6, 2, -6, 2, 10, 12, 16, 10),
        look("ni-toy", "Toy Camera", "Toy vignette, shifted colour", "Vignette mainan, warna bergeser",
            116, 6, 250, 6, -6, 8, -8, 10, -6, 6, 20, 38, 12),
        look("ni-charcoal", "Charcoal Mono", "Soft monochrome, preserved highlights", "Monokrom lembut, highlight terjaga",
            0, -6, 258, 0, 0, 0, 0, 16, -12, -4, 16, 24, 0),
        look("ni-graphite", "Graphite Mono", "Glossy blacks, sharp monochrome contrast", "Hitam mengilap, kontras mono tegas",
            0, 12, 246, -2, 0, -2, 0, -14, 10, 6, 12, 18, 12),
    ) }

    private fun sonyInspired() = looks("Sony-inspired") { listOf(
        look("so-pt", "PT Skin", "Soft skin tone portrait finish", "Finishing potret kulit lembut",
            94, 4, 254, 5, -2, 4, -1, 5, -1, -1, 3, 8, 2),
        look("so-vv", "VV Vivid", "Saturated flowers, sky and ocean", "Bunga, langit, laut jenuh",
            122, -8, 266, -2, -2, -4, -2, -4, 4, 8, 3, 10, 0),
        look("so-fl", "FL Film", "Calm colour, sharp contrast, strong greens", "Warna tenang, kontras tajam, hijau kuat",
            90, 12, 248, 4, 2, 2, 2, 0, 4, -4, 16, 20, 18),
        look("so-fl2", "FL2 Nostalgia", "High-contrast calm nostalgia", "Nostalgia tenang berkontras tinggi",
            86, 16, 244, 8, 0, 10, -2, 6, -2, -4, 18, 22, 16),
        look("so-fl3", "FL3 Clear", "Clear colour, gently lowered contrast", "Warna jernih, kontras diturunkan lembut",
            104, 2, 258, -4, 0, -6, 0, -4, 2, 6, 10, 14, 6),
        look("so-in", "IN Matte Instant", "Matte instant texture, suppressed contrast", "Tekstur instan matte, kontras diredam",
            84, 20, 242, 2, 4, 0, 4, -2, 6, -6, 14, 18, 16),
        look("so-sh", "SH Soft Highkey", "Bright transparent high-key mood", "Suasana high-key terang transparan",
            88, 22, 250, 6, -2, 8, -4, 4, -4, 0, 6, 10, 14),
        look("so-bw", "BW Monotone", "Classic black and white monotone", "Monoton hitam putih klasik",
            0, 0, 252, 0, 0, 0, 0, -10, -14, 18, 10, 16, 6),
    ) }

    private fun panasonicInspired() = looks("Panasonic-inspired") { listOf(
        look("pa-classic", "L.Classic", "Light film tones, soft contrast", "Nada film ringan, kontras lembut",
            92, 10, 250, -2, 6, -4, 6, -4, 8, -4, 14, 18, 14),
        look("pa-neo", "L.ClassicNeo", "Refreshing cyan film colour", "Warna film sian menyegarkan",
            98, 6, 254, -4, 4, -6, 4, -2, 6, 2, 10, 14, 8),
        look("pa-gold", "L.ClassicGold", "Warm yellow film tones", "Nada film kuning hangat",
            100, 8, 252, 12, -2, 14, -4, 10, -4, -2, 12, 16, 12),
        look("pa-natural", "Natural Soft", "Softer quality, lower contrast", "Kualitas lembut, kontras rendah",
            94, 4, 254, 2, 4, 0, 4, -2, 6, -2, 6, 10, 6),
        look("pa-mono", "L.Mono Rich", "Rich gradation, crisp black accents", "Gradasi kaya, aksen hitam tegas",
            0, -2, 254, 0, 0, 0, 0, -16, 18, 6, 14, 20, 0),
        look("pa-mono-d", "L.Mono Dynamic", "Dynamic highlights and shadows", "Highlight dan bayangan dinamis",
            0, -8, 260, 0, 0, 0, 0, 20, -16, -8, 10, 26, 0),
        look("pa-cinelike", "Cinelike Balance", "Film-like dynamic range balance", "Keseimbangan rentang dinamis ala film",
            88, 14, 246, -4, 4, -2, 2, -2, 6, 4, 8, 12, 16),
        look("pa-portrait", "Portrait Healthy", "Healthy beautiful skin tone", "Warna kulit sehat dan cantik",
            97, 2, 256, 6, -1, 5, -1, 5, -1, 1, 4, 10, 2),
    ) }

    private fun omInspired() = looks("OM-inspired") { listOf(
        look("om-pop", "Pop Art", "Emphasised beauty of colour", "Keindahan warna ditekankan",
            128, -8, 266, 4, -6, 2, -8, 8, -6, 8, 6, 16, 0),
        look("om-pale", "Pale Light", "Scattered warm light, slight overexposure", "Cahaya hangat menyebar, sedikit overexposure",
            82, 24, 244, 2, 2, 4, 0, 0, 2, -2, 8, 12, 18),
        look("om-grainy", "Grainy Film Mono", "Rough black and white impact", "Dampak hitam putih kasar",
            0, 10, 246, 4, 0, 4, 0, 22, -18, -6, 34, 28, 10),
        look("om-pinhole", "Pin Hole Toy", "Old toy camera, dimmed perimeter", "Kamera mainan tua, tepi meredup",
            104, 8, 248, 6, -4, 6, -6, 8, -4, 4, 18, 52, 14),
        look("om-dramatic", "Dramatic Tone", "Dramatic local contrast mood", "Suasana kontras lokal dramatis",
            110, -8, 258, -6, 2, -8, 0, -6, 4, 12, 10, 34, 0),
        look("om-vintage", "Vintage Print", "Vintage print colour and fade", "Warna dan pudar cetakan vintage",
            88, 16, 246, 10, -2, 12, -4, 8, -4, -2, 20, 24, 22),
        look("om-bleach", "Bleach Bypass", "Subdued colour, hard contrast", "Warna diredam, kontras keras",
            72, -6, 260, 0, 2, -2, 2, -2, 4, 2, 12, 20, 4),
        look("om-instant", "Instant Film", "Film shadow and skin tones", "Bayangan dan kulit ala film",
            90, 18, 244, 6, 0, 8, -2, 4, -2, -2, 16, 20, 16),
    ) }

    private fun pentaxInspired() = looks("Pentax-inspired") { listOf(
        look("pe-bright", "Bright Sky", "Deep blue skies, fresh green leaves", "Langit biru pekat, daun hijau segar",
            116, -4, 266, -4, -2, -6, -2, -6, 2, 10, 4, 10, 0),
        look("pe-portrait", "Portrait Magenta Skin", "Magenta-leaning healthy skin", "Kulit sehat condong magenta",
            98, 2, 256, 8, -6, 8, -7, 8, -6, 2, 4, 10, 2),
        look("pe-vibrant", "Vibrant Primaries", "Blue green red primaries emphasised", "Primer biru hijau merah ditekankan",
            126, -8, 266, 2, -4, 0, -6, 6, -4, 6, 4, 12, 0),
        look("pe-muted", "Muted High-Key", "High-key low contrast, toned saturation", "High-key kontras rendah, saturasi diredam",
            72, 14, 252, 0, 2, 2, 2, -2, 4, -2, 8, 10, 10),
        look("pe-reversal", "Reversal Deep", "Deep black, rich reversal colour", "Hitam pekat, warna reversal kaya",
            114, -8, 256, 0, -4, -2, -6, 2, -6, 8, 10, 22, 0),
        look("pe-cross", "Cross Process Shift", "Shifted hue and contrast", "Rona dan kontras bergeser",
            112, 2, 256, -8, 10, -10, 12, -8, 14, 10, 14, 20, 8),
    ) }

    private fun sigmaInspired() = looks("Sigma-inspired") { listOf(
        look("si-cinema", "Cinema Shadow", "Reduced saturation, emphasised shadows", "Saturasi dikurangi, bayangan ditekankan",
            86, -4, 248, -4, 2, -2, 0, -2, 4, 8, 12, 28, 10),
        look("si-teal-orange", "Teal and Orange", "Orange skin against turquoise", "Kulit jingga melawan toska",
            108, -6, 260, 8, -2, -10, 8, 10, 10, 12, 8, 22, 2),
        look("si-sunset", "Sunset Red", "Emphasised red sunset rendering", "Rendering merah matahari terbenam ditekankan",
            112, -4, 258, 14, -6, 16, -8, 14, -8, -2, 8, 24, 4),
        look("si-forest", "Forest Green", "Emphasised green foliage rendering", "Rendering hijau dedaunan ditekankan",
            102, -6, 256, -2, 10, -4, 12, -6, 14, -4, 10, 24, 2),
        look("si-fov-blue", "Fov Classic Blue", "Rich blue sky expression", "Ekspresi langit biru kaya",
            100, 4, 254, -12, 0, -14, 2, -10, 2, 16, 12, 18, 10),
        look("si-fov-yellow", "Fov Classic Yellow", "Rich yellow colour tone emphasis", "Penekanan nada warna kuning kaya",
            104, 6, 252, 12, 4, 14, 6, 12, 6, -6, 12, 18, 12),
    ) }

    private fun appCamera() = looks("App Camera") { listOf(
        look("ap-grd-flash", "GRD Flash-style", "Indoor direct flash, dense street colour", "Flash langsung indoor, warna jalanan padat",
            108, -8, 264, -4, -6, -6, -8, -2, -8, 10, 12, 30, 0),
        look("ap-ofm-outdoor", "OFM Outdoor-style", "Outdoor no-flash clean colour", "Warna bersih outdoor tanpa flash",
            112, -2, 264, 4, -2, 2, -4, 4, -4, 4, 10, 16, 0),
        look("ap-fxn-temp", "FXN Temp-style", "Adjustable-temperature film colour", "Warna film temperatur bisa diatur",
            96, 8, 252, 10, -2, 12, -4, 8, -4, 0, 16, 18, 14),
        look("ap-cpm35", "CPM35 Compact-style", "Film compact snapshot colour", "Warna snapshot kamera film kompak",
            100, 10, 250, 6, 0, 8, -2, 6, -2, 2, 22, 22, 12),
        look("ap-ccd-r", "CCD R-style", "Small CCD colour, hard flash whites", "Warna CCD kecil, putih flash tegas",
            114, -6, 266, 0, -8, -2, -10, -4, -10, 12, 14, 24, 0),
        look("ap-disposable", "Disposable-style", "Single-use camera colour and falloff", "Warna dan falloff kamera sekali pakai",
            102, 12, 248, 8, -4, 10, -6, 8, -6, 4, 28, 36, 12),
        look("ap-dark-sunset", "Dark Sunset", "Dark sunset sky, warm skin, deep edges", "Langit senja gelap, kulit hangat, tepi pekat",
            110, -8, 248, 12, -6, 14, -8, 12, -8, 0, 10, 38, 2),
        look("ap-red-flash", "Red Flash Night", "Red night flash, magenta shadows", "Flash malam merah, bayangan magenta",
            116, -6, 250, 14, -10, 16, -12, 16, -12, 6, 14, 40, 0),
    ) }

    private fun looks(family: String, block: ColorFamily.() -> List<FilmFilter>) =
        ColorFamily(family).block()

    private class ColorFamily(private val family: String) {
        // Same anchor model as FilmLookRecipes: chroma, neutral black/white,
        // endpoint casts, opponent cross-talk, renderer defaults.
        fun look(
            id: String, name: String, en: String, local: String,
            saturation: Int, black: Int, white: Int,
            warmBlack: Int, greenBlack: Int, warmWhite: Int, greenWhite: Int,
            redGreen: Int, greenBlue: Int, blueRed: Int,
            grain: Int, vignette: Int, fade: Int,
        ): FilmFilter {
            val sat = saturation / 100f
            val rg = redGreen / 100f
            val gb = greenBlue / 100f
            val br = blueRed / 100f
            val baseR = 0.2126f * (1f - sat)
            val baseG = 0.7152f * (1f - sat)
            val baseB = 0.0722f * (1f - sat)
            val m = floatArrayOf(
                baseR + sat + rg + br, baseG - rg, baseB - br, 0f, 0f,
                baseR - rg, baseG + sat + rg + gb, baseB - gb, 0f, 0f,
                baseR - br, baseG - gb, baseB + sat + gb + br, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
            tone(m, 0, black + warmBlack * 0.55f, white + warmWhite * 0.55f)
            tone(m, 1, black + greenBlack * 0.65f, white + greenWhite * 0.65f)
            tone(m, 2, black - warmBlack * 0.55f, white - warmWhite * 0.55f)
            val authored = recipesById[id]
            val recipe = authored?.copy(
                fade = fade / 100f, grain = grain / 100f,
                vignette = vignette / 100f,
                grainSize = if (grain >= 20) 0.62f else 0.46f,
                grainRoughness = if (grain >= 20) 0.58f else 0.44f,
            )
            return FilmFilter(id, name, family, en, local, m, grain / 100f,
                vignette / 100f, if (recipe != null) 0f else fade / 100f,
                recipe = recipe)
        }

        private fun tone(matrix: FloatArray, row: Int, black: Float, white: Float) {
            val i = row * 5
            val gain = (white - black) / 255f
            for (col in 0..2) matrix[i + col] *= gain
            matrix[i + 4] = black
        }
    }
}
