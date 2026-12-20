package com.limaraya.raya.data

import java.util.Locale

internal enum class CameraShelf { Film, RetroDigital, Flagship, Studio, Originals }

/**
 * Current Camera Lab catalog. Names are visual references, not official LUTs.
 * Recipes are versioned by their stable IDs, not shelf order or display text.
 * The matrix is neutral so the entire look lives in editable tool values.
 */
internal object RayaCameraCatalog {
    private val shelves = linkedMapOf(
        CameraShelf.Film to film(),
        CameraShelf.RetroDigital to digital(),
        CameraShelf.Flagship to flagship(),
        CameraShelf.Studio to (studio() + studioCollection()),
        CameraShelf.Originals to filmStockLooks(),
    )
    val all: List<FilmFilter> = shelves.filterKeys { it != CameraShelf.Originals }.values.flatten()
    val originalLooks = shelves.getValue(CameraShelf.Originals)
    val editorLooks = originalLooks + all + StudioCinemaLooks.entries.map { it.filter }
    val editorIds = editorLooks.map { it.id }
    val retiredOriginalLooks = originals()
    private val byId = (editorLooks + retiredOriginalLooks).associateBy { it.id }
    private val shelfById = shelves.flatMap { (shelf, looks) -> looks.map { it.id to shelf } }.toMap() +
        StudioCinemaLooks.entries.associate { it.filter.id to CameraShelf.Studio }

    fun byId(id: String) = byId[id]
    fun displayCode(id: String) = StudioCinemaLooks.info(id)?.code ?: byId[id]?.let { id.removePrefix("camera100-").uppercase(Locale.ROOT) }
    fun shelf(id: String): CameraShelf? = shelfById[id]

    private fun stableId(code: String) = "camera100-" + code.lowercase(Locale.ROOT)

    private enum class Curve { N, S, P, D, F }
    private enum class Chroma {
        GOLD, SNAP, SKIN, FUJI, PASTEL, CHROME, VELVET, ROSE, CINE, TUNG, NEON,
        MONO, ACROS, ORTHO, CYAN, RED, BLUE, XENON, FLASH, G7, POS, NEG, REAL, CLEAN, LEICA, RAIN,
        AIR, STREET, PORCH, CAFE, TWILIGHT, SIGNS,
    }

    private fun look(
        code: String, name: String, brand: String,
        ev: Int, contrast: Int, sat: Int, warm: Int, tint: Int, high: Int, low: Int,
        blacks: Int, whites: Int, fade: Int, grain: Int, crisp: Int,
        glow: Int, halo: Int, vignette: Int, curve: Curve, chroma: Chroma,
    ): FilmFilter {
        val mono = chroma == Chroma.MONO || chroma == Chroma.ACROS || chroma == Chroma.ORTHO
        val tone = when (curve) {
            Curve.N -> GradeCurve(listOf(CurvePoint(32, 31), CurvePoint(126, 128), CurvePoint(222, 220)))
            Curve.S -> GradeCurve(listOf(CurvePoint(35, 31), CurvePoint(118, 119), CurvePoint(202, 207), CurvePoint(239, 236)))
            Curve.P -> GradeCurve(listOf(CurvePoint(27, 32), CurvePoint(104, 110), CurvePoint(217, 213), CurvePoint(255, 249)))
            Curve.D -> GradeCurve(listOf(CurvePoint(24, 29), CurvePoint(88, 95), CurvePoint(202, 201), CurvePoint(255, 248)))
            Curve.F -> GradeCurve(listOf(CurvePoint(36, 28), CurvePoint(117, 119), CurvePoint(220, 225), CurvePoint(255, 251)))
        }
        val recipe = LookRecipe(
            exposure = ev / 100f, contrast = contrast / 100f, saturation = sat / 100f,
            warmth = warm / 100f, tint = tint / 100f, highlights = high / 100f, shadows = low / 100f,
            blacks = blacks / 100f, whites = whites / 100f, fade = fade / 100f,
            redBalance = when (chroma) { Chroma.ORTHO -> -.60f; Chroma.ACROS -> .20f; else -> 0f },
            greenBalance = if (chroma == Chroma.ORTHO) .22f else 0f,
            blueBalance = if (chroma == Chroma.ACROS) -.25f else 0f,
            grain = grain / 100f, grainSize = if (grain == 0) .5f else .20f + grain / 100f,
            grainRoughness = if (grain == 0) .5f else .34f + grain / 100f,
            sharpness = crisp / 100f, glow = glow / 100f, halation = halo / 100f, vignette = vignette / 100f,
            grade = if (mono) ColorGrade(master = tone) else color(chroma).copy(master = tone),
        )
        return FilmFilter(
            stableId(code), name, brand, "", "",
            floatArrayOf(1f,0f,0f,0f,0f, 0f,1f,0f,0f,0f, 0f,0f,1f,0f,0f, 0f,0f,0f,1f,0f),
            recipe.grain, recipe.vignette, recipe.fade, recipe,
        )
    }

