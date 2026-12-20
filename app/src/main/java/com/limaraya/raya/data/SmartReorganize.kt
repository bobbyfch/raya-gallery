package com.limaraya.raya.data

import java.util.Locale

internal data class OrganizeInput(
    val key: String,
    val albumId: String,
    val albumName: String,
    val screenshot: Boolean,
    val video: Boolean,
    val captureDay: String? = null,
)

internal enum class OrganizeReason { SameAlbumName, SameCaptureDay, Screenshots, Videos }

internal data class OrganizeSource(val name: String, val coverKey: String)

internal data class OrganizeSuggestion(
    val id: String,
    val albumName: String?,
    val reason: OrganizeReason,
    val albumCount: Int,
    val keys: List<String>,
    val sources: List<OrganizeSource>,
)

internal fun suggestOrganization(items: List<OrganizeInput>): List<OrganizeSuggestion> {
    data class Group(val label: String?, val reason: OrganizeReason) {
        val keys = LinkedHashSet<String>()
        val albums = HashSet<String>()
        val sourceCovers = ArrayList<OrganizeSource>(2)
        fun add(item: OrganizeInput) {
            if (!keys.add(item.key)) return
            if (albums.add(item.albumId) && sourceCovers.size < 2) {
                sourceCovers += OrganizeSource(item.albumName, item.key)
            }
        }
    }
    val groups = HashMap<String, Group>()
    for (item in items) {
        if (item.key.isBlank() || item.albumId.isBlank()) continue
        val label = item.albumName.trim().take(64)
        if (label.isNotBlank()) {
            val key = "album:${label.lowercase(Locale.ROOT)}"
            groups.getOrPut(key) { Group(label, OrganizeReason.SameAlbumName) }.add(item)
        }
        item.captureDay?.takeUnless { item.screenshot || item.video }?.let { day ->
            groups.getOrPut("date:$day") { Group(day, OrganizeReason.SameCaptureDay) }.add(item)
        }
        if (item.screenshot && !item.video) {
            groups.getOrPut("screenshots") { Group(null, OrganizeReason.Screenshots) }.add(item)
        }
        if (item.video) {
            groups.getOrPut("videos") { Group(null, OrganizeReason.Videos) }.add(item)
        }
    }
    return groups.entries.asSequence()
        .filter { (_, group) -> group.albums.size >= 2 && group.keys.size >= (if (group.reason == OrganizeReason.SameCaptureDay) 6 else 2) }
        .sortedWith(compareBy({ it.value.reason.ordinal }, { -it.value.keys.size }, { it.key }))
        .take(12)
        .map { (id, group) -> OrganizeSuggestion(id, group.label, group.reason, group.albums.size, group.keys.toList(), group.sourceCovers.toList()) }
        .toList()
}
