package com.limaraya.raya.data

private val androidMediaPackage = Regex("""Android/media/([a-zA-Z][a-zA-Z0-9_]*(?:\.[a-zA-Z][a-zA-Z0-9_]*)+)(?:/[^/]+)*/?""")

/** A package-namespaced directory, not a guess based on a folder's label.
 * Reject traversal, root/sibling lookalikes and mixed paths. This identifies
 * the directory namespace, not the author of each file. */
internal fun albumAppPackage(paths: Iterable<String>): String? {
    val iter = paths.iterator()
    if (!iter.hasNext()) return null
    val first = iter.next().trimEnd('/')
    fun validPath(value: String): Boolean = value.split('/').none { it == "." || it == ".." || it.isBlank() || it.any { ch -> ch.isISOControl() } || '\\' in it }
    if (!validPath(first)) return null
    val packageName = androidMediaPackage.matchEntire(first)?.groupValues?.get(1) ?: return null
    while (iter.hasNext()) if (iter.next().trimEnd('/') != first) return null
    return packageName
}