    private fun color(profile: Chroma): ColorGrade = when (profile) {
        Chroma.GOLD -> colors(217f,.03f,43f,.11f, GradeBand.Yellow to BandGrade(-7f,.14f,.03f), GradeBand.Red to BandGrade(2f,.03f,0f))
        Chroma.SNAP -> colors(216f,.025f,45f,.045f, GradeBand.Blue to BandGrade(-5f,.10f,0f), GradeBand.Red to BandGrade(0f,.08f,0f))
        Chroma.SKIN -> colors(216f,.015f,40f,.034f, GradeBand.Red to BandGrade(4f,-.13f,.025f), GradeBand.Yellow to BandGrade(-3f,-.15f,.015f))
        Chroma.FUJI -> colors(193f,.070f,46f,.031f, GradeBand.Green to BandGrade(7f,.11f,-.02f), GradeBand.Red to BandGrade(4f,-.09f,.015f))
        Chroma.PASTEL -> colors(207f,.043f,48f,.025f, GradeBand.Green to BandGrade(-5f,-.26f,.09f), GradeBand.Blue to BandGrade(0f,-.17f,.08f))
        Chroma.CHROME -> colors(218f,.098f,42f,.035f, GradeBand.Blue to BandGrade(-12f,-.27f,-.025f), GradeBand.Red to BandGrade(4f,-.11f,0f))
        Chroma.VELVET -> colors(224f,.058f,50f,.025f, GradeBand.Green to BandGrade(7f,.22f,-.064f), GradeBand.Magenta to BandGrade(4f,.15f,-.028f), GradeBand.Red to BandGrade(0f,.04f,0f))
        Chroma.ROSE -> colors(218f,.025f,334f,.053f, GradeBand.Red to BandGrade(2f,-.085f,.034f), GradeBand.Magenta to BandGrade(5f,.08f,0f))
        Chroma.CINE -> colors(205f,.095f,43f,.105f, GradeBand.Yellow to BandGrade(-5f,-.05f,.01f), GradeBand.Green to BandGrade(8f,-.19f,-.026f))
        Chroma.TUNG -> colors(219f,.11f,38f,.055f, GradeBand.Blue to BandGrade(-8f,-.04f,-.025f), GradeBand.Red to BandGrade(4f,.02f,0f))
        Chroma.NEON -> colors(200f,.14f,31f,.075f, GradeBand.Cyan to BandGrade(-7f,.10f,.02f), GradeBand.Red to BandGrade(-6f,.15f,.01f))
        Chroma.CYAN -> colors(190f,.13f,58f,.058f, GradeBand.Green to BandGrade(12f,-.23f,-.025f), GradeBand.Blue to BandGrade(-15f,-.20f,-.028f))
        Chroma.RED -> colors(8f,.28f,32f,.27f, GradeBand.Green to BandGrade(-28f,-.32f,-.08f), GradeBand.Blue to BandGrade(4f,-.62f,-.10f))
        Chroma.BLUE -> colors(221f,.071f,42f,.028f, GradeBand.Blue to BandGrade(-7f,.065f,-.009f), GradeBand.Yellow to BandGrade(-2f,-.08f,0f))
        Chroma.XENON -> colors(220f,.06f,207f,.042f, GradeBand.Green to BandGrade(5f,-.16f,0f), GradeBand.Red to BandGrade(5f,-.03f,.012f))
        Chroma.FLASH -> colors(222f,.08f,43f,.025f, GradeBand.Red to BandGrade(3f,.08f,.018f), GradeBand.Blue to BandGrade(-8f,.065f,-.018f))
        Chroma.G7 -> colors(225f,.073f,30f,.047f, GradeBand.Magenta to BandGrade(4f,-.10f,0f), GradeBand.Red to BandGrade(5f,-.09f,.035f))
        Chroma.POS -> colors(210f,.072f,47f,.074f, GradeBand.Green to BandGrade(-9f,-.10f,-.027f), GradeBand.Red to BandGrade(4f,.08f,-.017f))
        Chroma.NEG -> colors(196f,.095f,50f,.087f, GradeBand.Green to BandGrade(-8f,-.15f,.014f), GradeBand.Blue to BandGrade(-12f,-.19f,.01f))
        Chroma.REAL -> colors(224f,.025f,56f,.022f, GradeBand.Green to BandGrade(4f,.075f,.013f), GradeBand.Magenta to BandGrade(12f,.052f,0f))
        Chroma.CLEAN -> colors(222f,.009f,46f,.011f, GradeBand.Red to BandGrade(2f,-.065f,.01f))
        Chroma.LEICA -> colors(219f,.06f,51f,.025f, GradeBand.Green to BandGrade(-6f,-.07f,-.027f), GradeBand.Red to BandGrade(4f,.06f,.013f))
        Chroma.RAIN -> colors(220f,.138f,44f,.077f, GradeBand.Blue to BandGrade(-10f,-.20f,-.019f), GradeBand.Yellow to BandGrade(-4f,.04f,.015f))
        Chroma.AIR -> colors(221f, .029f, 52f, .018f,
            GradeBand.Green to BandGrade(-5f, .105f, .030f),
            GradeBand.Yellow to BandGrade(3f, -.090f, .009f),
            GradeBand.Blue to BandGrade(-3f, -.012f, -.016f))
        Chroma.STREET -> colors(218f, .037f, 43f, .027f,
            GradeBand.Red to BandGrade(4f, .036f, .019f),
            GradeBand.Cyan to BandGrade(4f, -.093f, -.019f),
            GradeBand.Blue to BandGrade(-2f, .082f, -.017f))
        Chroma.PORCH -> colors(205f, .037f, 63f, .031f,
            GradeBand.Green to BandGrade(5f, -.12f, .048f),
            GradeBand.Yellow to BandGrade(-5f, -.12f, .020f),
            GradeBand.Red to BandGrade(2f, -.05f, .031f))
        Chroma.CAFE -> colors(218f, .017f, 42f, .052f,
            GradeBand.Yellow to BandGrade(-7f, -.18f, .018f),
            GradeBand.Red to BandGrade(2f, -.055f, .063f),
            GradeBand.Green to BandGrade(5f, -.09f, 0f))
        Chroma.TWILIGHT -> colors(217f, .044f, 51f, .048f,
            GradeBand.Blue to BandGrade(4f, -.075f, .037f),
            GradeBand.Cyan to BandGrade(4f, -.079f, .027f),
            GradeBand.Yellow to BandGrade(-4f, .070f, .006f))
        Chroma.SIGNS -> colors(221f, .056f, 40f, .042f,
            GradeBand.Yellow to BandGrade(-5f, -.15f, .040f),
            GradeBand.Cyan to BandGrade(7f, .083f, .022f),
            GradeBand.Magenta to BandGrade(3f, .049f, .012f))
        Chroma.MONO, Chroma.ACROS, Chroma.ORTHO -> ColorGrade()
    }

