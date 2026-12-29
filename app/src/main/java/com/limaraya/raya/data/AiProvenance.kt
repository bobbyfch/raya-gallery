package com.limaraya.raya.data

internal enum class AiMediaAction { Generated, Edited, Labeled, Possible, Credentials }

internal data class AiProvenance(
    val action: AiMediaAction,
    val provider: String? = null,
    val model: String? = null,
    val evidence: String,
    /** A separately declared authoring tool, not necessarily the origin provider. */
    val softwareHint: String? = null,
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
    """gpt[ -]image[ -]\d+(?:\.\d+)?(?:[ -](?:mini|latest|sunburst|flash))?|dall[-· ]e[ -][23]|sora[ -]2(?:[ -]pro)?""" to "OpenAI",
    """imagen[ -][234](?:[ -](?:fast|ultra))?|veo[ -]?[23](?:\.\d+)?(?:[ -]fast)?|nano[ -]banana(?:[ -](?:pro|[123])(?:[ -](?:lite|pro))?)?|gemini[ -]omni(?:[ -]flash)?|gemini[ -][234](?:\.\d+)?[ -](?:pro|flash(?:[ -]lite)?)[ -]image""" to "Google",
    """(?:dola[ -])?seedream[ -/v]+\d(?:[.-]\d+)?(?:[ -](?:pro|lite))?|(?:dreamina[ -])?seedance[ -/v]+\d(?:[.-]\d+)?(?:[ -/](?:pro|lite|flash))?""" to "ByteDance",
    """muse[ -](?:image|video)[ -]?[12](?:\.\d+)?""" to "Meta AI",
    """pixverse[ /-]v?\d+(?:\.\d+)?""" to "PixVerse",
    """vidu[ /-]q\d+(?:\.\d+)?""" to "Vidu",
    """ltx[ -]2(?:\.\d+)?(?:[ -](?:pro|fast))?""" to "Lightricks",
    """mai[ -]image[ -]\d+(?:\.\d+)?""" to "Microsoft",
    """reve[ /-]2(?:\.\d+)?""" to "Reve",
    """krea[ -]2(?:[ -]turbo)?""" to "Krea",
    """z[ -]image(?:[ -]turbo)?""" to "Alibaba",
    """soul cinema|higgsfield[ -]soul(?:[ -]\d+(?:\.\d+)?)?""" to "Higgsfield",
    """wan[ -]3(?:\.\d+)?""" to "Alibaba",
    """minimax[ /-]h3(?:[ -](?:max|turbo))?""" to "MiniMax",
    """firefly(?: image| video)?(?: model)?[ -][1-5](?:[ -](?:ultra|fast))?""" to "Adobe",
    """gen[ -][234](?:\.\d+)?(?:[ -](?:alpha|turbo))?""" to "Runway",
    """flux[. -][12](?:\.\d+)?(?:[ -](?:pro|dev|schnell|flex|klein|max))?""" to "Black Forest Labs",
    """stable diffusion xl|stable diffusion[ -]\d(?:\.\d+)?|sdxl[ -]1\.0""" to "Stability AI",
    """kling(?: ai)?[ -]\d(?:\.\d+)?|kling[ -]o1""" to "Kling AI",
    """midjourney[ -]v?\d(?:\.\d+)?|niji[ -]\d(?:\.\d+)?""" to "Midjourney",
    """qwen[ -]image(?:[ -]edit)?(?:[ -]\d+(?:\.\d+)?)?""" to "Alibaba",
    """wan[ -]2\.\d|hunyuan[ -]video(?:[ -]1\.\d)?|grok[ -]imagine(?:[ -]1\.\d)?|ray[ -][23](?:\.\d+)?|hailuo[ -]\d(?:\.\d+)?|ideogram[ -]\d(?:\.\d+)?|recraft[ -]v?\d""" to "",
).map { (pattern, provider) -> ModelLabel(Regex("""(?<![\w.])(?:$pattern)(?![\w.])""", RegexOption.IGNORE_CASE), provider) }

