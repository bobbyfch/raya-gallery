package com.limaraya.raya.data

/** Details only. All readers use the already bounded header/tail windows; no
 * decoding pixels, extra full-file reads, or guessing software from filenames. */
internal fun mediaSoftwareAttribution(existing: EditAttribution?, windows: List<ByteArray>, video: Boolean): EditAttribution? {
    val png = windows.firstOrNull()?.pngFields().orEmpty()
    val packets = windows.flatMap(::completeXmpPackets) + listOfNotNull(png["xml:com.adobe.xmp"])
    val histories = listOfNotNull(existing) + packets.distinct().take(4).mapNotNull {
        describeEditAttribution(null, it.encodeToByteArray())
    }
    val first = windows.firstOrNull()
    val videoTools = if (!video || first == null) emptyList() else when {
        first.size >= 8 && first.decodeToString(4, 8) == "ftyp" ->
            windows.flatMap(::bmffEncoderTools)
        first.size >= 4 && first.take(4) == listOf(0x1a.toByte(), 0x45.toByte(), 0xdf.toByte(), 0xa3.toByte()) ->
            matroskaWritingTools(first)
        else -> emptyList()
    }
    fun names(values: Iterable<String>) = values.mapNotNull { it.cleanSoftware() }.distinctBy { it.lowercase() }.take(12)
    val tools = names(videoTools + listOfNotNull(png["software"]) + windows.flatMap(::declaredC2paSoftware))
    val result = EditAttribution(
        software = names(histories.flatMap { it.software }),
        editedBy = histories.mapNotNull { it.editedBy }.lastOrNull(),
        createdBy = names(histories.flatMap { it.createdBy }),
        editedHistory = names(histories.flatMap { it.editedHistory } + histories.mapNotNull { it.editedBy }),
        processedBy = names(histories.flatMap { it.processedBy }),
        savedBy = names(histories.flatMap { it.savedBy }),
        containerTools = tools,
    )
    return result.takeIf { it.software.isNotEmpty() || it.editedBy != null || it.createdBy.isNotEmpty() ||
        it.processedBy.isNotEmpty() || it.savedBy.isNotEmpty() || it.containerTools.isNotEmpty() }
}

/** Complete text packet with its own namespace declarations; the SAX reader
 * still checks the actual XMP namespace and rejects external entities. */
private fun completeXmpPackets(bytes: ByteArray): List<String> {
    val text = bytes.decodeToString()
    val starts = Regex("""<([\w.-]+:)?(?:xmpmeta|RDF)(?=[\s>])""").findAll(text).take(8)
    return starts.mapNotNull { match ->
        val local = match.value.substring(1)
        val endToken = "</$local>"
        val end = text.indexOf(endToken, match.range.last + 1)
        val size = end + endToken.length - match.range.first
        if (end < 0 || size !in 1..65536) null else text.substring(match.range.first, end + endToken.length)
    }.distinct().toList()
}

private fun ByteArray.u32(at: Int): Long? {
    if (at < 0 || at > size - 4) return null
    var v = 0L
    repeat(4) { v = (v shl 8) or (this[at + it].toLong() and 255) }
    return v
}

/** A complete ©too/©swr tag and a complete typed UTF-8 data atom, not loose
 * vendor strings. It records an exporter/encoder, not proof of pixel editing. */
internal fun bmffEncoderTools(bytes: ByteArray): List<String> {
    val result = mutableListOf<String>()
    for (i in 4 until bytes.size - 20) {
        if (bytes[i] != 0xa9.toByte()) continue
        val id = bytes.decodeToString(i + 1, i + 4)
        if (id !in setOf("too", "swr")) continue
        val length = bytes.u32(i - 4) ?: continue
        val end = i - 4 + length
        if (length !in 25L..512L || end > bytes.size) continue
        val child = i + 4
        val size = bytes.u32(child) ?: continue
        if (size < 17 || child + size != end || bytes.decodeToString(child + 4, child + 8) != "data" ||
            bytes.u32(child + 8) != 1L) continue
        val value = bytes.decodeToString(child + 16, end.toInt()).trimEnd('\u0000').cleanSoftware() ?: continue
        if (result.none { it.equals(value,true) }) result.add(value)
        if (result.size == 8) break
    }
    return result
}

private data class EbmlValue(val value: Long, val width: Int, val unknown: Boolean = false)
private fun ByteArray.ebml(at: Int, sizeField: Boolean): EbmlValue? {
    if (at !in indices) return null
    val first = this[at].toInt() and 255
    if (first == 0) return null
    var mask = 0x80
    var width = 1
    while (first and mask == 0) { mask = mask shr 1; width++ }
    if (width > (if (sizeField) 8 else 4) || at + width > size) return null
    var value = (if (sizeField) first and (mask - 1) else first).toLong()
    for (i in 1 until width) value = (value shl 8) or (this[at+i].toLong() and 255)
    val unknown = sizeField && value == (1L shl (width * 7)) - 1L
    return EbmlValue(value, width, unknown)
}

/** Matroska/WebM Segment → Info → MuxingApp / WritingApp, never arbitrary
 * frame data or a byte search for an application name. */
internal fun matroskaWritingTools(bytes: ByteArray): List<String> {
    val header = bytes.ebml(0, false) ?: return emptyList()
    if (header.value != 0x1a45dfa3L) return emptyList()
    val hsize = bytes.ebml(header.width, true) ?: return emptyList()
    val segmentAt = header.width + hsize.width + hsize.value
    if (hsize.unknown || segmentAt >= bytes.size) return emptyList()
    val segment = bytes.ebml(segmentAt.toInt(), false) ?: return emptyList()
    if (segment.value != 0x18538067L) return emptyList()
    val segmentSize = bytes.ebml(segmentAt.toInt() + segment.width, true) ?: return emptyList()
    var p = (segmentAt + segment.width + segmentSize.width).toInt()
    val limit = if (segmentSize.unknown) bytes.size.toLong() else minOf(bytes.size.toLong(), p + segmentSize.value)
    repeat(256) {
        if (p >= limit) return emptyList()
        val element = bytes.ebml(p, false) ?: return emptyList()
        val count = bytes.ebml(p + element.width, true) ?: return emptyList()
        val content = p + element.width + count.width
        val end = content + count.value
        if (count.unknown || end > limit) return emptyList()
        if (element.value == 0x1549a966L) {
            val result = mutableListOf<String>()
            var child = content
            repeat(128) {
                if (child >= end) return result.distinct()
                val id = bytes.ebml(child, false) ?: return emptyList()
                val length = bytes.ebml(child + id.width, true) ?: return emptyList()
                val start = child + id.width + length.width
                val stop = start + length.value
                if (length.unknown || stop > end) return emptyList()
                if (id.value in setOf(0x4d80L, 0x5741L) && length.value in 1..120) {
                    bytes.decodeToString(start, stop.toInt()).trimEnd('\u0000').cleanSoftware()?.let(result::add)
                }
                child = stop.toInt()
            }
            return result.distinct()
        }
        p = end.toInt()
    }
    return emptyList()
}
