package com.limaraya.raya.data

/**
 * Logika murni editor foto Raya: penyesuaian warna, filter film, dan crop.
 *
 * File ini sengaja TIDAK memakai API Android (tanpa android.graphics) supaya
 * seluruh logika bisa diuji unit test JVM biasa. Renderer (Compose/Canvas/
 * Bitmap) tinggal mengambil [FloatArray] dari [colorMatrixFor] dan
 * memasangnya ke ColorMatrix Android apa adanya.
 *
 * Format matriks: 4x5 row-major, 20 elemen, persis format ColorMatrix
 * Android:
 *
 *     R' = m[0]*R  + m[1]*G  + m[2]*B  + m[3]*A  + m[4]
 *     G' = m[5]*R  + m[6]*G  + m[7]*B  + m[8]*A  + m[9]
 *     B' = m[10]*R + m[11]*G + m[12]*B + m[13]*A + m[14]
 *     A' = m[15]*R + m[16]*G + m[17]*B + m[18]*A + m[19]
 *
 * Nilai RGB dalam skala 0..255 (offset matriks juga dalam skala itu).
 * Baris alpha selalu identitas (0,0,0,1,0) dan kolom alpha pada baris RGB
 * selalu 0: editor ini tidak pernah mengubah alpha.
 *
 * Matriks di katalog dibuat sendiri; bukan LUT atau simulasi film resmi.
 * Nama dan ID lama dipertahankan untuk kompatibilitas.
 */

/**
 * Penyesuaian manual editor.
 *
 * Rentang yang diharapkan:
 * - [brightness], [contrast], [saturation], [warmth], [tint], [highlights],
 *   [shadows], [sharpness]: -1f..1f, 0f = netral.
 * - [vignette], [grain], [fade]: 0f..1f, 0f = mati.
 * - [filterIntensity]: 0f..1f, 0f = filter tidak berpengaruh sama sekali.
 * - Grain size/roughness, light leak, border, glow and halation use 0..1.
 * - Leak side is left for nonpositive values, right for positive. Leak color
 *   blends from cool (-1) to warm (+1). Timestamp requires explicit text.
 * - Exposure, white/black endpoints and RGB gains are -1..1. [colorGrade]
 *   is a separate nonlinear pass applied after the matrix.
 *
 * Nilai di luar rentang (atau NaN) tidak ditolak di sini; [colorMatrixFor]
 * yang men-clamp/sanitasi, supaya slider UI yang overshoot sesaat tidak
 * membuat editor crash.
 *
 * [warmth] positif = lebih hangat (merah naik, biru turun), negatif = lebih
 * dingin. [tint] positif = ke magenta (hijau turun), negatif = ke hijau.
 *
 * Yang masuk matriks warna: brightness, contrast, saturation, warmth, tint,
 * highlights, shadows, dan fade (sebagian, lihat catatan di [colorMatrixFor]).
 * Yang TIDAK masuk matriks dan harus ditangani renderer secara spasial:
 * [sharpness] (konvolusi), [vignette] (gradien radial), [grain] (noise).
 */
data class EditAdjustments(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val sharpness: Float = 0f,
    val vignette: Float = 0f,
    val grain: Float = 0f,
    val fade: Float = 0f,
    val filterId: String? = null,
    val filterIntensity: Float = 1f,
    val grainOverride: Float? = null,
    val grainSize: Float = 0.5f,
    val grainRoughness: Float = 0.5f,
    val lightLeak: Float = 0f,
    val lightLeakSide: Float = 0f,
    val lightLeakColor: Float = 0f,
    val glow: Float = 0f,
    val halation: Float = 0f,
    val timestamp: Boolean = false,
    val timestampText: String? = null,
    val border: Float = 0f,
    val exposure: Float = 0f,
    val whites: Float = 0f,
    val blacks: Float = 0f,
    val redBalance: Float = 0f,
    val greenBalance: Float = 0f,
    val blueBalance: Float = 0f,
    val colorGrade: ColorGrade = ColorGrade(),
)

/**
 * Satu filter film.
 *
 * [matrix] adalah matriks warna 4x5 (20 elemen) filter ini pada intensitas
 * penuh, TANPA komponen fade: fade filter disimpan terpisah di [fade] dan
 * baru digabung oleh [colorMatrixFor] (lihat keputusannya di sana).
 * [grain] dan [vignette] adalah nilai bawaan yang disarankan untuk renderer,
 * idealnya diskalakan [EditAdjustments.filterIntensity] oleh pemanggil;
 * keduanya tidak pernah masuk matriks warna.
 *
 * equals/hashCode ditulis manual karena [matrix] adalah [FloatArray]:
 * perbandingan harus berdasarkan isi, bukan referensi.
 */
data class FilmFilter(
    val id: String,
    val name: String,
    val family: String,
    val descriptionEn: String,
    val descriptionId: String,
    val matrix: FloatArray,
    val grain: Float,
    val vignette: Float,
    val fade: Float,
    /** Recipe settings written into the editor tools on selection; see [LookRecipe]. */
    val recipe: LookRecipe? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is FilmFilter) return false
        return id == other.id &&
            name == other.name &&
            family == other.family &&
            descriptionEn == other.descriptionEn &&
            descriptionId == other.descriptionId &&
            matrix.contentEquals(other.matrix) &&
            grain == other.grain &&
            vignette == other.vignette &&
            fade == other.fade &&
            recipe == other.recipe
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + family.hashCode()
        result = 31 * result + descriptionEn.hashCode()
        result = 31 * result + descriptionId.hashCode()
        result = 31 * result + matrix.contentHashCode()
        result = 31 * result + grain.hashCode()
        result = 31 * result + vignette.hashCode()
        result = 31 * result + fade.hashCode()
        result = 31 * result + recipe.hashCode()
        return result
    }

    override fun toString(): String =
        "FilmFilter(id=$id, name=$name, family=$family, " +
            "matrix=${matrix.contentToString()}, grain=$grain, " +
            "vignette=$vignette, fade=$fade)"
}

