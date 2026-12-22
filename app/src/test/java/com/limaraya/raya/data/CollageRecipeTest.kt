package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Test

class CollageRecipeTest {
    @Test fun styleRoundTripsEverySupportedCountAndRatioWithoutMediaKeys() {
        for (count in 2..9) for (ratio in CollageRatio.entries) {
            val recipe = CollageRecipe(count, ratio, collageLayouts(count, ratio).first().id, 2f, "artistic-blue")
            val encoded = encodeCollageRecipe(recipe)
            assertEquals(recipe, decodeCollageRecipe(encoded, count))
            assertFalse(encoded.contains("content://"))
        }
    }

    @Test fun malformedRecipeOrWrongPhotoCountCannotChangeCurrentLayout() {
        val valid = CollageRecipe(2, CollageRatio.Square, collageLayouts(2, CollageRatio.Square).first().id, 2f, "white")
        val encoded = encodeCollageRecipe(valid)
        assertNull(decodeCollageRecipe(encoded, 3))
        assertNull(decodeCollageRecipe(encoded.replace("|2.0|", "|NaN|"), 2))
        assertNull(decodeCollageRecipe(encoded.replace("|white", "|content://media/42"), 2))
        assertNull(decodeCollageRecipe(encoded.replace(valid.layoutId, "h-44444-0"), 2))
        assertNull(decodeCollageRecipe(encoded.replace("1|2|", "2|2|"), 2))
    }
}
