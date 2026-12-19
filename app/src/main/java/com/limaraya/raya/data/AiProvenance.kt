package com.limaraya.raya.data

internal enum class AiMediaAction { Generated, Edited, Labeled, Possible, Credentials }

internal data class AiProvenance(
    val action: AiMediaAction,
    val provider: String? = null,
    val model: String? = null,
    val evidence: String,
)

private val xmpDescription = Regex("""<(?:[\w.-]+:)?Description(?=[\s/>])[^>]{0,8192}>""", RegexOption.IGNORE_CASE)
private val xmpAttribute = Regex("""([\w.-]+):([\w.-]+)\s*=\s*(["'])([^<>"']{1,260})\3""", RegexOption.IGNORE_CASE)
private val xmpElement = Regex("""<([\w.-]+):([\w.-]+)\s*>([^<>]{1,260})</\1:\2\s*>""", RegexOption.IGNORE_CASE)
private val xmpFields = setOf("digitalsourcetype", "creatortool", "credit", "software", "aimodel", "modelname", "aisystemused", "aisystemversionused", "model")
private val typeUri = Regex("""https?://cv\.iptc\.org/newscodes/digitalsourcetype/([a-zA-Z]+)""", RegexOption.IGNORE_CASE)
private val credentialsMarker = Regex("""\bc2pa\.(?:actions|claim|manifest)\b|\bcontent\s*credentials\b""", RegexOption.IGNORE_CASE)
private val providerFields = setOf("creatortool", "credit", "software", "aisystemused")
private val modelFields = setOf("aimodel", "modelname", "aisystemversionused", "model")

private data class ModelLabel(val pattern: Regex, val provider: String)
private val modelLabels = listOf(
    """gpt[ -]image[ -]\d+(?:\.\d+)?(?:[ -](?:mini|latest))?|dall[-· ]e[ -][23]|sora[ -]2(?:[ -]pro)?""" to "OpenAI",
    """imagen[ -][234](?:[ -](?:fast|ultra))?|veo[ -][23](?:\.\d+)?(?:[ -]fast)?|nano banana(?: pro| [12])?""" to "Google",
    """seedream[ -]\d(?:\.\d+)?|seedance[ -]\d(?:\.\d+)?(?:[ -](?:pro|lite))?""" to "ByteDance",
    """firefly(?: image| video)?(?: model)?[ -][1-5](?:[ -](?:ultra|fast))?""" to "Adobe",
    """gen[ -][234](?:\.\d+)?(?:[ -](?:alpha|turbo))?""" to "Runway",
    """flux[. -][12](?:\.\d+)?(?:[ -](?:pro|dev|schnell|flex))?""" to "Black Forest Labs",
    """stable diffusion xl|stable diffusion[ -]\d(?:\.\d+)?|sdxl[ -]1\.0""" to "Stability AI",
    """kling(?: ai)?[ -]\d(?:\.\d+)?|kling[ -]o1""" to "Kling AI",
    """midjourney[ -]v?\d(?:\.\d+)?|niji[ -]\d(?:\.\d+)?""" to "Midjourney",
    """qwen[ -]image(?:[ -]edit)?(?:[ -]\d{4})?""" to "Alibaba",
    """wan[ -]2\.\d|hunyuan[ -]video(?:[ -]1\.\d)?|grok[ -]imagine(?:[ -]1\.\d)?|ray[ -][23](?:\.\d+)?|hailuo[ -]\d(?:\.\d+)?|ideogram[ -]\d(?:\.\d+)?|recraft[ -]v?\d""" to "",
).map { (pattern, provider) -> ModelLabel(Regex("""(?<![\w.])(?:$pattern)(?![\w.])""", RegexOption.IGNORE_CASE), provider) }

private fun providerFor(detection: AiDetection): String? = when (detection.source) {
    AiSource.OpenAI -> "OpenAI"
    AiSource.Google, AiSource.Veo -> "Google"
    AiSource.AdobeFirefly -> "Adobe"
    AiSource.Seedream -> "ByteDance"
    AiSource.Flux -> "Black Forest Labs"
    AiSource.Hailuo -> "MiniMax"
    AiSource.Wan, AiSource.Qwen -> "Alibaba"
    AiSource.Hunyuan -> "Tencent"
    AiSource.Kling -> "Kling AI"
    AiSource.Generic -> null
    else -> detection.displayName
}

private val c2paVideoUuid = byteArrayOf(
    0xd8.toByte(), 0xfe.toByte(), 0xc3.toByte(), 0xd6.toByte(), 0x1b, 0x0e, 0x48, 0x3c,
    0x92.toByte(), 0x97.toByte(), 0x58, 0x28, 0x87.toByte(), 0x7e, 0xc4.toByte(), 0x81.toByte(),
)
private val bmffC2paType = "uuid".encodeToByteArray() + c2paVideoUuid
private val jumbType = "jumb".encodeToByteArray()
private val c2paName = "c2pa".encodeToByteArray()

