package com.limaraya.raya.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

internal enum class SmartLookReason {
    OpenShadows, KeepHighlights, BalanceWarmth, BalanceCoolness, SoftColor, ColorSeparation, Monochrome, Balanced,
}

internal data class SmartLookCandidate(
    val filterId: String,
    val family: String,
    val matrix: FloatArray,
    val strength: Float = 0.72f,
)

internal data class SmartLookRecommendation(
    val filterId: String,
    val strength: Float,
    val reason: SmartLookReason,
)

private const val SMART_SAMPLE_LIMIT = 1024
private const val SAFE_LOOK_STRENGTH = 0.72f
private val defaultSmartLooks by lazy {
    FilmFilters.activeAnalogIds.mapNotNull(FilmFilters::byId).map { filter ->
        val distinctFamily = if (filter.id.startsWith("r35-")) {
            "Roll 35:" + filter.id.removePrefix("r35-").substringBefore('-')
        } else when (filter.family) {
            "Fujiyama" -> "Fuji-inspired"
            "Kodok" -> "Kodak-inspired"
            "Leica reference" -> "Leika"
            "Polaris" -> "Instant & Flash"
            else -> filter.family
        }
        SmartLookCandidate(
            filter.id, distinctFamily,
            colorMatrixFor(EditAdjustments(filterId = filter.id, filterIntensity = SAFE_LOOK_STRENGTH)),
            SAFE_LOOK_STRENGTH,
        )
    }
}

internal fun smartLookCandidates(): List<SmartLookCandidate> = defaultSmartLooks

/** Uses only a capped array of packed RGB values. No content, face or person classification. */
internal fun recommendSmartLooks(
    pixels: IntArray,
    candidates: List<SmartLookCandidate> = smartLookCandidates(),
    limit: Int = 3,
): List<SmartLookRecommendation> {
    if (pixels.isEmpty() || limit <= 0) return emptyList()
    val sample = if (pixels.size <= SMART_SAMPLE_LIMIT) pixels else IntArray(SMART_SAMPLE_LIMIT) { index ->
        val offset = ((index * 2L + 1) * pixels.size / (2L * SMART_SAMPLE_LIMIT)).toInt()
        pixels[offset]
    }
    val before = SmartStats.of(sample)
    val ranked = candidates.asSequence()
        .filter { it.filterId.isNotBlank() && it.strength in 0f..1f &&
            it.matrix.size == 20 && it.matrix.all { value -> value.isFinite() && abs(value) <= 1024f } }
        .distinctBy { it.filterId }
        .mapNotNull { assessLook(it, sample, before) }
        .sortedWith(compareByDescending<ScoredLook> { it.score }.thenBy { it.candidate.filterId })
        .toMutableList()
    val chosen = ArrayList<ScoredLook>(limit.coerceAtMost(4))
    while (ranked.isNotEmpty() && chosen.size < limit.coerceAtMost(4)) {
        val next = ranked.maxBy { look ->
            look.score - (chosen.maxOfOrNull { previous ->
                val similarOutput = (0.065f - outputDistance(look.pixels, previous.pixels)).coerceAtLeast(0f) * 12f
                similarOutput + if (look.candidate.family == previous.candidate.family) 0.24f else 0f
            } ?: 0f)
        }
        chosen += next
        ranked.remove(next)
    }
    return chosen.map { SmartLookRecommendation(it.candidate.filterId, it.candidate.strength, it.reason) }
}

private data class SmartStats(
    val low: Int, val mid: Int, val high: Int, val nearWhite: Int,
    val chroma: Float, val temperature: Float, val gray: Float,
) {
    val contrast: Int get() = high - low
    val dark: Boolean get() = mid < 84 && high < 182

    companion object {
        fun of(pixels: IntArray): SmartStats {
            val bins = IntArray(256)
            var chromaSum = 0
            var temperatureSum = 0
            var gray = 0
            for (pixel in pixels) {
                val r = (pixel ushr 16) and 255
                val g = (pixel ushr 8) and 255
                val b = pixel and 255
                val chroma = maxOf(r, g, b) - minOf(r, g, b)
                bins[(54 * r + 183 * g + 19 * b) ushr 8]++
                chromaSum += chroma
                temperatureSum += r - b
                if (chroma <= 15) gray++
            }
            fun percentile(ratio: Float): Int {
                var cumulative = 0
                val position = ((pixels.size - 1) * ratio).toInt()
                for (i in bins.indices) {
                    cumulative += bins[i]
                    if (cumulative > position) return i
                }
                return 255
            }
            val scale = pixels.size * 255f
            return SmartStats(
                percentile(0.10f), percentile(0.50f), percentile(0.90f), percentile(0.98f),
                chromaSum / scale, temperatureSum / scale, gray.toFloat() / pixels.size,
            )
        }
    }
}

