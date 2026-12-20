package com.limaraya.raya.data

import kotlin.math.roundToInt

/**
 * Recipe half of a look, modelled on how real camera look systems work:
 * a film-simulation core (the [FilmFilter.matrix]) plus published recipe
 * settings (tone, colour, white-balance shift, grain, clarity) that live in
 * the editor tools. Selecting a look writes these values into
 * [EditAdjustments], so every tool panel shows — and can further edit —
 * exactly what the look did. Nothing is hidden inside the filter.
 *
 * All bipolar fields use the editor's -1..1 range, unit fields 0..1.
 * [grade] carries the nonlinear part an affine matrix cannot express:
 * master/RGB curves, shadow/midtone/highlight wheels and HSL bands.
 */
data class LookRecipe(
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val whites: Float = 0f,
    val blacks: Float = 0f,
    val redBalance: Float = 0f,
    val greenBalance: Float = 0f,
    val blueBalance: Float = 0f,
    val fade: Float = 0f,
    val grain: Float = 0f,
    val grainSize: Float = 0.5f,
    val grainRoughness: Float = 0.5f,
    val vignette: Float = 0f,
    val glow: Float = 0f,
    val halation: Float = 0f,
    val sharpness: Float = 0f,
    val grade: ColorGrade = ColorGrade(),
) {
    /** Linear blend toward neutral; curves interpolate point-wise to identity. */
    fun scaled(strength: Float): LookRecipe {
        val s = strength.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
        if (s == 1f) return this
        return LookRecipe(
            exposure = exposure * s, contrast = contrast * s,
            saturation = saturation * s, warmth = warmth * s, tint = tint * s,
            highlights = highlights * s, shadows = shadows * s,
            whites = whites * s, blacks = blacks * s,
            redBalance = redBalance * s, greenBalance = greenBalance * s,
            blueBalance = blueBalance * s, fade = fade * s,
            grain = grain * s,
            grainSize = 0.5f + (grainSize - 0.5f) * s,
            grainRoughness = 0.5f + (grainRoughness - 0.5f) * s,
            vignette = vignette * s, glow = glow * s, halation = halation * s,
            sharpness = sharpness * s, grade = grade.scaled(s),
        )
    }
}

private fun GradeCurve.scaled(s: Float): GradeCurve =
    if (points.isEmpty() || s == 1f) this
    else GradeCurve(points.map {
        CurvePoint(it.input, (it.input + (it.output - it.input) * s).roundToInt())
    })

private fun GradeWheel.scaled(s: Float): GradeWheel = GradeWheel(hue, amount * s)

private fun ColorGrade.scaled(s: Float): ColorGrade = ColorGrade(
    shadows = shadows.scaled(s), midtones = midtones.scaled(s),
    highlights = highlights.scaled(s),
    bands = bands.mapValues { (_, b) ->
        BandGrade(b.hueShift * s, b.saturation * s, b.lightness * s)
    },
    master = master.scaled(s), red = red.scaled(s),
    green = green.scaled(s), blue = blue.scaled(s),
)

/** Legacy looks without an authored recipe still surface their defaults in tools. */
internal fun FilmFilter.effectiveRecipe(): LookRecipe = recipe ?: LookRecipe(
    fade = fade, grain = grain, vignette = vignette,
)

/**
 * Apply [filter] at [strength] to [adj]: recipe fields are replaced by the
 * scaled recipe (visible and editable in every tool panel), while geometry
 * and decoration choices the look does not own (crop lives outside
 * adjustments; timestamp, border, light leak) are preserved. Passing a null
 * filter clears the recipe back to neutral tools.
 */
fun applyLook(adj: EditAdjustments, filter: FilmFilter?, strength: Float): EditAdjustments {
    val s = strength.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
    val r = filter?.effectiveRecipe()?.scaled(s) ?: LookRecipe()
    return adj.copy(
        brightness = 0f,
        contrast = r.contrast, saturation = r.saturation,
        warmth = r.warmth, tint = r.tint,
        highlights = r.highlights, shadows = r.shadows,
        sharpness = r.sharpness, vignette = r.vignette,
        grain = r.grain, fade = r.fade,
        filterId = filter?.id, filterIntensity = s,
        grainOverride = r.grain, grainSize = r.grainSize,
        grainRoughness = r.grainRoughness,
        glow = r.glow, halation = r.halation,
        exposure = r.exposure, whites = r.whites, blacks = r.blacks,
        redBalance = r.redBalance, greenBalance = r.greenBalance,
        blueBalance = r.blueBalance, colorGrade = r.grade,
    )
}

/** Standalone adjustments that render [filter] exactly as selecting it would. */
fun lookPreviewAdjustments(filter: FilmFilter?, strength: Float = 1f): EditAdjustments =
    applyLook(EditAdjustments(), filter, strength)