private fun ByteArray.containsTag(tag: ByteArray): Boolean {
    for (i in 0..size - tag.size) {
        if (this[i] == tag[0] && tag.indices.all { this[i + it] == tag[it] }) return true
    }
    return false
}

private fun ByteArray.hasC2paContainer(): Boolean =
    containsTag(bmffC2paType) || (containsTag(jumbType) && containsTag(c2paName))

/** Read exact, adjacent definite-length text pairs. Not a manifest or signature validator. */
private fun ByteArray.credentialTextValues(key: String): List<String> {
    val name = key.encodeToByteArray()
    if (name.size !in 1..23) return emptyList()
    val header = (0x60 + name.size).toByte()
    val result = ArrayList<String>(2)
    for (i in 0 until (size - name.size - 1).coerceAtLeast(0)) {
        if (this[i] != header || !name.indices.all { this[i + 1 + it] == name[it] }) continue
        val valueIndex = i + 1 + name.size
        val code = this[valueIndex].toInt() and 255
        val (start, length) = when (code) {
            in 0x61..0x77 -> valueIndex + 1 to code - 0x60
            0x78 -> {
                if (valueIndex + 1 >= size) continue
                valueIndex + 2 to (this[valueIndex + 1].toInt() and 255)
            }
            else -> continue
        }
        if (length == 0 || start + length > size) continue
        val value = decodeToString(start, start + length)
        if (value.any { it.isISOControl() || it == '\uFFFD' }) continue
        if (value !in result) result.add(value)
        if (result.size >= 16) break
    }
    return result
}

private val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)

/** Read bounded, complete PNG text chunks; compressed input never expands beyond the cap. */
private fun ByteArray.pngFields(): Map<String, String> {
    if (size < 20 || pngSignature.indices.any { this[it] != pngSignature[it] }) return emptyMap()
    val fields = LinkedHashMap<String, String>()
    var cursor = 8
    var count = 0
    while (cursor + 12 <= size && count++ < 2048) {
        var length = 0L
        for (offset in 0..3) length = (length shl 8) or (this[cursor + offset].toLong() and 255)
        if (length > size - cursor - 12) break
        val kind = decodeToString(cursor + 4, cursor + 8)
        val start = cursor + 8
        val end = start + length.toInt()
        cursor = end + 4
        if (kind == "IEND") break
        if (kind !in setOf("tEXt", "iTXt", "zTXt") || length !in 3..131072) continue
        var separator = start
        while (separator < minOf(end, start + 80) && this[separator] != 0.toByte()) separator++
        if (separator >= minOf(end, start + 80)) continue
        val key = decodeToString(start, separator).lowercase()
        if (key !in setOf("parameters", "prompt", "workflow", "xml:com.adobe.xmp")) continue
        var value = separator + 1
        var compressed = false
        if (kind == "zTXt") {
            if (value >= end || this[value] != 0.toByte()) continue
            value++
            compressed = true
        } else if (kind == "iTXt") {
            if (value + 2 > end || this[value].toInt() !in 0..1 || this[value + 1] != 0.toByte()) continue
            compressed = this[value].toInt() == 1
            value += 2
            repeat(2) {
                while (value < end && this[value] != 0.toByte()) value++
                value++
            }
        }
        if (value >= end) continue
        val decoded = if (compressed) runCatching {
            java.util.zip.InflaterInputStream(java.io.ByteArrayInputStream(this, value, end - value)).use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (out.size() <= 131072) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                }
                out.toByteArray().takeIf { it.size <= 131072 }?.decodeToString()
            }
        }.getOrNull() else decodeToString(value, end)
        if (decoded != null) fields.putIfAbsent(key, decoded)
        if (fields.size == 4) break
    }
    return fields
}

private fun typeAction(kinds: Set<String>): AiMediaAction? = when {
    "compositewithtrainedalgorithmicmedia" in kinds || "compositedwithtrainedalgorithmicmedia" in kinds -> AiMediaAction.Edited
    "trainedalgorithmicmedia" in kinds -> AiMediaAction.Generated
    else -> null
}

/**
 * Only complete XMP field values can support the explicit action/model line.
 * Legacy raw-header and filename matches remain hints, not attribution.
 * Nothing here validates the origin or integrity of an assertion.
 */
