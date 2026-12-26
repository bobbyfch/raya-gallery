package com.limaraya.raya.feature.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorModeTest {
    @Test
    fun standaloneKeepsExportChrome() {
        val policy = editorChromePolicy(EditorMode.Standalone)
        assertEquals(EditorPrimaryAction.Export, policy.primaryAction)
        assertTrue(policy.showExport)
        assertTrue(policy.showExportMenuItems)
        assertFalse(policy.backReturnsToCollage)
    }

    @Test
    fun collageCellHasNoExportAnywhere() {
        val policy = editorChromePolicy(EditorMode.CollageCell)
        assertEquals(EditorPrimaryAction.ApplyToCell, policy.primaryAction)
        assertFalse(policy.showExport)
        assertFalse(policy.showExportMenuItems)
        assertTrue(policy.backReturnsToCollage)
    }

    @Test
    fun collageApplyRendersOnlyWhenEdited() {
        assertFalse(collageApplyNeedsRender(hasEdits = false))
        assertTrue(collageApplyNeedsRender(hasEdits = true))
    }

    /**
     * Fixture nama nyata dari strip: tile pertama pendek, nama preset
     * panjang, dan nama yang pasti ellipsis di satu baris. Geometri
     * tidak boleh bergantung pada nama mana pun.
     */
    @Test
    fun tileGeometryIsIdenticalForEveryName() {
        val names = listOf(
            "Asli",
            "Original",
            "Film Lab",
            "Kodak Portra 400",
            "Terinspirasi Panasonic",
            "LUT Saya 12",
            "Nama preset yang sangat panjang sekali",
        )
        for (fontScale in listOf(0.85f, 1f, 1.3f, 2f)) {
            val widths = names.map { LookTileSpec.stripWidthDp(fontScale) }.toSet()
            val heights = names.map { LookTileSpec.stripHeightDp(fontScale) }.toSet()
            assertEquals("width at fontScale $fontScale", 1, widths.size)
            assertEquals("height at fontScale $fontScale", 1, heights.size)
        }
        // Tile pertama tidak lebih kecil: lebar strip tetap 84dp di skala normal.
        assertEquals(84f, LookTileSpec.stripWidthDp(1f), 0f)
        // Teks besar melebarkan strip secukupnya, dibatasi 1,4x.
        assertEquals(84f * 1.4f, LookTileSpec.stripWidthDp(2f), 0.001f)
        assertEquals(84f, LookTileSpec.stripWidthDp(0.85f), 0f)
        // Label selalu slot dua baris; ring terpilih lebih tebal dari hairline.
        assertEquals(2, LookTileSpec.labelLines)
        assertTrue(LookTileSpec.selectedRingDp > LookTileSpec.hairlineDp)
        // Skala spacing 4/8/12/16: gap antar-tile 8dp, tinggi strip
        // 84 preview + 4 + label dua baris 32 + 4 = 124dp.
        assertEquals(8f, LookTileSpec.gapDp, 0f)
        assertEquals(124f, LookTileSpec.stripHeightDp(1f), 0f)
        // Touch target strip jauh di atas minimum 48dp.
        assertTrue(LookTileSpec.stripWidthDp(1f) >= 48f)
        assertTrue(LookTileSpec.stripHeightDp(1f) >= 48f)
    }
}