/** Only normalize known model ID spellings. Retain other declared versions verbatim. */
private fun readableModel(value: String): String = when {
    Regex("""(?i)(?:dola[ -])?seedream[ -/v]+5[.-]5(?:-\d{6})?""").matches(value) -> "Seedream 5.5"
    Regex("""(?i)(?:dreamina[ -])?seedance[ -/v]+2[.-]6(?:-\d{6})?""").matches(value) -> "Seedance 2.6"
    Regex("""(?i)muse[ -]image[ -]2(?:\.0)?""").matches(value) -> "Muse Image 2"
    Regex("""(?i)muse[ -]video[ -]2(?:\.0)?""").matches(value) -> "Muse Video 2"
    else -> value
}

private fun providerFor(detection: AiDetection): String? = when (detection.source) {
    AiSource.OpenAI -> "OpenAI"
    AiSource.Google, AiSource.Veo -> "Google"
    AiSource.AdobeFirefly -> "Adobe"
    AiSource.Seedream, AiSource.Seedance -> "ByteDance"
    AiSource.Muse, AiSource.MetaAI -> "Meta AI"
    AiSource.Ltx -> "Lightricks"
    AiSource.MicrosoftImage -> "Microsoft"
    AiSource.Flux -> "Black Forest Labs"
    AiSource.Hailuo -> "MiniMax"
    AiSource.Wan, AiSource.Qwen, AiSource.ZImage -> "Alibaba"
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

/**
 * C2PA 2.5 distinguishes the action softwareAgent from the claim generator.
 * Read the bounded inline generator-info map form (previous versions used text).
 * Indexed agents and arbitrary/malformed maps aren't guessed or authenticated here.
 */
private fun ByteArray.credentialInlineSoftwareAgents(): List<String> {
    val key = "softwareAgent".encodeToByteArray()
    val names = linkedSetOf<String>()
    fun text(index: Int): Pair<String, Int>? {
        if (index !in indices) return null
        val code = this[index].toInt() and 255
        val start = index + if (code == 0x78) 2 else 1
        val length = when (code) {
            in 0x61..0x77 -> code - 0x60
            0x78 -> getOrNull(index + 1)?.toInt()?.and(255) ?: return null
            else -> return null
        }
        if (length !in 1..128 || start + length > size) return null
        val value = decodeToString(start, start + length)
        if (value.any { it.isISOControl() || it == '\uFFFD' }) return null
        return value to (start + length)
    }
    for (index in 0 until (size - key.size - 1).coerceAtLeast(0)) {
        if ((this[index].toInt() and 255) != 0x60 + key.size ||
            !key.indices.all { this[index + it + 1] == key[it] }) continue
        val map = index + key.size + 1
        val count = (this[map].toInt() and 255) - 0xa0
        if (count !in 1..8) continue
        var cursor = map + 1
        var name: String? = null
        var valid = true
        val seen = hashSetOf<String>()
        for (entry in 0 until count) {
            val field = text(cursor)
            val value = field?.let { text(it.second) }
            if (field == null || value == null || !seen.add(field.first)) { valid = false; break }
            cursor = value.second
            if (field.first == "name") name = value.first
        }
        if (valid) name?.let(names::add)
        if (names.size >= 16) break
    }
    return names.toList()
}

/** The lightweight grid may name an action agent only when the bounded
 * container also has an explicit generative AI source declaration. */
internal fun declaredC2paAiSource(bytes: ByteArray): AiDetection? {
    if (!bytes.hasC2paContainer()) return null
    val kinds = bytes.credentialTextValues("digitalSourceType").mapNotNull {
        typeUri.matchEntire(it)?.groupValues?.get(1)?.lowercase()
    }.toSet()
    if (typeAction(kinds) == null) return null
    val candidates = (bytes.credentialTextValues("softwareAgent") + bytes.credentialInlineSoftwareAgents())
        .mapNotNull(::detectDeclaredAiSource).distinctBy { it.source }
    return candidates.singleOrNull()?.copy(field = "C2PA action agent")
}

internal fun declaredC2paSoftware(bytes: ByteArray): List<String> =
    if (!bytes.hasC2paContainer()) emptyList() else
        (bytes.credentialTextValues("softwareAgent") + bytes.credentialInlineSoftwareAgents() +
            bytes.credentialTextValues("claim_generator")).mapNotNull { it.cleanSoftware() }.distinct().take(12)

private fun declaredAiProvider(value: String): String? = when (value.trim().lowercase()) {
    "google", "google deepmind" -> "Google"
    "adobe" -> "Adobe"
    "bytedance", "byteplus" -> "ByteDance"
    "microsoft" -> "Microsoft"
    "tencent" -> "Tencent"
    "alibaba" -> "Alibaba"
    else -> detectDeclaredAiSource(value)?.let(::providerFor)
}

private val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)