private data class ScoredLook(
    val candidate: SmartLookCandidate,
    val score: Float,
    val reason: SmartLookReason,
    val pixels: IntArray,
)

private fun assessLook(candidate: SmartLookCandidate, input: IntArray, before: SmartStats): ScoredLook? {
    val matrix = candidate.matrix
    var newBlack = 0
    var newWhite = 0
    var neutralCast = 0
    val rendered = IntArray(input.size)
    for (i in input.indices) {
        val pixel = input[i]
        val r = (pixel ushr 16) and 255
        val g = (pixel ushr 8) and 255
        val b = pixel and 255
        fun output(row: Int, original: Int): Int {
            val estimate = matrix[row] * r + matrix[row + 1] * g + matrix[row + 2] * b +
                matrix[row + 3] * 255f + matrix[row + 4]
            if (estimate <= 2f && original > 7) newBlack++
            if (estimate >= 253f && original < 248) newWhite++
            return estimate.coerceIn(0f, 255f).roundToInt()
        }
        val outR = output(0, r)
        val outG = output(5, g)
        val outB = output(10, b)
        val inChroma = maxOf(r, g, b) - minOf(r, g, b)
        if (inChroma <= 15) {
            val outChroma = maxOf(outR, outG, outB) - minOf(outR, outG, outB)
            neutralCast += (outChroma - inChroma).coerceAtLeast(0)
        }
        rendered[i] = (outR shl 16) or (outG shl 8) or outB
    }
    val denominator = input.size * 3f
    val black = newBlack / denominator
    val white = newWhite / denominator
    // Do not suggest a look with widespread newly clipped channels, even as a creative alternate.
    if (black > 0.14f || white > 0.11f) return null
    val after = SmartStats.of(rendered)
    val contrastChange = (after.contrast - before.contrast) / 255f
    val midChange = (after.mid - before.mid) / 255f
    val chromaChange = after.chroma - before.chroma
    val temperatureImprovement = abs(before.temperature) - abs(after.temperature)
    val castPenalty = neutralCast / (input.size * 255f)
    val impact = outputDistance(input, rendered)
    var quality = -black * (if (before.dark) 14f else 8f) - white * 15f
    quality -= castPenalty * (1.9f + 3f * before.gray)
    quality -= max(0f, -contrastChange - 0.10f) * 4.5f
    quality -= max(0f, contrastChange - 0.18f) * 3f
    quality -= max(0f, chromaChange - (if (before.chroma > 0.30f) 0.03f else 0.10f)) * 4f
    quality += temperatureImprovement.coerceIn(-0.12f, 0.12f) * 1.25f
    if (before.dark) quality += midChange.coerceIn(-0.16f, 0.12f) * 2.8f
    else quality -= abs(midChange).coerceAtMost(0.3f) * 1.6f
    if (before.nearWhite >= 236 && after.nearWhite < before.nearWhite) quality += 0.04f
    // Prefer a visible but restrained result; diversity is selected separately.
    quality -= abs(impact - 0.062f) * 3.3f
    val reason = when {
        before.dark && after.mid >= before.mid + 7 && after.low >= before.low -> SmartLookReason.OpenShadows
        before.nearWhite >= 230 && after.nearWhite <= before.nearWhite - 5 && white < 0.02f ->
            SmartLookReason.KeepHighlights
        before.temperature >= 0.075f && temperatureImprovement > 0.025f -> SmartLookReason.BalanceWarmth
        before.temperature <= -0.075f && temperatureImprovement > 0.025f -> SmartLookReason.BalanceCoolness
        before.chroma >= 0.09f && after.chroma <= before.chroma * 0.55f -> SmartLookReason.Monochrome
        chromaChange < -0.045f -> SmartLookReason.SoftColor
        chromaChange > 0.025f || contrastChange > 0.045f -> SmartLookReason.ColorSeparation
        else -> SmartLookReason.Balanced
    }
    return ScoredLook(candidate, quality, reason, rendered)
}

private fun outputDistance(left: IntArray, right: IntArray): Float {
    var difference = 0
    for (index in left.indices) {
        val a = left[index]
        val b = right[index]
        difference += abs((a ushr 16 and 255) - (b ushr 16 and 255)) +
            abs((a ushr 8 and 255) - (b ushr 8 and 255)) +
            abs((a and 255) - (b and 255))
    }
    return difference / (left.size * 255f * 3f)
}
