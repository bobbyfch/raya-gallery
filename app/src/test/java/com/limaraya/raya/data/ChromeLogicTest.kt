package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromeLogicTest {

    @Test fun transferActionAlwaysStaysInOverflow() {
        assertEquals(
            listOf(SelectionActionId.Bagikan) to listOf(SelectionActionId.PindahSalin),
            selectionActionLayout(listOf(SelectionActionId.Bagikan, SelectionActionId.PindahSalin), 4),
        )
    }

    @Test
    fun `menu utama tepat empat dengan urutan resmi`() {
        assertEquals(
            listOf("timeline", "albums", "collections", "tools"),
            DEFAULT_TAB_ORDER.map { it.storageId },
        )
    }

    @Test
    fun `arah transisi tab mengikuti urutan`() {
        assertEquals(1, tabTransitionDirection(RayaTab.Timeline, RayaTab.Tools))
        assertEquals(-1, tabTransitionDirection(RayaTab.Collections, RayaTab.Album))
        assertEquals(0, tabTransitionDirection(RayaTab.Album, RayaTab.Album))
    }

    @Test
    fun `tools contains only create and library actions in display order`() {
        assertEquals(
            listOf(
                ToolGroup.Create to listOf(ToolEntry.Collage, ToolEntry.Compress),
                ToolGroup.Library to listOf(ToolEntry.Cleanup, ToolEntry.PrivacyScan),
            ),
            toolsGrouped(),
        )
    }

    @Test
    fun `paste tone becomes available only with a copied tone`() {
        assertFalse(toolsGrouped().flatMap { it.second }.contains(ToolEntry.PasteTone))
        assertEquals(
            ToolGroup.Create to listOf(ToolEntry.Collage, ToolEntry.Compress, ToolEntry.PasteTone),
            toolsGrouped(hasCopiedTone = true).first(),
        )
        assertEquals(toolsGrouped().last(), toolsGrouped(hasCopiedTone = true).last())
    }

    @Test
    fun `album management leaves memories separately reachable`() {
        assertEquals(
            listOf(AlbumCollection.Archive, AlbumCollection.Vault),
            MANAGED_COLLECTIONS,
        )
        assertFalse(AlbumCollection.Trash in MANAGED_COLLECTIONS)
    }

    @Test
    fun `tab order ignores obsolete and duplicate ids and appends missing tabs`() {
        assertEquals(DEFAULT_TAB_ORDER, decodeTabOrder(null))
        assertEquals(
            listOf(RayaTab.Tools, RayaTab.Album, RayaTab.Timeline, RayaTab.Collections),
            decodeTabOrder("Tools,Cari,Album,Tools,unknown"),
        )
    }

    @Test
    fun `moving a tab updates real order and preserves every destination`() {
        val reordered = moveTab(DEFAULT_TAB_ORDER, RayaTab.Tools, 0)
        assertEquals(listOf(RayaTab.Tools, RayaTab.Timeline, RayaTab.Album, RayaTab.Collections), reordered)
        assertEquals(-1, tabTransitionDirection(RayaTab.Timeline, RayaTab.Tools, reordered))
        assertEquals(reordered, moveTab(reordered, RayaTab.Tools, -1))
    }

    @Test
    fun `compare remains in overflow even with free primary space`() {
        assertEquals(
            listOf(SelectionActionId.Bagikan) to listOf(SelectionActionId.Bandingkan),
            selectionActionLayout(listOf(SelectionActionId.Bagikan, SelectionActionId.Bandingkan)),
        )
    }

    @Test
    fun `bar hanya morph bila permukaan aktif punya seleksi`() {
        assertEquals(BottomBarMode.Seleksi, bottomBarMode(1, true))
        assertEquals(BottomBarMode.Navigasi, bottomBarMode(0, true))
        // Seleksi sisa tab lain tidak menimpa navigasi.
        assertEquals(BottomBarMode.Navigasi, bottomBarMode(3, false))
    }

    @Test
    fun `aksi seleksi primer maksimal empat sisanya overflow`() {
        val all = listOf(
            SelectionActionId.Bagikan, SelectionActionId.Favorit,
            SelectionActionId.Arsip, SelectionActionId.Hapus,
            SelectionActionId.PilihSemua, SelectionActionId.Slideshow,
            SelectionActionId.Kolase,
        )
        val (primary, overflow) = selectionActionLayout(all)
        assertEquals(4, primary.size)
        assertEquals(
            listOf(
                SelectionActionId.PilihSemua,
                SelectionActionId.Slideshow,
                SelectionActionId.Kolase,
            ),
            overflow,
        )
        val (p2, o2) = selectionActionLayout(all.take(2))
        assertEquals(2, p2.size)
        assertTrue(o2.isEmpty())
        // Id ganda dari permukaan seleksi tidak boleh menggandakan menu
        // overflow (crash More diklik, laporan Bobby 19 Des 2026).
        val dup = listOf(
            SelectionActionId.Bagikan, SelectionActionId.Bagikan,
            SelectionActionId.Hapus, SelectionActionId.Hapus,
        )
        val (p3, o3) = selectionActionLayout(dup, maxPrimary = 1)
        assertEquals(listOf(SelectionActionId.Bagikan), p3)
        assertEquals(listOf(SelectionActionId.Hapus), o3)
    }

    @Test
    fun `target kembali viewer terlihat langsung morph`() {
        assertEquals(
            ViewerReturnPlan.MorphToVisible,
            viewerReturnPlan("b", listOf("a", "b", "c"), setOf("b", "c")),
        )
    }

    @Test
    fun `target kembali di luar layar scroll dulu`() {
        assertEquals(
            ViewerReturnPlan.ScrollThenMorph(2),
            viewerReturnPlan("c", listOf("a", "b", "c"), setOf("a")),
        )
    }

    @Test
    fun `target kembali tidak ada di grid fade saja`() {
        assertEquals(
            ViewerReturnPlan.FadeOnly,
            viewerReturnPlan("x", listOf("a", "b"), setOf("a", "b")),
        )
        assertEquals(
            ViewerReturnPlan.FadeOnly,
            viewerReturnPlan(null, listOf("a"), setOf("a")),
        )
    }

    @Test
    fun `shared element viewer hanya halaman settle tidak zoom bukan video`() {
        assertTrue(viewerSharedElementEnabled(true, isVideo = false, zoomed = false))
        assertFalse(viewerSharedElementEnabled(false, isVideo = false, zoomed = false))
        assertFalse(viewerSharedElementEnabled(true, isVideo = true, zoomed = false))
        assertFalse(viewerSharedElementEnabled(true, isVideo = false, zoomed = true))
        assertTrue(videoPosterSharedElementEnabled(true))
        assertFalse(videoPosterSharedElementEnabled(false))
    }
}
