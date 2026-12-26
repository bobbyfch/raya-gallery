package com.limaraya.raya.feature.collections

import org.junit.Assert.assertEquals
import org.junit.Test

class YouPersonalizationTest {
    @Test fun defaultAndRoundTripKeepAllShortcutsAndOrder() {
        val original = YouPersonalization()
        assertEquals(original, decodeYouPersonalization(null))
        val layout = original.moveShortcut(5, 0).copy(collectionsFirst = true, automaticFirst = true, density = YouDensity.Compact)
        assertEquals(listOf(YouSection.Collections, YouSection.Shortcuts), layout.sections)
        assertEquals(YouShortcut.Memories, layout.shortcuts.first())
        assertEquals(layout, decodeYouPersonalization(encodeYouPersonalization(layout)))
        assertEquals(layout, layout.moveShortcut(-1, 0))
    }

    @Test fun corruptOrOlderPreferencesNeverLoseEssentialDestinations() {
        val restored = decodeYouPersonalization("1|true|false|Unexpected|Trash,Trash,Unknown,Favorites")
        assertEquals(listOf(YouShortcut.Trash, YouShortcut.Favorites, YouShortcut.Vault,
            YouShortcut.Archive, YouShortcut.QuickReview, YouShortcut.Memories), restored.shortcuts)
        assertEquals(YouDensity.Balanced, restored.density)
    }

    @Test fun smallOrLargeTextCannotBeForcedIntoUnreadablyDenseGrid() {
        assertEquals(2, personalizedYouColumns(342f, 1f, YouDensity.Balanced))
        assertEquals(1, personalizedYouColumns(342f, 1f, YouDensity.Large))
        assertEquals(3, personalizedYouColumns(460f, 1f, YouDensity.Compact))
        assertEquals(2, personalizedYouColumns(460f, 1.3f, YouDensity.Compact))
        assertEquals(1, personalizedYouColumns(460f, 1.5f, YouDensity.Compact))
        assertEquals(1, personalizedYouColumns(245f, 1f, YouDensity.Compact))
        // Density stays one step from balanced on wide windows too.
        assertEquals(2, personalizedYouColumns(728f, 1f, YouDensity.Large))
        assertEquals(3, personalizedYouColumns(728f, 1f, YouDensity.Balanced))
        assertEquals(4, personalizedYouColumns(728f, 1f, YouDensity.Compact))
        assertEquals(3, personalizedYouColumns(1048f, 1f, YouDensity.Large))
        assertEquals(5, personalizedYouColumns(1048f, 1f, YouDensity.Compact))
    }
}
