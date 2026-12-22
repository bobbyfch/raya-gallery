package com.limaraya.raya.data

/** A reusable style only: no media identity, photo path, or per-photo content. */
internal data class CollageRecipe(
    val count: Int,
    val ratio: CollageRatio,
    val layoutId: String,
    val gap: Float,
    val backgroundId: String,
)

internal val collageBackgroundIds = listOf("white", "black", "artistic-blue", "burgundy", "olive", "cream")
private val layoutKey = Regex("[hv]-[1-4]{1,5}-[0-6]")

internal fun encodeCollageRecipe(recipe: CollageRecipe): String =
    "1|${recipe.count}|${recipe.ratio.name}|${recipe.layoutId}|${recipe.gap}|${recipe.backgroundId}"

internal fun decodeCollageRecipe(encoded: String?, expectedCount: Int): CollageRecipe? {
    if (expectedCount !in 2..9 || encoded == null || encoded.length > 128) return null
    val parts = encoded.split('|')
    if (parts.size != 6 || parts[0] != "1" || parts[1].toIntOrNull() != expectedCount) return null
    val ratio = CollageRatio.entries.firstOrNull { it.name == parts[2] } ?: return null
    val id = parts[3].takeIf { layoutKey.matches(it) } ?: return null
    val gap = parts[4].toFloatOrNull()?.takeIf { it.isFinite() && it in 0f..4f } ?: return null
    val background = parts[5].takeIf { it in collageBackgroundIds } ?: return null
    if (collageLayouts(expectedCount, ratio).none { it.id == id }) return null
    return CollageRecipe(expectedCount, ratio, id, gap, background)
}
