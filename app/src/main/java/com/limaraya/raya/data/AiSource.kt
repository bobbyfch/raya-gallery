package com.limaraya.raya.data

/**
 * Database label AI Raya, versi 2026-12-24.
 *
 * Sumber AI-generated yang dikenali dari metadata header file
 * (C2PA / XMP / IPTC / EXIF teks / PNG text chunk / atom MP4-MOV).
 * Daftar token diteliti Des 2026; token yang belum terverifikasi di
 * file asli tidak dijadikan bukti tunggal.
 *
 * Aturan presisi (akar bug "dibuat Seedream malah terlabel Grok"):
 * 1. Field provenance didahulukan: nilai claim_generator,
 *    CreatorTool, Software, encoder, dan kunci PNG text dibaca
 *    sebagai field, bukan sekadar substring di seluruh header.
 * 2. Token persis dengan word boundary; substring longgar ditolak.
 * 3. Semua kandidat dikumpulkan lalu dinilai: field provenance >
 *    token spesifik di header > frasa generik > pola nama file.
 *    Seedream yang eksplisit tidak pernah kalah oleh kata "grok"
 *    yang kebetulan ada di caption/prompt.
 * 4. Kata ambigu (grok, flux, wan, kling, pika, luma, veo) butuh
 *    konteks generator/model/AI di sekitarnya atau field provenance.
 */
const val AI_LABEL_DB_VERSION = "2026-12-24"

enum class AiSource(val displayName: String) {
    OpenAI("OpenAI"),
    Google("Gemini"),
    Midjourney("Midjourney"),
    AdobeFirefly("Firefly"),
    StableDiffusion("Stable Diffusion"),
    ComfyUI("ComfyUI"),
    xAI("Grok"),
    MetaAI("Meta AI"),
    Muse("Muse"),
    Seedance("Seedance"),
    Seedream("Seedream"),
    Flux("Flux"),
    Ideogram("Ideogram"),
    Leonardo("Leonardo"),
    Recraft("Recraft"),
    Runway("Runway"),
    Kling("Kling"),
    Veo("Veo"),
    Pika("Pika"),
    Luma("Luma"),
    Hailuo("Hailuo"),
    Wan("Wan"),
    Hunyuan("Hunyuan"),
    Qwen("Qwen Image"),
    Higgsfield("Higgsfield"),
    PixVerse("PixVerse"),
    Vidu("Vidu"),
    Ltx("LTX"),
    MicrosoftImage("MAI Image"),
    Krea("Krea"),
    ZImage("Z-Image"),
    Reve("Reve"),
    Generic("AI"),
}

enum class AiConfidence { Tinggi, Sedang, Rendah }

data class AiDetection(
    val source: AiSource,
    val displayName: String,
    val evidence: String,
    val confidence: AiConfidence = AiConfidence.Sedang,
    /** Field asal bukti, mis. "claim_generator", "CreatorTool", "header". */
    val field: String = "header",
)

fun detectAiSource(header: ByteArray, length: Int = header.size): AiDetection? {
    val n = length.coerceIn(0, header.size)
    if (n == 0) return null
    val chars = CharArray(n)
    for (i in 0 until n) {
        var c = header[i].toInt() and 0xFF
        if (c in 65..90) c += 32
        chars[i] = c.toChar()
    }
    val text = String(chars)
    val result = detectInLowercase(text)
    // Only inspect container bytes when the inexpensive header scan found a container clue.
    if ((result == null || result.source == AiSource.Generic) &&
        ("jumb" in text || "c2pa" in text || "uuid" in text)) {
        declaredC2paAiSource(if (n == header.size) header else header.copyOf(n))?.let { return it }
    }
    return result
}

fun detectAiSourceFromText(text: String): AiDetection? =
    if (text.isEmpty()) null else detectInLowercase(text.lowercase())

/** Satu aturan token: pola persis -> sumber + nama tampil + bukti. */
private data class Rule(
    val pattern: String,
    val source: AiSource,
    val display: String,
    val evidence: String,
    /** Butuh konteks generator di sekitar token (kata ambigu). */
    val needsContext: Boolean = false,
    /** Prioritas dasar; lebih besar menang bila skor field sama. */
    val priority: Int = 50,
    val fieldOnly: Boolean = false,
)

