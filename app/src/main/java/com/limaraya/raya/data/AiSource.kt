package com.limaraya.raya.data

/**
 * Sumber AI-generated yang dikenali dari metadata header file
 * (C2PA / XMP / IPTC / EXIF teks).
 *
 * [displayName] di enum adalah nama dasar; nama tampil final ada di
 * [AiDetection.displayName] karena satu sumber bisa punya beberapa nama
 * model — mis. Google bisa tampil "Imagen", "Gemini", atau "Google AI"
 * tergantung penanda yang benar-benar ada di metadata.
 */
enum class AiSource(val displayName: String) {
    OpenAI("OpenAI"),
    Google("Gemini"),
    Midjourney("Midjourney"),
    AdobeFirefly("Firefly"),
    StableDiffusion("Stable Diffusion"),
    ComfyUI("ComfyUI"),
    xAI("Grok"),
    MetaAI("Meta AI"),
    Generic("AI"),
}

/**
 * Hasil deteksi: [source] untuk logika, [displayName] untuk UI,
 * [evidence] penanda kanonis yang cocok (string pendek dari daftar pola
 * kita sendiri, bukan salinan metadata file — tidak ada data pribadi
 * yang ikut terbawa).
 */
data class AiDetection(
    val source: AiSource,
    val displayName: String,
    val evidence: String,
)

/**
 * Deteksi dari byte header file (pemanggil membatasi maks 512KB, sama
 * seperti pindai header lain di ExifTrace).
 *
 * Efisiensi: satu kali konversi ke String dengan lowercase ASCII
 * dilakukan sekalian saat menyalin byte ke CharArray — jadi hanya satu
 * CharArray + satu String sebesar header, tanpa salinan lowercase
 * berulang per pola. Byte di atas 0x7F dipertahankan apa adanya
 * (pemetaan Latin-1), sehingga urutan UTF-8 seperti "DALL·E"
 * (0xC2 0xB7) dikenali lewat varian pola tersendiri. Semua pencarian
 * pola sesudahnya memakai indexOf di String yang sama.
 *
 * Batasan jujur: metadata UTF-16 (mis. tag XP Windows) tidak dikenali,
 * dan ini bukan validasi C2PA penuh — hanya penanda teks di header.
 */
fun detectAiSource(header: ByteArray, length: Int = header.size): AiDetection? {
    val n = length.coerceIn(0, header.size)
    if (n == 0) return null
    val chars = CharArray(n)
    for (i in 0 until n) {
        var c = header[i].toInt() and 0xFF
        if (c in 65..90) c += 32 // A-Z -> a-z, sisanya apa adanya
        chars[i] = c.toChar()
    }
    return detectInLowercase(String(chars))
}

/** Varian untuk pemanggil yang sudah punya string metadata. */
fun detectAiSourceFromText(text: String): AiDetection? =
    if (text.isEmpty()) null else detectInLowercase(text.lowercase())

/**
 * Urutan pemeriksaan: sumber spesifik dulu, generik terakhir. Bila
 * metadata menyebut lebih dari satu generator (mis. hasil Midjourney
 * yang diedit Firefly), yang menang adalah yang lebih dulu di urutan
 * ini — bukan yang posisinya paling awal di file.
 */
