package com.limaraya.raya.data

/**
 * Camera Lab wave 1: brand-pure shelves (Fuji ya Fuji, Canon ya Canon, dst).
 * Original Raya affine recipes inspired by published maker look systems and
 * current app/scene trends. No manufacturer LUT, profile, or extracted asset.
 * Each look is authored to differ from its shelf neighbours across saturation,
 * black/white anchors, endpoint casts, cross-talk, grain, vignette and fade;
 * PresetCatalogTest enforces a minimum fingerprint distance inside this wave.
 */
internal object CameraLabLooks {
    val families: Map<String, List<FilmFilter>> = linkedMapOf(
        "Canon-inspired" to canonInspired(),
        "Nikon-inspired" to nikonInspired(),
        "Sony-inspired" to sonyInspired(),
        "Panasonic-inspired" to panasonicInspired(),
        "OM-inspired" to omInspired(),
        "Pentax-inspired" to pentaxInspired(),
        "Sigma-inspired" to sigmaInspired(),
        "App Camera" to appCamera(),
    )

    val ids: List<String> = families.values.flatten().map { it.id }

    private fun canonInspired() = looks("Canon-inspired") { listOf(
        look("ca-g7x-flash", "G7X Party Flash", "Direct flash, pink skin, dense night edges", "Flash langsung, kulit merah muda, tepi malam pekat",
            112, -12, 282, -18, -20, -6, -4, 14, -6, 16, 12, 30, 0),
        look("ca-ixus-mirror", "IXUS Mirror Flash", "Hard mirror flash, cyan greys", "Flash cermin tegas, kelabu sian",
            108, -8, 276, -22, 18, -10, 2, 20, 14, -12, 16, 26, 2),
        look("ca-portrait", "Portrait Skin", "Smooth skin, soft contrast", "Kulit halus, kontras lembut",
            94, 8, 256, 10, -8, 14, -4, 16, -8, 4, 8, 10, 8),
        look("ca-landscape", "Landscape Vivid", "Vivid blue sky and green leaves", "Langit biru dan daun hijau hidup",
            138, -6, 266, -14, 6, -8, 10, -12, 18, 8, 6, 14, 2),
        look("ca-faithful", "Faithful Daylight", "Honest daylight colour, subdued contrast", "Warna siang jujur, kontras diredam",
            96, 6, 252, 2, 0, 2, 0, 2, 0, -2, 8, 8, 6),
        look("ca-neutral", "Neutral Edit Base", "Flat neutral base for grading", "Basis netral datar untuk grading",
            82, 14, 244, 0, 2, 0, 2, 0, 0, 0, 6, 6, 12),
        look("ca-ccd-school", "CCD School Trip", "Sky cyan, hard whites, small-sensor colour", "Langit sian, putih tegas, warna sensor kecil",
            122, 0, 280, -16, 4, -14, 8, -10, 16, 10, 14, 18, 0),
        look("ca-charmera", "Charmera Lo-Fi", "Tiny keychain camera, pixel colour, date-stamp mood", "Kamera gantungan mungil, warna piksel, rasa cap tanggal",
            118, 4, 262, -8, -14, 18, -10, 22, 8, 18, 22, 20, 10),
    ) }

    private fun nikonInspired() = looks("Nikon-inspired") { listOf(
        look("ni-dream", "Dream", "Warm amber softness, bright shadows", "Lembut ambar hangat, bayangan terang",
            88, 24, 250, 16, -6, 24, -8, 8, -6, 10, 10, 12, 16),
        look("ni-morning", "Morning", "Crisp morning air, clean blues", "Udara pagi jernih, biru bersih",
            104, 2, 262, -18, 4, -16, 6, -6, 12, 4, 8, 10, 4),
        look("ni-pop", "Pop", "Colourful hues and clear texture", "Rona warna-warni, tekstur jernih",
            142, -8, 268, -10, 8, -6, 12, -14, 16, 12, 8, 16, 0),
        look("ni-sunday", "Sunday", "Relaxed weekend colour, open midtones", "Warna akhir pekan santai, midtone terbuka",
            98, 12, 256, 8, 6, 12, 4, 6, 4, 2, 12, 12, 10),
        look("ni-denim", "Denim", "Blue denim shadows, faded reds", "Bayangan biru denim, merah pudar",
            86, 6, 248, -26, -4, -20, 2, -8, 10, 18, 18, 20, 14),
        look("ni-toy", "Toy Camera", "Toy vignette, shifted colour", "Vignette mainan, warna bergeser",
            124, 10, 258, -6, -18, 20, -14, 18, 12, 20, 20, 42, 12),
        look("ni-charcoal", "Charcoal Mono", "Soft monochrome, preserved highlights", "Monokrom lembut, highlight terjaga",
            0, 18, 246, 4, 2, 2, 0, 0, 0, 0, 16, 18, 10),
        look("ni-graphite", "Graphite Mono", "Glossy blacks, sharp monochrome contrast", "Hitam mengilap, kontras mono tegas",
            0, -16, 268, -4, -2, -2, 0, 0, 0, 0, 14, 28, 2),
    ) }