object FilmFilters {
    private val legacy: List<FilmFilter> = listOf(
        // --- Keluarga Fujiyama ---
        FilmFilter(
            id = "fujiyama-vivid",
            name = "Fujiyama Vivid",
            family = "Fujiyama",
            descriptionEn = "Punchy, saturated slide-film colour with crisp greens and blues.",
            descriptionId = "Warna film slide yang jenuh dan nendang, hijau dan biru terasa segar.",
            matrix = chain(
                saturationMatrix(1.45f),
                contrastMatrix(1.12f),
                gainOffsetMatrix(rGain = 1.02f, gGain = 1.04f, bGain = 1.03f),
            ),
            grain = 0.12f,
            vignette = 0.18f,
            fade = 0.05f,
        ),
        FilmFilter(
            id = "fujiyama-soft",
            name = "Fujiyama Soft",
            family = "Fujiyama",
            descriptionEn = "Gentle, natural colour with soft contrast, kind to skin.",
            descriptionId = "Warna lembut dan natural dengan kontras halus, ramah di kulit.",
            matrix = chain(
                saturationMatrix(0.92f),
                contrastMatrix(0.92f),
                gainOffsetMatrix(
                    rGain = 1.02f, gGain = 1.01f, bGain = 0.99f,
                    rOffset = 3f, bOffset = -2f,
                ),
            ),
            grain = 0.18f,
            vignette = 0.12f,
            fade = 0.12f,
        ),
        FilmFilter(
            id = "fujiyama-chrome",
            name = "Fujiyama Chrome",
            family = "Fujiyama",
            descriptionEn = "Faded, low-contrast look with a green-brown cast, like an old print.",
            descriptionId = "Pudar dan kontras rendah dengan semburat hijau-cokelat, seperti cetakan lama.",
            matrix = chain(
                saturationMatrix(0.68f),
                contrastMatrix(0.82f),
                // Semburat hijau-cokelat: hijau diangkat, biru ditekan,
                // sedikit hijau bocor ke kanal merah.
                crossMatrix(
                    rRow = floatArrayOf(0.98f, 0.04f, 0f),
                    gRow = floatArrayOf(0.02f, 1.03f, 0f),
                    bRow = floatArrayOf(0f, 0.03f, 0.86f),
                    offsets = floatArrayOf(6f, 8f, -2f),
                ),
            ),
            grain = 0.28f,
            vignette = 0.22f,
            fade = 0.35f,
        ),
        FilmFilter(
            id = "fujiyama-mono",
            name = "Fujiyama Mono",
            family = "Fujiyama",
            descriptionEn = "Soft monochrome with gentle contrast and open shadows.",
            descriptionId = "Monokrom lembut dengan kontras halus dan bayangan yang terbuka.",
            matrix = monoMatrix(contrast = 0.92f, extraOffset = 6f),
            grain = 0.22f,
            vignette = 0.15f,
            fade = 0.15f,
        ),

        // --- Keluarga Leika ---
        FilmFilter(
            id = "leika-cinema",
            name = "Leika Cinema",
            family = "Leika",
            descriptionEn = "Cinematic contrast, deep reds, and cool shadows.",
            descriptionId = "Kontras sinematik, merah yang dalam, dan bayangan yang dingin.",
            matrix = chain(
                saturationMatrix(1.05f),
                contrastMatrix(1.22f),
                // Split tone versi matriks afin: merah diperkuat di highlight
                // (gain besar, offset negatif), biru diangkat di bayangan
                // (gain kecil, offset positif). Di tengah keduanya bertemu.
                gainOffsetMatrix(
                    rGain = 1.10f, gGain = 0.99f, bGain = 0.96f,
                    rOffset = -10f, gOffset = 0f, bOffset = 14f,
                ),
            ),
            grain = 0.15f,
            vignette = 0.30f,
            fade = 0.08f,
        ),
        FilmFilter(
            id = "leika-mono",
            name = "Leika Mono",
            family = "Leika",
            descriptionEn = "Dense, dramatic monochrome with deep blacks.",
            descriptionId = "Monokrom pekat dan dramatis dengan hitam yang dalam.",
            matrix = monoMatrix(contrast = 1.30f, extraOffset = -6f),
            grain = 0.25f,
            vignette = 0.35f,
            fade = 0.04f,
        ),

        // --- Keluarga Kodok ---
        FilmFilter(
            id = "kodok-portrait",
            name = "Kodok Portrait",
            family = "Kodok",
            descriptionEn = "Warm, soft portrait colour that flatters skin tones.",
            descriptionId = "Warna potret yang hangat dan lembut, menyanjung warna kulit.",
            matrix = chain(
                saturationMatrix(0.96f),
                contrastMatrix(0.94f),
                // Kulit hangat: merah diangkat, sedikit merah bocor ke hijau,
                // biru ditekan.
                crossMatrix(
                    rRow = floatArrayOf(1.07f, 0f, 0f),
                    gRow = floatArrayOf(0.03f, 1.00f, 0f),
                    bRow = floatArrayOf(0f, 0f, 0.92f),
                    offsets = floatArrayOf(6f, 2f, -4f),
                ),
            ),
            grain = 0.14f,
            vignette = 0.10f,
            fade = 0.10f,
        ),
        FilmFilter(
            id = "kodok-gold",
            name = "Kodok Gold",
            family = "Kodok",
            descriptionEn = "Golden, sun-warmed colour with glowing highlights.",
            descriptionId = "Warna keemasan hangat matahari dengan highlight yang berpendar.",
            matrix = chain(
                saturationMatrix(1.18f),
                contrastMatrix(1.05f),
                gainOffsetMatrix(
                    rGain = 1.12f, gGain = 1.03f, bGain = 0.82f,
                    rOffset = 8f, gOffset = 2f, bOffset = -8f,
                ),
            ),
            grain = 0.20f,
            vignette = 0.20f,
            fade = 0.12f,
        ),
        FilmFilter(
            id = "kodok-vivid",
            name = "Kodok Vivid",
            family = "Kodok",
            descriptionEn = "Warm, saturated colour with bold reds and yellows.",
            descriptionId = "Warna jenuh yang hangat dengan merah dan kuning yang berani.",
            matrix = chain(
                saturationMatrix(1.38f),
                contrastMatrix(1.10f),
                gainOffsetMatrix(
                    rGain = 1.05f, gGain = 1.00f, bGain = 1.04f,
                    rOffset = 4f, bOffset = -2f,
                ),
            ),
            grain = 0.10f,
            vignette = 0.15f,
            fade = 0.03f,
        ),

        // --- Look suasana Limaraya ---
        FilmFilter(
            id = "senja",
            name = "Senja",
            family = "Limaraya",
            descriptionEn = "Golden-hour glow: warm light, long shadows, rich sky.",
            descriptionId = "Pendaran golden hour: cahaya hangat, bayangan panjang, langit kaya warna.",
            matrix = chain(
                saturationMatrix(1.22f),
                contrastMatrix(1.06f),
                gainOffsetMatrix(
                    rGain = 1.16f, gGain = 1.02f, bGain = 0.78f,
                    rOffset = 10f, gOffset = 2f, bOffset = -10f,
                ),
            ),
            grain = 0.12f,
            vignette = 0.28f,
            fade = 0.08f,
        ),
        FilmFilter(
            id = "hujan",
            name = "Hujan",
            family = "Limaraya",
            descriptionEn = "Cold, rainy blue with muted colour and soft light.",
            descriptionId = "Biru dingin sehabis hujan, warna diredam dan cahaya melembut.",
            matrix = chain(
                saturationMatrix(0.78f),
                contrastMatrix(0.96f),
                gainOffsetMatrix(
                    rGain = 0.88f, gGain = 0.98f, bGain = 1.14f,
                    rOffset = -4f, gOffset = 2f, bOffset = 8f,
                ),
            ),
            grain = 0.18f,
            vignette = 0.22f,
            fade = 0.18f,
        ),
        FilmFilter(
            id = "arsip",
            name = "Arsip",
            family = "Limaraya",
            descriptionEn = "Faded vintage archive print with a sepia lean and heavy grain.",
            descriptionId = "Cetakan arsip vintage yang pudar, condong sepia, grain terasa.",
            matrix = chain(
                // Cross-talk sepia buatan sendiri, lalu diredam saturasi dan
                // kontrasnya; lift hitamnya datang dari fade bawaan filter.
                crossMatrix(
                    rRow = floatArrayOf(0.85f, 0.18f, 0.02f),
                    gRow = floatArrayOf(0.12f, 0.78f, 0.05f),
                    bRow = floatArrayOf(0.05f, 0.12f, 0.62f),
                    offsets = floatArrayOf(6f, 4f, 0f),
                ),
                saturationMatrix(0.72f),
                contrastMatrix(0.85f),
            ),
            grain = 0.38f,
            vignette = 0.30f,
            fade = 0.45f,
        ),
    ) + generatedFilters()