private val RULES: List<Rule> = listOf(
    // Seedream/ByteDance — diperiksa dengan prioritas tinggi agar
    // tidak kalah kata ambigu lain di prompt/caption.
    Rule("seedream", AiSource.Seedream, "Seedream", "Seedream", priority = 90),
    Rule("seedance", AiSource.Seedance, "Seedance", "Seedance", priority = 94),
    Rule("bytedance", AiSource.Seedream, "ByteDance", "ByteDance", needsContext = true, priority = 70),
    Rule("dreamina", AiSource.Seedream, "Dreamina", "Dreamina", priority = 85),
    // Current model families, only known declarations for ambiguous new aliases.
    Rule("muse image", AiSource.Muse, "Muse Image", "Muse Image", priority = 95, fieldOnly = true),
    Rule("muse-image", AiSource.Muse, "Muse Image", "Muse Image", priority = 95, fieldOnly = true),
    Rule("muse video", AiSource.Muse, "Muse Video", "Muse Video", priority = 95, fieldOnly = true),
    Rule("muse-video", AiSource.Muse, "Muse Video", "Muse Video", priority = 95, fieldOnly = true),
    Rule("meta muse", AiSource.Muse, "Muse", "Meta Muse", priority = 92, fieldOnly = true),
    Rule("muse ai", AiSource.Muse, "Muse", "Muse AI", priority = 91, fieldOnly = true),
    Rule("gemini omni", AiSource.Google, "Gemini", "Gemini Omni", priority = 92, fieldOnly = true),
    Rule("gemini-omni", AiSource.Google, "Gemini", "Gemini Omni", priority = 92, fieldOnly = true),
    Rule("nano-banana", AiSource.Google, "Gemini", "Nano Banana", priority = 89, fieldOnly = true),
    // OpenAI
    Rule("openai", AiSource.OpenAI, "OpenAI", "OpenAI", priority = 88),
    Rule("chatgpt", AiSource.OpenAI, "OpenAI", "ChatGPT", priority = 88),
    Rule("dall-e", AiSource.OpenAI, "OpenAI", "DALL·E", priority = 88),
    Rule("dall·e", AiSource.OpenAI, "OpenAI", "DALL·E", priority = 88),
    Rule("dallÂ·e", AiSource.OpenAI, "OpenAI", "DALL·E", priority = 88),
    Rule("dallâ·e", AiSource.OpenAI, "OpenAI", "DALL·E", priority = 88),
    Rule("gpt-image", AiSource.OpenAI, "OpenAI", "GPT Image", priority = 88),
    Rule("gpt image", AiSource.OpenAI, "OpenAI", "GPT Image", priority = 88),
    // Google
    Rule("imagen", AiSource.Google, "Imagen", "Imagen", priority = 87),
    Rule("nano banana", AiSource.Google, "Gemini", "Nano Banana", priority = 87),
    Rule("gemini", AiSource.Google, "Gemini", "Gemini", priority = 86),
    // SynthID can be used by partner models; never attribute it to Google alone.
    Rule("google ai", AiSource.Google, "Google AI", "Google AI", priority = 80),
    Rule("google deepmind", AiSource.Google, "Google AI", "Google DeepMind", priority = 80),
    Rule("veo", AiSource.Veo, "Veo", "Veo", needsContext = true, priority = 82),
    // Midjourney / Firefly / ComfyUI / SD
    Rule("midjourney", AiSource.Midjourney, "Midjourney", "Midjourney", priority = 86),
    Rule("adobe firefly", AiSource.AdobeFirefly, "Firefly", "Adobe Firefly", priority = 86),
    Rule("firefly", AiSource.AdobeFirefly, "Firefly", "Firefly", needsContext = true, priority = 78),
    Rule("comfyui", AiSource.ComfyUI, "ComfyUI", "ComfyUI", priority = 86),
    Rule("comfy ui", AiSource.ComfyUI, "ComfyUI", "ComfyUI", priority = 86),
    Rule("stable diffusion", AiSource.StableDiffusion, "Stable Diffusion", "Stable Diffusion", priority = 84),
    Rule("stable-diffusion", AiSource.StableDiffusion, "Stable Diffusion", "Stable Diffusion", priority = 84),
    Rule("stablediffusion", AiSource.StableDiffusion, "Stable Diffusion", "Stable Diffusion", priority = 84),
    Rule("automatic1111", AiSource.StableDiffusion, "Stable Diffusion", "AUTOMATIC1111", priority = 84),
    Rule("invokeai", AiSource.StableDiffusion, "Stable Diffusion", "InvokeAI", priority = 80),
    // Flux / Ideogram / Leonardo / Recraft
    Rule("black forest labs", AiSource.Flux, "Flux", "Black Forest Labs", priority = 84),
    Rule("flux.2", AiSource.Flux, "Flux", "FLUX.2", priority = 85, fieldOnly = true),
    Rule("flux.1", AiSource.Flux, "Flux", "FLUX.1", priority = 84),
    Rule("flux", AiSource.Flux, "Flux", "Flux", needsContext = true, priority = 74),
    Rule("ideogram", AiSource.Ideogram, "Ideogram", "Ideogram", priority = 86),
    Rule("leonardo.ai", AiSource.Leonardo, "Leonardo", "Leonardo.Ai", priority = 86),
    Rule("leonardo ai", AiSource.Leonardo, "Leonardo", "Leonardo AI", priority = 84),
    Rule("recraft", AiSource.Recraft, "Recraft", "Recraft", priority = 86),
    // Video generators
    Rule("runway", AiSource.Runway, "Runway", "Runway", needsContext = true, priority = 80),
    Rule("runway gen-4.5", AiSource.Runway, "Runway", "Gen-4.5", priority = 88, fieldOnly = true),
    Rule("gen-4", AiSource.Runway, "Runway", "Gen-4", needsContext = true, priority = 78),
    Rule("gen-3", AiSource.Runway, "Runway", "Gen-3", needsContext = true, priority = 78),
    Rule("kling", AiSource.Kling, "Kling", "Kling", needsContext = true, priority = 82),
    Rule("kuaishou", AiSource.Kling, "Kling", "Kuaishou", needsContext = true, priority = 76),
    Rule("pika", AiSource.Pika, "Pika", "Pika", needsContext = true, priority = 80),
    Rule("luma dream machine", AiSource.Luma, "Luma", "Luma Dream Machine", priority = 86),
    Rule("lumalabs", AiSource.Luma, "Luma", "LumaLabs", priority = 84),
    Rule("hailuo", AiSource.Hailuo, "Hailuo", "Hailuo", priority = 86),
    Rule("minimax", AiSource.Hailuo, "Hailuo", "MiniMax", needsContext = true, priority = 78),
    Rule("wan 2", AiSource.Wan, "Wan", "Wan", priority = 85, fieldOnly = true),
    Rule("wan-2", AiSource.Wan, "Wan", "Wan", priority = 85, fieldOnly = true),
    Rule("grok imagine", AiSource.xAI, "Grok", "Grok Imagine", priority = 84, fieldOnly = true),
    Rule("wan2", AiSource.Wan, "Wan", "Wan2", needsContext = true, priority = 80),
    Rule("wan-video", AiSource.Wan, "Wan", "Wan-Video", priority = 82),
    Rule("hunyuan", AiSource.Hunyuan, "Hunyuan", "Hunyuan", priority = 86),
    Rule("qwen-image", AiSource.Qwen, "Qwen Image", "Qwen-Image", priority = 86),
    Rule("qwen image", AiSource.Qwen, "Qwen Image", "Qwen Image", priority = 86),
    // xAI/Grok — ambigu: butuh konteks, prioritas di bawah token
    // spesifik lain agar tidak menimpa Seedream dkk.
    Rule("x.ai", AiSource.xAI, "Grok", "xAI", priority = 76),
    Rule("grok", AiSource.xAI, "Grok", "Grok", needsContext = true, priority = 70),
    // Meta AI
    Rule("imagine with meta", AiSource.MetaAI, "Meta AI", "Imagine with Meta AI", priority = 84),
    Rule("meta ai", AiSource.MetaAI, "Meta AI", "Meta AI", priority = 82),
    Rule("meta.ai", AiSource.MetaAI, "Meta AI", "Meta AI", priority = 82),
    Rule("meta imagine", AiSource.MetaAI, "Meta AI", "Meta Imagine", priority = 82),
    Rule("higgsfield", AiSource.Higgsfield, "Higgsfield", "Higgsfield", priority = 84, fieldOnly = true),
    Rule("soul cinema", AiSource.Higgsfield, "Higgsfield", "Soul Cinema", priority = 89, fieldOnly = true),
    Rule("pixverse", AiSource.PixVerse, "PixVerse", "PixVerse", priority = 86, fieldOnly = true),
    Rule("vidu", AiSource.Vidu, "Vidu", "Vidu", priority = 85, fieldOnly = true),
    Rule("ltx-video", AiSource.Ltx, "LTX", "LTX Video", priority = 86, fieldOnly = true),
    Rule("ltx video", AiSource.Ltx, "LTX", "LTX Video", priority = 86, fieldOnly = true),
    Rule("ltx 2", AiSource.Ltx, "LTX", "LTX", priority = 86, fieldOnly = true),
    Rule("ltx-2", AiSource.Ltx, "LTX", "LTX", priority = 86, fieldOnly = true),
    Rule("lightricks", AiSource.Ltx, "LTX", "Lightricks", priority = 82, fieldOnly = true),
    Rule("mai-image", AiSource.MicrosoftImage, "MAI Image", "MAI Image", priority = 86, fieldOnly = true),
    Rule("mai image", AiSource.MicrosoftImage, "MAI Image", "MAI Image", priority = 86, fieldOnly = true),
    Rule("krea-2", AiSource.Krea, "Krea", "Krea 2", priority = 86, fieldOnly = true),
    Rule("krea 2", AiSource.Krea, "Krea", "Krea 2", priority = 86, fieldOnly = true),
    Rule("z-image", AiSource.ZImage, "Z-Image", "Z-Image", priority = 86, fieldOnly = true),
    Rule("reve/2", AiSource.Reve, "Reve", "Reve", priority = 86, fieldOnly = true),
    Rule("reve 2", AiSource.Reve, "Reve", "Reve", priority = 86, fieldOnly = true),
    Rule("reve image", AiSource.Reve, "Reve", "Reve Image", priority = 85, fieldOnly = true),
    Rule("minimax h3", AiSource.Hailuo, "MiniMax", "MiniMax H3", priority = 86, fieldOnly = true),
    Rule("minimax/h3", AiSource.Hailuo, "MiniMax", "MiniMax H3", priority = 86, fieldOnly = true),
    Rule("wan 3", AiSource.Wan, "Wan", "Wan", priority = 85, fieldOnly = true),
    Rule("wan-3", AiSource.Wan, "Wan", "Wan", priority = 85, fieldOnly = true),
    Rule("content seal", AiSource.MetaAI, "Meta AI", "Content Seal", priority = 81, fieldOnly = true),
)