    private fun colors(
        shadowHue: Float, shadowAmount: Float, lightHue: Float, lightAmount: Float,
        vararg bands: Pair<GradeBand, BandGrade>,
    ) = ColorGrade(
        shadows = GradeWheel(shadowHue, shadowAmount),
        highlights = GradeWheel(lightHue, lightAmount),
        bands = mapOf(*bands),
    )

    private fun film() = listOf(
        look("KD-G2", "Kodak Gold 200", "Kodak", 2, 9, 10, 15, 0, -10, 2, -3, -2, 8, 18, -4, 2, 0, 5, Curve.N, Chroma.GOLD),
        look("KD-U4", "Kodak UltraMax 400", "Kodak", 1, 7, 7, 5, 3, -6, 1, -4, 1, 5, 26, -6, 1, 0, 6, Curve.N, Chroma.SNAP),
        look("KD-P1", "Kodak Portra 160", "Kodak", 8, -9, -9, 5, 1, -16, 8, 1, -3, 5, 10, -5, 3, 0, 2, Curve.P, Chroma.SKIN),
        look("KD-P4", "Kodak Portra 400", "Kodak", 3, -4, -7, 8, 2, -17, 8, 1, -5, 8, 15, -4, 4, 0, 4, Curve.P, Chroma.SKIN),
        look("KD-P8", "Kodak Portra 800", "Kodak", 7, 0, -8, 7, 4, -19, 12, 1, -5, 9, 26, -8, 6, 2, 5, Curve.D, Chroma.SKIN),
        look("KD-EK", "Kodak Ektar 100", "Kodak", -1, 13, 19, 6, 2, -7, -3, -3, 4, 2, 7, 9, 0, 0, 3, Curve.S, Chroma.GOLD),
        look("FJ-C2", "Fujicolor C200", "Fujifilm", 4, 4, -1, -4, -4, -10, 4, -2, -1, 7, 16, -4, 1, 0, 5, Curve.N, Chroma.FUJI),
        look("FJ-S4", "Fujicolor Superia X-TRA 400", "Fujifilm", 0, 7, 6, -6, 3, -6, 2, -1, 1, 5, 24, -4, 1, 0, 6, Curve.N, Chroma.FUJI),
        look("FJ-H4", "Fujicolor PRO 400H", "Fujifilm", 7, -9, -12, -3, -2, -19, 11, 5, -4, 12, 13, -6, 5, 0, 3, Curve.P, Chroma.PASTEL),
        look("KD-E1", "Kodak Ektachrome E100", "Kodak", -1, 13, 6, -7, 1, -10, -5, -4, 2, 1, 6, 5, 1, 0, 3, Curve.S, Chroma.CHROME),
        look("FJ-P1", "Fujichrome Provia 100F", "Fujifilm", 2, 6, 8, -1, 1, -8, 2, -2, 2, 1, 5, 4, 0, 0, 3, Curve.S, Chroma.FUJI),
        look("FJ-V5", "Fujichrome Velvia 50", "Fujifilm", -2, 15, 24, -1, 3, -8, -3, -5, 5, 1, 6, 7, 0, 0, 4, Curve.S, Chroma.VELVET),
        look("AG-R1", "Agfachrome RSX II 100", "Agfa", 0, 10, 5, -5, 7, -12, -1, -4, 0, 3, 9, 4, 1, 0, 3, Curve.S, Chroma.ROSE),
        look("CV-50", "Kodak Vision3 50D", "Kodak", 3, 0, -5, 2, 0, -18, 6, 0, -6, 3, 6, 0, 3, 0, 3, Curve.P, Chroma.CINE),
        look("CV-25", "Kodak Vision3 250D", "Kodak", 2, 3, -7, 5, 1, -20, 8, 0, -7, 4, 13, -3, 4, 0, 4, Curve.P, Chroma.CINE),
        look("CV-20", "Kodak Vision3 200T", "Kodak", 5, -1, -8, -9, 3, -20, 10, 1, -6, 4, 13, -2, 4, 0, 4, Curve.D, Chroma.TUNG),
        look("CV-50T", "Kodak Vision3 500T", "Kodak", 6, 2, -12, -13, 5, -22, 14, 0, -8, 5, 25, -5, 6, 1, 6, Curve.D, Chroma.TUNG),
        look("CS-80", "CineStill 800T", "CineStill", 3, 6, -9, -16, 4, -18, 6, -2, -4, 4, 23, -6, 7, 21, 7, Curve.D, Chroma.NEON),
        look("BW-TX", "Kodak Tri-X 400", "Kodak", 0, 13, -100, 0, 0, -7, 1, -5, 2, 3, 27, 5, 0, 0, 5, Curve.S, Chroma.MONO),
        look("BW-TM", "Kodak T-Max 100", "Kodak", 3, 8, -100, 0, 0, -9, 2, -5, 3, 1, 12, 10, 0, 0, 3, Curve.N, Chroma.MONO),
        look("BW-AC", "Fujifilm Neopan Acros II", "Fujifilm", 1, 8, -100, 0, 0, -12, 4, -4, 1, 2, 13, 6, 0, 0, 4, Curve.P, Chroma.ACROS),
        look("BW-HP", "Ilford HP5 Plus", "Ilford", 2, 5, -100, 0, 0, -10, 5, -1, 0, 6, 25, 3, 0, 0, 5, Curve.N, Chroma.MONO),
        look("BW-D3", "Ilford Delta 3200", "Ilford", 9, 5, -100, 0, 0, -15, 10, -2, -2, 8, 46, -3, 1, 0, 6, Curve.D, Chroma.MONO),
        look("BW-OR", "Ilford Ortho Plus 80", "Ilford", 1, 9, -100, 0, 0, -10, 4, -2, 2, 4, 16, 4, 0, 0, 4, Curve.N, Chroma.ORTHO),
        look("SN-FS", "Kodak FunSaver 800", "Kodak", 5, 14, 10, 12, 4, -10, -4, -3, 3, 5, 35, -9, 4, 2, 22, Curve.F, Chroma.GOLD),
        look("SN-QS", "Fujifilm QuickSnap 400", "Fujifilm", 1, 9, 4, -2, -4, -9, -3, -4, 1, 8, 27, -8, 3, 1, 17, Curve.F, Chroma.SNAP),
        look("SN-MJ", "Olympus mju-II + Superia 400 + flash", "Olympus", 1, 11, 3, -9, 4, -7, -6, -3, 2, 4, 24, -4, 2, 0, 15, Curve.F, Chroma.FUJI),
        look("SN-T2", "Contax T2 + Portra 400", "Contax", 4, 1, -8, 6, 1, -16, 6, -1, -4, 5, 15, 2, 2, 0, 4, Curve.P, Chroma.SKIN),
        look("SN-QB", "Fujifilm QuickSnap Black and White", "Fujifilm", 2, 15, -100, 0, 0, -8, -8, -5, 2, 6, 33, -8, 2, 0, 19, Curve.F, Chroma.MONO),
        look("SN-A1", "Canon Sure Shot A-1 + Gold 200", "Canon", 5, 6, 13, 8, -2, -13, -3, -3, 2, 4, 18, -4, 3, 0, 9, Curve.S, Chroma.GOLD),
        look("SN-IN", "Fujifilm Instax Print", "Fujifilm", 7, 5, 11, 2, -4, -12, 1, -1, -4, 14, 14, -12, 7, 0, 8, Curve.P, Chroma.SNAP),
        look("SN-SX", "Polaroid SX-70 Color Print", "Polaroid", 8, -5, 13, 9, 4, -20, 5, 2, -8, 18, 19, -15, 12, 0, 10, Curve.P, Chroma.PASTEL),
        look("LB-PH", "Harman Phoenix II", "Harman", -1, 17, 17, 10, 6, -12, -3, -2, 2, 4, 33, -4, 2, 5, 10, Curve.F, Chroma.GOLD),
        look("LB-MT", "LomoChrome Metropolis", "Lomography", -3, 16, -34, 1, -6, -12, -3, -4, -2, 10, 20, 0, 1, 0, 8, Curve.S, Chroma.CYAN),
        look("LB-RS", "Harman Red 125", "Harman", 0, 14, -12, 25, 12, -17, -6, -5, -3, 9, 29, -4, 2, 4, 11, Curve.F, Chroma.RED),
        look("LB-BB", "Bleach bypass", "Lab", 0, 20, -45, -5, 0, -13, 2, -2, 1, 2, 24, 8, 1, 0, 7, Curve.F, Chroma.CHROME),
    )