    /**
     * Keluarga filter lanjutan: resep matriks buatan sendiri (bukan LUT
     * proprietary unduhan). Tiap keluarga punya kode urut (FJ-5, LK-3,
     * KD-4, AG-1, IL-1, SS-1, PO-1, LM-1) untuk drill-down di editor.
     * Lisensi: kode Raya sendiri; tidak ada aset pihak ketiga.
     */
    private fun generatedFilters(): List<FilmFilter> {
        fun f(
            id: String, name: String, family: String,
            sat: Float, con: Float,
            rG: Float = 1f, gG: Float = 1f, bG: Float = 1f,
            rO: Float = 0f, gO: Float = 0f, bO: Float = 0f,
            grain: Float = 0.15f, vig: Float = 0.18f, fade: Float = 0.08f,
            en: String, idn: String,
        ) = FilmFilter(
            id = id, name = name, family = family,
            descriptionEn = en, descriptionId = idn,
            matrix = chain(
                saturationMatrix(sat), contrastMatrix(con),
                gainOffsetMatrix(rG, gG, bG, rO, gO, bO),
            ),
            grain = grain, vignette = vig, fade = fade,
        )
        fun mono(
            id: String, name: String, family: String,
            con: Float, off: Float, grain: Float, vig: Float, fade: Float,
            en: String, idn: String,
        ) = FilmFilter(
            id = id, name = name, family = family,
            descriptionEn = en, descriptionId = idn,
            matrix = monoMatrix(contrast = con, extraOffset = off),
            grain = grain, vignette = vig, fade = fade,
        )
        return listOf(
            // Fujiyama lanjutan
            f("fj-5", "FJ-5 Provia-ish", "Fujiyama", 1.25f, 1.08f, 1.0f, 1.03f, 1.05f, grain = 0.08f, vig = 0.12f, fade = 0.02f, en = "Clean slide colour, honest blues.", idn = "Warna slide bersih, biru jujur."),
            f("fj-6", "FJ-6 Astia-ish", "Fujiyama", 0.95f, 0.95f, 1.03f, 1.0f, 0.98f, 3f, 0f, -2f, grain = 0.14f, vig = 0.10f, fade = 0.10f, en = "Soft portrait slide, gentle skin.", idn = "Slide potret lembut, kulit halus."),
            f("fj-7", "FJ-7 Natura", "Fujiyama", 1.10f, 1.0f, 1.02f, 1.05f, 0.96f, 0f, 3f, -3f, grain = 0.22f, vig = 0.20f, fade = 0.12f, en = "Night-friendly greens, warm lamps.", idn = "Hijau ramah malam, lampu hangat."),
            f("fj-8", "FJ-8 Classic", "Fujiyama", 0.85f, 1.05f, 0.98f, 1.02f, 0.94f, 4f, 5f, -2f, grain = 0.26f, vig = 0.24f, fade = 0.22f, en = "Muted classic negative feel.", idn = "Rasa negatif klasik yang diredam."),
            f("fj-9", "FJ-9 Eterna-ish", "Fujiyama", 0.80f, 0.90f, 0.99f, 1.01f, 1.0f, 2f, 2f, 2f, grain = 0.10f, vig = 0.08f, fade = 0.14f, en = "Flat cinema colour, easy to grade.", idn = "Warna sinema datar, enak di-grade."),
            mono("fj-10", "FJ-10 Acros-ish", "Fujiyama", 1.12f, 2f, 0.20f, 0.20f, 0.08f, en = "Fine-grain mono, rich midtones.", idn = "Mono grain halus, midtone kaya."),
            // Leika lanjutan
            f("lk-3", "LK-3 Summi", "Leika", 1.08f, 1.15f, 1.04f, 1.0f, 0.98f, -4f, 0f, 4f, grain = 0.12f, vig = 0.26f, fade = 0.04f, en = "Crisp contrast, deep shadows.", idn = "Kontras tegas, bayangan dalam."),
            f("lk-4", "LK-4 Nocti", "Leika", 0.92f, 1.18f, 1.02f, 0.98f, 1.04f, -6f, -2f, 8f, grain = 0.24f, vig = 0.38f, fade = 0.06f, en = "Night street look, glowing lights.", idn = "Look jalanan malam, lampu berpendar."),
            mono("lk-5", "LK-5 Mono Rich", "Leika", 1.20f, -2f, 0.28f, 0.32f, 0.05f, en = "Rich mono, inky blacks.", idn = "Mono pekat, hitam tinta."),
            mono("lk-6", "LK-6 Mono Soft", "Leika", 1.02f, 6f, 0.18f, 0.18f, 0.12f, en = "Soft mono for portraits.", idn = "Mono lembut untuk potret."),
            f("lk-7", "LK-7 Reportage", "Leika", 0.98f, 1.10f, 1.0f, 1.0f, 1.0f, grain = 0.30f, vig = 0.22f, fade = 0.10f, en = "Honest reportage colour.", idn = "Warna reportase apa adanya."),
            f("lk-8", "LK-8 Velvet", "Leika", 1.02f, 0.94f, 1.05f, 1.0f, 0.95f, 5f, 1f, -4f, grain = 0.16f, vig = 0.28f, fade = 0.16f, en = "Velvet warmth, soft edges.", idn = "Hangat beludru, tepi lembut."),
            // Kodok lanjutan
            f("kd-4", "KD-4 Ektar-ish", "Kodok", 1.42f, 1.12f, 1.04f, 1.0f, 1.06f, grain = 0.06f, vig = 0.14f, fade = 0.02f, en = "Vivid landscape colour.", idn = "Warna lanskap yang hidup."),
            f("kd-5", "KD-5 Portra-ish 160", "Kodok", 0.94f, 0.92f, 1.04f, 1.01f, 0.96f, 4f, 1f, -3f, grain = 0.12f, vig = 0.08f, fade = 0.12f, en = "Fine portrait negative.", idn = "Negatif potret halus."),
            f("kd-6", "KD-6 Portra-ish 800", "Kodok", 1.0f, 0.96f, 1.06f, 1.02f, 0.94f, 5f, 2f, -5f, grain = 0.30f, vig = 0.16f, fade = 0.14f, en = "Fast film grain, warm skin.", idn = "Grain film cepat, kulit hangat."),
            f("kd-7", "KD-7 Tri-ish", "Kodok", 0.30f, 1.14f, 1.02f, 1.0f, 0.98f, grain = 0.26f, vig = 0.20f, fade = 0.06f, en = "Near-mono with a hint of colour.", idn = "Nyaris mono, sisa warna tipis."),
            f("kd-8", "KD-8 Gold 200-ish", "Kodok", 1.16f, 1.02f, 1.10f, 1.02f, 0.86f, 7f, 2f, -7f, grain = 0.20f, vig = 0.18f, fade = 0.12f, en = "Sunny consumer film gold.", idn = "Emas film konsumen cerah."),
            f("kd-9", "KD-9 Vision-ish", "Kodok", 0.88f, 0.94f, 1.0f, 1.01f, 1.03f, 2f, 2f, 4f, grain = 0.18f, vig = 0.14f, fade = 0.16f, en = "Motion-picture negative calm.", idn = "Tenang negatif film sinema."),
            // Agpa
            f("ag-1", "AG-1 Vista-ish", "Agpa", 1.20f, 1.06f, 1.06f, 1.0f, 0.94f, 4f, 0f, -4f, grain = 0.18f, vig = 0.16f, fade = 0.08f, en = "Warm consumer colour, red-leaning.", idn = "Warna konsumen hangat, condong merah."),
            f("ag-2", "AG-2 Ultra-ish", "Agpa", 1.30f, 1.10f, 1.05f, 1.02f, 1.0f, grain = 0.14f, vig = 0.18f, fade = 0.05f, en = "Punchy holiday colour.", idn = "Warna liburan yang nendang."),
            f("ag-3", "AG-3 Optima-ish", "Agpa", 1.05f, 1.0f, 1.03f, 1.0f, 0.97f, 3f, 0f, -2f, grain = 0.20f, vig = 0.14f, fade = 0.10f, en = "Everyday balanced colour.", idn = "Warna harian seimbang."),
            mono("ag-4", "AG-4 Scala-ish", "Agpa", 1.16f, 0f, 0.22f, 0.24f, 0.06f, en = "Slide mono, bright whites.", idn = "Mono slide, putih terang."),
            f("ag-5", "AG-5 Faded", "Agpa", 0.72f, 0.88f, 1.04f, 1.0f, 0.92f, 8f, 5f, -2f, grain = 0.32f, vig = 0.26f, fade = 0.34f, en = "Expired roll, faded warmth.", idn = "Roll kedaluwarsa, hangat pudar."),
            f("ag-6", "AG-6 Neon", "Agpa", 1.35f, 1.14f, 1.02f, 0.98f, 1.10f, -2f, 0f, 6f, grain = 0.16f, vig = 0.30f, fade = 0.04f, en = "Neon nights, electric blues.", idn = "Malam neon, biru elektrik."),
            // Ilpord mono
            mono("il-1", "IL-1 HP-ish", "Ilpord", 1.08f, 3f, 0.24f, 0.18f, 0.08f, en = "Classic press mono.", idn = "Mono pers klasik."),
            mono("il-2", "IL-2 Delta-ish", "Ilpord", 1.04f, 5f, 0.14f, 0.14f, 0.10f, en = "Smooth modern mono.", idn = "Mono modern yang halus."),
            mono("il-3", "IL-3 Pan-ish", "Ilpord", 1.22f, -4f, 0.20f, 0.26f, 0.04f, en = "High-contrast pan mono.", idn = "Mono pan kontras tinggi."),
            mono("il-4", "IL-4 SFX-ish", "Ilpord", 1.14f, 8f, 0.28f, 0.30f, 0.12f, en = "Bright high-contrast grey.", idn = "Kelabu terang berkontras tinggi."),
            mono("il-5", "IL-5 Soft", "Ilpord", 0.94f, 8f, 0.18f, 0.12f, 0.18f, en = "Soft grey portrait mono.", idn = "Mono abu lembut untuk potret."),
            mono("il-6", "IL-6 Push", "Ilpord", 1.34f, -8f, 0.36f, 0.36f, 0.02f, en = "Hard contrast with dark grey tones.", idn = "Kontras tegas, nada kelabu gelap."),
            // Sinestill
            f("ss-1", "SS-1 800T-ish", "Sinestill", 1.02f, 1.04f, 0.96f, 1.0f, 1.10f, -2f, 0f, 8f, grain = 0.24f, vig = 0.24f, fade = 0.08f, en = "Cool tungsten night colour.", idn = "Warna tungsten malam yang dingin."),
            f("ss-2", "SS-2 50D-ish", "Sinestill", 1.08f, 1.02f, 1.04f, 1.02f, 0.96f, 3f, 1f, -3f, grain = 0.10f, vig = 0.12f, fade = 0.06f, en = "Daylight cinema calm.", idn = "Tenang sinema siang."),
            f("ss-3", "SS-3 400D-ish", "Sinestill", 1.12f, 1.05f, 1.06f, 1.01f, 0.95f, 4f, 1f, -4f, grain = 0.18f, vig = 0.16f, fade = 0.08f, en = "Warm daylight, gentle glow.", idn = "Siang hangat, pendaran lembut."),
            f("ss-4", "SS-4 Redscale", "Sinestill", 1.10f, 1.08f, 1.28f, 0.86f, 0.62f, 14f, -4f, -14f, grain = 0.28f, vig = 0.28f, fade = 0.10f, en = "Redscale fire tones.", idn = "Nada api redscale."),
            f("ss-5", "SS-5 Bleach", "Sinestill", 0.62f, 1.24f, 1.02f, 1.0f, 1.02f, -4f, -2f, 2f, grain = 0.22f, vig = 0.26f, fade = 0.03f, en = "Bleach-bypass grit.", idn = "Kasar bleach-bypass."),
            f("ss-6", "SS-6 Teal", "Sinestill", 1.06f, 1.12f, 0.94f, 1.04f, 1.08f, -6f, 2f, 6f, grain = 0.16f, vig = 0.30f, fade = 0.05f, en = "Cyan tint with crisp contrast.", idn = "Rona sian dengan kontras tegas."),
            // Polaris instant
            f("po-1", "PO-1 Instant", "Polaris", 1.05f, 0.96f, 1.05f, 1.01f, 0.95f, 6f, 3f, -3f, grain = 0.12f, vig = 0.20f, fade = 0.20f, en = "Instant print softness.", idn = "Lembut cetakan instan."),
            f("po-2", "PO-2 SX-ish", "Polaris", 0.92f, 0.92f, 1.03f, 1.02f, 0.97f, 8f, 6f, 0f, grain = 0.16f, vig = 0.24f, fade = 0.28f, en = "Dreamy instant fade.", idn = "Pudar instan seperti mimpi."),
            f("po-3", "PO-3 Spectra-ish", "Polaris", 1.14f, 1.0f, 1.02f, 1.0f, 1.02f, 4f, 2f, 2f, grain = 0.10f, vig = 0.16f, fade = 0.14f, en = "Wide instant colour.", idn = "Warna instan lebar."),
            f("po-4", "PO-4 Duochrome", "Polaris", 0.55f, 1.06f, 0.90f, 1.0f, 1.22f, 0f, 4f, 12f, grain = 0.18f, vig = 0.28f, fade = 0.12f, en = "Blue duochrome instant.", idn = "Instan duochrome biru."),
            mono("po-5", "PO-5 Mono Instant", "Polaris", 1.0f, 7f, 0.16f, 0.26f, 0.20f, en = "Instant mono, soft blacks.", idn = "Mono instan, hitam lembut."),
            f("po-6", "PO-6 Expired", "Polaris", 0.78f, 0.86f, 1.08f, 1.03f, 0.90f, 12f, 8f, -4f, grain = 0.24f, vig = 0.32f, fade = 0.40f, en = "Expired instant, milky fade.", idn = "Instan kedaluwarsa, pudar susu."),
            // Limaraya lanjutan
            f("lm-1", "LM-1 Samudra", "Limaraya", 1.12f, 1.06f, 0.94f, 1.02f, 1.12f, -4f, 2f, 8f, grain = 0.12f, vig = 0.20f, fade = 0.06f, en = "Ocean blue, clean air.", idn = "Biru samudra, udara bersih."),
            f("lm-2", "LM-2 Rimba", "Limaraya", 1.16f, 1.04f, 0.96f, 1.10f, 0.92f, -3f, 5f, -5f, grain = 0.16f, vig = 0.24f, fade = 0.08f, en = "Jungle greens after rain.", idn = "Hijau rimba sehabis hujan."),
            f("lm-3", "LM-3 Anggrek", "Limaraya", 1.08f, 1.0f, 1.08f, 0.96f, 1.10f, 5f, -3f, 7f, grain = 0.14f, vig = 0.22f, fade = 0.10f, en = "Orchid violet glow.", idn = "Pendaran ungu anggrek."),
            f("lm-4", "LM-4 Kunyit", "Limaraya", 1.18f, 1.03f, 1.14f, 1.06f, 0.80f, 9f, 4f, -9f, grain = 0.18f, vig = 0.20f, fade = 0.10f, en = "Turmeric gold warmth.", idn = "Hangat emas kunyit."),
            f("lm-5", "LM-5 Toska", "Limaraya", 1.04f, 1.08f, 0.92f, 1.06f, 1.06f, -5f, 4f, 4f, grain = 0.14f, vig = 0.26f, fade = 0.06f, en = "Teal dusk, calm streets.", idn = "Senja toska, jalan tenang."),
            f("lm-6", "LM-6 Arang", "Limaraya", 0.42f, 1.16f, 1.0f, 1.0f, 1.02f, -2f, 0f, 3f, grain = 0.30f, vig = 0.34f, fade = 0.05f, en = "Charcoal near-mono.", idn = "Nyaris mono arang."),
        )
    }

