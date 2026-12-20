package com.limaraya.raya.data

import kotlin.math.abs
import kotlin.math.roundToInt

data class GradeWheel(val hue: Float = 0f, val amount: Float = 0f)
enum class GradeBand { Red, Yellow, Green, Cyan, Blue, Magenta }
data class BandGrade(
    val hueShift: Float = 0f,
    val saturation: Float = 0f,
    val lightness: Float = 0f,
)
data class CurvePoint(val input: Int, val output: Int)
data class GradeCurve(val points: List<CurvePoint> = emptyList()) {
    fun withPoint(input: Int, output: Int): GradeCurve {
        val x = input.coerceIn(0, 255)
        return GradeCurve(
            (points.filterNot { it.input.coerceIn(0, 255) == x } + CurvePoint(x, output.coerceIn(0, 255)))
                .sortedBy { it.input },
        )
    }
}

/** Neutral by default. Changes are value replacements, not mutable pixel state. */
data class ColorGrade(
    val shadows: GradeWheel = GradeWheel(),
    val midtones: GradeWheel = GradeWheel(),
    val highlights: GradeWheel = GradeWheel(),
    val bands: Map<GradeBand, BandGrade> = emptyMap(),
    val master: GradeCurve = GradeCurve(),
    val red: GradeCurve = GradeCurve(),
    val green: GradeCurve = GradeCurve(),
    val blue: GradeCurve = GradeCurve(),
) {
    fun band(band: GradeBand): BandGrade = bands[band] ?: BandGrade()

    fun withBand(band: GradeBand, value: BandGrade): ColorGrade =
        copy(bands = if (normalizedBand(value) == BandGrade()) bands - band else bands + (band to value))

    val isIdentity: Boolean
        get() = shadows.strength() == 0f && midtones.strength() == 0f &&
            highlights.strength() == 0f && bands.values.all { normalizedBand(it) == BandGrade() } &&
            master.isNeutral() && red.isNeutral() && green.isNeutral() && blue.isNeutral()
}

private fun Float.orZero(): Float = if (isFinite() && this != 0f) this else 0f
private fun GradeCurve.isNeutral(): Boolean = points.isEmpty() || canonicalPoints().all { it.input == it.output }
private fun GradeWheel.strength(): Float = amount.orZero().coerceIn(0f, 1f)
private fun normalizedBand(grade: BandGrade): BandGrade = BandGrade(
    grade.hueShift.orZero().coerceIn(-180f, 180f),
    grade.saturation.orZero().coerceIn(-1f, 1f),
    grade.lightness.orZero().coerceIn(-1f, 1f),
)

private fun normalizedHue(hue: Float): Float {
    val wrapped = hue.orZero() % 360f
    return if (wrapped < 0f) wrapped + 360f else wrapped
}

internal fun GradeCurve.canonicalPoints(): List<CurvePoint> {
    val byInput = sortedMapOf(0 to 0, 255 to 255)
    points.forEach { point ->
        byInput[point.input.coerceIn(0, 255)] = point.output.coerceIn(0, 255)
    }
    return byInput.map { (input, output) -> CurvePoint(input, output) }
}

/** Move an existing point without crossing its neighbors. Endpoints retain their input. */
internal fun GradeCurve.movePoint(oldInput: Int, input: Int, output: Int): GradeCurve {
    val ordered = canonicalPoints()
    val index = ordered.indexOfFirst { it.input == oldInput }
    if (index < 0) return this
    val next = if (index == 0 || index == ordered.lastIndex) oldInput
        else input.coerceIn(ordered[index - 1].input + 1, ordered[index + 1].input - 1)
    return GradeCurve(points.filterNot { it.input == oldInput }).withPoint(next, output)
}

internal fun GradeCurve.removePoint(input: Int): GradeCurve =
    GradeCurve(points.filterNot { it.input == input })

