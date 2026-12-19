package com.limaraya.raya.data

import java.util.Locale

internal enum class FolderOrganizationLayout { Flatten, KeepSubfolders }
internal enum class FolderOrganizationIssue { NameConflict, AlreadyThere, TargetWithinSource, OutsideVolume, Unsupported }

internal data class OrganizerMediaKey(val volume: String, val key: String)
internal data class OrganizerMedia(
    val key: OrganizerMediaKey,
    val folder: String,
    val name: String,
    val trashed: Boolean = false,
)
internal data class OrganizerDestination(
    val source: OrganizerMediaKey,
    val displayName: String,
    val destination: SelectionFolder,
    val issue: FolderOrganizationIssue? = null,
)

internal data class FolderOrganizationPlan(val entries: List<OrganizerDestination>) {
    val ready: List<OrganizerDestination> get() = entries.filter { it.issue == null }
    val issueCounts: Map<FolderOrganizationIssue, Int> get() = entries.mapNotNull { it.issue }.groupingBy { it }.eachCount()
}

internal fun MediaItem.organizerKey() = OrganizerMediaKey(volumeName, key)
internal fun MediaItem.organizerMedia() = OrganizerMedia(organizerKey(), relativePath, name, trashed)

private data class OccupiedName(val volume: String, val folder: String, val name: String)
private fun namedPath(volume: String, path: String, name: String) =
    OccupiedName(volume, path.lowercase(Locale.ROOT), name.lowercase(Locale.ROOT))

internal fun planFolderOrganization(
    library: List<OrganizerMedia>,
    sourceFolders: Set<SelectionFolder>,
    selectedMedia: Set<OrganizerMediaKey>,
    target: SelectionFolder,
    layout: FolderOrganizationLayout,
    mode: SelectionTransferMode,
): FolderOrganizationPlan {
    val targetPath = selectionFolderPath(target.path) ?: return FolderOrganizationPlan(emptyList())
    val anchors = sourceFolders.mapNotNull { folder ->
        selectionFolderPath(folder.path)?.let { folder.volume to it }
    }.toHashSet()
    val occupied = HashSet<OccupiedName>(library.size)
    val cleanLibrary = library.filterNot { it.trashed }.distinctBy { it.key }
    for (entry in cleanLibrary) {
        val folder = selectionFolderPath(entry.folder) ?: continue
        occupied.add(namedPath(entry.key.volume, folder, entry.name))
    }
    val entries = ArrayList<OrganizerDestination>()
    for (entry in cleanLibrary) {
        val volume = entry.key.volume
        val folder = selectionFolderPath(entry.folder)
        // Walking path components is O(depth); don't scan the list of selected folders per media file.
        val outermostAnchor = folder?.let { path ->
            var end = path.indexOf('/')
            var found: String? = null
            while (end >= 0) {
                val parent = path.substring(0, end + 1)
                if ((volume to parent) in anchors) { found = parent; break }
                end = path.indexOf('/', end + 1)
            }
            found
        }
        if (outermostAnchor == null && entry.key !in selectedMedia) continue
        val nameValid = entry.name.isNotBlank() && entry.name != "." && entry.name != ".." &&
            '/' !in entry.name && '\\' !in entry.name && entry.name.none { it.isISOControl() }
        val route = if (layout == FolderOrganizationLayout.KeepSubfolders && folder != null) {
            val root = outermostAnchor ?: folder
            targetPath + root.trimEnd('/').substringAfterLast('/') + "/" + folder.removePrefix(root)
        } else {
            targetPath
        }
        val destination = target.copy(path = route)
        val issue = when {
            folder == null || !nameValid -> FolderOrganizationIssue.Unsupported
            volume == target.volume && outermostAnchor != null && targetPath.startsWith(outermostAnchor) ->
                FolderOrganizationIssue.TargetWithinSource
            else -> when (selectionTransferBlock(volume, folder, destination, mode)) {
                SelectionTransferStatus.SameFolder -> FolderOrganizationIssue.AlreadyThere
                SelectionTransferStatus.CrossVolumeMove -> FolderOrganizationIssue.OutsideVolume
                null -> if (occupied.add(namedPath(target.volume, route, entry.name))) null
                    else FolderOrganizationIssue.NameConflict
                else -> FolderOrganizationIssue.Unsupported
            }
        }
        entries += OrganizerDestination(entry.key, entry.name, destination, issue)
    }
    return FolderOrganizationPlan(entries)
}
