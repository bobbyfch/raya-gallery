package com.limaraya.raya.feature.memories

import android.content.Context
import com.limaraya.raya.data.CollageRecipe
import com.limaraya.raya.data.decodeCollageRecipe
import com.limaraya.raya.data.encodeCollageRecipe

/** One private layout preference for each supported photo count. No photo keys are saved. */
internal class CollageRecipeStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("collage_styles", Context.MODE_PRIVATE)

    fun load(count: Int): CollageRecipe? = runCatching {
        decodeCollageRecipe(preferences.getString("recipe_$count", null), count)
    }.getOrNull()

    fun save(recipe: CollageRecipe): Boolean = runCatching {
        val encoded = encodeCollageRecipe(recipe)
        if (decodeCollageRecipe(encoded, recipe.count) != recipe) return@runCatching false
        preferences.edit().putString("recipe_${recipe.count}", encoded).commit()
    }.getOrDefault(false)
}
