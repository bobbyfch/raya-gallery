package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromeLogicTest {

    @Test
    fun `menu utama tepat empat dengan urutan resmi`() {
        assertEquals(
            listOf("Timeline", "Album", "Tools", "Search"),
            RayaTab.entries.map { it.label },
        )
    }

    @Test
    fun `arah transisi tab mengikuti urutan`() {
        assertEquals(1, tabTransitionDirection(RayaTab.Timeline, RayaTab.Tools))
        assertEquals(-1, tabTransitionDirection(RayaTab.Cari, RayaTab.Album))
        assertEquals(0, tabTransitionDirection(RayaTab.Album, RayaTab.Album))
    }

    @Test
    fun `semua fitur non-album lama terjangkau dari Tools`() {
        val legacy = TOOL_CATALOG.map { it.legacyRoute }.toSet()
        val wajib = setOf(
            "Trash", "Vault", "Memories", "Cleanup", "ArchiveDialog",
            "PrivacyDialog", "Collage", "Slideshow", "FavoritesFilter",
            "Settings",
        )
        assertTrue("rute lama hilang: ${wajib - legacy}", legacy.containsAll(wajib))
        // Tidak ada id ganda.
        assertEquals(TOOL_CATALOG.size, TOOL_CATALOG.map { it.id }.toSet().size)
    }

    @Test
    fun `tools berkelompok lengkap dan berurutan`() {
        val grouped = toolsGrouped()
        assertEquals(ToolGroup.entries, grouped.map { it.first })
        assertEquals(
            TOOL_CATALOG.size,
            grouped.sumOf { it.second.size },
        )
        grouped.forEach { (group, entries) ->
            assertTrue(entries.isNotEmpty())
            assertTrue(entries.all { it.group == group })
        }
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
