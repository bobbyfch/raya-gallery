package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromeLogicTest {

    @Test fun scrubUsesCurrentOrderAndLayoutDirectionWithoutReordering() {
        val order = listOf(RayaTab.Album, RayaTab.Tools, RayaTab.Timeline, RayaTab.Collections)
        assertEquals(RayaTab.Album, tabAtBarPosition(order, -10f, 360, false))
        assertEquals(RayaTab.Tools, tabAtBarPosition(order, 90f, 360, false))
        assertEquals(RayaTab.Collections, tabAtBarPosition(order, 396f, 360, false))
        assertEquals(RayaTab.Timeline, tabAtBarPosition(order, 90f, 360, true))
        assertEquals(null, tabAtBarPosition(order, 90f, 0, false))
    }

    @Test fun transferActionAlwaysStaysInOverflow() {
        assertEquals(
            listOf(SelectionActionId.Bagikan) to listOf(SelectionActionId.PindahSalin),
            selectionActionLayout(listOf(SelectionActionId.Bagikan, SelectionActionId.PindahSalin), 4),
        )
    }

    @Test
    fun `menu utama tepat lima dengan urutan resmi`() {
        assertEquals(
            listOf("timeline", "search", "albums", "collections", "tools"),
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
    fun `tools groups actions by purpose in display order`() {
        assertEquals(
            listOf(
                ToolGroup.Optimize to listOf(ToolEntry.Cleanup, ToolEntry.OrganizeFolders),
                ToolGroup.Create to listOf(ToolEntry.Collage, ToolEntry.LongScreenshot, ToolEntry.Wallpaper, ToolEntry.Story, ToolEntry.Memories),
                ToolGroup.Check to listOf(ToolEntry.PrivacyScan, ToolEntry.Redact, ToolEntry.Vault),
                ToolGroup.Transform to listOf(ToolEntry.Compress, ToolEntry.BatchRename, ToolEntry.ExtractAudio),
            ),
            toolsGrouped(),
        )
    }

    @Test
    fun `paste tone becomes available only with a copied tone`() {
        assertFalse(toolsGrouped().flatMap { it.second }.contains(ToolEntry.PasteTone))
        assertEquals(
            ToolGroup.Create to listOf(ToolEntry.Collage, ToolEntry.PasteTone, ToolEntry.LongScreenshot, ToolEntry.Wallpaper, ToolEntry.Story, ToolEntry.Memories),
            toolsGrouped(hasCopiedTone = true).first { it.first == ToolGroup.Create },
        )
        assertEquals(toolsGrouped().last(), toolsGrouped(hasCopiedTone = true).last())
    }

    @Test fun selectionReservesCountWidthAtCommonPhoneSizes() {
        assertEquals(3, selectionActionSlots(292f, 1f))
        assertEquals(4, selectionActionSlots(362f, 1f))
        assertEquals(3, selectionActionSlots(362f, 1.4f))
    }

    @Test fun selectionLabelsAdaptToWindowAndTextScale() {
        assertFalse(showSelectionActionLabels(304f, 1f))
        assertTrue(showSelectionActionLabels(374f, 1f))
        assertFalse(showSelectionActionLabels(374f, 1.4f))
        assertTrue(showSelectionActionLabels(756f, 1f))
        assertFalse(showSelectionActionLabels(1160f, 2f))
    }

    @Test
    fun `tab order ignores obsolete and duplicate ids and appends missing tabs`() {
        assertEquals(DEFAULT_TAB_ORDER, decodeTabOrder(null))
        assertEquals(
            listOf(RayaTab.Search, RayaTab.Tools, RayaTab.Album, RayaTab.Timeline, RayaTab.Collections),
            decodeTabOrder("Tools,Cari,Album,Tools,unknown"),
        )
        // Urutan empat tab lama: Cari disisipkan sesudah Momen,
        // bukan ditempel di ujung.
        assertEquals(
            DEFAULT_TAB_ORDER,
            decodeTabOrder("timeline,albums,collections,tools"),
        )
        assertEquals(
            listOf(RayaTab.Tools, RayaTab.Timeline, RayaTab.Search, RayaTab.Album, RayaTab.Collections),
            decodeTabOrder("tools,timeline,albums,collections"),
        )
    }

    @Test
    fun `moving a tab updates real order and preserves every destination`() {
        val reordered = moveTab(DEFAULT_TAB_ORDER, RayaTab.Tools, 0)
        assertEquals(listOf(RayaTab.Tools, RayaTab.Timeline, RayaTab.Search, RayaTab.Album, RayaTab.Collections), reordered)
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
        assertEquals(listOf(SelectionActionId.Hapus), p3)
        assertEquals(listOf(SelectionActionId.Bagikan), o3)
    }

    @Test fun selectionKeepsDeleteAndFavoritesVisibleBeforeArchive() {
        val all = listOf(
            SelectionActionId.Bagikan, SelectionActionId.Favorit, SelectionActionId.Arsip,
            SelectionActionId.Hapus, SelectionActionId.PilihSemua, SelectionActionId.Tags,
        )
        for (width in listOf(320f, 360f, 390f, 840f)) {
            val actionSlots = selectionActionSlots(width - 16f, 1f) - 1
            val (primary, overflow) = selectionActionLayout(all, actionSlots)
            assertTrue(SelectionActionId.Hapus in primary)
            assertTrue(SelectionActionId.Favorit in primary)
            assertEquals(all.toSet(), (primary + overflow).toSet())
            assertEquals(all.size, primary.size + overflow.size)
            assertTrue(SelectionActionId.Arsip in overflow)
        }
        val (small, more) = selectionActionLayout(all, 1)
        assertEquals(listOf(SelectionActionId.Hapus), small)
        assertEquals(all.size - 1, more.size)
    }

    @Test fun permanentDeleteDoesNotDisplaceRestore() {
        val (primary, more) = selectionActionLayout(
            listOf(SelectionActionId.Pulihkan, SelectionActionId.HapusPermanen, SelectionActionId.PilihSemua),
            1,
        )
        assertEquals(listOf(SelectionActionId.Pulihkan), primary)
        assertTrue(SelectionActionId.HapusPermanen in more)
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
