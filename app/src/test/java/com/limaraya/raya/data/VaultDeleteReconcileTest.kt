package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultDeleteReconcileTest {
    @Test fun onlyProvenGoneOriginalsClearRemaining() {
        val outcome = reconcilePendingDelete(
            pendingIds = setOf("gone", "exists", "unverifiable"),
            existence = mapOf(
                "gone" to VaultOriginalExistence.Gone,
                "exists" to VaultOriginalExistence.Exists,
                "unverifiable" to VaultOriginalExistence.Unverifiable,
            ),
        )
        assertEquals(setOf("gone"), outcome.goneIds)
        // Journal fully cleared: every outcome here is final.
        assertTrue(outcome.retainedJournalIds.isEmpty())
    }

    @Test fun failedChecksStayJournaledForRetry() {
        val outcome = reconcilePendingDelete(
            pendingIds = setOf("gone", "failed"),
            existence = mapOf(
                "gone" to VaultOriginalExistence.Gone,
                "failed" to VaultOriginalExistence.CheckFailed,
            ),
        )
        assertEquals(setOf("gone"), outcome.goneIds)
        assertEquals(setOf("failed"), outcome.retainedJournalIds)
    }

    @Test fun idsNoLongerInVaultLeaveTheJournal() {
        // Absent from the existence map: the Vault item itself is gone,
        // so there is no label to fix and nothing to retry.
        val outcome = reconcilePendingDelete(
            pendingIds = setOf("removed", "exists"),
            existence = mapOf("exists" to VaultOriginalExistence.Exists),
        )
        assertTrue(outcome.goneIds.isEmpty())
        assertTrue(outcome.retainedJournalIds.isEmpty())
    }

    @Test fun emptyJournalReconcilesToNothing() {
        val outcome = reconcilePendingDelete(emptySet(), emptyMap())
        assertTrue(outcome.goneIds.isEmpty())
        assertTrue(outcome.retainedJournalIds.isEmpty())
    }
}
