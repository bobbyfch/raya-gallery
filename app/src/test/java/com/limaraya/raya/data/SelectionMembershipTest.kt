package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionMembershipTest {
    @Test fun emptyNoneMixedAndAllAreDistinct() {
        val favorites = setOf("a", "outside")
        assertEquals(SelectionMembership.Empty, selectionMembership(emptySet(), favorites))
        assertEquals(SelectionMembership.None, selectionMembership(setOf("b"), favorites))
        assertEquals(SelectionMembership.Some, selectionMembership(setOf("a", "b"), favorites))
        assertEquals(SelectionMembership.All, selectionMembership(setOf("a"), favorites))
    }

    @Test fun mixedRemoveActionStaysInOverflowWithoutDisplacingPrimaryFavorite() {
        val (primary, more) = selectionActionLayout(listOf(
            SelectionActionId.Favorit, SelectionActionId.LepasFavorit,
            SelectionActionId.Hapus, SelectionActionId.Bagikan,
        ), 2)
        assertTrue(SelectionActionId.Favorit in primary)
        assertTrue(SelectionActionId.Hapus in primary)
        assertTrue(SelectionActionId.LepasFavorit in more)
    }
}