    private fun digital() = listOf(
        look("RI-4S", "iPhone 4S", "iPhone", 3, 13, 4, 4, 3, -4, -3, -4, 4, 1, 2, -9, 2, 0, 4, Curve.F, Chroma.SNAP),
        look("RI-05", "iPhone 5", "iPhone", 1, 9, 1, -5, 2, -12, 4, -3, 2, 0, 1, -4, 1, 0, 2, Curve.N, Chroma.BLUE),
        look("RI-5C", "iPhone 5c", "iPhone", 4, 8, 7, 0, -3, -6, 2, -2, 4, 1, 1, -7, 0, 0, 3, Curve.N, Chroma.SNAP),
        look("RI-5S", "iPhone 5s", "iPhone", 3, 9, 2, 7, 4, -10, -1, -4, 3, 0, 2, -3, 0, 0, 4, Curve.F, Chroma.SKIN),
        look("RI-06", "iPhone 6", "iPhone", 5, 5, -1, -1, 0, -11, 6, 0, 1, 0, 1, -3, 0, 0, 2, Curve.N, Chroma.BLUE),
        look("RI-6S", "iPhone 6s / SE generasi 1", "iPhone", 2, 8, 5, 3, 1, -9, 5, -2, 2, 0, 1, 4, 0, 0, 2, Curve.N, Chroma.SKIN),
        look("RI-07", "iPhone 7", "iPhone", 2, 10, 9, -3, 2, -10, 4, -3, 2, 0, 1, 6, 0, 0, 2, Curve.S, Chroma.SNAP),
        look("RI-XR", "iPhone XR", "iPhone", 5, 2, 3, 5, 0, -17, 12, 1, -2, 0, 0, 3, 1, 0, 1, Curve.P, Chroma.SKIN),
        look("RN-L0", "Nokia Lumia 1020", "Nokia", 0, 13, 3, -9, 3, -8, -5, -4, 4, 0, 3, 5, 1, 0, 9, Curve.F, Chroma.XENON),
        look("JC-I0", "Canon IXY DIGITAL 10 / IXUS 70 / SD1000", "Canon", 5, 14, 8, 9, -5, -6, -4, -3, 5, 2, 8, -5, 2, 0, 14, Curve.F, Chroma.FLASH),
        look("JC-13", "Canon IXUS 130 / IXY 400F / SD1400 IS", "Canon", 3, 12, 6, 6, -2, -10, -5, -4, 4, 4, 6, -3, 1, 0, 12, Curve.F, Chroma.FLASH),
        look("JC-S9", "Canon PowerShot S95", "Canon", 5, 5, -2, 7, 4, -13, 5, -2, -1, 2, 7, -4, 2, 0, 4, Curve.D, Chroma.SKIN),
        look("JS-W8", "Sony Cyber-shot DSC-W800", "Sony", 4, 12, 9, -6, -1, -7, -4, -3, 4, 1, 5, 3, 0, 0, 6, Curve.S, Chroma.VELVET),
        look("JS-T9", "Sony Cyber-shot DSC-T90", "Sony", 2, 11, 7, -7, 4, -10, -5, -3, 2, 2, 6, -5, 1, 0, 9, Curve.F, Chroma.XENON),
        look("JN-S3", "Nikon Coolpix S3300", "Nikon", 3, 9, 6, 2, -3, -9, -2, -3, 4, 2, 4, -5, 1, 0, 7, Curve.S, Chroma.SNAP),
        look("JP-L5", "Panasonic Lumix LX5", "Lumix", 3, 6, -4, -4, 2, -14, 7, -2, -1, 2, 5, -2, 1, 0, 5, Curve.D, Chroma.CHROME),
        look("JO-X1", "Olympus XZ-1", "Olympus", 6, 3, -3, 8, 2, -14, 6, 0, -3, 3, 4, -5, 3, 0, 5, Curve.P, Chroma.SKIN),
        look("JF-F2", "Fujifilm FinePix F200EXR", "Fujifilm", 4, 4, 3, -6, -2, -21, 9, 0, -5, 0, 2, 2, 0, 0, 3, Curve.P, Chroma.FUJI),
        look("JF-F3", "Fujifilm FinePix F31fd", "Fujifilm", 8, 2, -4, 4, 3, -14, 10, -1, -4, 1, 7, -6, 1, 0, 4, Curve.D, Chroma.SKIN),
        look("JR-D4", "Ricoh GR DIGITAL IV · Positive Film", "Ricoh GR", -1, 15, 12, 2, 2, -8, -4, -6, 1, 3, 8, 5, 0, 0, 7, Curve.S, Chroma.POS),
        look("JC-I6", "Canon IXY 650 m / IXUS 285 HS A / ELPH 360 HS A", "Canon", 4, 8, 4, 3, -1, -9, 1, -3, 3, 0, 2, 4, 0, 0, 7, Curve.N, Chroma.FLASH),
        look("JC-G7", "Canon PowerShot G7 X Mark III", "Canon", 3, 11, 7, -2, 4, -12, -4, -5, 2, 0, 3, 5, 2, 0, 10, Curve.F, Chroma.G7),
        look("JS-R3", "Sony RX100 III", "Sony", 0, 7, 2, -4, 2, -16, 6, -2, -3, 0, 1, 8, 0, 0, 4, Curve.N, Chroma.CHROME),
        look("JN-S6", "Nikon Coolpix S6900", "Nikon", 5, 8, 4, 5, 2, -8, -4, -3, 3, 2, 3, -8, 1, 0, 9, Curve.F, Chroma.ROSE),
        look("JA-Z7", "Casio Exilim EX-ZR70", "Casio", 8, 1, -1, 5, 4, -13, 6, 2, -4, 5, 0, -12, 3, 0, 4, Curve.P, Chroma.SKIN),
        look("JK-C1", "Kodak PIXPRO C1", "Kodak", 8, 9, 8, 7, 0, -10, -1, -3, 4, 2, 4, -9, 1, 0, 7, Curve.S, Chroma.GOLD),
        look("JK-F5", "Kodak PIXPRO FZ55", "Kodak", 4, 10, 5, 6, -4, -3, -5, -4, 5, 2, 5, -6, 1, 0, 11, Curve.F, Chroma.FLASH),
        look("JR-G4", "Ricoh GR IV · Negative Film", "Ricoh GR", 2, 7, -9, 8, -1, -15, 4, -1, -4, 9, 5, 1, 0, 0, 4, Curve.N, Chroma.NEG),
        look("JR-3X", "Ricoh GR IIIx · Positive Film", "Ricoh GR", -1, 16, 11, -2, 1, -12, -5, -5, 2, 2, 4, 7, 0, 0, 4, Curve.S, Chroma.POS),
        look("JS-Z2", "Sony ZV-1 II Creative Look FL", "Sony", 0, 10, -10, -7, 3, -12, -2, -3, -1, 5, 2, 5, 0, 0, 3, Curve.S, Chroma.CYAN),
        look("JH-EV", "Fujifilm Instax mini Evo · Digital Retro", "Fujifilm", 3, 3, -11, 9, 5, -14, 5, 3, -5, 17, 12, -10, 4, 0, 9, Curve.P, Chroma.NEG),
        look("JF-X6", "Fujifilm X100VI · Classic Chrome", "Fujifilm", 1, 10, -15, -7, 1, -13, 0, -3, -2, 3, 5, 3, 0, 0, 4, Curve.S, Chroma.CHROME),
        look("JF-CN", "Fujifilm X100VI · Classic Neg.", "Fujifilm", 2, 14, -4, 5, -5, -11, -3, -4, 1, 6, 7, 2, 0, 0, 5, Curve.S, Chroma.NEG),
        look("JF-RA", "Fujifilm X100VI · REALA ACE", "Fujifilm", 3, 6, 0, -2, 3, -14, 7, -3, -2, 0, 3, 6, 0, 0, 2, Curve.P, Chroma.REAL),
        look("JQ-VC", "Pentax Q · Vintage Color", "Pentax", 3, 11, -6, 10, -4, -10, -5, -2, -4, 12, 11, -8, 2, 0, 15, Curve.F, Chroma.NEG),
        look("JO-PF", "Olympus PEN-F digital · Mono Profile", "Olympus", 1, 15, -100, 0, 0, -10, -2, -6, 2, 2, 18, 8, 0, 0, 5, Curve.S, Chroma.ACROS),
        look("JL-M9", "Leica M9", "Leica", 0, 12, 3, 5, 7, -14, -5, -4, -2, 3, 4, 6, 0, 0, 5, Curve.S, Chroma.ROSE),
        look("JS-F8", "Sony Cyber-shot DSC-F828", "Sony", 0, 11, 12, -4, -3, -12, 1, -4, 1, 1, 5, 6, 0, 0, 4, Curve.S, Chroma.REAL),
        look("JF-S5", "Fujifilm FinePix S5 Pro", "Fujifilm", 6, -4, -6, 3, 3, -25, 11, 0, -7, 1, 3, -5, 3, 0, 2, Curve.P, Chroma.SKIN),
        look("JG-D2", "Sigma DP2 Merrill", "Sigma", 0, 14, 4, -4, -1, -13, -3, -6, 3, 0, 2, 13, 0, 0, 3, Curve.S, Chroma.XENON),
        look("JP-LC", "Panasonic Lumix DMC-LC1", "Lumix", 1, 8, -4, 4, 1, -12, 3, -2, -2, 3, 5, -1, 1, 0, 5, Curve.N, Chroma.CINE),
        look("JR-S1", "Ricoh GXR · S10", "Ricoh GR", 1, 11, 5, -5, 3, -10, -4, -4, 2, 4, 7, 3, 0, 0, 7, Curve.S, Chroma.POS),
    )