    val cameraFamilies: List<String> = FilmLookRecipes.cameraFamilies.keys.toList() +
        CameraLabLooks.families.keys.toList() + ROLL35_FAMILY
    val editorFamilies: List<String> = FilmLookRecipes.families.keys.toList() + cameraFamilies
    val curatedIds: List<String> = FilmLookRecipes.cameraFeaturedIds + roll35FeaturedIds + FilmLookRecipes.curatedIds
    private val legacyByFamily = legacy.groupBy { it.family }
    private val byFamilyMap = (FilmLookRecipes.families.mapValues { (family, looks) ->
        looks + AtelierLooks.byFamily[family].orEmpty() + HypeLooks.byFamily[family].orEmpty()
    } + FilmLookRecipes.cameraFamilies.mapValues { (family, looks) ->
        (if (family == "iPhone-inspired") looks + LegendPhoneLooks.looks else looks) +
            HypeLooks.byFamily[family].orEmpty()
    } + CameraLabLooks.families.mapValues { (family, looks) ->
        looks + HypeLooks.byFamily[family].orEmpty()
    } +
        (ROLL35_FAMILY to roll35Looks()) + legacyByFamily +
        ("Leica reference" to FilmLookRecipes.leicaReferences) +
        ("Ricoh GR reference" to FilmLookRecipes.ricohReferences))
        .mapValues { (_, looks) -> looks.map(AuthoredRecipes::withRecipe) }