    private fun sonyInspired() = looks("Sony-inspired") { listOf(
        look("so-pt", "PT Skin", "Soft skin tone portrait finish", "Finishing potret kulit lembut",
            92, 10, 254, 12, -10, 16, -6, 18, -10, 2, 6, 10, 8),
        look("so-vv", "VV Vivid", "Saturated flowers, sky and ocean", "Bunga, langit, laut jenuh",
            146, -10, 270, -12, 10, -8, 14, -16, 18, 14, 6, 16, 0),
        look("so-fl", "FL Film", "Calm colour, sharp contrast, strong greens", "Warna tenang, kontras tajam, hijau kuat",
            92, -14, 258, -10, 14, -12, 16, -6, 20, 6, 14, 20, 6),
        look("so-fl2", "FL2 Nostalgia", "High-contrast calm nostalgia", "Nostalgia tenang berkontras tinggi",
            84, -18, 252, 14, -4, 18, -6, 10, -4, 12, 20, 24, 12),
        look("so-fl3", "FL3 Clear", "Clear colour, gently lowered contrast", "Warna jernih, kontras diturunkan lembut",
            102, 16, 260, -6, 4, -4, 6, -4, 8, 0, 8, 10, 8),
        look("so-in", "IN Matte Instant", "Matte instant texture, suppressed contrast", "Tekstur instan matte, kontras diredam",
            74, 30, 240, 10, 6, 14, 4, 6, 2, 6, 12, 18, 24),
        look("so-sh", "SH Soft Highkey", "Bright transparent high-key mood", "Suasana high-key terang transparan",
            96, 34, 272, 6, -4, 8, -2, 4, -4, 2, 6, 8, 14),
        look("so-bw", "BW Monotone", "Classic black and white monotone", "Monoton hitam putih klasik",
            0, -6, 260, 0, 0, 0, 0, 0, 0, 0, 12, 16, 4),
    ) }

    private fun panasonicInspired() = looks("Panasonic-inspired") { listOf(
        look("pa-classic", "L.Classic", "Light film tones, soft contrast", "Nada film ringan, kontras lembut",
            84, 20, 248, 8, 4, 10, 2, 6, 2, 4, 16, 16, 18),
        look("pa-neo", "L.ClassicNeo", "Refreshing cyan film colour", "Warna film sian menyegarkan",
            96, 12, 254, -20, 12, -18, 10, -8, 16, 8, 14, 14, 12),
        look("pa-gold", "L.ClassicGold", "Warm yellow film tones", "Nada film kuning hangat",
            102, 8, 256, 22, -8, 28, -10, 14, -8, 6, 16, 16, 10),
        look("pa-natural", "Natural Soft", "Softer quality, lower contrast", "Kualitas lembut, kontras rendah",
            90, 14, 250, 4, 2, 6, 0, 4, 0, 0, 8, 10, 10),
        look("pa-mono", "L.Mono Rich", "Rich gradation, crisp black accents", "Gradasi kaya, aksen hitam tegas",
            0, -10, 262, 2, 0, 0, 0, 0, 0, 0, 14, 20, 4),
        look("pa-mono-d", "L.Mono Dynamic", "Dynamic highlights and shadows", "Highlight dan bayangan dinamis",
            0, -22, 276, -2, -2, -4, 0, 0, 0, 0, 18, 30, 0),
        look("pa-cinelike", "Cinelike Balance", "Film-like dynamic range balance", "Keseimbangan rentang dinamis ala film",
            86, 10, 258, -4, 6, -2, 4, -4, 8, 4, 10, 12, 10),
        look("pa-portrait", "Portrait Healthy", "Healthy beautiful skin tone", "Warna kulit sehat dan cantik",
            98, 6, 258, 14, -6, 18, -4, 16, -6, 4, 8, 12, 6),
    ) }