/** Shape-preserving cubic interpolation sampled once; no overshoot between control points. */
internal fun colorGradeCurveLut(curve: GradeCurve): IntArray {
    val points = curve.canonicalPoints()
    val width = DoubleArray(points.size - 1) { (points[it + 1].input - points[it].input).toDouble() }
    val slope = DoubleArray(width.size) { (points[it + 1].output - points[it].output) / width[it] }
    val tangent = DoubleArray(points.size) { index ->
        when (index) {
            0 -> slope.first()
            points.lastIndex -> slope.last()
            else -> {
                val before = slope[index - 1]
                val after = slope[index]
                if (before * after <= 0.0) 0.0 else {
                    val w1 = 2 * width[index] + width[index - 1]
                    val w2 = width[index] + 2 * width[index - 1]
                    (w1 + w2) / (w1 / before + w2 / after)
                }
            }
        }
    }
    val lut = IntArray(256)
    for (index in width.indices) {
        val left = points[index]
        val right = points[index + 1]
        for (input in left.input..right.input) {
            val t = (input - left.input) / width[index]
            val t2 = t * t
            val t3 = t2 * t
            val mapped = (2 * t3 - 3 * t2 + 1) * left.output +
                (t3 - 2 * t2 + t) * width[index] * tangent[index] +
                (-2 * t3 + 3 * t2) * right.output +
                (t3 - t2) * width[index] * tangent[index + 1]
            lut[input] = mapped.roundToInt().coerceIn(
                minOf(left.output, right.output), maxOf(left.output, right.output),
            )
        }
    }
    return lut
}

internal data class GradeWheelVector(val r: Float, val g: Float, val b: Float)
private fun GradeWheel.vector(): GradeWheelVector {
    val strength = strength() * 0.25f
    if (strength == 0f) return GradeWheelVector(0f, 0f, 0f)
    val h = normalizedHue(hue) / 60f
    val sector = h.toInt().coerceIn(0, 5)
    val x = 1f - abs(h % 2f - 1f)
    val r = when (sector) { 0, 5 -> 1f; 1, 4 -> x; else -> 0f }
    val g = when (sector) { 1, 2 -> 1f; 0, 3 -> x; else -> 0f }
    val b = when (sector) { 3, 4 -> 1f; 2, 5 -> x; else -> 0f }
    val y = luma(r, g, b)
    return GradeWheelVector((r - y) * strength, (g - y) * strength, (b - y) * strength)
}

private fun luma(r: Float, g: Float, b: Float): Float = 0.2126f * r + 0.7152f * g + 0.0722f * b
private fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
private fun tweak(value: Float, adjustment: Float): Float =
    if (adjustment >= 0) value + (1f - value) * adjustment else value * (1f + adjustment)

private fun gamutScale(value: Float, delta: Float): Float = when {
    delta > 0f -> (1f - value) / delta
    delta < 0f -> value / -delta
    else -> 1f
}

/** Build once per apply. Null means the source can be returned without scanning pixels. */
internal fun compileColorGrade(grade: ColorGrade): CompiledColorGrade? {
    if (grade.isIdentity) return null

    val master = colorGradeCurveLut(grade.master)
    fun composed(curve: GradeCurve): IntArray {
        val channel = colorGradeCurveLut(curve)
        return IntArray(256) { channel[master[it]] }
    }
    val tones = arrayOf(grade.shadows.vector(), grade.midtones.vector(), grade.highlights.vector())
    val bands = GradeBand.entries.map { normalizedBand(grade.band(it)) }.toTypedArray()
    return CompiledColorGrade(
        composed(grade.red), composed(grade.green), composed(grade.blue),
        tones, bands,
    )
}