private val CONTEXT_WORDS = listOf(
    "generator", "model", "software", "creatortool", "creator tool",
    "generated", "created with", "created by", "text-to-image",
    "text to image", "text-to-video", "text to video", "ai",
    "claim_generator", "claim generator", "content credentials",
    "digital source", "digitalsourcetype", "encoder", "prompt",
)

/** Field provenance yang nilainya dibaca khusus, urut prioritas. */
private val PROVENANCE_FIELDS = listOf(
    "claim_generator", "claim generator", "creatortool", "creator tool",
    "software", "generator", "encoder", "model", "aisystemused", "modelname", "aimodel", "aisystemversionused",
)

private data class Candidate(val rule: Rule, val score: Int, val field: String)

// Bound complete, adjacent declaration values before legacy byte-window hints.
// Captions, prompt text and arbitrary nearby words must not override them.
private val declaredXml = Regex("""<(?:[\w.-]+:)?(aisystemused|aisystemversionused|aimodel|modelname|creatortool|software|generator|encoder|model)\s*>([^<>]{1,260})</(?:[\w.-]+:)?\1\s*>""")
private val declaredAttributes = Regex("""[\w.-]+:(aisystemused|aisystemversionused|aimodel|modelname|creatortool|software|generator|encoder|model)\s*=\s*(['"])([^<>"']{1,260})\2""")
private val declaredJson = Regex("""["'](aisystemused|aisystemversionused|aimodel|modelname|creatortool|software|generator|encoder|model|claim_generator)["']\s*:\s*["']([^"'\\]{1,260})["']""", RegexOption.IGNORE_CASE)
private fun declarationPriority(field: String): Int = when (field) {
    "aisystemused", "aimodel", "modelname", "model" -> 3300
    "aisystemversionused" -> 3200
    "creatortool", "software", "generator", "encoder" -> 3000
    else -> 2700
}
internal fun detectDeclaredAiSource(value: String): AiDetection? {
    if (value.isBlank() || value.length > 260) return null
    val lower = value.lowercase()
    val best = RULES.filter { lower.hasBounded(it.pattern) }.maxByOrNull { it.priority }
        ?: return if (lower.hasSoraContext() || lower == "sora")
            AiDetection(AiSource.OpenAI, "OpenAI", "Sora", AiConfidence.Tinggi, "declaration")
        else null
    return AiDetection(best.source, best.display, best.evidence, AiConfidence.Tinggi, "declaration")
}