    private fun flagship() = listOf(
        look("IP-NT", "iPhone 18 Pro · Neutral", "iPhone", 3, 4, 0, 0, 0, -16, 7, -1, 0, 0, 0, 2, 0, 0, 0, Curve.P, Chroma.CLEAN),
        look("IP-WM", "iPhone 18 Pro · Warm Skin", "iPhone", 4, 3, -3, 3, 1, -15, 8, 0, -2, 0, 0, 1, 0, 0, 0, Curve.P, Chroma.SKIN),
        look("IP-DR", "iPhone 18 Pro · Dramatic", "iPhone", -2, 13, -9, -4, 2, -18, -4, -5, 1, 0, 0, 3, 0, 0, 2, Curve.S, Chroma.CHROME),
        look("PX-RT", "Google Pixel 11 Pro · Balanced Skin", "Google Pixel", 3, 5, -2, 1, 2, -19, 9, -1, -2, 0, 0, 2, 0, 0, 0, Curve.P, Chroma.SKIN),
        look("SG-CL", "Samsung Galaxy S26 Ultra · Clear Day", "Samsung", 6, 7, 4, -3, 1, -14, 7, -2, 2, 0, 0, 4, 0, 0, 0, Curve.N, Chroma.CLEAN),
        look("XM-AU", "Xiaomi 18 Pro Max · Leica Authentic", "Xiaomi", -2, 14, -4, 1, 3, -16, -5, -5, 0, 1, 0, 2, 0, 0, 7, Curve.S, Chroma.LEICA),
        look("XM-VI", "Xiaomi 18 Pro Max · Leica Vibrant", "Xiaomi", 3, 8, 13, 2, 1, -14, 4, -3, 1, 0, 0, 3, 0, 0, 3, Curve.N, Chroma.LEICA),
        look("VV-NC", "vivo X500 Pro Max · ZEISS Natural Color", "vivo", 3, 4, -4, 0, 0, -15, 6, -1, -1, 0, 0, 2, 0, 0, 0, Curve.P, Chroma.REAL),
        look("VV-SP", "vivo X500 Pro Max · Soft Portrait", "vivo", 6, -5, -5, 4, 2, -19, 9, 1, -4, 0, 0, -8, 2, 0, 1, Curve.P, Chroma.SKIN),
        look("OP-MS", "OPPO Find X10 · Hasselblad Master", "OPPO", 1, 10, -3, -2, 3, -17, 1, -3, -2, 0, 0, 4, 0, 0, 1, Curve.S, Chroma.REAL),
        look("OP-PT", "OPPO Find X10 · Hasselblad Portrait", "OPPO", 4, -3, -7, 5, 1, -17, 6, 1, -4, 1, 0, -5, 2, 0, 3, Curve.P, Chroma.SKIN),
        look("HW-OR", "Huawei XMAGE · Original", "Huawei", 2, 6, -4, -1, 2, -14, 4, -2, -1, 0, 0, 2, 0, 0, 0, Curve.N, Chroma.CLEAN),
        look("HW-VI", "Huawei XMAGE · Vivid", "Huawei", 2, 9, 14, 2, 2, -13, 4, -3, 1, 0, 0, 4, 0, 0, 0, Curve.S, Chroma.VELVET),
        look("HW-BR", "Huawei XMAGE · Bright", "Huawei", 9, 0, 2, 1, 1, -21, 11, 0, -4, 0, 0, 2, 0, 0, 0, Curve.P, Chroma.CLEAN),
    )