    private fun omInspired() = looks("OM-inspired") { listOf(
        look("om-pop", "Pop Art", "Emphasised beauty of colour", "Keindahan warna ditekankan",
            150, -12, 272, -8, 12, -4, 16, -18, 20, 16, 8, 18, 0),
        look("om-pale", "Pale Light", "Scattered warm light, slight overexposure", "Cahaya hangat menyebar, sedikit overexposure",
            82, 38, 266, 18, -4, 22, -6, 8, -6, 8, 10, 10, 22),
        look("om-grainy", "Grainy Film Mono", "Rough black and white impact", "Dampak hitam putih kasar",
            0, -8, 258, 6, 2, 4, 0, 0, 0, 0, 38, 26, 6),
        look("om-pinhole", "Pin Hole Toy", "Old toy camera, dimmed perimeter", "Kamera mainan tua, tepi meredup",
            104, 16, 252, -10, -12, 14, -10, 16, 10, 18, 24, 52, 16),
        look("om-dramatic", "Dramatic Tone", "Dramatic local contrast mood", "Suasana kontras lokal dramatis",
            112, -20, 270, -12, 4, -10, 8, -10, 14, 10, 16, 32, 2),
        look("om-vintage", "Vintage Print", "Vintage print colour and fade", "Warna dan pudar cetakan vintage",
            78, 26, 242, 18, 2, 22, -2, 10, 0, 8, 26, 24, 30),
        look("om-bleach", "Bleach Bypass", "Subdued colour, hard contrast", "Warna diredam, kontras keras",
            58, -18, 266, -4, 2, -2, 4, -6, 6, 8, 22, 28, 2),
        look("om-instant", "Instant Film", "Film shadow and skin tones", "Bayangan dan kulit ala film",
            96, 18, 252, 12, -6, 16, -4, 12, -4, 6, 14, 20, 18),
    ) }

    private fun pentaxInspired() = looks("Pentax-inspired") { listOf(
        look("pe-bright", "Bright Sky", "Deep blue skies, fresh green leaves", "Langit biru pekat, daun hijau segar",
            132, -6, 264, -16, 10, -12, 14, -12, 18, 8, 8, 14, 2),
        look("pe-portrait", "Portrait Magenta Skin", "Magenta-leaning healthy skin", "Kulit sehat condong magenta",
            96, 8, 256, 16, -14, 20, -12, 20, -12, 10, 8, 10, 8),
        look("pe-vibrant", "Vibrant Primaries", "Blue green red primaries emphasised", "Primer biru hijau merah ditekankan",
            148, -10, 270, -6, 8, -2, 10, -16, 16, 18, 8, 16, 0),
        look("pe-muted", "Muted High-Key", "High-key low contrast, toned saturation", "High-key kontras rendah, saturasi diredam",
            72, 36, 254, 8, 4, 10, 2, 6, 2, 4, 12, 10, 20),
        look("pe-reversal", "Reversal Deep", "Deep black, rich reversal colour", "Hitam pekat, warna reversal kaya",
            126, -24, 262, -8, 6, -6, 8, -10, 14, 10, 10, 22, 0),
        look("pe-cross", "Cross Process Shift", "Shifted hue and contrast", "Rona dan kontras bergeser",
            118, 4, 258, -24, -16, 20, -18, 24, 16, 26, 22, 28, 8),
    ) }

    private fun sigmaInspired() = looks("Sigma-inspired") { listOf(
        look("si-cinema", "Cinema Shadow", "Reduced saturation, emphasised shadows", "Saturasi dikurangi, bayangan ditekankan",
            76, -16, 250, -6, 8, -4, 10, -6, 12, 8, 16, 26, 8),
        look("si-teal-orange", "Teal and Orange", "Orange skin against turquoise", "Kulit jingga melawan toska",
            118, -10, 262, 18, -12, 24, -14, 20, 18, 22, 10, 22, 2),
        look("si-sunset", "Sunset Red", "Emphasised red sunset rendering", "Rendering merah matahari terbenam ditekankan",
            124, 2, 260, 30, -16, 36, -18, 26, -14, 10, 14, 24, 6),
        look("si-forest", "Forest Green", "Emphasised green foliage rendering", "Rendering hijau dedaunan ditekankan",
            118, -4, 258, -14, 22, -12, 26, -10, 24, 4, 12, 20, 4),
        look("si-fov-blue", "Fov Classic Blue", "Rich blue sky expression", "Ekspresi langit biru kaya",
            116, -8, 266, -30, 6, -28, 8, -8, 14, 16, 8, 16, 0),
        look("si-fov-yellow", "Fov Classic Yellow", "Rich yellow colour tone emphasis", "Penekanan nada warna kuning kaya",
            112, 6, 260, 28, -10, 34, -12, 22, -10, 8, 14, 18, 8),
    ) }

