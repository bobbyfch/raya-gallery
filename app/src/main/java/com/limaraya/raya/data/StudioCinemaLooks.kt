package com.limaraya.raya.data

import java.util.Locale
import com.limaraya.raya.data.GradeBand.*

internal enum class StudioPresetSeries { Cities, Cinema }

internal data class StudioPresetInfo(
    val filter: FilmFilter,
    val code: String,
    val label: String,
    val series: StudioPresetSeries,
    val notes: String = "",
)

/** Original editable grades inspired by films, not official or extracted LUTs. */
internal object StudioCinemaLooks {
    val entries = listOf(
        city("JKT-01", "Jakarta", "Jakarta Maghrib", LookRecipe(exposure = .027f, contrast = .06f, saturation = -.12f, highlights = -.13f, shadows = .13f, grain = .12f,
            grade = grade(w(218, .11f), w(206, .038f), w(38, .092f), curve(29, 31, 102, 101, 220, 218),
                Blue to h(-7, -.08f, .025f), Yellow to h(-9, .12f, .03f), Green to h(4, -.17f, 0f)))),
        city("TPE-01", "Taipei", "Millennium Mambo", LookRecipe(contrast = .08f, saturation = -.08f, warmth = -.012f, highlights = -.17f, shadows = .05f, halation = .07f,
            grade = grade(w(233, .16f), w(245, .033f), w(319, .065f), curve(31, 29, 126, 124, 212, 218, 255, 249),
                Blue to h(9, .26f, .018f), Magenta to h(8, .23f, .018f), Cyan to h(12, .11f, 0f), Red to h(5, -.10f, .009f)))),
        city("JOG-01", "Yogyakarta", "Jogja · Siti", LookRecipe(saturation = -1f, contrast = .035f, exposure = .02f, highlights = -.11f, shadows = .11f, grain = .26f, grainSize = .35f, grainRoughness = .62f, sharpness = .12f,
            grade = grade(tone = curve(0, 8, 37, 42, 137, 137, 220, 222, 255, 250)))),
        city("HKG-01", "Hong Kong", "Wong Kar Wai · In the Mood for Love", LookRecipe(contrast = .09f, saturation = -.075f, highlights = -.10f, shadows = .07f, grain = .16f, halation = .075f,
            grade = grade(w(349, .085f), w(27, .052f), w(40, .060f), curve(30, 30, 88, 89, 200, 201, 255, 252),
                Red to h(-7, .25f, -.027f), Yellow to h(-12, .12f, .014f), Green to h(2, -.28f, -.018f), Magenta to h(8, .07f, -.012f), Blue to h(-4, -.17f, -.018f)))),
        city("TYO-01", "Tokyo", "Perfect Days", LookRecipe(exposure = .018f, contrast = .025f, saturation = -.025f, highlights = -.11f, shadows = .085f, grain = .06f,
            grade = grade(w(204, .035f), w(121, .012f), w(55, .026f), curve(29, 33, 113, 115, 214, 211, 255, 252),
                Green to h(5, .17f, .015f), Yellow to h(5, -.13f, .02f), Cyan to h(-2, -.06f, .01f)))),
        city("HAN-01", "Hanoi", "The Vertical Ray of the Sun", LookRecipe(exposure = .025f, saturation = -.075f, contrast = -.105f, shadows = .13f, highlights = -.10f, glow = .06f,
            grade = grade(w(153, .076f), w(103, .035f), w(50, .018f), curve(0, 6, 33, 38, 119, 127, 220, 218, 255, 251),
                Green to h(-9, .08f, .021f), Cyan to h(-8, .020f, .014f), Red to h(4, -.10f, .014f), Blue to h(-8, -.12f, .012f)))),
        city("SGN-01", "Saigon", "Ho Chi Minh City · Cyclo", LookRecipe(contrast = .105f, saturation = .015f, highlights = -.12f, shadows = .045f, grain = .18f, sharpness = .075f,
            grade = grade(w(201, .085f), w(210, .021f), w(47, .032f), curve(33, 29, 111, 110, 216, 220, 255, 250),
                Red to h(-6, .27f, .025f), Blue to h(9, .17f, -.017f), Green to h(-4, -.17f, 0f), Yellow to h(-6, -.13f, 0f)))),
        city("HKG-02", "Hong Kong", "Wong Kar Wai · Fallen Angels", LookRecipe(exposure = -.017f, contrast = .085f, saturation = -.105f, highlights = -.13f, shadows = .07f, grain = .19f, halation = .08f, vignette = .085f,
            grade = grade(w(165, .185f), w(128, .062f), w(62, .050f), curve(32, 31, 90, 86, 169, 168, 228, 229, 255, 249),
                Green to h(11, .24f, .035f), Cyan to h(-13, .15f, .014f), Red to h(-5, .25f, -.004f), Blue to h(-11, -.12f, -.012f)))),
        city("TPE-02", "Taipei", "Left-Handed Girl", LookRecipe(exposure = .041f, contrast = .045f, saturation = .045f, highlights = -.18f, shadows = .08f, grain = .12f, glow = .05f,
            grade = grade(w(236, .060f), w(352, .027f), w(44, .084f), curve(25, 28, 93, 96, 180, 186, 244, 240),
                Red to h(4, .19f, .028f), Yellow to h(-6, .19f, .018f), Green to h(-4, -.07f, 0f), Magenta to h(-3, .10f, .004f)))),
        city("SEL-01", "Seoul", "House of Hummingbird", LookRecipe(exposure = .03f, contrast = -.125f, saturation = -.15f, highlights = -.10f, shadows = .08f, grain = .15f,
            grade = grade(w(225, .049f), w(331, .025f), w(54, .034f), curve(0, 4, 34, 41, 108, 114, 230, 226, 255, 249),
                Red to h(6, -.15f, .015f), Magenta to h(-5, -.01f, .013f), Green to h(-7, -.20f, .045f), Blue to h(-6, -.14f, .03f)))),
        city("BKK-01", "Bangkok", "Last Life in the Universe", LookRecipe(contrast = -.05f, saturation = -.23f, highlights = -.13f, shadows = .105f, grain = .10f, glow = .09f,
            grade = grade(w(178, .10f), w(145, .042f), w(51, .031f), curve(0, 6, 42, 48, 127, 127, 218, 214, 255, 246),
                Green to h(11, -.13f, .012f), Yellow to h(14, -.14f, -.009f), Blue to h(-13, -.22f, .007f), Red to h(5, -.08f, .005f)))),
        city("MNL-01", "Manila", "Manila in the Claws of Light", LookRecipe(contrast = .043f, saturation = -.20f, shadows = .11f, highlights = -.12f, grain = .28f, grainSize = .39f, grainRoughness = .64f, sharpness = .08f,
            grade = grade(w(208, .060f), w(58, .024f), w(35, .030f), curve(0, 8, 40, 43, 124, 121, 225, 219, 255, 247),
                Red to h(3, .22f, -.005f), Yellow to h(-10, -.15f, .01f), Green to h(-11, -.26f, -.02f), Cyan to h(-7, -.085f, 0f)))),
        city("KUL-01", "Kuala Lumpur", "Abang Adik · Pudu", LookRecipe(contrast = .10f, saturation = -.06f, highlights = -.15f, shadows = .10f, grain = .14f, halation = .045f,
            grade = grade(w(181, .09f), w(139, .032f), w(72, .065f), curve(28, 27, 96, 96, 204, 207, 255, 250),
                Red to h(1, .18f, .006f), Green to h(6, .12f, .015f), Yellow to h(3, -.12f, .016f), Blue to h(-8, -.08f, 0f)))),
        city("SIN-01", "Singapore", "Ilo Ilo · Singapura", LookRecipe(exposure = .04f, contrast = -.047f, saturation = -.11f, highlights = -.14f, shadows = .083f, grain = .065f,
            grade = grade(w(213, .047f), w(219, .022f), w(49, .027f), curve(30, 35, 116, 120, 213, 215, 255, 252),
                Blue to h(-8, .026f, .054f), Yellow to h(-3, -.14f, .024f), Green to h(4, -.20f, .02f)))),
        city("PNH-01", "Phnom Penh", "Diamond Island", LookRecipe(contrast = .05f, saturation = -.135f, highlights = -.14f, shadows = .12f, grain = .13f, halation = .075f,
            grade = grade(w(214, .145f), w(239, .022f), w(339, .095f), curve(0, 5, 29, 36, 105, 110, 220, 217, 255, 249),
                Magenta to h(4, .17f, .038f), Red to h(-7, .015f, .013f), Blue to h(-10, .07f, .032f), Yellow to h(-6, -.18f, 0f)))),
        city("SHA-01", "Shanghai", "Suzhou River", LookRecipe(exposure = -.01f, contrast = .055f, saturation = -.32f, highlights = -.10f, shadows = .095f, grain = .32f, grainSize = .45f, grainRoughness = .68f, sharpness = .06f,
            grade = grade(w(162, .063f), w(91, .021f), w(53, .022f), curve(0, 5, 40, 40, 125, 123, 223, 219, 255, 246),
                Red to h(-4, .31f, .002f), Green to h(-12, -.06f, -.038f), Cyan to h(-15, -.11f, 0f), Blue to h(5, -.16f, -.025f)))),
        city("BOM-01", "Mumbai", "The Lunchbox", LookRecipe(exposure = .018f, contrast = -.04f, saturation = -.085f, highlights = -.16f, shadows = .09f, grain = .17f,
            grade = grade(w(201, .060f), w(36, .047f), w(44, .037f), curve(0, 5, 39, 45, 125, 126, 219, 217, 255, 251),
                Red to h(5, .125f, .012f), Blue to h(-4, .084f, 0f), Yellow to h(1, -.15f, .01f), Green to h(-8, -.03f, 0f)))),
        cinema("C01", "The Red Shoes", LookRecipe(exposure = .008f, contrast = .13f, saturation = .065f, highlights = -.16f, shadows = .04f, grain = .12f,
            grade = grade(w(232, .10f), w(339, .023f), w(57, .022f), curve(32, 27, 105, 103, 192, 205, 255, 250),
                Red to h(-5, .28f, .013f), Blue to h(8, .22f, -.028f), Green to h(1, -.13f, -.008f), Yellow to h(3, -.09f, .008f)))),
        cinema("C02", "Days of Heaven", LookRecipe(contrast = -.018f, saturation = -.11f, highlights = -.14f, shadows = .09f, grain = .14f, halation = .067f,
            grade = grade(w(222, .092f), w(34, .026f), w(43, .12f), curve(0, 5, 36, 40, 122, 123, 214, 214, 255, 249),
                Yellow to h(-9, .15f, .031f), Blue to h(5, -.005f, .008f), Green to h(-13, -.19f, -.007f)))),
        cinema("C03", "Floating Weeds", LookRecipe(exposure = .014f, contrast = .034f, saturation = -.060f, highlights = -.094f, shadows = .078f, grain = .10f,
            grade = grade(w(198, .037f), w(44, .014f), w(52, .032f), curve(29, 32, 117, 121, 218, 215, 255, 251),
                Red to h(-5, .21f, .020f), Green to h(-6, -.095f, .034f), Blue to h(8, -.09f, .016f), Yellow to h(4, -.14f, 0f)))),
        cinema("C04", "Three Colors: Blue", LookRecipe(exposure = -.018f, contrast = .068f, saturation = -.17f, highlights = -.11f, shadows = .086f, grain = .15f,
            grade = grade(w(227, .20f), w(220, .090f), w(225, .014f), curve(0, 4, 26, 27, 100, 98, 209, 211, 255, 252),
                Blue to h(9, .31f, .009f), Cyan to h(13, .14f, -.022f), Yellow to h(4, -.24f, 0f), Magenta to h(-8, -.15f, 0f)))),
        cinema("C05", "La Haine", LookRecipe(saturation = -1f, contrast = .15f, highlights = -.14f, shadows = .075f, sharpness = .17f, grain = .33f, grainSize = .36f, grainRoughness = .71f,
            grade = grade(tone = curve(0, 4, 31, 26, 85, 73, 146, 150, 209, 221, 255, 249)))),
        cinema("C06", "Paris, Texas", LookRecipe(exposure = .006f, contrast = .084f, saturation = -.058f, highlights = -.16f, shadows = .08f, grain = .115f,
            grade = grade(w(199, .073f), w(202, .018f), w(57, .048f), curve(29, 30, 115, 119, 209, 217, 255, 251),
                Red to h(-4, .28f, .02f), Blue to h(1, .22f, .012f), Cyan to h(15, .075f, .012f), Yellow to h(-8, -.13f, .008f)))),
        cinema("C07", "Kagemusha", LookRecipe(exposure = -.014f, contrast = .123f, saturation = .06f, highlights = -.18f, shadows = .052f, grain = .135f,
            grade = grade(w(241, .091f), w(30, .026f), w(45, .058f), curve(31, 24, 106, 100, 188, 198, 240, 237, 255, 249),
                Red to h(0, .23f, -.006f), Blue to h(13, .25f, -.02f), Yellow to h(-8, .19f, .018f), Green to h(11, .07f, -.033f)))),
        cinema("C08", "Love Letter", LookRecipe(exposure = .035f, contrast = -.103f, saturation = -.18f, highlights = -.115f, shadows = .122f, glow = .092f, grain = .095f,
            grade = grade(w(218, .076f), w(221, .024f), w(210, .014f), curve(0, 5, 28, 37, 108, 116, 215, 217, 255, 252),
                Red to h(1, -.045f, .004f), Yellow to h(3, -.25f, 0f), Blue to h(-6, -.13f, .039f), Green to h(-2, -.24f, .014f)))),
        cinema("C09", "Tiga Dara", LookRecipe(exposure = .052f, saturation = -1f, contrast = -.13f, highlights = -.12f, shadows = .125f, glow = .07f, grain = .20f, grainSize = .26f, grainRoughness = .43f,
            grade = grade(tone = curve(0, 11, 30, 42, 94, 110, 151, 166, 229, 231, 255, 250)))),
        cinema("C10", "Red Desert", LookRecipe(exposure = .013f, contrast = .036f, saturation = -.30f, highlights = -.14f, shadows = .11f, grain = .15f,
            grade = grade(w(196, .072f), w(204, .015f), w(46, .021f), curve(0, 6, 35, 42, 116, 116, 225, 221, 255, 248),
                Red to h(-3, .34f, .021f), Yellow to h(-3, .17f, .016f), Blue to h(4, .12f, -.006f), Green to h(-7, -.35f, -.018f), Cyan to h(-5, -.20f, .005f)))),
    )