    private fun studio() = listOf(
        look("ST-MW", "Majalah Minggu", "Studio", 3, 17, -7, -3, 1, -8, -5, -7, 5, 1, 8, 5, 0, 0, 2, Curve.S, Chroma.CLEAN),
        look("ST-GS", "Gerimis Sore", "Studio", 0, 7, -17, -11, 3, -13, 4, -2, -3, 4, 12, -1, 2, 1, 7, Curve.D, Chroma.RAIN),
        look("ST-PS", "Pagi Susu", "Studio", 9, -6, -14, 2, 3, -22, 11, 2, -6, 8, 8, -6, 7, 0, 1, Curve.P, Chroma.PASTEL),
        look("ST-AR", "Arsip Rumah", "Studio", 3, 4, -19, 6, -5, -13, 8, 4, -6, 18, 20, -7, 3, 0, 6, Curve.N, Chroma.NEG),
        look("ST-TT", "Toko Tengah Malam", "Studio", -1, 12, -7, -4, -9, -22, 3, -4, -5, 3, 18, -3, 3, 4, 7, Curve.D, Chroma.NEON),
        look("ST-DB", "Dua Warna Lampu", "Studio", 0, 11, -7, -2, 0, -18, 1, -4, -1, 3, 16, -2, 4, 3, 5, Curve.D, Chroma.CINE),
        look("ST-IC", "Ink Contact", "Studio", 0, 19, -100, 0, 0, -10, -2, -3, 5, 0, 20, 8, 0, 0, 4, Curve.F, Chroma.ORTHO),
        look("ST-SK", "Cahaya Balik Kaca", "Studio", 5, -2, -10, 1, 4, -22, 8, 0, -6, 4, 10, -5, 13, 2, 4, Curve.P, Chroma.BLUE),
    )

