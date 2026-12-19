package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.BandGrade
import com.limaraya.raya.data.ColorGrade
import com.limaraya.raya.data.CurvePoint
import com.limaraya.raya.data.EditAdjustments
import com.limaraya.raya.data.FilmFilters
import com.limaraya.raya.data.GradeBand
import com.limaraya.raya.data.GradeCurve
import com.limaraya.raya.data.GradeWheel
import org.json.JSONArray
import org.json.JSONObject

internal data class EditorRecipe(val name: String, val adjustments: EditAdjustments)
internal const val EDITOR_RECIPE_LIMIT = 24

internal fun recipeName(raw: String): String? = raw.trim().takeIf {
    it.length in 1..40 && it.none(Char::isISOControl)
}

private fun JSONArray.f(index: Int, default: Float = 0f, min: Float = -1f, max: Float = 1f): Float =
    optDouble(index, default.toDouble()).toFloat().takeIf(Float::isFinite)?.coerceIn(min, max) ?: default
private fun unit(v: Float) = v.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
private fun bipolar(v: Float) = v.takeIf(Float::isFinite)?.coerceIn(-1f, 1f) ?: 0f
private fun hue(v: Float) = v.takeIf(Float::isFinite)?.coerceIn(-360f, 360f) ?: 0f
private fun wheel(w: GradeWheel): JSONArray = JSONArray().put(hue(w.hue).toDouble()).put(unit(w.amount).toDouble())
private fun JSONArray?.wheel(): GradeWheel = this?.let { GradeWheel(it.f(0, min = -360f, max = 360f), it.f(1, min = 0f)) } ?: GradeWheel()

private fun GradeCurve.toJson(): JSONArray = JSONArray().also { arr ->
    points.take(256).forEach { p -> arr.put(JSONArray().put(p.input.coerceIn(0, 255)).put(p.output.coerceIn(0, 255))) }
}

private fun JSONArray?.curve(): GradeCurve = GradeCurve(buildList {
    val rows = this@curve ?: return@buildList
    for (i in 0 until rows.length().coerceAtMost(256)) rows.optJSONArray(i)?.let {
        add(CurvePoint(it.optInt(0).coerceIn(0, 255), it.optInt(1).coerceIn(0, 255)))
    }
})

private fun encodeGrade(g: ColorGrade): JSONObject = JSONObject()
    .put("s", wheel(g.shadows)).put("m", wheel(g.midtones)).put("h", wheel(g.highlights))
    .put("b", JSONObject().apply {
        g.bands.forEach { (k, v) -> put(k.name, JSONArray().put(hue(v.hueShift).toDouble())
            .put(bipolar(v.saturation).toDouble()).put(bipolar(v.lightness).toDouble())) }
    }).put("master", g.master.toJson()).put("red", g.red.toJson())
    .put("green", g.green.toJson()).put("blue", g.blue.toJson())

private fun decodeGrade(g: JSONObject?): ColorGrade = g?.let {
    val b = g.optJSONObject("b")
    ColorGrade(
        shadows = it.optJSONArray("s").wheel(), midtones = it.optJSONArray("m").wheel(), highlights = it.optJSONArray("h").wheel(),
        bands = GradeBand.entries.mapNotNull { k ->
            b?.optJSONArray(k.name)?.let { value -> k to BandGrade(value.f(0, min = -180f, max = 180f), value.f(1), value.f(2)) }
        }.toMap(),
        master = it.optJSONArray("master").curve(), red = it.optJSONArray("red").curve(),
        green = it.optJSONArray("green").curve(), blue = it.optJSONArray("blue").curve(),
    )
} ?: ColorGrade()

internal fun encodeEditorLook(a: EditAdjustments): JSONObject = JSONObject()
    .put("filter", a.filterId ?: JSONObject.NULL)
    .put("grainOverride", a.grainOverride?.let { unit(it).toDouble() } ?: JSONObject.NULL)
    .put("grade", encodeGrade(a.colorGrade))
    .put("v", JSONArray().apply {
        listOf(a.brightness, a.contrast, a.saturation, a.warmth, a.tint, a.highlights, a.shadows, a.sharpness,
            a.vignette, a.grain, a.fade, a.filterIntensity, a.grainSize, a.grainRoughness, a.lightLeak,
            a.lightLeakSide, a.lightLeakColor, a.glow, a.halation, a.border, a.exposure, a.whites, a.blacks,
            a.redBalance, a.greenBalance, a.blueBalance).forEach { put(bipolar(it).toDouble()) }
    })

internal fun decodeEditorLook(o: JSONObject): EditAdjustments {
    val a = o.optJSONArray("v") ?: JSONArray()
    fun u(i: Int, default: Float = 0f) = a.f(i, default, min = 0f)
    return EditAdjustments(
        brightness = a.f(0), contrast = a.f(1), saturation = a.f(2), warmth = a.f(3), tint = a.f(4),
        highlights = a.f(5), shadows = a.f(6), sharpness = a.f(7), vignette = u(8), grain = u(9), fade = u(10),
        filterId = o.optString("filter", "").takeIf { FilmFilters.byId(it) != null }, filterIntensity = u(11, 1f),
        grainOverride = if (o.isNull("grainOverride")) null else
            o.optDouble("grainOverride", 0.0).toFloat().takeIf(Float::isFinite)?.coerceIn(0f, 1f),
        grainSize = u(12, 0.5f), grainRoughness = u(13, 0.5f), lightLeak = u(14), lightLeakSide = a.f(15),
        lightLeakColor = a.f(16), glow = u(17), halation = u(18), border = u(19), exposure = a.f(20),
        whites = a.f(21), blacks = a.f(22), redBalance = a.f(23), greenBalance = a.f(24), blueBalance = a.f(25),
        colorGrade = decodeGrade(o.optJSONObject("grade")),
    )
}

internal fun encodeEditorRecipes(recipes: List<EditorRecipe>): String =
    JSONObject().put("version", 1).put("recipes", JSONArray().apply {
        recipes.take(EDITOR_RECIPE_LIMIT).forEach { row ->
            recipeName(row.name)?.let { put(JSONObject().put("name", it).put("look", encodeEditorLook(row.adjustments))) }
        }
    }).toString()

/** Invalid stored data isn't overwritten by a read; salvage only intact rows from known versions. */
internal fun decodeEditorRecipes(raw: String?): List<EditorRecipe>? {
    if (raw == null) return emptyList()
    if (raw.length > 512_000) return null
    return runCatching {
        val root = JSONObject(raw)
        if (root.optInt("version") != 1) return null
        val rows = root.getJSONArray("recipes")
        buildList<EditorRecipe> {
            for (i in 0 until rows.length().coerceAtMost(EDITOR_RECIPE_LIMIT)) {
                val row = rows.optJSONObject(i) ?: continue
                val name = recipeName(row.optString("name")) ?: continue
                val look = row.optJSONObject("look") ?: continue
                if (none { it.name.equals(name, ignoreCase = true) }) add(EditorRecipe(name, decodeEditorLook(look)))
            }
        }
    }.getOrNull()
}
