package com.limaraya.raya.data

import kotlin.math.abs

private const val STUDIO_SAMPLE_LIMIT = 288
private const val SHORTLIST_LIMIT = 8
private const val ZONES = 9
private val studioStrengths = floatArrayOf(.35f, .55f, .75f)

/** Works on a transient, small sRGB preview. No people or scene classification. */
internal fun recommendStudioLooks(
    pixels: IntArray,
    limit: Int = 3,
    width: Int = 0,
    checkCancelled: () -> Unit = {},
): List<SmartLookRecommendation> {
    if (pixels.isEmpty() || limit < 1) return emptyList()
    val sample = studioSample(pixels, width)
    if (sample.size < 8) return emptyList()
    val coarse = IntArray(minOf(sample.size, 72)) { sample[it * sample.size / minOf(sample.size, 72)].rgb }
    val all = smartLookCandidates()
    val color = all.filterNot { it.monochrome }
    val studio = color.filter { RayaCameraCatalog.shelf(it.filterId) == CameraShelf.Studio }
    checkCancelled()
    // Reserve slots for color treatments instead of letting a bright B&W grade crowd them out.
    val global = recommendSmartLooks(coarse, candidates = color, limit = 4)
    checkCancelled()
    val creative = recommendSmartLooks(coarse, candidates = studio, limit = 3)
    val seeds = (global + creative).distinctBy { it.filterId }.toMutableList()
    val used = seeds.mapTo(mutableSetOf()) { it.filterId }
    if (seeds.size < SHORTLIST_LIMIT - 1) {
        checkCancelled()
        seeds += recommendSmartLooks(coarse, candidates = color.filterNot { it.filterId in used },
            limit = SHORTLIST_LIMIT - 1 - seeds.size)
    }
    checkCancelled()
    val before = StudioTone.of(coarse)
    if (before.mid >= 76 && before.chroma < 55f) {
        seeds += recommendSmartLooks(coarse, candidates = all.filter { it.monochrome }, limit = 1)
    }
    return rerankStudioLooks(
        sample, seeds.mapNotNull { FilmFilters.byId(it.filterId) }.take(SHORTLIST_LIMIT).map { filter ->
            val recipe = filter.recipe
            StudioTransformCandidate(
                filter.id,
                monochrome = (recipe?.saturation ?: 0f) <= -.95f,
                liftsLowContrast = recipe != null && recipe.contrast <= -.075f && recipe.shadows >= .09f,
            ) { strength ->
                val transform = EditorColorTransform(lookPreviewAdjustments(filter, strength))
                transform::transformArgb
            }
        }, limit, checkCancelled,
    )
}

internal data class StudioTransformCandidate(
    val id: String,
    val monochrome: Boolean = false,
    val liftsLowContrast: Boolean = false,
    val transform: (Float) -> (Int) -> Int,
)
internal data class StudioSample(val rgb: Int, val zone: Int)

internal fun studioSample(pixels: IntArray, width: Int): List<StudioSample> {
    val w = width.takeIf { it > 0 && pixels.size % it == 0 } ?: pixels.size.coerceAtLeast(1)
    val h = (pixels.size / w).coerceAtLeast(1)
    val count = minOf(pixels.size, STUDIO_SAMPLE_LIMIT)
    return (0 until count).mapNotNull { i ->
        val index = ((i * 2L + 1) * pixels.size / (2L * count)).toInt()
        val rgb = pixels[index]
        if (rgb ushr 24 < 224) null
        else StudioSample(rgb, (index / w * 3 / h) * 3 + (index % w * 3 / w))
    }
}

internal fun rerankStudioLooks(
    sample: List<StudioSample>,
    candidates: List<StudioTransformCandidate>,
    limit: Int = 3,
    checkCancelled: () -> Unit = {},
): List<SmartLookRecommendation> {
    if (sample.size < 8 || limit < 1) return emptyList()
    val original = IntArray(sample.size) { sample[it].rgb }
    val source = StudioTone.of(original)
    val lowKey = source.mid < 85 && source.low < 48
    val scored = candidates.distinctBy { it.id }.take(SHORTLIST_LIMIT).mapNotNull { candidate ->
        // A daylight-style wash can score well by raising every shadow. Keep deliberate low-key
        // scenes intact; this only gates suggestions, never availability in the preset browser.
        if (lowKey && candidate.liftsLowContrast) return@mapNotNull null
        studioStrengths.asSequence().mapNotNull { strength ->
            checkCancelled()
            val transform = candidate.transform(strength)
            val rendered = IntArray(sample.size) { transform(original[it]) }
            assessStudioLook(sample, original, source, rendered)?.let { (quality, reason) ->
                StudioGrade(SmartLookRecommendation(candidate.id, strength, reason), quality, rendered, candidate.monochrome)
            }
        }.maxWithOrNull(compareBy<StudioGrade> { it.quality }.thenBy { -it.result.strength })
    }.sortedWith(compareByDescending<StudioGrade> { it.quality }.thenBy { it.result.filterId })
    val picks = mutableListOf<StudioGrade>()
    val preferred = scored.filterNot { it.monochrome }
    // A thumbnail can be less colorful yet technically safer. That is not a reason to erase
    // the user's color: B&W is an alternate, never the first pick on an RGB photo.
    val order = preferred + scored.filter { it.monochrome }.take(1)
    for (look in order) {
        if (look.monochrome && picks.isEmpty() && source.chroma > 12f) continue
        // Suppress near-duplicate renderings even if their category or preset codes differ.
        if (picks.none { studioDifference(look.rendered, it.rendered) < 5.5f }) picks += look
        if (picks.size >= limit.coerceAtMost(3)) break
    }
    // Empty is intentional: the ungraded image remains the best recommendation.
    return picks.map { it.result }
}