    // These are the two original color trials that passed the Raya catalog comparison.
    // Keep the editable grade as source, rather than shipping a duplicate binary .cube asset.
    private fun studioCollection() = listOf(
        studioEdition("ST-03", LookRecipe(
            contrast = .06f, saturation = -.22f, highlights = -.17f, shadows = .10f,
            grade = editionGrade(
                GradeWheel(145f, .24f), GradeWheel(124f, .12f), GradeWheel(58f, .06f),
                GradeBand.Green to BandGrade(-27f, .12f, .04f),
                GradeBand.Yellow to BandGrade(23f, -.03f, .02f),
                GradeBand.Blue to BandGrade(-33f, -.23f, .03f),
                GradeBand.Red to BandGrade(12f, .16f, .01f),
            ),
        )),
        studioEdition("ST-04", LookRecipe(
            contrast = .11f, exposure = .018f, saturation = -.16f, highlights = -.19f, shadows = .07f,
            grade = editionGrade(
                GradeWheel(274f, .23f), GradeWheel(345f, .07f), GradeWheel(216f, .085f),
                GradeBand.Red to BandGrade(-15f, .22f, .006f),
                GradeBand.Magenta to BandGrade(-17f, .11f, .018f),
                GradeBand.Blue to BandGrade(6f, .23f, .025f),
                GradeBand.Green to BandGrade(16f, -.32f, -.02f),
            ),
        )),
    )

