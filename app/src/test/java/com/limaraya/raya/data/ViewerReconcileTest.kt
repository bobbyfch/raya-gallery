package com.limaraya.raya.data

import org.junit.Assert.assertSame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerReconcileTest {
    @Test fun externalGrantCannotPersistOldViewerWindow() {
        val local = (0L..999L).toList()
        assertEquals((250L..750L).map(Long::toString), localViewerRestoreWindow(local, "500", Long::toString, { it }))
        assertEquals(emptyList<String>(), localViewerRestoreWindow(listOf(-1L), "-1", Long::toString, { it }))
        assertEquals(emptyList<String>(), localViewerRestoreWindow(local, "missing", Long::toString, { it }))
    }


    private data class Fake(val id: Long, val name: String = "$id.jpg", val trashed: Boolean = false) {
        val key get() = "content://media/external/images/media/$id"
    }

    private fun reconcile(
        snapshot: List<Fake>,
        live: List<Fake>,
        trashed: List<Fake>,
        fromTrash: Boolean,
    ) = reconcileViewerSnapshot(snapshot, live, trashed, fromTrash, Fake::key, Fake::id)

    @Test
    fun `trashed from another screen leaves the viewer snapshot`() {
        val snapshot = listOf(Fake(1), Fake(2), Fake(3))
        val result = reconcile(
            snapshot,
            live = listOf(Fake(1), Fake(3)),
            trashed = listOf(Fake(2, trashed = true)),
            fromTrash = false,
        )
        assertEquals(listOf(1L, 3L), result.map { it.id })
    }

    @Test
    fun `viewer opened from trash keeps trashed items`() {
        val snapshot = listOf(Fake(2, trashed = true), Fake(4, trashed = true))
        val result = reconcile(snapshot, emptyList(), snapshot, fromTrash = true)
        assertEquals(listOf(2L, 4L), result.map { it.id })
    }

    @Test
    fun `gone items drop and live versions win`() {
        val snapshot = listOf(Fake(1), Fake(9))
        val result = reconcile(
            snapshot,
            live = listOf(Fake(1, name = "renamed.jpg")),
            trashed = emptyList(),
            fromTrash = false,
        )
        assertEquals(1, result.size)
        assertEquals("renamed.jpg", result[0].name)
    }

    @Test
    fun `external snapshot is untouched`() {
        val snapshot = listOf(Fake(-1), Fake(-2))
        assertEquals(snapshot, reconcile(snapshot, emptyList(), emptyList(), fromTrash = false))
    }

    @Test
    fun `small snapshot follows live metadata with a 100k media library`() {
        val live = (1L..100_000L).map { Fake(it) }
        val external = Fake(-1)
        val snapshot = listOf(Fake(99_999, "old.jpg"), external, Fake(100_001), Fake(1))
        val result = reconcile(snapshot, live, listOf(Fake(100_001, trashed = true)), false)
        assertSame(live[99_998], result[0])
        assertSame(external, result[1])
        assertSame(live[0], result[2])
        assertSame(live, reconcile(live, live, emptyList(), false))
    }

    @Test
    fun `restore window centers on current key and caps size`() {
        val keys = (0 until 1000).map { "k$it" }
        val window = viewerRestoreWindow(keys, "k500", radius = 250)
        assertEquals(501, window.size)
        assertTrue("k500" in window)
        assertEquals(listOf("k0", "k1"), viewerRestoreWindow(listOf("k0", "k1"), null))
        // Wajib Serializable: disimpan rememberSaveable, subList crash
        // saat onSaveInstanceState.
        assertTrue(window is java.io.Serializable)
    }

    @Test
    fun `restore rebuilds from live and trash without duplicates`() {
        val keys = listOf(Fake(3).key, Fake(2).key, Fake(3).key, "content://media/gone")
        val result = restoreViewerItems(
            keys,
            live = listOf(Fake(1), Fake(3)),
            trashed = listOf(Fake(2, trashed = true)),
            keyOf = Fake::key,
        )
        assertEquals(listOf(3L, 2L), result.map { it.id })
    }
}