private fun detectInLowercase(text: String): AiDetection? {
    val candidates = ArrayList<Candidate>()
    // Every exact/window match must contain the literal token. Filter once
    // first, avoiding expensive declaration regexes and N×rules work on
    // ordinary headers without changing field priority or word boundaries.
    val possibleRules = RULES.filter { text.contains(it.pattern) }
    // Prefer exact, complete values, with origin system/model ahead of export tools.
    fun exact(field: String, value: String) {
        possibleRules.filter { value.hasBounded(it.pattern) }.forEach {
            candidates += Candidate(it, declarationPriority(field) + it.priority, field)
        }
    }
    if (possibleRules.isNotEmpty()) {
        declaredXml.findAll(text).take(64).forEach { exact(it.groupValues[1], it.groupValues[2]) }
        declaredAttributes.findAll(text).take(64).forEach { exact(it.groupValues[1], it.groupValues[3]) }
        declaredJson.findAll(text).take(64).forEach { exact(it.groupValues[1], it.groupValues[2]) }
    }
    // 1) Nilai field provenance: jendela sesudah nama field.
    for (field in if (possibleRules.isEmpty()) emptyList() else PROVENANCE_FIELDS) {
        var from = 0
        while (true) {
            val i = text.indexOf(field, from)
            if (i < 0) break
            val window = text.substring(i, minOf(text.length, i + 160))
            for (rule in possibleRules) {
                if (!rule.fieldOnly && window.hasBounded(rule.pattern)) {
                    candidates += Candidate(rule, 1000 + rule.priority, field)
                }
            }
            from = i + field.length
        }
    }
    // 2) Seluruh header, token persis; kata ambigu butuh konteks.
    for (rule in possibleRules) {
        if (rule.fieldOnly) continue
        if (rule.needsContext) {
            if (text.hasBoundedNear(rule.pattern, CONTEXT_WORDS, radius = 80)) {
                candidates += Candidate(rule, 500 + rule.priority, "header")
            }
        } else if (text.hasBounded(rule.pattern)) {
            candidates += Candidate(rule, 500 + rule.priority, "header")
        }
    }
    // Sora: konteks khusus (nama orang / kata langit).
    if (text.hasSoraContext()) {
        candidates += Candidate(
            Rule("sora", AiSource.OpenAI, "OpenAI", "Sora", priority = 84),
            500 + 84, "header",
        )
    }
    // Meta di konteks C2PA.
    if (text.hasBoundedNear(
            "meta",
            listOf("c2pa", "claim_generator", "claim generator", "content credentials", "contentcredentials"),
            radius = 64,
        )
    ) {
        candidates += Candidate(
            Rule("meta", AiSource.MetaAI, "Meta AI", "Meta (C2PA)", priority = 72),
            500 + 72, "header",
        )
    }
    val best = candidates.maxByOrNull { it.score }
    if (best != null) {
        return AiDetection(
            source = best.rule.source,
            displayName = best.rule.display,
            evidence = best.rule.evidence,
            confidence = if (best.score >= 1000) {
                AiConfidence.Tinggi
            } else {
                AiConfidence.Sedang
            },
            field = best.field,
        )
    }
    // Structured GB 45438 AIGC declarations are generic unless a provider is actually named.
    when (aigcDeclaration(text)) {
        "1" -> return generic("AIGC metadata")
        "2", "3" -> return AiDetection(AiSource.Generic, "AI", "AIGC metadata", AiConfidence.Rendah, "header")
    }
    if (text.hasBounded("synthid")) return generic("SynthID")
    // 3) Generik IPTC / frasa / C2PA tanpa nama generator.
    if (text.hasBounded("compositewithtrainedalgorithmicmedia")) {
        return generic("compositeWithTrainedAlgorithmicMedia")
    }
    if (text.hasBounded("trainedalgorithmicmedia")) {
        return generic("trainedAlgorithmicMedia")
    }
    if (text.hasBounded("digitalsourcetype") && text.contains("algorithmic")) {
        return generic("digitalSourceType: algorithmic")
    }
    for ((pattern, evidence) in listOf(
        "ai-generated" to "AI-generated",
        "ai generated" to "AI generated",
        "generated by ai" to "Generated by AI",
        "generated with ai" to "Generated with AI",
    )) {
        if (text.hasBounded(pattern)) return generic(evidence)
    }
    if (text.hasBounded("content credentials") || text.hasBounded("contentcredentials")) {
        return generic("Content Credentials")
    }
    if (text.hasBounded("c2pa") && C2PA_CONTEXT.any { text.contains(it) }) {
        return generic("C2PA")
    }
    return null
}