/** Read bounded, complete PNG text chunks; compressed input never expands beyond the cap. */
internal fun ByteArray.pngFields(): Map<String, String> {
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
        val crc = java.util.zip.CRC32().apply { update(this@pngFields, start - 4, length.toInt() + 4) }.value
        var expected = 0L
        for (i in end until end + 4) expected = (expected shl 8) or (this[i].toLong() and 255)
        if (crc != expected) continue
        var separator = start
        while (separator < minOf(end, start + 80) && this[separator] != 0.toByte()) separator++
        if (separator >= minOf(end, start + 80)) continue
        val key = decodeToString(start, separator).lowercase()
        if (key !in setOf("parameters", "prompt", "workflow", "xml:com.adobe.xmp", "aigc", "software", "model", "generator")) continue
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
        if (fields.size == 8) break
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
    exifSoftware: String? = null,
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
    val softwareAgents = credentials.flatMap {
        it.credentialTextValues("softwareAgent") + it.credentialInlineSoftwareAgents()
    }
    val pngDeclared = listOfNotNull(png["model"], png["software"], png["generator"])
    val possibleModelFields = fields.filter { it.first in modelFields || it.first in providerFields }.map { it.second } + softwareAgents + pngDeclared
    val modelMatches = possibleModelFields.flatMap { fieldValue ->
        modelLabels.mapNotNull { item -> item.pattern.find(fieldValue)?.value?.let { it to item.provider } }
    }.distinctBy { it.first.lowercase() }
    val systemProviders = fields.filter { it.first == "aisystemused" }.mapNotNull { (_, value) ->
        declaredAiProvider(value)
    }.distinct()
    val declaredProviders = fields.filter { it.first in providerFields && it.first != "aisystemused" }
        .mapNotNull { (_, value) -> detectDeclaredAiSource(value)?.let(::providerFor) }.distinct()
    val softwareHint = exifSoftware?.let(::detectDeclaredAiSource)?.let(::providerFor)
    val signerTools = credentials.flatMap { it.credentialTextValues("claim_generator") }
        .mapNotNull { value -> detectDeclaredAiSource(value)?.let(::providerFor) }.distinct()
    val associatedProviders = modelMatches.map { it.second }.filter(String::isNotBlank).distinct()
    val actionProviders = softwareAgents.mapNotNull(::declaredAiProvider).distinct()
    val provider = when {
        systemProviders.isNotEmpty() -> systemProviders.singleOrNull()
        associatedProviders.isNotEmpty() -> associatedProviders.singleOrNull()
        actionProviders.isNotEmpty() -> actionProviders.singleOrNull()
        else -> declaredProviders.singleOrNull()
    }
    val explicitModel = fields.singleOrNull { it.first == "modelname" || it.first == "aimodel" }?.second
        ?.takeIf { it.length in 2..80 && it.all { c -> c.isLetterOrDigit() || c in " ._-/+·" } }
    val version = fields.singleOrNull { it.first == "aisystemversionused" }?.second
        ?.takeIf { it.length in 1..24 && it.all { c -> c.isLetterOrDigit() || c in ".-_" } }
    val system = fields.singleOrNull { it.first == "aisystemused" }?.second
        ?.takeIf { it.length in 2..64 && it.all { c -> c.isLetterOrDigit() || c in " ._-/+·" } }
    fun agreesWithProvider(value: String): Boolean = provider == null ||
        modelLabels.none { candidate ->
            candidate.provider.isNotBlank() && candidate.provider != provider && candidate.pattern.containsMatchIn(value)
        }
    val compatibleMatches = modelMatches.filter { (_, maker) -> provider == null || maker.isBlank() || maker == provider }
    val declaredModel = compatibleMatches.singleOrNull()?.first ?: explicitModel?.takeIf(::agreesWithProvider) ?: system?.let { name ->
        if (!agreesWithProvider(name)) null
        else version?.takeIf(::agreesWithProvider)?.let { "$name · $it" }
            ?: name.takeUnless { it.equals(provider, ignoreCase = true) }
    }
    val model = declaredModel?.let(::readableModel)
    if (action != null) return AiProvenance(action, provider, model,
        if (xmpAction != null) "IPTC Digital Source Type (XMP)" else "Content Credentials",
        softwareHint = softwareHint.takeIf { provider == null })
    if (credentials.isNotEmpty() || texts.any { text ->
        // A match must contain one of these literal prefixes. Avoid a
        // Unicode boundary regex over ordinary compressed binary payloads.
        (text.contains("c2pa.", ignoreCase = true) || text.contains("content", ignoreCase = true)) &&
            credentialsMarker.containsMatchIn(text)
    }) {
        // A camera's credentials alone are not an AI declaration. A distinct
        // filename/header AI hint remains visible at low confidence.
        val hint = legacy?.let { thumbnailAiDetection(it, "") }
        if (hint == null && provider == null && model == null) return AiProvenance(
            AiMediaAction.Credentials, signerTools.singleOrNull(), evidence = "Content Credentials",
            softwareHint = softwareHint.takeIf { signerTools.singleOrNull() == null },
        )
    }
    val aigc = (texts.mapNotNull { raw ->
        if (raw.contains("aigc", ignoreCase = true)) aigcDeclaration(raw.replace("&quot;", "\"")) else null
    } +
        listOfNotNull(png["aigc"]?.let { value -> aigcDeclaration(value) ?: aigcDeclaration("{\"AIGC\":$value}") }))
        .distinct().singleOrNull()
    if (aigc != null) return AiProvenance(if (aigc == "1") AiMediaAction.Labeled else AiMediaAction.Possible,
        provider, model, "AIGC metadata")
    if (provider != null || model != null) return AiProvenance(AiMediaAction.Labeled, provider, model,
        if (pngDeclared.isNotEmpty() && fields.isEmpty()) "PNG metadata" else "XMP")
    pngDeclared.mapNotNull { detectDeclaredAiSource(it)?.let(::providerFor) }.distinct().singleOrNull()?.let {
        return AiProvenance(AiMediaAction.Labeled, it, evidence = "PNG metadata")
    }
    val settings = png["parameters"]
    if (settings != null && listOf("Steps:", "Sampler:", "CFG scale:", "Seed:").all(settings::contains)) {
        return AiProvenance(AiMediaAction.Labeled, "Stable Diffusion", evidence = "PNG parameters")
    }
    if (png["workflow"]?.contains("\"nodes\"") == true && png["prompt"]?.contains("\"class_type\"") == true) {
        return AiProvenance(AiMediaAction.Labeled, "ComfyUI", evidence = "PNG workflow")
    }
    if (softwareHint != null) return AiProvenance(AiMediaAction.Labeled, softwareHint, evidence = "EXIF Software")
    if (legacy == null) return null
    val hintProvider = providerFor(legacy)
    val filenameHint = legacy.field.filterNot(Char::isWhitespace).equals("filename", ignoreCase = true)
    // Raw complete JSON field values may contain the actual model ID while the
    // legacy scan only names its family. Keep the lower-confidence classification;
    // never promote a filename, caption, or unrelated export tool to exact model.
    val hintedModels = if (filenameHint || hintProvider == null) emptyList() else texts
        .flatMap(::jsonAiMetadataValues)
        .flatMap { value -> modelLabels.mapNotNull { label ->
            label.pattern.find(value)?.value?.takeIf { label.provider == hintProvider ||
                (label.provider.isBlank() && detectDeclaredAiSource(value)?.let(::providerFor) == hintProvider) }
        } }
        .map(::readableModel).distinctBy(String::lowercase)
    return AiProvenance(AiMediaAction.Possible, hintProvider, hintedModels.singleOrNull(),
        if (filenameHint) "Filename" else "Header")
}
