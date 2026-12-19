package com.limaraya.raya.data

/**
 * Database label AI Raya, versi 2026-12-19.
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
const val AI_LABEL_DB_VERSION = "2026-12-19"

enum class AiSource(val displayName: String) {
    OpenAI("OpenAI"),
    Google("Gemini"),
    Midjourney("Midjourney"),
    AdobeFirefly("Firefly"),
    StableDiffusion("Stable Diffusion"),
    ComfyUI("ComfyUI"),
    xAI("Grok"),
    MetaAI("Meta AI"),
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
    return detectInLowercase(String(chars))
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
)

private val RULES: List<Rule> = listOf(
    // Seedream/ByteDance — diperiksa dengan prioritas tinggi agar
    // tidak kalah kata ambigu lain di prompt/caption.
    Rule("seedream", AiSource.Seedream, "Seedream", "Seedream", priority = 90),
    Rule("seedance", AiSource.Seedream, "Seedance", "Seedance", priority = 90),
    Rule("bytedance", AiSource.Seedream, "Seedream", "ByteDance", needsContext = true, priority = 70),
    Rule("dreamina", AiSource.Seedream, "Dreamina", "Dreamina", priority = 85),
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
    Rule("synthid", AiSource.Google, "Google AI", "SynthID", priority = 84),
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
    Rule("flux.1", AiSource.Flux, "Flux", "FLUX.1", priority = 84),
    Rule("flux", AiSource.Flux, "Flux", "Flux", needsContext = true, priority = 74),
    Rule("ideogram", AiSource.Ideogram, "Ideogram", "Ideogram", priority = 86),
    Rule("leonardo.ai", AiSource.Leonardo, "Leonardo", "Leonardo.Ai", priority = 86),
    Rule("leonardo ai", AiSource.Leonardo, "Leonardo", "Leonardo AI", priority = 84),
    Rule("recraft", AiSource.Recraft, "Recraft", "Recraft", priority = 86),
    // Video generators
    Rule("runway", AiSource.Runway, "Runway", "Runway", needsContext = true, priority = 80),
    Rule("gen-4", AiSource.Runway, "Runway", "Gen-4", needsContext = true, priority = 78),
    Rule("gen-3", AiSource.Runway, "Runway", "Gen-3", needsContext = true, priority = 78),
    Rule("kling", AiSource.Kling, "Kling", "Kling", needsContext = true, priority = 82),
    Rule("kuaishou", AiSource.Kling, "Kling", "Kuaishou", needsContext = true, priority = 76),
    Rule("pika", AiSource.Pika, "Pika", "Pika", needsContext = true, priority = 80),
    Rule("luma dream machine", AiSource.Luma, "Luma", "Luma Dream Machine", priority = 86),
    Rule("lumalabs", AiSource.Luma, "Luma", "LumaLabs", priority = 84),
    Rule("hailuo", AiSource.Hailuo, "Hailuo", "Hailuo", priority = 86),
    Rule("minimax", AiSource.Hailuo, "Hailuo", "MiniMax", needsContext = true, priority = 78),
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
    "software", "generator", "encoder", "model",
)

private data class Candidate(val rule: Rule, val score: Int, val field: String)

private fun detectInLowercase(text: String): AiDetection? {
    val candidates = ArrayList<Candidate>()
    // 1) Nilai field provenance: jendela sesudah nama field.
    for (field in PROVENANCE_FIELDS) {
        var from = 0
        while (true) {
            val i = text.indexOf(field, from)
            if (i < 0) break
            val window = text.substring(i, minOf(text.length, i + 160))
            for (rule in RULES) {
                if (window.hasBounded(rule.pattern)) {
                    candidates += Candidate(rule, 1000 + rule.priority, field)
                }
            }
            from = i + field.length
        }
    }
    // 2) Seluruh header, token persis; kata ambigu butuh konteks.
    for (rule in RULES) {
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

/**
 * Bukti lemah terakhir: pola nama file unduhan generator. Hanya
 * dipakai pemanggil bila header tidak memberi hasil; keyakinan
 * rendah dan tidak pernah menimpa bukti metadata.
 */
fun detectAiSourceFromFileName(name: String): AiDetection? {
    val n = name.lowercase()
    val weak = listOf(
        "seedream" to AiSource.Seedream,
        "chatgpt image" to AiSource.OpenAI,
        "dall-e" to AiSource.OpenAI,
        "midjourney" to AiSource.Midjourney,
        "firefly" to AiSource.AdobeFirefly,
        "ideogram" to AiSource.Ideogram,
        "recraft" to AiSource.Recraft,
        "hailuo" to AiSource.Hailuo,
        "hunyuan" to AiSource.Hunyuan,
    )
    for ((token, source) in weak) {
        if (n.hasBounded(token)) {
            return AiDetection(
                source, source.displayName, "file name: $token",
                AiConfidence.Rendah, "file name",
            )
        }
    }
    return null
}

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