    /** Browse, suggestion and collage share this editorial shortlist. Preserve historical recipes and IDs. */
    internal val activeAnalogIds = listOf(
        "if-direct", "fc-chrome", "kn-portrait", "lc-chrome", "ccd-party", "ss-1", "ip-roll-05", "il-1",
        "fc-neg", "fj-6", "fj-9", "fj-10",
        "kn-sunprint", "kd-4", "kd-5", "kd-6", "kd-8",
        "lc-classic", "lc-contemporary", "lc-selenium", "gr-positive", "gr-negative",
        "ccd-school", "ccd-blue-hour", "ccd-web",
        "ip-roll-03", "ip-roll-08", "ip-roll-13", "ip-roll-18",
        "ss-2", "ss-3", "il-2", "ag-1", "ag-4",
        "if-milk", "po-2", "r35-neg-flash", "r35-mono-silver", "r35-cine-glass",
        "utara-es", "lembar-pagi", "kaca-siang",
    ) + CameraLabLooks.ids + AtelierLooks.ids + LegendPhoneLooks.ids + HypeLooks.ids


    val families: List<String> = byFamilyMap.keys.toList()
    val all: List<FilmFilter> = byFamilyMap.values.flatten()

    fun isLegacyFamily(family: String): Boolean = family in legacyByFamily
    fun byFamily(family: String): List<FilmFilter> = byFamilyMap[family].orEmpty()

    private val byIdMap: Map<String, FilmFilter> = all.associateBy { it.id }

    private val codePrefixes = mapOf(
        "Limaraya Editions" to "LR", "Everyday" to "EV", "Portrait" to "PT",
        "Editorial" to "ED", "Print & Negative" to "PN", "Documentary" to "DC",
        "Available Light" to "AL", "Slide" to "SL", "Night" to "NT",
        "Monochrome" to "BW", "Fujiyama" to "FJ", "Leika" to "LK",
        "Kodok" to "KD", "Limaraya" to "LM", "Agpa" to "AG",
        "Ilpord" to "IL", "Sinestill" to "SS", "Polaris" to "PO",
        "iPhone-inspired" to "IP", "Fuji-inspired" to "FC", "Kodak-inspired" to "KN",
        "Pocket CCD" to "CC", "Instant & Flash" to "IF", ROLL35_FAMILY to "35", "Leica reference" to "LC", "Ricoh GR reference" to "GR",
        "Canon-inspired" to "CA", "Nikon-inspired" to "NI", "Sony-inspired" to "SO",
        "Panasonic-inspired" to "PA", "OM-inspired" to "OM", "Pentax-inspired" to "PE",
        "Sigma-inspired" to "SI", "App Camera" to "AP",
    )

    /**
     * Display code = two-letter camera/family kind + one-or-two character
     * look mark, e.g. IP-6S, IP-7, CA-G7, SO-FL, EV-PB. The mark comes from
     * the look itself (model token or name initials), never from list order,
     * so inserting a look never renumbers the others.
     */
    private val codeMarkOverrides = mapOf(
        "ip-legend-4" to "4", "ip-legend-5s" to "5S",
        "ip-legend-5" to "5", "ip-legend-6" to "6",
        "ip-legend-6s" to "6S", "ip-legend-7" to "7",
        "ca-g7x-flash" to "G7", "ca-ixus-mirror" to "IX",
        "ca-ccd-school" to "CC", "ca-charmera" to "CH",
        "so-pt" to "PT", "so-vv" to "VV", "so-fl" to "FL",
        "so-fl2" to "F2", "so-fl3" to "F3", "so-in" to "IN",
        "so-sh" to "SH", "so-bw" to "BW",
        "pa-classic" to "LC", "pa-neo" to "LN", "pa-gold" to "LG",
        "pa-mono" to "LM", "pa-mono-d" to "LD", "pa-cinelike" to "CL",
        "ap-grd-flash" to "GR", "ap-ofm-outdoor" to "OF",
        "ap-fxn-temp" to "FX", "ap-cpm35" to "35",
        "ap-ccd-r" to "CC", "ap-disposable" to "DS",
        "gr-positive" to "PO", "gr-negative" to "NE",
        "lc-chrome" to "CH", "lc-classic" to "CL",
        "lc-contemporary" to "CO", "lc-selenium" to "SE",
    )