    private fun studioEdition(code: String, recipe: LookRecipe) = FilmFilter(
        stableId(code), code, "Studio", "", "",
        floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f),
        recipe.grain, recipe.vignette, recipe.fade, recipe,
    )

    private fun editionGrade(
        shadow: GradeWheel, middle: GradeWheel, highlight: GradeWheel,
        vararg bands: Pair<GradeBand, BandGrade>,
    ) = ColorGrade(
        shadows = shadow, midtones = middle, highlights = highlight,
        master = GradeCurve(listOf(CurvePoint(17, 18), CurvePoint(197, 201), CurvePoint(251, 246))),
        bands = bands.toMap(),
    )

    // Raya Originals: six working light recipes, not camera-model claims.
    private fun originals() = listOf(
        look("RY-UD", "Udara", "Raya", 4, 3, 3, -2, 0, -15, 9, 0, -2, 2, 5, 3, 0, 0, 0, Curve.P, Chroma.AIR),
        look("RY-JL", "Jalan", "Raya", 3, 9, 3, -1, 1, -13, 5, -2, 1, 1, 5, 5, 1, 0, 1, Curve.S, Chroma.STREET),
        look("RY-TR", "Teras", "Raya", 7, -3, -5, 2, 3, -13, 10, 1, -3, 6, 7, -4, 2, 0, 2, Curve.P, Chroma.PORCH),
        look("RY-KP", "Kopi", "Raya", 10, 1, -3, 4, 4, -15, 14, 2, -4, 3, 7, 1, 4, 0, 2, Curve.D, Chroma.CAFE),
        look("RY-JB", "Jam Biru", "Raya", 7, 3, -3, 5, 2, -13, 14, 0, -2, 3, 6, 2, 2, 0, 1, Curve.D, Chroma.TWILIGHT),
        look("RY-LM", "Lampu", "Raya", 6, 6, -4, -4, 3, -18, 10, 0, -3, 4, 10, -3, 6, 8, 2, Curve.D, Chroma.SIGNS),
    )


    private fun filmStockLooks() = listOf(
        stock("FL-01", "Kodak", .025f, -.01f, .17f, .02f, 0f, .04f),
        stock("FL-02", "Fujifilm", .020f, -.025f, .23f, .025f, 0f, .08f),
        stock("FL-03", "Fujifilm", .005f, -.005f, .08f, .010f, 0f, .02f),
        stock("FL-04", "Polaroid", .050f, -.035f, .20f, .085f, .02f, .09f),
        stock("FL-05", "Fujifilm", .075f, -.045f, .26f, .040f, .02f, .05f),
        stock("FL-06", "Film Lab", .080f, -.055f, .15f, .045f, .08f, .07f),
    )

    private fun stock(
        code: String, brand: String, ev: Float, warmth: Float,
        grain: Float, glow: Float, halation: Float, vignette: Float,
    ): FilmFilter {
        val recipe = LookRecipe(
            exposure = ev, warmth = warmth, grain = grain, grainSize = .28f + grain / 2f,
            grainRoughness = .44f + grain / 2f, glow = glow, halation = halation, vignette = vignette,
        )
        return FilmFilter(
            stableId(code), code, brand, "", "",
            floatArrayOf(1f,0f,0f,0f,0f, 0f,1f,0f,0f,0f, 0f,0f,1f,0f,0f, 0f,0f,0f,1f,0f),
            grain, vignette, 0f, recipe,
        )
    }

}