internal fun describeAiProvenance(
    metadataWindows: List<ByteArray>,
    legacy: AiDetection?,
): AiProvenance? {
    val png = metadataWindows.firstOrNull()?.pngFields().orEmpty()
    val texts = metadataWindows.map { it.toString(Charsets.UTF_8) } + listOfNotNull(png["xml:com.adobe.xmp"])
    val fields = linkedSetOf<Pair<String, String>>()
    texts.forEach { text ->
        xmpDescription.findAll(text).take(64).forEach { desc ->
            xmpAttribute.findAll(desc.value).take(96).forEach { match ->
                val key = match.groupValues[2].lowercase()
                if (key in xmpFields) fields += key to match.groupValues[4].trim()
            }
        }
        xmpElement.findAll(text).take(256).forEach { match ->
            val key = match.groupValues[2].lowercase()
            if (key in xmpFields) fields += key to match.groupValues[3].trim()
        }
    }
    val declaredKinds = fields.filter { it.first == "digitalsourcetype" }
        .mapNotNull { (_, value) -> typeUri.matchEntire(value)?.groupValues?.get(1)?.lowercase() }.toSet()
    val credentials = metadataWindows.filter { it.hasC2paContainer() }
    val manifestKinds = credentials.flatMap { it.credentialTextValues("digitalSourceType") }
        .mapNotNull { value -> typeUri.matchEntire(value)?.groupValues?.get(1)?.lowercase() }.toSet()
    val xmpAction = typeAction(declaredKinds)
    val manifestAction = typeAction(manifestKinds)
    val action = xmpAction ?: manifestAction
    val softwareAgents = credentials.flatMap { it.credentialTextValues("softwareAgent") }
    val possibleModelFields = fields.filter { it.first in modelFields || it.first in providerFields }.map { it.second } + softwareAgents
    val modelMatches = possibleModelFields.flatMap { fieldValue ->
        modelLabels.mapNotNull { item -> item.pattern.find(fieldValue)?.value?.let { it to item.provider } }
    }.distinctBy { it.first.lowercase() }
    val declaredProviders = fields.filter { it.first in providerFields }.mapNotNull { (_, value) ->
        detectAiSourceFromText(value)?.let(::providerFor)
    }.distinct()
    val signerTools = credentials.flatMap { it.credentialTextValues("claim_generator") }
        .mapNotNull { value -> detectAiSourceFromText(value)?.let(::providerFor) }.distinct()
    val associatedProviders = modelMatches.map { it.second }.filter(String::isNotBlank).distinct()
    val actionProviders = softwareAgents.mapNotNull { value -> detectAiSourceFromText(value)?.let(::providerFor) }.distinct()
    val provider = when {
        associatedProviders.isNotEmpty() -> associatedProviders.singleOrNull()
        declaredProviders.isNotEmpty() -> declaredProviders.singleOrNull()
        else -> actionProviders.singleOrNull()
    }
    val explicitModel = fields.singleOrNull { it.first == "modelname" || it.first == "aimodel" }?.second
        ?.takeIf { it.length in 2..80 && it.all { c -> c.isLetterOrDigit() || c in " ._-/+·" } }
    val version = fields.singleOrNull { it.first == "aisystemversionused" }?.second
        ?.takeIf { it.length in 1..24 && it.all { c -> c.isLetterOrDigit() || c in ".-_" } }
    val system = fields.singleOrNull { it.first == "aisystemused" }?.second
        ?.takeIf { it.length in 2..64 && it.all { c -> c.isLetterOrDigit() || c in " ._-/+·" } }
    val model = modelMatches.singleOrNull()?.first ?: explicitModel ?: system?.let { name ->
        version?.let { "$name · $it" } ?: name.takeUnless { it.equals(provider, ignoreCase = true) }
    }
    if (action != null) return AiProvenance(action, provider, model,
        if (xmpAction != null) "IPTC Digital Source Type (XMP)" else "Content Credentials")
    if (credentials.isNotEmpty() || texts.any(credentialsMarker::containsMatchIn)) return AiProvenance(
        AiMediaAction.Credentials, provider ?: signerTools.singleOrNull(), model, "Content Credentials",
    )
    if (provider != null || model != null) return AiProvenance(AiMediaAction.Labeled, provider, model, "XMP")
    val settings = png["parameters"]
    if (settings != null && listOf("Steps:", "Sampler:", "CFG scale:", "Seed:").all(settings::contains)) {
        return AiProvenance(AiMediaAction.Labeled, "Stable Diffusion", evidence = "PNG parameters")
    }
    if (png["workflow"]?.contains("\"nodes\"") == true && png["prompt"]?.contains("\"class_type\"") == true) {
        return AiProvenance(AiMediaAction.Labeled, "ComfyUI", evidence = "PNG workflow")
    }
    if (legacy == null) return null
    return if (legacy.source == AiSource.Generic && legacy.confidence != AiConfidence.Rendah) {
        AiProvenance(AiMediaAction.Possible, evidence = "Header")
    } else {
        AiProvenance(AiMediaAction.Possible, providerFor(legacy), evidence = if (legacy.field == "filename") "Filename" else "Header")
    }
}