    private fun codeMarkCandidates(look: FilmFilter): List<String> {
        codeMarkOverrides[look.id]?.let { return listOf(it) }
        val words = look.name.uppercase().split(Regex("[^A-Z0-9]+")).filter { it.isNotEmpty() }
        val out = mutableListOf<String>()
        // Model-like token with a digit wins: "Pocket 5S" style, "LM-4" style.
        words.firstOrNull { w -> w.any(Char::isDigit) && w.length <= 2 }?.let(out::add)
        if (words.size >= 2) out += "${words[0][0]}${words[1][0]}"
        if (words.isNotEmpty() && words[0].length >= 2) out += words[0].take(2)
        if (words.size >= 3) out += "${words[0][0]}${words[2][0]}"
        if (words.size >= 2 && words[1].length >= 2) out += "${words[0][0]}${words[1][1]}"
        if (words.isNotEmpty()) {
            val consonants = words.joinToString("").filter { it !in "AEIOU" }
            if (consonants.length >= 2) out += consonants.take(2)
            out += words[0].take(1)
        }
        return out.distinct()
    }

    private val displayCodes: Map<String, String> = run {
        val used = mutableSetOf<String>()
        val codes = mutableMapOf<String, String>()
        // Overrides claim their marks first so initials never steal a model code.
        val ordered = byFamilyMap.values.flatten()
            .sortedByDescending { it.id in codeMarkOverrides }
        for (look in ordered) {
            val prefix = codePrefixes.getValue(look.family)
            val candidates = codeMarkCandidates(look)
            var mark = candidates.firstOrNull { "$prefix-$it" !in used }
            if (mark == null) {
                val base = candidates.firstOrNull() ?: "X"
                mark = ('A'..'Z').map { "${base[0]}$it" }
                    .firstOrNull { "$prefix-$it" !in used } ?: base
            }
            val code = "$prefix-$mark"
            used += code
            codes[look.id] = code
        }
        codes
    }

    /** Short UI label. Persist and look up the original filter ID, never the label. */
    fun displayCode(id: String?): String = id?.let(displayCodes::get) ?: "--"


    /** Filter dengan [id] tersebut, atau null bila id null/tidak dikenal. */
    fun byId(id: String?): FilmFilter? = id?.let { byIdMap[it] }
}

/** Null override means preset/legacy behavior; explicit zero disables grain. */
internal fun effectiveFilmGrain(adj: EditAdjustments): Float {
    val explicit = adj.grainOverride
    if (explicit != null && explicit.isFinite()) return clampUnit(explicit)
    val preset = (FilmFilters.byId(adj.filterId)?.grain ?: 0f) * clampUnit(adj.filterIntensity)
    return maxOf(clampUnit(adj.grain), preset)
}

private fun fineTone(value: Float): Float {
    val v = clampBipolar(value)
    return v * (0.55f + 0.45f * kotlin.math.abs(v))
}

/**
 * Matriks warna gabungan untuk [adj]: filter (diinterpolasi menurut
 * [EditAdjustments.filterIntensity]) diterapkan lebih dulu, lalu penyesuaian
 * manual di atasnya.
 *
 * Jaminan:
 * - Semua penyesuaian 0 dan tanpa filter => matriks identitas persis.
 * - filterIntensity 0 dan tanpa penyesuaian manual => identitas persis,
 *   apa pun filternya (termasuk fade bawaan filter).
 * - Input ekstrem/di luar rentang/NaN di-clamp dan disanitasi; elemen
 *   matriks hasil dibatasi (koefisien -3..3, offset -255..255) sehingga
 *   tidak meledak dan tidak menghasilkan NaN.
 *
 * Aproksimasi yang jujur: matriks 4x5 adalah transformasi afin per kanal,
 * jadi kurva nonlinear sejati tidak bisa diwakili persis.
 * - Highlights didekati gain yang berjangkar di hitam (gain 1 + 0,20*h,
 *   offset 0): putih bergerak paling banyak, midtone setengahnya, hitam
 *   diam. Tidak ada rolloff lembut di highlight; nilai berlebih ter-clamp
 *   di renderer/[applyColorMatrix].
 * - Shadows didekati gain+offset yang berjangkar di putih
 *   (gain 1 - 0,14*s, offset +36*s): hitam terangkat (s positif) atau
 *   diperdalam (s negatif), putih praktis diam, midtone bergerak sebagian.
 *   Ini linearisasi kurva bayangan, bukan kurva luminansi per piksel.
 *
 * Keputusan fade: fade SEBAGIAN masuk matriks, sebagai lift hitam +
 * kompresi kontras (gain 1 - 0,30*f, offset +42*f; hitam naik, putih turun).
 * Fade manual dan fade bawaan filter digabung jenuh
 * (f = 1 - (1-fManual) * (1-fFilter*intensitas)) lalu diterapkan sekali di
 * akhir rantai. Konsekuensinya renderer TIDAK boleh menerapkan fade lagi di
 * luar matriks ini, kalau tidak hasilnya dobel. [FilmFilter.matrix] sendiri
 * tidak mengandung fade, jadi memakai matriks filter secara langsung tanpa
 * lewat fungsi ini berarti tanpa fade.
 *
 * Sharpness, vignette, dan grain tidak berpengaruh ke matriks ini sama
 * sekali; ketiganya urusan renderer spasial.
 */
