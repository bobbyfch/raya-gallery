package com.limaraya.raya.feature.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class BrandPinStoreTest {
    @Test fun pinsLeadWithDisplayNamesOrderedWithinEachGroup() {
        val names = mapOf("iphone" to "iPhone", "fuji" to "Fujifilm", "kodak" to "Kodak", "leica" to "Leica")
        val families = listOf("leica", "iphone", "fuji", "kodak", "fuji")
        assertEquals(
            listOf("fuji", "leica", "iphone", "kodak"),
            orderBrandTiles(families, setOf("leica", "missing", "fuji"), names::getValue),
        )
    }
}
