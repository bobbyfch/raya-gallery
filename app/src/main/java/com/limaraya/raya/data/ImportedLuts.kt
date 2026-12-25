package com.limaraya.raya.data

import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** App-private files; LUTs are only loaded on use. No device or network access here. */
internal object ImportedLuts {
    private const val MAX_FILES = 24
    private val filename = Regex("(lu-\\d{2}-[0-9a-f]{32})\\.cube")
    private val loaded = object : LinkedHashMap<String, CubeLut>(4, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CubeLut>?) = size > 3
    }
    private var folder: File? = null
    private val state = MutableStateFlow<List<FilmFilter>>(emptyList())
    val filters = state.asStateFlow()

    @Synchronized fun install(directory: File) {
        folder = directory
        loaded.clear()
        refresh()
    }

    fun byId(id: String?): FilmFilter? = id?.let { current -> state.value.firstOrNull { it.id == current } }
    fun displayCode(id: String?): String? = byId(id)?.id?.removePrefix("import-")?.take(5)?.uppercase(Locale.ROOT)

    /** Called on a worker before applying a LUT. */
    @Synchronized fun cube(id: String?): CubeLut? {
        val filter = byId(id) ?: return null
        loaded[filter.id]?.let { return it }
        val file = folder?.resolve(filter.id.removePrefix("import-") + ".cube") ?: return null
        return runCatching { file.inputStream().buffered().use { CubeLut.read(it) } }
            .getOrNull()?.also { loaded[filter.id] = it }
    }

    @Synchronized fun add(input: InputStream): FilmFilter {
        val dir = checkNotNull(folder)
        check(dir.isDirectory || dir.mkdirs()) { "Cannot create LUT directory" }
        val existing = items(dir)
        if (existing.size >= MAX_FILES) throw ImportedLutLimit()
        val lut = CubeLut.read(input)
        val used = existing.map { it.name.lowercase(Locale.ROOT) }.toSet()
        val code = (1..99).map { "lu-" + it.toString().padStart(2, '0') }.first { it !in used }
        val base = "$code-${UUID.randomUUID().toString().replace("-", "")}"
        val tmp = File.createTempFile(".import-", ".pending", dir)
        val output = dir.resolve("$base.cube")
        try {
            tmp.outputStream().buffered().use { lut.writeTo(it) }
            check(tmp.renameTo(output)) { "Cannot save LUT" }
        } finally {
            tmp.delete()
        }
        refresh()
        return checkNotNull(byId("import-$base")).also { loaded[it.id] = lut }
    }

    @Synchronized fun remove(id: String): Boolean {
        val filter = byId(id) ?: return false
        val file = folder?.resolve(filter.id.removePrefix("import-") + ".cube") ?: return false
        if (!file.delete()) return false
        loaded.remove(id)
        EditorColorLuts.invalidate(id)
        refresh()
        return true
    }

    private fun refresh() { state.value = folder?.let(::items).orEmpty() }

    private fun items(dir: File): List<FilmFilter> = dir.listFiles().orEmpty().asSequence()
        .filter(File::isFile).mapNotNull { filename.matchEntire(it.name)?.groupValues?.getOrNull(1) }
        .sorted().take(MAX_FILES).map(::filter).toList()

    private fun filter(code: String) = FilmFilter(
        id = "import-$code", name = code.take(5).uppercase(Locale.ROOT), family = "My LUTs",
        descriptionEn = "", descriptionId = "",
        matrix = floatArrayOf(1f,0f,0f,0f,0f, 0f,1f,0f,0f,0f, 0f,0f,1f,0f,0f, 0f,0f,0f,1f,0f),
        grain = 0f, vignette = 0f, fade = 0f, recipe = LookRecipe(),
    )
}

internal class ImportedLutLimit : IllegalStateException("Imported LUT storage is full")