fun colorMatrixFor(adj: EditAdjustments): FloatArray {
    val brightness = clampBipolar(adj.brightness)
    val contrast = clampBipolar(adj.contrast)
    val saturation = clampBipolar(adj.saturation)
    val warmth = clampBipolar(adj.warmth)
    val tint = clampBipolar(adj.tint)
    val highlights = clampBipolar(adj.highlights)
    val shadows = clampBipolar(adj.shadows)
    val manualFade = clampUnit(adj.fade)
    val intensity = clampUnit(adj.filterIntensity)

    val filter = FilmFilters.byId(adj.filterId)

    // Filter diinterpolasi linear dari identitas menurut intensitas.
    // Intensitas 0 dilewati total supaya hasilnya identitas persis,
    // bukan identitas-plus-sisa-floating-point.
    var result = identityMatrix()
    if (filter != null && intensity > 0f) {
        result = interpolateFromIdentity(filter.matrix, intensity)
    }

    // Fade efektif: gabungan jenuh fade manual + fade filter terintensitas.
    val filterFade = if (filter != null && filter.recipe == null && manualFade == 0f) {
        clampUnit(filter.fade) * intensity
    } else {
        0f
    }
    val effectiveFade = 1f - (1f - manualFade) * (1f - filterFade)

    // Penyesuaian manual, dalam urutan penerapan.
    val manualSteps = mutableListOf<FloatArray>()
    // The UI shows stops (EV), so a displayed +0.50 must result in +0.50 EV.
    val exposure = clampBipolar(adj.exposure)
    if (exposure != 0f) {
        // One stop in linear light, approximated as gain in encoded sRGB.
        val gain = Math.pow(2.0, exposure.toDouble() / 2.2).toFloat()
        manualSteps += gainOffsetMatrix(rGain = gain, gGain = gain, bGain = gain)
    }
    val whites = fineTone(adj.whites)
    val blacks = fineTone(adj.blacks)
    if (whites != 0f || blacks != 0f) {
        // Affine endpoint controls: zero keeps the respective endpoint fixed.
        val offset = 25f * blacks
        val gain = 1f + 0.18f * whites - offset / 255f
        manualSteps += gainOffsetMatrix(gain, gain, gain, offset, offset, offset)
    }
    val red = fineTone(adj.redBalance)
    val green = fineTone(adj.greenBalance)
    val blue = fineTone(adj.blueBalance)
    if (red != 0f || green != 0f || blue != 0f) {
        manualSteps += gainOffsetMatrix(1f + 0.25f * red, 1f + 0.25f * green, 1f + 0.25f * blue)
    }
    if (saturation != 0f) {
        manualSteps += saturationMatrix(1f + saturation)
    }
    if (warmth != 0f || tint != 0f) {
        manualSteps += gainOffsetMatrix(
            rGain = 1f + 0.16f * warmth + 0.07f * tint,
            gGain = 1f + 0.03f * warmth - 0.11f * tint,
            bGain = 1f - 0.16f * warmth + 0.07f * tint,
            rOffset = 9f * warmth + 4f * tint,
            gOffset = 2f * warmth - 5f * tint,
            bOffset = -9f * warmth + 4f * tint,
        )
    }
    if (highlights != 0f) {
        val gain = 1f + 0.20f * highlights
        manualSteps += gainOffsetMatrix(rGain = gain, gGain = gain, bGain = gain)
    }
    if (shadows != 0f) {
        val gain = 1f - 0.14f * shadows
        val offset = 36f * shadows
        manualSteps += gainOffsetMatrix(
            rGain = gain, gGain = gain, bGain = gain,
            rOffset = offset, gOffset = offset, bOffset = offset,
        )
    }
    if (contrast != 0f) {
        val factor = if (contrast >= 0f) 1f + 0.65f * contrast else 1f + 0.55f * contrast
        manualSteps += contrastMatrix(factor)
    }
    if (brightness != 0f) {
        val offset = 72f * brightness
        manualSteps += gainOffsetMatrix(
            rGain = 1f, gGain = 1f, bGain = 1f,
            rOffset = offset, gOffset = offset, bOffset = offset,
        )
    }
    if (effectiveFade > 0f) {
        val gain = 1f - 0.30f * effectiveFade
        val offset = 42f * effectiveFade
        manualSteps += gainOffsetMatrix(
            rGain = gain, gGain = gain, bGain = gain,
            rOffset = offset, gOffset = offset, bOffset = offset,
        )
    }

    for (step in manualSteps) {
        result = multiply(step, result)
    }
    return clampMatrix(result)
}

/**
 * Terapkan [matrix] (20 elemen, format seperti di atas) ke satu piksel
 * [r], [g], [b] dalam skala 0..255. Hasilnya FloatArray(3) RGB yang sudah
 * ter-clamp 0..255. Untuk unit test dan renderer perangkat lunak; renderer
 * GPU/Canvas sebaiknya memakai matriksnya langsung.
 *
 * Input/coefisien non-finite (NaN/Infinity) diperlakukan sebagai 0 supaya
 * hasil tidak pernah NaN.
 *
 * @throws IllegalArgumentException bila [matrix] bukan 20 elemen.
 */
fun applyColorMatrix(matrix: FloatArray, r: Float, g: Float, b: Float): FloatArray {
    require(matrix.size == 20) { "Matriks warna harus 20 elemen, dapat ${matrix.size}" }
    val sr = finiteOrZero(r)
    val sg = finiteOrZero(g)
    val sb = finiteOrZero(b)
    fun channel(row: Int): Float {
        val base = row * 5
        val value = finiteOrZero(matrix[base]) * sr +
            finiteOrZero(matrix[base + 1]) * sg +
            finiteOrZero(matrix[base + 2]) * sb +
            // Kolom alpha (base + 3) sengaja diabaikan: alpha tidak diubah
            // dan piksel di sini tidak membawa alpha.
            finiteOrZero(matrix[base + 4])
        return value.coerceIn(0f, 255f)
    }
    return floatArrayOf(channel(0), channel(1), channel(2))
}

/**
 * Kotak crop dalam koordinat ternormalisasi 0..1 terhadap ukuran gambar
 * (left/top = pojok kiri-atas, right/bottom = pojok kanan-bawah).
 */
