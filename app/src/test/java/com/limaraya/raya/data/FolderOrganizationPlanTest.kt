package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderOrganizationPlanTest {
    private val source = SelectionFolder("external_primary", "DCIM/Camera/", "Camera")
    private val destination = SelectionFolder("external_primary", "Pictures/Reviewed/", "Reviewed")
    private fun photo(id: String, path: String, name: String = "$id.jpg", volume: String = source.volume, trashed: Boolean = false) =
        OrganizerMedia(OrganizerMediaKey(volume, id), path, name, trashed)

    @Test fun foldersAndSingleSelectionsAreDeduplicatedAndChildrenStayGrouped() {
        val camera = photo("one", "DCIM/Camera/")
        val child = photo("two", "DCIM/Camera/Trips/2026/")
        val single = photo("three", "Download/Todo/")
        val trash = photo("four", "DCIM/Camera/", trashed = true)
        val neighbor = photo("five", "DCIM/CameraBackup/")
        val plan = planFolderOrganization(
            listOf(camera, child, single, child, trash, neighbor),
            setOf(source, source.copy(path = "DCIM/Camera/Trips/")), setOf(child.key, single.key),
            destination, FolderOrganizationLayout.KeepSubfolders, SelectionTransferMode.Copy,
        )
        assertEquals(listOf(
            "Pictures/Reviewed/Camera/", "Pictures/Reviewed/Camera/Trips/2026/", "Pictures/Reviewed/Todo/",
        ), plan.ready.map { it.destination.path })
    }

    @Test fun flattenPreviewsCaseInsensitiveFilenameCollisionsWithoutReplacingAnything() {
        val first = photo("one", source.path, "BEACH.JPG")
        val second = photo("two", source.path, "Beach.jpg")
        val existing = photo("existing", destination.path, "office.JPG")
        val office = photo("office", source.path, "Office.jpg")
        val plan = planFolderOrganization(
            listOf(first, second, existing, office), setOf(source), emptySet(), destination,
            FolderOrganizationLayout.Flatten, SelectionTransferMode.Copy,
        )
        assertEquals(listOf(first.key), plan.ready.map { it.source })
        assertEquals(mapOf(FolderOrganizationIssue.NameConflict to 2), plan.issueCounts)
    }

    @Test fun targetSubtreeIsNeverProcessedRecursively() {
        val child = photo("one", "DCIM/Camera/Trips/")
        val target = source.copy(path = "DCIM/Camera/New/")
        val plan = planFolderOrganization(
            listOf(child), setOf(source), emptySet(), target, FolderOrganizationLayout.KeepSubfolders,
            SelectionTransferMode.Copy,
        )
        assertTrue(plan.ready.isEmpty())
        assertEquals(FolderOrganizationIssue.TargetWithinSource, plan.entries.single().issue)
    }

    @Test fun differentVolumeCanCopyButCannotMoveEvenWhenPathLooksTheSame() {
        val first = photo("one", source.path, volume = "card-1")
        val copied = planFolderOrganization(listOf(first), emptySet(), setOf(first.key), source,
            FolderOrganizationLayout.Flatten, SelectionTransferMode.Copy)
        val moved = planFolderOrganization(listOf(first), emptySet(), setOf(first.key), source,
            FolderOrganizationLayout.Flatten, SelectionTransferMode.Move)
        assertEquals(1, copied.ready.size)
        assertEquals(FolderOrganizationIssue.OutsideVolume, moved.entries.single().issue)
    }

    @Test fun tenThousandEntriesDoNotReplicateSelectionsOrLeaveTheTarget() {
        val photos = (0 until 10_000).map { photo("p$it", "DCIM/Camera/Sub${it % 100}/") }
        val plan = planFolderOrganization(photos + photos.take(10), setOf(source), emptySet(), destination,
            FolderOrganizationLayout.KeepSubfolders, SelectionTransferMode.Move)
        assertEquals(10_000, plan.ready.size)
        assertTrue(plan.ready.all { it.destination.path.startsWith(destination.path) })
    }
}
