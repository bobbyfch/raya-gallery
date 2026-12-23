package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test

class ManualPhotoStacksTest {
    private fun id(n: Int, volume: String = "external_primary", added: Long = 10) =
        StackPhotoIdentity("content://media/external/images/media/$n", volume, added)
    private fun pick(n: Int, bucket: Long = 1) = StackPhotoSelection(id(n), bucket)
    private fun state(vararg n: Int): ManualPhotoStackState =
        createManualPhotoStack(ManualPhotoStackState(), "manual", n.map { pick(it) })!!
    private fun project(
        photos: List<StackPhotoSelection>,
        state: ManualPhotoStackState,
        vararg auto: IntRange,
    ) = projectPhotoStacks(photos, state, auto.toList(), { it.identity.key }, { it.identity }, { it.bucket })

    @Test fun groupsRequireSameBucketAndKnownDistinctIdentity() {
        assertNull(createManualPhotoStack(ManualPhotoStackState(), "x", listOf(pick(1), pick(2, 2))))
        assertNull(createManualPhotoStack(ManualPhotoStackState(), "x", listOf(pick(1), pick(1))))
        assertNull(createManualPhotoStack(ManualPhotoStackState(), "x",
            listOf(pick(1), StackPhotoSelection(id(2, volume = ""), 1))))
        assertNull(createManualPhotoStack(state(1, 2), "x", listOf(pick(2), pick(3))))
    }

    @Test fun manualPriorityOnlyCollapsesExactVisibleMembers() {
        val photos = (1..6).map { pick(it) }
        val grouped = project(photos, state(1, 3), 0..1, 2..3, 4..5)
        assertEquals(listOf("manual", null), grouped.map { it.manualId })
        assertEquals(listOf(id(1), id(3)), grouped[0].members.map { it.identity })
        assertEquals(listOf(id(5), id(6)), grouped[1].members.map { it.identity })
        assertTrue(project(photos.filterNot { it.identity == id(3) }, state(1, 3), 0..1).isEmpty())
        assertTrue(project(listOf(pick(1), pick(3, 2)), state(1, 3)).isEmpty())
    }

    @Test fun reusedUriOrChangedVolumeCannotRejoinOldStack() {
        assertTrue(project(listOf(pick(1), StackPhotoSelection(id(2, added = 11), 1)), state(1, 2)).isEmpty())
        assertTrue(project(listOf(pick(1), StackPhotoSelection(id(2, volume = "sdcard"), 1)), state(1, 2)).isEmpty())
        assertTrue(project(listOf(pick(1), pick(1), pick(2)), state(1, 2)).isEmpty())
        assertTrue(project(listOf(pick(1), StackPhotoSelection(id(1, added = 11), 1), pick(2)), state(1, 2)).isEmpty())
    }

    @Test fun coverIsExistingMemberAndUnstackSuppressesAutomaticRegrouping() {
        val initial = state(1, 2)
        assertNull(changeManualPhotoStackCover(initial, "manual", id(3)))
        val covered = changeManualPhotoStackCover(initial, "manual", id(2))!!
        assertEquals(id(2).key, project(listOf(pick(1), pick(2)), covered).single().coverKey)
        val unstacked = unstackPhotos(covered, "manual", listOf(id(1), id(2)))!!
        assertTrue(unstacked.stacks.isEmpty())
        assertTrue(project(listOf(pick(1), pick(2)), unstacked, 0..1).isEmpty())
        val reused = listOf(StackPhotoSelection(id(1, added = 11), 1), StackPhotoSelection(id(2, added = 11), 1))
        assertEquals(1, project(reused, unstacked, 0..1).size)
        assertNotNull(createManualPhotoStack(unstacked, "new", listOf(pick(1), pick(2))))
    }

    @Test fun automaticRangesCannotCollideEvenIfProviderReturnsOverlap() {
        val photos = (1..4).map { pick(it) }
        val groups = project(photos, ManualPhotoStackState(), 0..2, 1..3)
        assertEquals(1, groups.size)
        assertEquals(3, groups.single().members.size)
    }
}
