package com.limaraya.raya.feature.memories

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class TimeCapsuleStoreTest {
    private val today = LocalDate.of(2026, 12, 23)
    private fun ref(id: Long, added: Long = 100L, volume: String = "external_primary") =
        CapsuleMediaRef("content://media/$volume/images/media/$id", volume, id, added)

    @Test fun futureDateRoundTripDueOnLocalDay() {
        val capsule = newTimeCapsule(" Future ", " Note ", today.plusDays(2), listOf(ref(1),ref(2)), today)!!
        assertEquals("Future", capsule.title)
        assertFalse(capsule.isDue(today.plusDays(1)))
        assertTrue(capsule.isDue(today.plusDays(2)))
        assertEquals(listOf(capsule), decodeTimeCapsules(encodeTimeCapsules(listOf(capsule))))
        assertNull(newTimeCapsule("Today", "", today, listOf(ref(1)), today))
        assertNull(newTimeCapsule("Past", "", today.minusDays(1), listOf(ref(1)), today))
    }

    @Test fun privateOrUncertainIdentityRejected() {
        assertNull(newTimeCapsule("Vault", "", today.plusDays(1),
            listOf(CapsuleMediaRef("file:///private/vault.jpg","",1,100)),today))
        assertNull(newTimeCapsule("Unknown", "", today.plusDays(1),listOf(ref(1,0)),today))
        assertNull(newTimeCapsule("Unknown volume", "", today.plusDays(1),listOf(ref(1,100,"")),today))
        assertNull(newTimeCapsule("Duplicate", "", today.plusDays(1),listOf(ref(1),ref(1)),today))
        assertNull(newTimeCapsule("Too many", "", today.plusDays(1),List(MAX_CAPSULE_REFS+1){ref(it.toLong())},today))
        assertNull(newTimeCapsule("x".repeat(MAX_CAPSULE_TITLE+1), "",today.plusDays(1),listOf(ref(1)),today))
    }

    @Test fun revalidationPreservesSelectionOrderAndRejectsReusedIds() {
        val desired = listOf(ref(3),ref(2),ref(1),ref(5))
        val current = listOf(ref(1),ref(2,200),ref(3),ref(5,100,"external_sd"))
        assertEquals(listOf(ref(3),ref(1)),
            resolveCapsuleMedia(desired,current,{it.key},{it}))
    }

    @Test fun invalidStorageIsNotEmptyStorage() {
        assertEquals(emptyList<TimeCapsule>(),decodeTimeCapsules(null))
        assertNull(decodeTimeCapsules("{broken"))
        assertNull(decodeTimeCapsules("""{"version":2,"capsules":[]}"""))
        assertNull(decodeTimeCapsules("""{"version":1,"capsules":[{}]}"""))
    }
}