private fun detectInLowercase(text: String): AiDetection? {
    // --- OpenAI: ChatGPT / DALL·E / GPT Image / Sora ---
    text.firstBounded(
        "openai" to "OpenAI",
        "chatgpt" to "ChatGPT",
        "dall-e" to "DALL·E",
        "dall·e" to "DALL·E",
        // Varian byte UTF-8 "DALL·E" setelah pemetaan Latin-1 di atas
        // (huruf besar untuk jalur ByteArray, huruf kecil bila string
        // yang sama masuk lewat detectAiSourceFromText).
        "dallÂ·e" to "DALL·E",
        "dallâ·e" to "DALL·E",
        "gpt-image" to "GPT Image",
        "gpt image" to "GPT Image",
    )?.let { return AiDetection(AiSource.OpenAI, AiSource.OpenAI.displayName, it) }
    if (text.hasSoraContext()) {
        return AiDetection(AiSource.OpenAI, AiSource.OpenAI.displayName, "Sora")
    }

    // --- Google: Imagen lebih spesifik daripada Gemini bila keduanya
    // disebut (aplikasi Gemini memakai model Imagen); SynthID adalah
    // watermark Google, tampil sebagai Google AI bila tanpa nama model.
    // "google" saja TIDAK cukup — foto kamera Google Pixel bukan AI.
    if (text.hasBounded("imagen")) return AiDetection(AiSource.Google, "Imagen", "Imagen")
    if (text.hasBounded("gemini")) return AiDetection(AiSource.Google, "Gemini", "Gemini")
    if (text.hasBounded("synthid")) return AiDetection(AiSource.Google, "Google AI", "SynthID")
    text.firstBounded(
        "google ai" to "Google AI",
        "google deepmind" to "Google DeepMind",
    )?.let { return AiDetection(AiSource.Google, "Google AI", it) }

    // --- Midjourney ---
    if (text.hasBounded("midjourney")) {
        return AiDetection(AiSource.Midjourney, AiSource.Midjourney.displayName, "Midjourney")
    }

    // --- Adobe Firefly. Photoshop/Lightroom saja bukan AI: keduanya
    // sengaja tidak ada di daftar pola; hasil Generative Fill tetap
    // tertangkap lewat penanda Firefly atau IPTC/C2PA generik di bawah.
    text.firstBounded(
        "adobe firefly" to "Adobe Firefly",
        "firefly" to "Firefly",
    )?.let { return AiDetection(AiSource.AdobeFirefly, AiSource.AdobeFirefly.displayName, it) }

    // --- ComfyUI sebelum Stable Diffusion: workflow ComfyUI sering
    // menyebut model Stable Diffusion, tapi alatnya adalah ComfyUI.
    text.firstBounded(
        "comfyui" to "ComfyUI",
        "comfy ui" to "ComfyUI",
    )?.let { return AiDetection(AiSource.ComfyUI, AiSource.ComfyUI.displayName, it) }

    // --- Stable Diffusion / AUTOMATIC1111 ---
    text.firstBounded(
        "stable diffusion" to "Stable Diffusion",
        "stable-diffusion" to "Stable Diffusion",
        "stablediffusion" to "Stable Diffusion",
        "automatic1111" to "AUTOMATIC1111",
    )?.let {
        return AiDetection(AiSource.StableDiffusion, AiSource.StableDiffusion.displayName, it)
    }

    // --- xAI / Grok: kata utuh saja, substring acak tidak dihitung.
    text.firstBounded(
        "x.ai" to "xAI",
        "xai" to "xAI",
        "grok" to "Grok",
    )?.let { return AiDetection(AiSource.xAI, AiSource.xAI.displayName, it) }

    // --- Meta AI. "meta" saja bukan Meta AI (kata metadata, caption,
    // dsb.); harus frasa eksplisit atau "meta" sebagai nama generator
    // di konteks C2PA.
    text.firstBounded(
        "imagine with meta" to "Imagine with Meta AI",
        "meta ai" to "Meta AI",
        "meta.ai" to "Meta AI",
        "meta imagine" to "Meta Imagine",
    )?.let { return AiDetection(AiSource.MetaAI, AiSource.MetaAI.displayName, it) }
    if (text.hasBoundedNear(
            "meta",
            listOf("c2pa", "claim_generator", "claim generator", "content credentials", "contentcredentials"),
            radius = 64,
        )
    ) {
        return AiDetection(AiSource.MetaAI, AiSource.MetaAI.displayName, "Meta (C2PA)")
    }

    // --- Generik IPTC DigitalSourceType ---
    // composite diperiksa duluan: ia mengandung trainedAlgorithmicMedia
    // sebagai substring, evidence-nya harus yang lebih tepat.
    if (text.hasBounded("compositewithtrainedalgorithmicmedia")) {
        return AiDetection(AiSource.Generic, AiSource.Generic.displayName, "compositeWithTrainedAlgorithmicMedia")
    }
    if (text.hasBounded("trainedalgorithmicmedia")) {
        return AiDetection(AiSource.Generic, AiSource.Generic.displayName, "trainedAlgorithmicMedia")
    }
    if (text.hasBounded("digitalsourcetype") && text.contains("algorithmic")) {
        return AiDetection(AiSource.Generic, AiSource.Generic.displayName, "digitalSourceType: algorithmic")
    }

    // --- Generik frasa label AI ---
    text.firstBounded(
        "ai-generated" to "AI-generated",
        "ai generated" to "AI generated",
        "generated by ai" to "Generated by AI",
        "generated with ai" to "Generated with AI",
    )?.let { return AiDetection(AiSource.Generic, AiSource.Generic.displayName, it) }

    // --- Generik C2PA / Content Credentials tanpa nama generator ---
    // "c2pa" 4 byte saja tidak cukup: di data piksel terkompresi,
    // urutan byte acak itu bisa muncul kebetulan. Manifest C2PA asli
    // selalu membawa konteks assertion/claim_generator/manifest,
    // jadi konteks itu yang disyaratkan.
    if (text.hasBounded("content credentials") || text.hasBounded("contentcredentials")) {
        return AiDetection(AiSource.Generic, AiSource.Generic.displayName, "Content Credentials")
    }
    if (text.hasBounded("c2pa") && C2PA_CONTEXT.any { text.contains(it) }) {
        return AiDetection(AiSource.Generic, AiSource.Generic.displayName, "C2PA")
    }

    return null
}

private val C2PA_CONTEXT = listOf(
    "claim_generator",
    "claim generator",
    "assertion",
    "manifest",
    "ingredients",
    "jumbf",
    "urn:uuid",
    "c2pa.",
)

/**
 * Pola cocok sebagai kata/frasa utuh: karakter sebelumnya bukan huruf
 * atau digit, karakter sesudahnya bukan huruf. Digit sesudah pola
 * diizinkan supaya nama model berversi tetap kena ("imagen3",
 * "grok4", "sora2"), sedangkan huruf sesudahnya berarti pola hanya
 * substring kata lain ("soraya", "grokking") dan ditolak.
 */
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

/** Evidence pola pertama (sesuai urutan daftar) yang cocok, atau null. */
private fun String.firstBounded(vararg patterns: Pair<String, String>): String? {
    for ((pattern, evidence) in patterns) {
        if (hasBounded(pattern)) return evidence
    }
    return null
}

/** Kata utuh [word] yang di sekitarnya (radius karakter) ada kata kunci konteks. */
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

/**
 * "sora" hanya dihitung dengan konteks generator/model: nama orang,
 * kata bahasa Jepang untuk langit, dan substring nama lain ("Soraya")
 * adalah foto kamera biasa. Konteks yang diterima: akhiran versi model
 * (sora2 / sora-2 / sora 2) atau kata kunci generator di sekitarnya.
 */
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
            // "sora2" / "sora-2" / "sora 2" adalah nama model; guard
            // digit sesudahnya supaya "Foto Sora 2024" tidak ikut kena.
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
