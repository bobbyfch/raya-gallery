package com.limaraya.raya.data

/** A reusable style only: no media identity, photo path, or per-photo content. */
internal data class CollageRecipe(
    val count: Int,
    val ratio: CollageRatio,
    val layoutId: String,
    val gap: Float,
    val backgroundId: String,
    val pattern: CollagePattern? = null,
    val patternScale: Float = COLLAGE_PATTERN_DEFAULT_SCALE,
    val repeat: CollageRepeat = CollageRepeat.Grid,
    val outerGap: Float? = null,
)

internal val collageBackgroundIds = listOf("white", "black", "artistic-blue", "burgundy", "olive", "cream")
private val layoutKey = Regex("[hv]-[1-4]{1,5}-[0-6]")

internal fun encodeCollageRecipe(recipe: CollageRecipe): String {
    val body = "${recipe.count}|${recipe.ratio.name}|${recipe.layoutId}|${recipe.gap}|${recipe.backgroundId}"
    if (recipe.pattern == null && recipe.outerGap == null) return "1|$body"
    return "2|$body|${recipe.pattern?.id ?: "-"}|${recipe.patternScale}|${recipe.repeat.name}|${recipe.outerGap ?: "auto"}"
}

internal fun decodeCollageRecipe(encoded: String?, expectedCount: Int): CollageRecipe? {
    if (expectedCount !in 2..9 || encoded == null || encoded.length > 128) return null
    val parts = encoded.split('|')
    val current = parts.size == 10 && parts[0] == "2"
    val legacy = parts.size == 6 && parts[0] == "1"
    if ((!current && !legacy) || parts[1].toIntOrNull() != expectedCount) return null
    val ratio = CollageRatio.entries.firstOrNull { it.name == parts[2] } ?: return null
    val id = parts[3].takeIf { layoutKey.matches(it) } ?: return null
    val gap = parts[4].toFloatOrNull()?.takeIf { it.isFinite() && it in 0f..4f } ?: return null
    val background = parts[5].takeIf { it in collageBackgroundIds } ?: return null
    if (collageLayouts(expectedCount, ratio).none { it.id == id }) return null
    if (legacy) return CollageRecipe(expectedCount, ratio, id, gap, background)
    val pattern = if (parts[6] == "-") null else
        CollagePattern.entries.firstOrNull { it.id == parts[6] } ?: return null
    val scale = parts[7].toFloatOrNull()?.takeIf { it.isFinite() && it in COLLAGE_PATTERN_MIN_SCALE..COLLAGE_PATTERN_MAX_SCALE } ?: return null
    val repeat = CollageRepeat.entries.firstOrNull { it.name == parts[8] } ?: return null
    val outerGap = if (parts[9] == "auto") null else
        parts[9].toFloatOrNull()?.takeIf { it.isFinite() && it in 0f..6f } ?: return null
    return CollageRecipe(expectedCount, ratio, id, gap, background, pattern, scale, repeat, outerGap)
}