data class NormalizedCrop(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/**
 * Crop terbesar di tengah gambar dengan aspek piksel [targetAspect]
 * (lebar/tinggi hasil crop, mis. 1f untuk kotak, 16f/9f untuk landscape).
 *
 * [imageAspect] adalah aspek piksel gambar asal (lebar/tinggi). Karena
 * koordinatnya ternormalisasi, rasio width/height crop yang dibutuhkan
 * adalah targetAspect / imageAspect.
 *
 * [targetAspect] null (mode bebas/penuh), atau aspek apa pun yang tidak
 * valid (<= 0, NaN, tak hingga), menghasilkan crop penuh (0,0,1,1).
 */
fun centeredCropForAspect(imageAspect: Float, targetAspect: Float?): NormalizedCrop {
    val full = NormalizedCrop(0f, 0f, 1f, 1f)
    if (targetAspect == null) return full
    if (!imageAspect.isFinite() || imageAspect <= 0f) return full
    if (!targetAspect.isFinite() || targetAspect <= 0f) return full

    val ratio = targetAspect / imageAspect // width/height dalam koordinat ternormalisasi
    if (!ratio.isFinite() || ratio <= 0f) return full
    return if (ratio >= 1f) {
        val height = 1f / ratio
        val top = (1f - height) / 2f
        NormalizedCrop(left = 0f, top = top, right = 1f, bottom = top + height)
    } else {
        val width = ratio
        val left = (1f - width) / 2f
        NormalizedCrop(left = left, top = 0f, right = left + width, bottom = 1f)
    }
}

/**
 * Paksa [crop] masuk batas 0..1 dengan lebar dan tinggi minimal [minSize]
 * (dalam koordinat ternormalisasi).
 *
 * Ukuran dipertahankan sebisa mungkin: crop yang keluar batas digeser masuk,
 * bukan diperkecil, kecuali ukurannya sendiri melebihi gambar. Crop terbalik
 * (right < left) diurutkan ulang. Nilai NaN diganti tepi terdekat yang masuk
 * akal (kiri/atas 0, kanan/bawah 1). [minSize] di-clamp ke 0,01..1
 * (NaN dianggap 0,1).
 */
fun clampCrop(crop: NormalizedCrop, minSize: Float = 0.1f): NormalizedCrop {
    val min = if (minSize.isFinite()) minSize.coerceIn(0.01f, 1f) else 0.1f

    fun axis(startRaw: Float, endRaw: Float): Pair<Float, Float> {
        var start = if (startRaw.isFinite()) startRaw else 0f
        var end = if (endRaw.isFinite()) endRaw else 1f
        if (end < start) {
            val tmp = start
            start = end
            end = tmp
        }
        val size = (end - start).coerceIn(min, 1f)
        val center = ((start + end) / 2f).coerceIn(size / 2f, 1f - size / 2f)
        return (center - size / 2f) to (center + size / 2f)
    }

    val (left, right) = axis(crop.left, crop.right)
    val (top, bottom) = axis(crop.top, crop.bottom)
    return NormalizedCrop(left = left, top = top, right = right, bottom = bottom)
}

// ---------------------------------------------------------------------------
// Pembangun matriks internal. Semua menghasilkan 20 elemen dengan baris alpha
// identitas dan kolom alpha nol.
// ---------------------------------------------------------------------------

private fun identityMatrix(): FloatArray = floatArrayOf(
    1f, 0f, 0f, 0f, 0f,
    0f, 1f, 0f, 0f, 0f,
    0f, 0f, 1f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f,
)

/** Matriks diagonal: gain + offset per kanal RGB. */
private fun gainOffsetMatrix(
    rGain: Float,
    gGain: Float,
    bGain: Float,
    rOffset: Float = 0f,
    gOffset: Float = 0f,
    bOffset: Float = 0f,
): FloatArray = floatArrayOf(
    rGain, 0f, 0f, 0f, rOffset,
    0f, gGain, 0f, 0f, gOffset,
    0f, 0f, bGain, 0f, bOffset,
    0f, 0f, 0f, 1f, 0f,
)

/**
 * Matriks saturasi standar berbasis bobot luminansi Rec. 709.
 * [factor] 0 = monokrom penuh, 1 = identitas, >1 = lebih jenuh.
 */
private fun saturationMatrix(factor: Float): FloatArray {
    val wr = 0.2126f
    val wg = 0.7152f
    val wb = 0.0722f
    val s = factor
    return floatArrayOf(
        wr + (1f - wr) * s, wg - wg * s, wb - wb * s, 0f, 0f,
        wr - wr * s, wg + (1f - wg) * s, wb - wb * s, 0f, 0f,
        wr - wr * s, wg - wg * s, wb + (1f - wb) * s, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
}

/** Kontras [factor] berporos di abu tengah 127,5. */
private fun contrastMatrix(factor: Float): FloatArray {
    val offset = 127.5f * (1f - factor)
    return gainOffsetMatrix(
        rGain = factor, gGain = factor, bGain = factor,
        rOffset = offset, gOffset = offset, bOffset = offset,
    )
}

/**
 * Monokrom sejati: ketiga baris RGB identik (bobot luminansi Rec. 709
 * dikali [contrast], offset sama), jadi R' = G' = B' persis untuk piksel
 * apa pun.
 */
private fun monoMatrix(contrast: Float, extraOffset: Float): FloatArray {
    val r = 0.2126f * contrast
    val g = 0.7152f * contrast
    val b = 0.0722f * contrast
    val offset = 127.5f * (1f - contrast) + extraOffset
    return floatArrayOf(
        r, g, b, 0f, offset,
        r, g, b, 0f, offset,
        r, g, b, 0f, offset,
        0f, 0f, 0f, 1f, 0f,
    )
}

/** Matriks cross-talk bebas: tiap baris RGB adalah kombinasi R,G,B + offset. */
private fun crossMatrix(
    rRow: FloatArray,
    gRow: FloatArray,
    bRow: FloatArray,
    offsets: FloatArray,
): FloatArray {
    require(rRow.size == 3 && gRow.size == 3 && bRow.size == 3 && offsets.size == 3) {
        "Baris crossMatrix harus 3 elemen"
    }
    return floatArrayOf(
        rRow[0], rRow[1], rRow[2], 0f, offsets[0],
        gRow[0], gRow[1], gRow[2], 0f, offsets[1],
        bRow[0], bRow[1], bRow[2], 0f, offsets[2],
        0f, 0f, 0f, 1f, 0f,
    )
}

/**
 * Komposisi matriks: hasil menerapkan [inner] lebih dulu, lalu [outer].
 * (outer ∘ inner)
 */
private fun multiply(outer: FloatArray, inner: FloatArray): FloatArray {
    val out = FloatArray(20)
    for (row in 0 until 4) {
        for (col in 0 until 4) {
            var sum = 0f
            for (k in 0 until 4) {
                sum += outer[row * 5 + k] * inner[k * 5 + col]
            }
            out[row * 5 + col] = sum
        }
        var offset = outer[row * 5 + 4]
        for (k in 0 until 4) {
            offset += outer[row * 5 + k] * inner[k * 5 + 4]
        }
        out[row * 5 + 4] = offset
    }
    return out
}

/** Rangkai matriks dalam urutan penerapan: yang pertama disebut, diterapkan pertama. */
private fun chain(vararg steps: FloatArray): FloatArray {
    var result = identityMatrix()
    for (step in steps) {
        result = multiply(step, result)
    }
    return result
}

/** Interpolasi linear dari identitas ke [matrix] menurut [t] (0..1). */
private fun interpolateFromIdentity(matrix: FloatArray, t: Float): FloatArray {
    val identity = identityMatrix()
    val out = FloatArray(20)
    for (i in 0 until 20) {
        out[i] = identity[i] + (finiteOrZero(matrix.getOrElse(i) { identity[i] }) - identity[i]) * t
    }
    // Alpha tidak pernah diinterpolasi: selalu identitas.
    out[3] = 0f
    out[8] = 0f
    out[13] = 0f
    out[15] = 0f
    out[16] = 0f
    out[17] = 0f
    out[18] = 1f
    out[19] = 0f
    return out
}

/**
 * Batasi elemen matriks hasil akhir: koefisien RGB -3..3, offset -255..255,
 * kolom alpha nol, baris alpha identitas. Nilai non-finite menjadi 0
 * (kecuali alpha yang dipaksa identitas).
 */
private fun clampMatrix(matrix: FloatArray): FloatArray {
    val out = FloatArray(20)
    for (row in 0 until 3) {
        for (col in 0 until 3) {
            val i = row * 5 + col
            out[i] = finiteOrZero(matrix[i]).coerceIn(-3f, 3f)
        }
        out[row * 5 + 3] = 0f
        out[row * 5 + 4] = finiteOrZero(matrix[row * 5 + 4]).coerceIn(-255f, 255f)
    }
    out[15] = 0f
    out[16] = 0f
    out[17] = 0f
    out[18] = 1f
    out[19] = 0f
    return out
}

private fun finiteOrZero(value: Float): Float = if (value.isFinite()) value else 0f

private fun clampBipolar(value: Float): Float =
    if (value.isFinite()) value.coerceIn(-1f, 1f) else 0f

private fun clampUnit(value: Float): Float =
    if (value.isFinite()) value.coerceIn(0f, 1f) else 0f
