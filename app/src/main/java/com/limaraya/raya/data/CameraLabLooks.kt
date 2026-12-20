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
            103, -12, 264, -14, -30, 30, -30, 27, -23, 34, 12, 30, 0),
        look("ca-ixus-mirror", "IXUS Mirror Flash", "Hard mirror flash, cyan greys", "Flash cermin tegas, kelabu sian",
            102, -8, 264, -9, 5, 30, -18, 34, 11, -6, 16, 26, 2),
        look("ca-portrait", "Portrait Skin", "Smooth skin, soft contrast", "Kulit halus, kontras lembut",
            91, 8, 256, 30, -30, 30, -4, 34, -34, 24, 8, 10, 8),
        look("ca-landscape", "Landscape Vivid", "Vivid blue sky and green leaves", "Langit biru dan daun hijau hidup",
            138, -6, 264, 17, 4, 26, -20, 1, 1, 34, 6, 14, 2),
        look("ca-faithful", "Faithful Daylight", "Honest daylight colour, subdued contrast", "Warna siang jujur, kontras diredam",
            99, 6, 252, 30, -24, 28, -10, 29, -3, 4, 8, 8, 6),
        look("ca-neutral", "Neutral Edit Base", "Flat neutral base for grading", "Basis netral datar untuk grading",
            88, 14, 244, 30, -30, 18, -30, 34, -31, 20, 6, 6, 12),
        look("ca-ccd-school", "CCD School Trip", "Sky cyan, hard whites, small-sensor colour", "Langit sian, putih tegas, warna sensor kecil",
            131, 0, 264, 30, -9, -4, -12, 3, -1, 34, 14, 18, 0),
        look("ca-charmera", "Charmera Lo-Fi", "Tiny keychain camera, pixel colour, date-stamp mood", "Kamera gantungan mungil, warna piksel, rasa cap tanggal",
            132, 14, 252, -26, 22, -22, 26, -28, 24, -26, 26, 24, 16),
    ) }

    private fun nikonInspired() = looks("Nikon-inspired") { listOf(
        look("ni-dream", "Dream", "Warm amber softness, bright shadows", "Lembut ambar hangat, bayangan terang",
            79, 24, 250, 6, 3, 30, -1, -26, 21, 10, 10, 12, 16),
        look("ni-morning", "Morning", "Crisp morning air, clean blues", "Udara pagi jernih, biru bersih",
            98, 2, 262, -19, 30, 20, 30, -26, 34, -24, 8, 10, 4),
        look("ni-pop", "Pop", "Colourful hues and clear texture", "Rona warna-warni, tekstur jernih",
            139, -8, 264, -2, 28, 22, 30, -20, 29, -2, 8, 16, 0),
        look("ni-sunday", "Sunday", "Relaxed weekend colour, open midtones", "Warna akhir pekan santai, midtone terbuka",
            98, 12, 256, 25, 30, 30, 21, -28, 31, 2, 12, 12, 10),
        look("ni-denim", "Denim", "Blue denim shadows, faded reds", "Bayangan biru denim, merah pudar",
            89, 6, 248, 0, 27, -8, 30, -28, 34, -10, 18, 20, 14),
        look("ni-toy", "Toy Camera", "Toy vignette, shifted colour", "Vignette mainan, warna bergeser",
            130, 10, 258, 29, -9, 24, -7, 12, 25, 6, 20, 42, 12),
        look("ni-charcoal", "Charcoal Mono", "Soft monochrome, preserved highlights", "Monokrom lembut, highlight terjaga",
            9, 18, 246, 30, 30, -2, 27, -34, 27, 0, 16, 18, 10),
        look("ni-graphite", "Graphite Mono", "Glossy blacks, sharp monochrome contrast", "Hitam mengilap, kontras mono tegas",
            12, -14, 264, 30, 18, -14, 30, -20, 34, -28, 14, 28, 2),
    ) }

    private fun sonyInspired() = looks("Sony-inspired") { listOf(
        look("so-pt", "PT Skin", "Soft skin tone portrait finish", "Finishing potret kulit lembut",
            83, 10, 254, -30, -30, 6, -30, -20, -24, 34, 6, 10, 8),
        look("so-vv", "VV Vivid", "Saturated flowers, sky and ocean", "Bunga, langit, laut jenuh",
            140, -10, 264, -30, 11, -26, 7, -34, 18, 31, 6, 16, 0),
        look("so-fl", "FL Film", "Calm colour, sharp contrast, strong greens", "Warna tenang, kontras tajam, hijau kuat",
            89, -14, 258, -30, -7, -30, 29, -16, -8, 34, 14, 20, 6),
        look("so-fl2", "FL2 Nostalgia", "High-contrast calm nostalgia", "Nostalgia tenang berkontras tinggi",
            84, -14, 252, -23, 8, -16, -23, -28, -18, 34, 20, 24, 12),
        look("so-fl3", "FL3 Clear", "Clear colour, gently lowered contrast", "Warna jernih, kontras diturunkan lembut",
            105, 16, 260, -30, -6, -30, 9, -28, 8, 17, 8, 10, 8),
        look("so-in", "IN Matte Instant", "Matte instant texture, suppressed contrast", "Tekstur instan matte, kontras diredam",
            80, 30, 240, -9, -26, -30, -23, -4, -26, 34, 12, 18, 24),
        look("so-sh", "SH Soft Highkey", "Bright transparent high-key mood", "Suasana high-key terang transparan",
            105, 34, 264, -4, -3, -30, -9, -34, -18, 34, 6, 8, 14),
        look("so-bw", "BW Monotone", "Classic black and white monotone", "Monoton hitam putih klasik",
            12, -6, 260, -1, -21, -30, 13, -24, 0, 17, 12, 16, 4),
    ) }

    private fun panasonicInspired() = looks("Panasonic-inspired") { listOf(
        look("pa-classic", "L.Classic", "Light film tones, soft contrast", "Nada film ringan, kontras lembut",
            75, 20, 248, -30, 16, 7, 13, -25, 34, 28, 16, 16, 18),
        look("pa-neo", "L.ClassicNeo", "Refreshing cyan film colour", "Warna film sian menyegarkan",
            90, 12, 254, -30, 30, -29, 30, -25, 34, 4, 14, 14, 12),
        look("pa-gold", "L.ClassicGold", "Warm yellow film tones", "Nada film kuning hangat",
            99, 8, 256, -11, 15, 9, 30, 11, 12, 16, 16, 16, 10),
        look("pa-natural", "Natural Soft", "Softer quality, lower contrast", "Kualitas lembut, kontras rendah",
            90, 14, 250, -20, 30, -21, 21, -27, 34, 24, 8, 10, 10),
        look("pa-mono", "L.Mono Rich", "Rich gradation, crisp black accents", "Gradasi kaya, aksen hitam tegas",
            3, -10, 262, -13, 30, -30, 30, -17, 34, -4, 14, 20, 4),
        look("pa-mono-d", "L.Mono Dynamic", "Dynamic highlights and shadows", "Highlight dan bayangan dinamis",
            6, -14, 264, -8, 10, -30, 11, -3, 20, 10, 18, 30, 0),
        look("pa-cinelike", "Cinelike Balance", "Film-like dynamic range balance", "Keseimbangan rentang dinamis ala film",
            95, 10, 258, -1, 30, -30, 30, -34, 34, 28, 10, 12, 10),
        look("pa-portrait", "Portrait Healthy", "Healthy beautiful skin tone", "Warna kulit sehat dan cantik",
            110, 6, 258, 26, 17, -30, 30, -1, 34, 0, 8, 12, 6),
    ) }

    private fun omInspired() = looks("OM-inspired") { listOf(
        look("om-pop", "Pop Art", "Emphasised beauty of colour", "Keindahan warna ditekankan",
            141, -12, 264, -11, -30, 30, -30, 2, -4, 34, 8, 18, 0),
        look("om-pale", "Pale Light", "Scattered warm light, slight overexposure", "Cahaya hangat menyebar, sedikit overexposure",
            76, 36, 264, 24, -27, 30, -30, 34, -16, 21, 10, 10, 22),
        look("om-grainy", "Grainy Film Mono", "Rough black and white impact", "Dampak hitam putih kasar",
            -3, -8, 258, 21, -30, 30, -11, 34, -34, 27, 38, 26, 6),
        look("om-pinhole", "Pin Hole Toy", "Old toy camera, dimmed perimeter", "Kamera mainan tua, tepi meredup",
            104, 16, 252, 14, -24, 30, -30, 34, -14, 34, 24, 52, 16),
        look("om-dramatic", "Dramatic Tone", "Dramatic local contrast mood", "Suasana kontras lokal dramatis",
            115, -14, 264, 21, -30, 9, -13, 24, 4, 23, 16, 32, 2),
        look("om-vintage", "Vintage Print", "Vintage print colour and fade", "Warna dan pudar cetakan vintage",
            84, 26, 242, 30, -30, 30, -30, 34, -34, 34, 26, 24, 30),
        look("om-bleach", "Bleach Bypass", "Subdued colour, hard contrast", "Warna diredam, kontras keras",
            67, -14, 264, 30, -21, 1, -27, 14, -18, 34, 22, 28, 2),
        look("om-instant", "Instant Film", "Film shadow and skin tones", "Bayangan dan kulit ala film",
            108, 18, 252, 30, -30, 11, -15, 34, -14, 19, 14, 20, 18),
    ) }

    private fun pentaxInspired() = looks("Pentax-inspired") { listOf(
        look("pe-bright", "Bright Sky", "Deep blue skies, fresh green leaves", "Langit biru pekat, daun hijau segar",
            123, -6, 264, -30, 5, 5, 14, -34, 34, -2, 8, 14, 2),
        look("pe-portrait", "Portrait Magenta Skin", "Magenta-leaning healthy skin", "Kulit sehat condong magenta",
            90, 8, 256, -12, 14, 29, 8, -11, 22, -28, 8, 10, 8),
        look("pe-vibrant", "Vibrant Primaries", "Blue green red primaries emphasised", "Primer biru hijau merah ditekankan",
            145, -10, 264, -25, 14, -1, 30, -33, 22, -6, 8, 16, 0),
        look("pe-muted", "Muted High-Key", "High-key low contrast, toned saturation", "High-key kontras rendah, saturasi diredam",
            72, 36, 254, -2, 30, 3, 12, -34, 22, -6, 12, 10, 20),
        look("pe-reversal", "Reversal Deep", "Deep black, rich reversal colour", "Hitam pekat, warna reversal kaya",
            129, -14, 262, -9, 23, -21, 30, -34, 34, -28, 10, 22, 0),
        look("pe-cross", "Cross Process Shift", "Shifted hue and contrast", "Rona dan kontras bergeser",
            124, 4, 258, -16, -21, -3, -18, 7, 22, 2, 22, 28, 8),
    ) }

    private fun sigmaInspired() = looks("Sigma-inspired") { listOf(
        look("si-cinema", "Cinema Shadow", "Reduced saturation, emphasised shadows", "Saturasi dikurangi, bayangan ditekankan",
            67, -14, 250, 8, -30, 30, -24, 11, 34, 34, 16, 26, 8),
        look("si-teal-orange", "Teal and Orange", "Orange skin against turquoise", "Kulit jingga melawan toska",
            112, -10, 262, 30, -18, 30, -28, 34, 34, 34, 10, 22, 2),
        look("si-sunset", "Sunset Red", "Emphasised red sunset rendering", "Rendering merah matahari terbenam ditekankan",
            121, 2, 260, 30, -30, 30, -12, 34, -4, 34, 14, 24, 6),
        look("si-forest", "Forest Green", "Emphasised green foliage rendering", "Rendering hijau dedaunan ditekankan",
            118, -4, 258, 27, 27, 30, 2, 7, 34, 34, 12, 20, 4),
        look("si-fov-blue", "Fov Classic Blue", "Rich blue sky expression", "Ekspresi langit biru kaya",
            119, -8, 264, 20, -11, 8, 4, 23, 34, 34, 8, 16, 0),
        look("si-fov-yellow", "Fov Classic Yellow", "Rich yellow colour tone emphasis", "Penekanan nada warna kuning kaya",
            104, 10, 258, 30, -18, 30, -30, -20, 26, -18, 14, 18, 8),
    ) }

    private fun appCamera() = looks("App Camera") { listOf(
        look("ap-grd-flash", "GRD Flash-style", "Indoor direct flash, dense street colour", "Flash langsung indoor, warna jalanan padat",
            128, -14, 264, -30, -30, -30, -30, 34, -22, 30, 20, 34, 0),
        look("ap-ofm-outdoor", "OFM Outdoor-style", "Outdoor no-flash clean colour", "Warna bersih outdoor tanpa flash",
            100, 4, 264, 6, -18, 30, -24, 29, 8, 26, 10, 12, 4),
        look("ap-fxn-temp", "FXN Temp-style", "Adjustable-temperature film colour", "Warna film temperatur bisa diatur",
            97, 8, 256, 30, -30, 30, -22, 34, -34, 34, 16, 16, 10),
        look("ap-cpm35", "CPM35 Compact-style", "Film compact snapshot colour", "Warna snapshot kamera film kompak",
            122, -2, 262, 18, -8, 22, -14, 10, -30, 12, 22, 20, 12),
        look("ap-ccd-r", "CCD R-style", "Small CCD colour, hard flash whites", "Warna CCD kecil, putih flash tegas",
            123, -6, 264, 25, -30, 17, -30, 34, -14, 34, 16, 28, 0),
        look("ap-disposable", "Disposable-style", "Single-use camera colour and falloff", "Warna dan falloff kamera sekali pakai",
            92, 22, 248, -24, 18, -20, 24, -26, 20, -24, 30, 38, 22),
        look("ap-dark-sunset", "Dark Sunset", "Dark sunset sky, warm skin, deep edges", "Langit senja gelap, kulit hangat, tepi pekat",
            125, -14, 252, 30, -30, 30, -30, 34, -30, 34, 12, 36, 4),
        look("ap-red-flash", "Red Flash Night", "Red night flash, magenta shadows", "Flash malam merah, bayangan magenta",
            96, -14, 246, 30, -30, 26, -30, -30, 30, -30, 24, 44, 8),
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
