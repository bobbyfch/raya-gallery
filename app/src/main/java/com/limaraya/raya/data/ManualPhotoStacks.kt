package com.limaraya.raya.data

/** A MediaStore URI alone is not a durable identity: IDs can be reused.
 * Date-added and volume are indispensable; unknown provider fields fail closed. */
internal data class StackPhotoIdentity(val key: String, val volume: String, val dateAddedSec: Long) {
    fun valid() = key.startsWith("content://media/") && key.length <= 512 &&
        volume.isNotBlank() && volume.length <= 128 && dateAddedSec > 0L
}

internal data class StackPhotoSelection(val identity: StackPhotoIdentity, val bucket: Long)
internal data class ManualPhotoStack(
    val id: String,
    val members: List<StackPhotoIdentity>,
    val cover: StackPhotoIdentity,
)
internal data class ManualPhotoStackState(
    val stacks: List<ManualPhotoStack> = emptyList(),
    val suppressed: Set<StackPhotoIdentity> = emptySet(),
) {
    fun valid(): Boolean {
        if (stacks.size > MAX_MANUAL_STACKS || suppressed.size > MAX_STACK_SUPPRESSIONS ||
            suppressed.any { !it.valid() } || stacks.map { it.id }.toSet().size != stacks.size) return false
        val occupied = HashSet<StackPhotoIdentity>()
        return stacks.all { stack ->
            stack.id.isNotBlank() && stack.id.length <= 128 &&
                stack.members.size in 2..MAX_STACK_MEMBERS && stack.cover in stack.members &&
                stack.members.all { it.valid() && occupied.add(it) }
        }
    }
}

internal const val MAX_MANUAL_STACKS = 128
internal const val MAX_STACK_MEMBERS = 48
internal const val MAX_STACK_SUPPRESSIONS = 2048

internal fun createManualPhotoStack(
    state: ManualPhotoStackState,
    id: String,
    selected: List<StackPhotoSelection>,
): ManualPhotoStackState? {
    if (!state.valid() || state.stacks.size >= MAX_MANUAL_STACKS ||
        selected.size !in 2..MAX_STACK_MEMBERS || selected.map { it.bucket }.distinct().size != 1) return null
    val members = selected.map { it.identity }
    if (members.any { !it.valid() } || members.distinct().size != members.size ||
        members.any { member -> state.stacks.any { member in it.members } }) return null
    val next = state.copy(stacks = state.stacks + ManualPhotoStack(id, members, members.first()))
    return next.takeIf { it.valid() }
}

internal fun changeManualPhotoStackCover(
    state: ManualPhotoStackState, id: String, cover: StackPhotoIdentity,
): ManualPhotoStackState? {
    val existing = state.stacks.firstOrNull { it.id == id } ?: return null
    if (cover !in existing.members) return null
    return state.copy(stacks = state.stacks.map { if (it.id == id) it.copy(cover = cover) else it })
        .takeIf { it.valid() }
}

/** Unstacking never deletes media. Suppression is durable and scoped to the
 * exact old MediaStore identity, so a reused ID will not inherit the decision. */
internal fun unstackPhotos(
    state: ManualPhotoStackState, manualId: String?, members: List<StackPhotoIdentity>,
): ManualPhotoStackState? {
    val set = members.toSet()
    if (!state.valid() || set.size < 2 || set.size != members.size || set.any { !it.valid() }) return null
    if (manualId != null) {
        val stack = state.stacks.firstOrNull { it.id == manualId } ?: return null
        if (stack.members.toSet() != set) return null
    } else if (state.stacks.any { stack -> stack.members.any { it in set } }) return null
    return state.copy(stacks = state.stacks.filterNot { it.id == manualId },
        suppressed = state.suppressed + set).takeIf { it.valid() }
}

internal data class ProjectedPhotoStack<T>(
    val manualId: String?,
    val members: List<T>,
    val coverKey: String?,
)

/** Manual membership wins, including groups that cannot collapse because one
 * member is hidden/archived, filtered, stale, or in a different date bucket.
 * Auto ranges with any conflict stay completely visible: never guess a split.
 * The caller runs this projection off the UI thread. */
internal fun <T> projectPhotoStacks(
    items: List<T>,
    state: ManualPhotoStackState,
    automaticRanges: List<IntRange>,
    keyOf: (T) -> String,
    identityOf: (T) -> StackPhotoIdentity?,
    bucketOf: (T) -> Long,
): List<ProjectedPhotoStack<T>> {
    val safeState = state.takeIf { it.valid() } ?: ManualPhotoStackState()
    val manualMembers = safeState.stacks.flatMap { it.members }.toHashSet()
    val blocked = manualMembers + safeState.suppressed
    val blockedKeys = blocked.mapTo(hashSetOf()) { it.key }
    val occupied = HashSet<Int>()
    val projected = ArrayList<Pair<Int, ProjectedPhotoStack<T>>>()
    if (manualMembers.isNotEmpty()) {
        val keysToFind = manualMembers.mapTo(hashSetOf()) { it.key }
        val identities = HashMap<StackPhotoIdentity, Int>()
        val seenKeys = HashSet<String>()
        val ambiguousKeys = HashSet<String>()
        items.forEachIndexed { index, item ->
            val key = keyOf(item)
            if (key in keysToFind) {
                if (!seenKeys.add(key)) ambiguousKeys += key
                val identity = identityOf(item)
                if (identity != null && identity in manualMembers) identities[identity] = index
            }
        }
        safeState.stacks.forEach { stack ->
            val indices = stack.members.mapNotNull { id -> identities[id]?.takeUnless { id.key in ambiguousKeys } }.sorted()
            if (indices.size != stack.members.size || indices.any { it in occupied }) return@forEach
            val members = indices.map(items::get)
            if (members.map(bucketOf).distinct().size != 1) return@forEach
            occupied.addAll(indices)
            projected += indices.first() to ProjectedPhotoStack(stack.id, members, stack.cover.key)
        }
    }
    automaticRanges.sortedBy { it.first }.forEach { range ->
        if (range.first < 0 || range.last >= items.size || range.isEmpty() || range.first == range.last) return@forEach
        if (range.any { index ->
                index in occupied || (keyOf(items[index]) in blockedKeys && identityOf(items[index])?.let { it in blocked } == true)
            }) return@forEach
        occupied.addAll(range)
        projected += range.first to ProjectedPhotoStack(null, items.subList(range.first, range.last + 1), null)
    }
    return projected.sortedBy { it.first }.map { it.second }
}