/** Holds only small LUTs and immutable numeric values; safe to reuse across rows. */
internal class CompiledColorGrade(
    private val redLut: IntArray,
    private val greenLut: IntArray,
    private val blueLut: IntArray,
    private val tones: Array<GradeWheelVector>,
    private val bands: Array<BandGrade>,
) {
    private val hasTones = tones.any { it.r != 0f || it.g != 0f || it.b != 0f }
    private val hasBands = bands.any { it != BandGrade() }

    fun applyRow(argb: IntArray, count: Int = argb.size) {
        require(count in 0..argb.size)
        for (index in 0 until count) argb[index] = applyArgb(argb[index])
    }

    fun applyArgb(argb: Int): Int {
        val alpha = argb and 0xff000000.toInt()
        if (alpha == 0) return argb
        val inR = argb ushr 16 and 255
        val inG = argb ushr 8 and 255
        val inB = argb and 255
        if (!hasBands && !hasTones) return pack(alpha, inR, inG, inB)

        var r = inR / 255f
        var g = inG / 255f
        var b = inB / 255f
        if (hasBands) {
            val high = maxOf(r, g, b)
            val low = minOf(r, g, b)
            val chroma = high - low
            // Neutral sources have no hue; band-specific edits leave them alone.
            if (chroma > 0.00001f) {
                val hue = normalizedHue(
                    60f * when (high) {
                        r -> (g - b) / chroma
                        g -> (b - r) / chroma + 2f
                        else -> (r - g) / chroma + 4f
                    },
                )
                val bandPosition = hue / 60f
                val lowerIndex = bandPosition.toInt().coerceIn(0, 5)
                val upperWeight = smooth(bandPosition - lowerIndex)
                val lower = bands[lowerIndex]
                val upper = bands[(lowerIndex + 1) % bands.size]
                val strength = smooth(chroma / 0.10f)
                val shift = ((1f - upperWeight) * lower.hueShift + upperWeight * upper.hueShift) * strength
                val sat = ((1f - upperWeight) * lower.saturation + upperWeight * upper.saturation) * strength
                val light = ((1f - upperWeight) * lower.lightness + upperWeight * upper.lightness) * strength
                if (shift != 0f || sat != 0f || light != 0f) {
                    val originalL = (high + low) / 2f
                    val originalS = (chroma / (1f - abs(2f * originalL - 1f))).coerceIn(0f, 1f)
                    val adjustedL = tweak(originalL, light)
                    val adjustedS = tweak(originalS, sat)
                    val h = normalizedHue(hue + shift) / 60f
                    val sector = h.toInt().coerceIn(0, 5)
                    val c = (1f - abs(2f * adjustedL - 1f)) * adjustedS
                    val x = c * (1f - abs(h % 2f - 1f))
                    val m = adjustedL - c / 2f
                    r = m + when (sector) { 0, 5 -> c; 1, 4 -> x; else -> 0f }
                    g = m + when (sector) { 1, 2 -> c; 0, 3 -> x; else -> 0f }
                    b = m + when (sector) { 3, 4 -> c; 2, 5 -> x; else -> 0f }
                }
            }
        }
        if (hasTones) {
            val y = luma(r, g, b)
            val shadow = 1f - smooth((y - 0.05f) / 0.45f)
            val highlight = smooth((y - 0.50f) / 0.45f)
            val middle = 1f - shadow - highlight
            val dr = shadow * tones[0].r + middle * tones[1].r + highlight * tones[2].r
            val dg = shadow * tones[0].g + middle * tones[1].g + highlight * tones[2].g
            val db = shadow * tones[0].b + middle * tones[1].b + highlight * tones[2].b
            // Move uniformly along the tint vector, rather than clipping one
            // channel early and shifting both hue and luminance.
            val gamut = minOf(minOf(1f, gamutScale(r, dr)), minOf(gamutScale(g, dg), gamutScale(b, db)))
                .coerceAtLeast(0f)
            r += dr * gamut
            g += dg * gamut
            b += db * gamut
        }
        return pack(
            alpha, (r * 255f).roundToInt().coerceIn(0, 255),
            (g * 255f).roundToInt().coerceIn(0, 255), (b * 255f).roundToInt().coerceIn(0, 255),
        )
    }

    private fun pack(alpha: Int, r: Int, g: Int, b: Int): Int =
        alpha or (redLut[r] shl 16) or (greenLut[g] shl 8) or blueLut[b]
}
