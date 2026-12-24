package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickDestinationTest {
    @Test fun publicActionsOnly() {
        QuickDestination.entries.forEach { assertEquals(it, quickDestination(QUICK_TAB_ACTION, it.wireId)) }
        for (invalid in listOf(null, "vault", "trash", "archive", "albums/private", "EDIT", "content://photo/1", ""))
            assertNull(quickDestination(QUICK_TAB_ACTION, invalid))
        assertNull(quickDestination("android.intent.action.VIEW", "editor"))
        assertEquals(RayaTab.Tools, QuickDestination.Tools.tab)
        assertNull(QuickDestination.Editor.tab)
    }
    @Test fun orderingIsBoundedAndUnknownIdsAreRejected() {
        val chosen = normalizeQuickWidgetActions(listOf("vault", "collage", "moments", "collage", "editor", "search", "albums"))
        assertEquals(listOf(QuickDestination.Collage, QuickDestination.Moments, QuickDestination.Editor, QuickDestination.Search), chosen)
        assertEquals(listOf(chosen[1], chosen[0], chosen[2], chosen[3]), moveQuickWidgetAction(chosen, 0, 1))
        assertEquals(chosen, moveQuickWidgetAction(chosen, 0, -1))
        assertEquals(emptyList<QuickDestination>(), normalizeQuickWidgetActions(listOf("vault")))
    }
    @Test fun responsiveCapacitiesAreDeterministic() {
        assertEquals(QuickWidgetLayout.Compact, quickWidgetLayout(110f, 64f))
        assertEquals(QuickWidgetLayout.Wide, quickWidgetLayout(244f, 64f))
        assertEquals(QuickWidgetLayout.Grid, quickWidgetLayout(110f, 112f))
        assertEquals(QuickWidgetLayout.Compact, quickWidgetLayout(-10f, Float.NaN))
        assertEquals(2, QuickWidgetLayout.Compact.capacity)
        assertEquals(4, QuickWidgetLayout.Grid.capacity)
    }
}