    private fun appCamera() = looks("App Camera") { listOf(
        look("ap-grd-flash", "GRD Flash-style", "Indoor direct flash, dense street colour", "Flash langsung indoor, warna jalanan padat",
            114, -14, 278, -14, -10, -8, -6, 12, -4, 14, 18, 32, 0),
        look("ap-ofm-outdoor", "OFM Outdoor-style", "Outdoor no-flash clean colour", "Warna bersih outdoor tanpa flash",
            106, 4, 264, -10, 8, -8, 10, -8, 14, 6, 10, 12, 4),
        look("ap-fxn-temp", "FXN Temp-style", "Adjustable-temperature film colour", "Warna film temperatur bisa diatur",
            100, 8, 256, 18, -6, 22, -8, 14, -6, 8, 16, 16, 10),
        look("ap-cpm35", "CPM35 Compact-style", "Film compact snapshot colour", "Warna snapshot kamera film kompak",
            108, 6, 260, 14, -4, 18, -6, 12, -2, 6, 22, 20, 12),
        look("ap-ccd-r", "CCD R-style", "Small CCD colour, hard flash whites", "Warna CCD kecil, putih flash tegas",
            120, -6, 282, -18, -16, -12, -10, 16, -8, 18, 16, 28, 0),
        look("ap-disposable", "Disposable-style", "Single-use camera colour and falloff", "Warna dan falloff kamera sekali pakai",
            110, 10, 258, 16, -8, 20, -10, 14, -4, 8, 26, 34, 14),
        look("ap-dark-sunset", "Dark Sunset", "Dark sunset sky, warm skin, deep edges", "Langit senja gelap, kulit hangat, tepi pekat",
            116, -24, 252, 26, -14, 30, -16, 22, -10, 12, 12, 36, 4),
        look("ap-red-flash", "Red Flash Night", "Red night flash, magenta shadows", "Flash malam merah, bayangan magenta",
            122, -18, 264, 34, -24, 38, -26, 28, -16, 24, 18, 38, 2),
    ) }

    private fun looks(family: String, block: ColorFamily.() -> List<FilmFilter>) =
        ColorFamily(family).block()

    private class ColorFamily(private val family: String) {
        // Same anchor model as FilmLookRecipes: chroma, neutral black/white,
        // endpoint casts, opponent cross-talk, renderer defaults.
        fun look(
            id: String, name: String, en: String, local: String,
            saturation: Int, black: Int, white: Int,
            warmBlack: Int, greenBlack: Int, warmWhite: Int, greenWhite: Int,
            redGreen: Int, greenBlue: Int, blueRed: Int,
            grain: Int, vignette: Int, fade: Int,
        ): FilmFilter {
            val sat = saturation / 100f
            val rg = redGreen / 100f
            val gb = greenBlue / 100f
            val br = blueRed / 100f
            val baseR = 0.2126f * (1f - sat)
            val baseG = 0.7152f * (1f - sat)
            val baseB = 0.0722f * (1f - sat)
            val m = floatArrayOf(
                baseR + sat + rg + br, baseG - rg, baseB - br, 0f, 0f,
                baseR - rg, baseG + sat + rg + gb, baseB - gb, 0f, 0f,
                baseR - br, baseG - gb, baseB + sat + gb + br, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
            tone(m, 0, black + warmBlack * 0.55f, white + warmWhite * 0.55f)
            tone(m, 1, black + greenBlack * 0.65f, white + greenWhite * 0.65f)
            tone(m, 2, black - warmBlack * 0.55f, white - warmWhite * 0.55f)
            return FilmFilter(id, name, family, en, local, m, grain / 100f,
                vignette / 100f, fade / 100f)
        }

        private fun tone(matrix: FloatArray, row: Int, black: Float, white: Float) {
            val i = row * 5
            val gain = (white - black) / 255f
            for (col in 0..2) matrix[i + col] *= gain
            matrix[i + 4] = black
        }
    }
}