private fun generic(evidence: String) = AiDetection(
    AiSource.Generic, AiSource.Generic.displayName, evidence,
    AiConfidence.Sedang, "header",
)

private val FILE_NAME_HINTS = listOf(
    "seedream" to AiSource.Seedream,
    "seedance" to AiSource.Seedance,
    "muse-image" to AiSource.Muse,
    "muse image" to AiSource.Muse,
    "muse-video" to AiSource.Muse,
    "muse video" to AiSource.Muse,
    "chatgpt image" to AiSource.OpenAI,
    "chatgpt-image" to AiSource.OpenAI,
    "gpt-image" to AiSource.OpenAI,
    "nano-banana" to AiSource.Google,
    "nano banana" to AiSource.Google,
    "gemini-omni" to AiSource.Google,
    "pixverse" to AiSource.PixVerse,
    "z-image" to AiSource.ZImage,
    "qwen-image" to AiSource.Qwen,
    "krea-2" to AiSource.Krea,
    "mai-image" to AiSource.MicrosoftImage,
    "dall-e" to AiSource.OpenAI,
    "midjourney" to AiSource.Midjourney,
    "firefly" to AiSource.AdobeFirefly,
    "ideogram" to AiSource.Ideogram,
    "recraft" to AiSource.Recraft,
    "hailuo" to AiSource.Hailuo,
    "hunyuan" to AiSource.Hunyuan,
)