    private val byId = entries.associateBy { it.filter.id }
    fun info(id: String?): StudioPresetInfo? = id?.let(byId::get)

    private fun city(code: String, label: String, notes: String, recipe: LookRecipe) =
        make(code, label, StudioPresetSeries.Cities, notes, recipe)

    private fun cinema(code: String, title: String, recipe: LookRecipe) =
        make(code, title, StudioPresetSeries.Cinema, title, recipe)

    private fun make(code: String, label: String, series: StudioPresetSeries, notes: String, recipe: LookRecipe) =
        StudioPresetInfo(
            FilmFilter(
                id = "studio-" + code.lowercase(Locale.ROOT), name = label, family = "Studio",
                descriptionEn = "", descriptionId = "",
                matrix = floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f),
                grain = recipe.grain, vignette = recipe.vignette, fade = recipe.fade, recipe = recipe,
            ), code, label, series, notes,
        )

    private fun w(hue: Int, amount: Float) = GradeWheel(hue.toFloat(), amount)
    private fun h(shift: Int, saturation: Float, lightness: Float) = BandGrade(shift.toFloat(), saturation, lightness)
    private fun curve(vararg pairs: Int) =
        GradeCurve((pairs.indices step 2).map { CurvePoint(pairs[it], pairs[it + 1]) })

    private fun grade(
        shadow: GradeWheel = GradeWheel(), mid: GradeWheel = GradeWheel(), high: GradeWheel = GradeWheel(),
        tone: GradeCurve, vararg bands: Pair<GradeBand, BandGrade>,
    ) = ColorGrade(shadows = shadow, midtones = mid, highlights = high, master = tone, bands = bands.toMap())
}