private data class StudioGrade(
    val result: SmartLookRecommendation,
    val quality: Float,
    val rendered: IntArray,
    val monochrome: Boolean,
)

private fun assessStudioLook(
    sample: List<StudioSample>, original: IntArray, before: StudioTone, rendered: IntArray,
): Pair<Float, SmartLookReason>? {
    val difference = studioDifference(original, rendered)
    // Prevent invisible changes at the low end and heavy, blanket casts at the high end.
    if (difference < 3f || difference > 29f) return null
    val zoneCount = IntArray(ZONES)
    val zoneClips = IntArray(ZONES)
    val zoneNeutrals = IntArray(ZONES)
    val zoneCast = IntArray(ZONES)
    var clips = 0
    for (i in original.indices) {
        val a = original[i]
        val b = rendered[i]
        val zone = sample[i].zone
        zoneCount[zone]++
        var clipped = false
        for (shift in 0..16 step 8) {
            val from = (a ushr shift) and 255
            val to = (b ushr shift) and 255
            if ((from in 9..247) && (to <= 2 || to >= 253)) {
                clips++
                clipped = true
            }
        }
        if (clipped) zoneClips[zone]++
        if (studioChroma(a) <= 12 && studioLuma(a) in 30..235) {
            zoneNeutrals[zone]++
            zoneCast[zone] += (studioChroma(b) - studioChroma(a)).coerceAtLeast(0)
        }
    }
    val clipRatio = clips / (3f * original.size)
    if (clipRatio > .04f || zoneCount.indices.any { zoneCount[it] >= 6 && zoneClips[it] > .25f * zoneCount[it] }) return null
    val neutralCast = zoneNeutrals.indices.maxOf { if (zoneNeutrals[it] >= 4) zoneCast[it] / zoneNeutrals[it].toFloat() else 0f }
    if (neutralCast > 24f) return null

    val after = StudioTone.of(rendered)
    val exposure = after.mid - before.mid
    val spread = (after.high - after.low) - (before.high - before.low)
    if ((before.mid < 101 && exposure < -8) || after.low < before.low - 20 || spread < -28) return null

    val shadowsOpened = before.low < 65 && after.low >= before.low + 5 && exposure in 0..24
    val highlightsKept = before.high > 228 && after.high in 202..(before.high - 5) && exposure >= -10
    val monochrome = before.chroma > 24 && after.chroma < before.chroma * .48f
    val overColor = (after.chroma - maxOf(42f, before.chroma + 12f)).coerceAtLeast(0f)
    val reason = when {
        shadowsOpened -> SmartLookReason.OpenShadows
        highlightsKept -> SmartLookReason.KeepHighlights
        monochrome -> SmartLookReason.Monochrome
        after.chroma < before.chroma - 7f -> SmartLookReason.SoftColor
        spread >= 5 || after.chroma >= before.chroma + 4f -> SmartLookReason.ColorSeparation
        else -> SmartLookReason.Balanced
    }
    // Preserve the original when alternatives make no improvement or only add a cast.
    val quality = .15f - abs(difference - 9f) * .015f - clipRatio * 6f - neutralCast * .010f -
        overColor * .012f - abs(exposure) * .004f - (-spread - 6).coerceAtLeast(0) * .012f +
        (if (shadowsOpened) .13f else 0f) + (if (highlightsKept) .11f else 0f) +
        (if (reason == SmartLookReason.ColorSeparation && after.chroma <= before.chroma + 10f) .06f else 0f) -
        (if (monochrome) .04f else 0f)
    return if (quality >= .06f) quality to reason else null
}

private data class StudioTone(val low: Int, val mid: Int, val high: Int, val chroma: Float) {
    companion object {
        fun of(values: IntArray): StudioTone {
            val bins = IntArray(256)
            var chroma = 0
            for (value in values) {
                bins[studioLuma(value)]++
                chroma += studioChroma(value)
            }
            fun percentile(p: Float): Int {
                val at = ((values.size - 1) * p).toInt()
                var count = 0
                for (i in bins.indices) {
                    count += bins[i]
                    if (count > at) return i
                }
                return 255
            }
            return StudioTone(percentile(.10f), percentile(.50f), percentile(.94f), chroma / values.size.toFloat())
        }
    }
}

private fun studioLuma(pixel: Int): Int =
    (54 * ((pixel ushr 16) and 255) + 183 * ((pixel ushr 8) and 255) + 19 * (pixel and 255)) ushr 8

private fun studioChroma(pixel: Int): Int {
    val r = (pixel ushr 16) and 255
    val g = (pixel ushr 8) and 255
    val b = pixel and 255
    return maxOf(r, g, b) - minOf(r, g, b)
}

private fun studioDifference(a: IntArray, b: IntArray): Float {
    var sum = 0
    for (i in a.indices) for (shift in 0..16 step 8) sum += abs(((a[i] ushr shift) and 255) - ((b[i] ushr shift) and 255))
    return sum / (3f * a.size)
}