/**
 * Bukti lemah terakhir: pola nama file unduhan generator. Hanya
 * dipakai pemanggil bila header tidak memberi hasil; keyakinan
 * rendah dan tidak pernah menimpa bukti metadata.
 */
fun detectAiSourceFromFileName(name: String): AiDetection? {
    val n = name.lowercase()
    val normalized = n.replace('_', '-')
    for ((token, source) in FILE_NAME_HINTS) {
        if (normalized.hasBounded(token) || (normalized != n && n.hasBounded(token))) {
            return AiDetection(
                source, source.displayName, "file name: $token",
                AiConfidence.Rendah, "file name",
            )
        }
    }
    return null
}

/** A thumbnail is a compact hint, even at low confidence. Plain camera
 * Content Credentials are not an AI marker by themselves. */
internal fun thumbnailAiDetection(header: AiDetection?, name: String): AiDetection? =
    header?.takeUnless { it.source == AiSource.Generic &&
        it.evidence in setOf("Content Credentials", "C2PA") }
        ?: detectAiSourceFromFileName(name)

/** Model/tool field values only, not prose or prompts; preserve actual case. */
internal fun jsonAiMetadataValues(text: String): List<String> = declaredJson.findAll(text)
    .take(64).map { it.groupValues[2].trim() }.filter { it.isNotEmpty() }.distinct().toList()

