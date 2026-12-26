package com.limaraya.raya.ui.components

import com.limaraya.raya.data.MotionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailHeroLogicTest {

    @Test fun collapseStartsAfterTitleApproachesBarAndSaturates() {
        val height = 1000f
        assertEquals(0f, heroCollapseFraction(0f, height), 0.001f)
        assertEquals(0f, heroCollapseFraction(600f, height), 0.001f)
        assertEquals(0.5f, heroCollapseFraction(680f, height), 0.001f)
        assertEquals(1f, heroCollapseFraction(760f, height), 0.001f)
        assertEquals(1f, heroCollapseFraction(100_000f, height), 0.001f)
        // Belum terukur: tidak kolaps, judul besar tetap satu-satunya.
        assertEquals(0f, heroCollapseFraction(500f, 0f), 0.001f)
    }

    @Test fun parallaxIsProportionalAndClampedToOverscan() {
        assertEquals(0f, heroParallaxTranslationPx(0f, 0.16f, 48f), 0.001f)
        assertEquals(16f, heroParallaxTranslationPx(100f, 0.16f, 48f), 0.001f)
        assertEquals(30f, heroParallaxTranslationPx(100f, 0.30f, 48f), 0.001f)
        // Scroll jauh tidak membuka celah di tepi potongan.
        assertEquals(48f, heroParallaxTranslationPx(100_000f, 0.30f, 48f), 0.001f)
        assertEquals(0f, heroParallaxTranslationPx(-50f, 0.16f, 48f), 0.001f)
    }

    @Test fun chosenCoverIsMainPieceOthersFromTop() {
        val items = listOf("a", "b", "c", "d", "e", "f", "g")
        assertEquals(
            listOf("d", "a", "b", "c", "e"),
            heroPieces(items, "d") { it },
        )
    }

    @Test fun withoutChosenCoverPiecesComeFromTop() {
        val items = listOf("a", "b", "c")
        assertEquals(listOf("a", "b", "c"), heroPieces(items, null) { it })
        assertEquals(listOf("a"), heroPieces(listOf("a"), null) { it })
        assertTrue(heroPieces(emptyList<String>(), null) { it }.isEmpty())
    }

    @Test fun piecesNeverDuplicateMain() {
        val items = listOf("a", "b", "a", "c", "d", "e")
        assertEquals(listOf("a", "b", "c", "d", "e"), heroPieces(items, "a") { it })
    }

    @Test fun decodeBucketBoundedByPieceSize() {
        // Potongan utama ±218dp di densitas 2.75: bucket 640, bukan penuh.
        assertEquals(640, heroPieceDecodePx(218f, 2.75f))
        assertEquals(192, heroPieceDecodePx(40f, 2f))
        assertEquals(1024, heroPieceDecodePx(900f, 3f))
    }

    @Test fun kenBurnsOnlyFullMotionIdleAndNotPowerSaving() {
        assertTrue(heroKenBurnsEnabled(MotionMode.Penuh, false, false, false))
        assertFalse(heroKenBurnsEnabled(MotionMode.Ringan, false, false, false))
        assertFalse(heroKenBurnsEnabled(MotionMode.Mati, false, false, false))
        assertFalse(heroKenBurnsEnabled(MotionMode.Penuh, true, false, false))
        assertFalse(heroKenBurnsEnabled(MotionMode.Penuh, false, true, false))
        assertFalse(heroKenBurnsEnabled(MotionMode.Penuh, false, false, true))
    }

    @Test fun accentPrefersSaturatedPixelsAndSoftens() {
        val blue = 0xFF2040C0.toInt()
        val gray = 0xFF808080.toInt()
        val pixels = IntArray(64) { if (it % 2 == 0) blue else gray }
        val accent = heroAccentArgb(pixels)
        val r = (accent shr 16) and 0xFF
        val g = (accent shr 8) and 0xFF
        val b = accent and 0xFF
        assertTrue("biru tetap dominan: $r,$g,$b", b > r && b > g)
        assertEquals(0xFF, (accent ushr 24) and 0xFF)
    }

    @Test fun accentRejectsEmptyAndTransparent() {
        assertEquals(0, heroAccentArgb(IntArray(0)))
        assertEquals(0, heroAccentArgb(IntArray(16) { 0x002040C0 }))
        assertEquals(0, heroAccentArgb(IntArray(16) { 0xFF050505.toInt() }))
    }

    @Test fun insetCardHeightAtPhoneWidth() {
        // 390dp layar, margin 16+16: kartu 358dp, tinggi 264,9dp.
        assertEquals(264.92f, heroCardHeightDp(358f), 0.01f)
        assertEquals(220f, heroCardHeightDp(200f), 0.01f)
        assertEquals(340f, heroCardHeightDp(900f), 0.01f)
    }

    @Test fun heroLeavesGridPeekInLandscapeAndShortWindows() {
        // 844x390 landscape: kartu 728dp tidak lagi 340dp (93% layar
        // dengan margin), melainkan 55% viewport = 214,5dp.
        assertEquals(214.5f, heroCardHeightDp(728f, 390f), 0.01f)
        // Jendela pendek 600dp: 330dp, bukan 340dp.
        assertEquals(330f, heroCardHeightDp(528f, 600f), 0.01f)
        // Tablet landscape 800dp dan potret tidak berubah.
        assertEquals(340f, heroCardHeightDp(783f, 800f), 0.01f)
        assertEquals(264.92f, heroCardHeightDp(358f, 844f), 0.01f)
        // Lantai judul/meta di jendela sangat pendek.
        assertEquals(190f, heroCardHeightDp(728f, 300f), 0.01f)
    }

    @Test fun wideShortBannerDropsSliverPieces() {
        assertEquals(3, heroShownPieceCount(5, 728f, 214.5f))
        assertEquals(5, heroShownPieceCount(5, 783f, 340f))
        assertEquals(2, heroShownPieceCount(2, 728f, 214.5f))
    }

    @Test fun stateCollapsedFlipsOncePerCrossing() {
        val state = DetailHeroState()
        state.onHeroHeight(1000)
        state.onScroll(100f)
        assertFalse(state.collapsed)
        state.onScroll(700f)
        assertTrue(state.collapsed)
        state.onScroll(100_000f)
        assertTrue(state.collapsed)
        state.onScroll(0f)
        assertFalse(state.collapsed)
    }
}
