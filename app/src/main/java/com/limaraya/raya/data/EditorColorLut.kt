package com.limaraya.raya.data

import kotlin.math.roundToInt

/** The same editable color transform is sampled for the preview, PNG/JPEG export and .cube export. */
internal class EditorColorTransform(adj: EditAdjustments, manualMatrixBaked: Boolean = false) {
    private val matrix = if (manualMatrixBaked) null else colorMatrixFor(adj)
    private val strength = adj.filterIntensity
    private val stock = if (strength > 0f) FilmStockLuts.forId(adj.filterId) else null
    private val cube = if (strength > 0f) ImportedLuts.cube(adj.filterId) else null
    private val grade = compileColorGrade(adj.colorGrade)

    fun transformArgb(argb: Int): Int {
        val alpha = argb and 0xff000000.toInt()
        if (alpha == 0) return argb
        val source = matrix?.let { m ->
            val a = argb ushr 24
            val r = (argb ushr 16) and 255
            val g = (argb ushr 8) and 255
            val b = argb and 255
            fun channel(i: Int) = (m[i] * r + m[i + 1] * g + m[i + 2] * b + m[i + 3] * a + m[i + 4])
                .coerceIn(0f, 255f).roundToInt()
            alpha or (channel(0) shl 16) or (channel(5) shl 8) or channel(10)
        } ?: argb
        val mapped = cube?.transformArgb(source, strength) ?: stock?.applyArgb(source, strength) ?: source
        return grade?.applyArgb(mapped) ?: mapped
    }
}

private val identityEditorMatrix = floatArrayOf(
    1f,0f,0f,0f,0f, 0f,1f,0f,0f,0f, 0f,0f,1f,0f,0f, 0f,0f,0f,1f,0f,
)

/** A chosen preset is rendered by the editor's LUT pass, not a Canvas filter. */
internal fun editorInputColorMatrix(adj: EditAdjustments): FloatArray =
    if (adj.filterId == null) colorMatrixFor(adj) else identityEditorMatrix.copyOf()

/** Excludes spatial tools so moving a grain/crop control doesn't rebuild the color cube. */
private fun lutColorKey(adj: EditAdjustments) = adj.copy(
    grain = 0f, grainOverride = null, grainSize = .5f, grainRoughness = .5f,
    vignette = 0f, sharpness = 0f, glow = 0f, halation = 0f,
    lightLeak = 0f, lightLeakSide = 0f, lightLeakColor = 0f, timestamp = false,
    timestampText = null, border = 0f,
)

internal object EditorColorLuts {
    private data class Key(val color: EditAdjustments, val size: Int)
    private val cache = object : LinkedHashMap<Key, CubeLut>(8, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, CubeLut>?) = size > 10
    }

    fun invalidate(id: String) { synchronized(cache) { cache.keys.removeAll { it.color.filterId == id } } }

    fun colored(adj: EditAdjustments, size: Int = 33): CubeLut {
        val key = Key(lutColorKey(adj), size)
        synchronized(cache) { cache[key] }?.let { return it }
        val transform = EditorColorTransform(key.color)
        val source = if (adj.filterIntensity > 0f) {
            if (FilmStockLuts.has(adj.filterId)) FilmFilters.displayCode(checkNotNull(adj.filterId))
            else ImportedLuts.cube(adj.filterId)?.sourceCode
        } else null
        return CubeLut.sample(size, "Raya Color", source, transform::transformArgb)
            .also { synchronized(cache) { cache[key] = it } }
    }
}