private val C2PA_CONTEXT = listOf(
    "claim_generator", "claim generator", "assertion", "manifest",
    "ingredients", "jumbf", "urn:uuid", "c2pa.",
)

private fun String.hasBounded(pattern: String): Boolean {
    var from = 0
    while (true) {
        val i = indexOf(pattern, from)
        if (i < 0) return false
        if (isBoundedAt(i, pattern.length)) return true
        from = i + 1
    }
}

private fun String.isBoundedAt(index: Int, patternLength: Int): Boolean {
    val beforeOk = index == 0 || !this[index - 1].isLetterOrDigit()
    val after = index + patternLength
    val afterOk = after >= length || !this[after].isLetter()
    return beforeOk && afterOk
}

private fun String.hasBoundedNear(word: String, keywords: List<String>, radius: Int): Boolean {
    var from = 0
    while (true) {
        val i = indexOf(word, from)
        if (i < 0) return false
        if (isBoundedAt(i, word.length)) {
            val window = substring(maxOf(0, i - radius), minOf(length, i + word.length + radius))
            if (keywords.any { window.hasBounded(it) }) return true
        }
        from = i + 1
    }
}

private fun String.hasSoraContext(): Boolean {
    val keywords = listOf(
        "generator", "model", "software", "creatortool",
        "generated", "created with", "created by",
        "text-to-video", "text to video", "ai",
    )
    var from = 0
    while (true) {
        val i = indexOf("sora", from)
        if (i < 0) return false
        if (isBoundedAt(i, 4)) {
            val after = i + 4
            val versionSuffix = after < length && (
                this[after].isDigit() ||
                    ((startsWith("-2", after) || startsWith(" 2", after)) &&
                        (after + 2 >= length || !this[after + 2].isDigit()))
                )
            if (versionSuffix) return true
            val window = substring(maxOf(0, i - 64), minOf(length, after + 64))
            if (keywords.any { window.hasBounded(it) }) return true
        }
        from = i + 1
    }
}

/** GB 45438-2025 Annex E: bounded, complete object containing the actual Label,
 * producer and creation ID. A label 1 is a declaration, 2/3 are only possible/suspected.
 * This does not authenticate the producer ID or decode visual watermarks. */
private val aigcObject = Regex("""["']aigc["']\s*:\s*\{([^{}]{1,4096})\}""", RegexOption.IGNORE_CASE)
private val aigcPair = Regex("""["']([a-z][a-z0-9]*)["']\s*:\s*["']([^"'\\]{0,512})["']""", RegexOption.IGNORE_CASE)
internal fun aigcDeclaration(text: String): String? {
    val labels = aigcObject.findAll(text).take(8).mapNotNull { match ->
        val body = match.groupValues[1]
        val pairs = aigcPair.findAll(body).toList()
        if (pairs.isEmpty() || body.substring(0, pairs.first().range.first).isNotBlank() ||
            body.substring(pairs.last().range.last + 1).isNotBlank()) return@mapNotNull null
        if (pairs.zipWithNext().any { (a, b) -> body.substring(a.range.last + 1, b.range.first).trim() != "," }) return@mapNotNull null
        val entries = pairs.map { it.groupValues[1].lowercase() to it.groupValues[2] }
        if (entries.map { it.first }.distinct().size != entries.size) return@mapNotNull null
        val fields = entries.toMap()
        if (fields["contentproducer"].isNullOrBlank() || fields["produceid"].isNullOrBlank()) return@mapNotNull null
        fields["label"]?.takeIf { it in setOf("1", "2", "3") }
    }.distinct().toList()
    return labels.singleOrNull()
}
