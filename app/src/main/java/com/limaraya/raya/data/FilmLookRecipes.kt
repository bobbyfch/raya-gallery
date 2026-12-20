package com.limaraya.raya.data

/**
 * Original affine looks, not stock emulations. Neutral anchors are RGB code values.
 * Creative direction: colour-negative saturation, daylight vs tungsten balance,
 * and monochrome channel filtration. No manufacturer matrices or LUTs used.
 */
internal object FilmLookRecipes {
    val curatedIds = listOf(
        "utara-es", "lembar-pagi", "siang-jujur", "wajah-terang",
        "jarak-merah", "cetakan-lokal", "buku-catatan", "lampu-dapur",
        "kaca-siang", "halte-biru", "tinta-netral", "nada-perak",
    )

    val families: Map<String, List<FilmFilter>> = linkedMapOf(
        "Limaraya Editions" to limarayaEditions(),
        "Everyday" to everyday(),
        "Portrait" to portrait(),
        "Editorial" to editorial(),
        "Print & Negative" to printNegative(),
        "Documentary" to documentary(),
        "Available Light" to availableLight(),
        "Slide" to slide(),
        "Night" to night(),
        "Monochrome" to monochrome(),
    )

    // These families are independent Raya interpretations. Numbering in the
    // iPhone-inspired roll is an editorial index, not a sensor/model calibration.
    val cameraFamilies: Map<String, List<FilmFilter>> = linkedMapOf(
        "iPhone-inspired" to phoneArchive(),
        "Fuji-inspired" to japanChrome(),
        "Kodak-inspired" to negativeLab(),
        "Pocket CCD" to pocketCcd(),
        "Instant & Flash" to instantFlash(),
    )

    val cameraFeaturedIds = listOf("ip-roll-03", "ip-roll-08", "ip-roll-13", "ip-roll-18",
        "fc-chrome", "kn-sunprint", "ccd-blue-hour", "if-direct")

    // Independent RGB starting points, not Leica camera profiles or LUTs.
    val leicaReferences = looks("Leica reference") { listOf(
        look("lc-chrome", "Chrome reference", "Quiet colour, defined shadows", "Warna tenang, bayangan tegas",
            76, -11, 254, -7, -3, 12, 2, -8, 3, 7, 6, 3, 0),
        look("lc-classic", "Classic reference", "Warm highlights with clear blacks", "Cahaya hangat, hitam tegas",
            73, -14, 251, -2, 1, 25, 5, 7, -5, -7, 9, 5, 1),
        look("lc-contemporary", "Contemporary reference", "Open shadows, neutral whites, subtle red", "Bayangan terbuka, putih netral, merah tipis",
            97, 11, 252, 5, -6, 7, 0, 5, 2, -1, 4, 3, 1),
    ) } + monos("Leica reference") { listOf(
        mono("lc-selenium", "Selenium reference", "Cool silver-grey, soft contrast", "Kelabu perak dingin, kontras lembut",
            24, 65, 11, 12, 248, -7, -2, 9, 4),
    ) }

    val ricohReferences = looks("Ricoh GR reference") { listOf(
        look("gr-positive", "GR positive reference", "Dense shadows, clean distinct blues", "Bayangan padat, biru jernih",
            112, -11, 253, -12, 3, 4, -1, -11, 7, 9, 5, 4, 0),
        look("gr-negative", "GR negative reference", "Restrained greens and open midtones", "Hijau tertahan, midtone terbuka",
            83, 10, 249, -2, 5, 12, -1, -6, -12, -5, 7, 3, 2),
    ) }

    private fun phoneArchive() = looks("iPhone-inspired") { listOf(
        look("ip-roll-01", "First Pocket", "Moss shadows · pale sun", "Bayang lumut · matahari pucat",
            76, 16, 237, -8, 25, -5, -2, 2, -2, 8, 13, 6, 10),
        look("ip-roll-02", "Low Res", "Soft blacks · apricot whites", "Hitam lunak · putih aprikot",
            85, 27, 250, -7, 6, 31, 8, -3, -4, -5, 20, 9, 11),
        look("ip-roll-03", "Cafe Window", "Magenta shade · cool daylight", "Bayang magenta · siang dingin",
            97, 8, 257, 17, -27, -9, -3, -15, 10, 3, 9, 5, 3),
        look("ip-roll-04", "Backlit Street", "Deep blacks · blue glare", "Hitam pekat · pendar biru",
            92, -13, 270, -20, 1, -25, -6, 2, 8, 15, 6, 6, 0),
        look("ip-roll-05", "Pocket Flash", "Direct flash · skin pink", "Flash langsung · kulit merah muda",
            111, 1, 270, 2, -9, 9, -7, 12, -6, 11, 8, 14, 2),
        look("ip-roll-06", "Cloud Break", "Clear blue · quiet greens", "Biru jernih · hijau tenang",
            107, 8, 261, -12, -2, -10, 4, -2, -11, -9, 2, 4, 1),
        look("ip-roll-07", "Warm Day", "Peach light · cyan shade", "Cahaya persik · bayang sian",
            104, 18, 258, -20, 14, 32, 5, 7, -4, -9, 4, 4, 2),
        look("ip-roll-08", "Train Glass", "Cool shade · glassy whites", "Bayang dingin · putih bening",
            72, -8, 275, -8, 21, -22, 8, -7, 18, -4, 3, 4, 1),
        look("ip-roll-09", "Neon Market", "Coral reds · mint light", "Merah koral · cahaya mint",
            120, 2, 259, 3, 12, -8, 25, -4, 10, 8, 7, 5, 0),
        look("ip-roll-10", "Wide Window", "Airy shadows · neutral whites", "Bayang lapang · putih netral",
            72, 26, 265, 2, 3, 1, -3, -5, -4, 7, 0, 1, 2),
        look("ip-roll-11", "Studio Rose", "Rose mids · slate blues", "Nada mawar · biru batu",
            94, 2, 254, 3, -11, 13, -14, 16, 1, -18, 2, 3, 1),
        look("ip-roll-12", "Rain Asphalt", "Graphite contrast · quiet teal", "Kontras grafit · toska tenang",
            70, -14, 257, -10, 12, -9, 0, -13, 19, -8, 4, 7, 0),
        look("ip-roll-13", "Day Neutral", "Clear daylight · neutral skin", "Siang jernih · kulit netral",
            97, 3, 259, 8, -4, 8, -4, -6, 5, -2, 0, 0, 0),
        look("ip-roll-14", "Late Indoor", "Amber bounce · stable greens", "Pantulan ambar · hijau tenang",
            87, 9, 256, 13, 3, 41, 7, -12, 8, -12, 2, 4, 2),
        look("ip-roll-15", "Stage Light", "Cool white · bright violet", "Putih dingin · violet terang",
            108, 0, 252, -11, -19, -10, -14, -10, -7, 21, 5, 4, 1),
        look("ip-roll-16", "Clean Skin", "Airy portrait · peach midtones", "Potret ringan · nada persik",
            89, 16, 265, 9, -7, 17, -2, 8, -6, -6, 0, 2, 1),
        look("ip-roll-17", "Midnight LED", "Blue blacks · cool LED whites", "Hitam biru · putih LED dingin",
            91, -5, 253, -34, -7, -30, 3, -9, 13, 25, 8, 8, 0),
        look("ip-roll-18", "Air and Ink", "White light · ink-blue depth", "Cahaya putih · biru tinta pekat",
            102, -9, 266, -27, -15, 14, 3, -13, -9, 15, 1, 3, 0),
    ) }

    private fun japanChrome() = looks("Fuji-inspired") { listOf(
        look("fc-chrome", "Chrome Walk", "Muted red · cool shadows", "Merah redup · bayang dingin",
            66, -11, 255, -15, 3, -14, -7, -18, -9, 17, 13, 8, 4),
        look("fc-green", "Garden Slide", "Leaf greens · clear blues", "Hijau daun · biru jernih",
            132, 0, 263, -18, 7, -16, -6, -15, 24, -9, 12, 9, 2),
        look("fc-soft", "Silk Portrait", "Muted pink · delicate whites", "Merah muda redup · putih lembut",
            67, 21, 248, 12, -16, -5, -6, 18, 9, -1, 18, 3, 5),
        look("fc-neg", "City Negative", "Copper reds · turquoise shade", "Merah tembaga · teduh toska",
            110, -9, 251, -24, 25, 18, 10, 19, 8, -12, 18, 6, 3),
        look("fc-amber", "Album Light", "Amber whites · violet lows", "Putih ambar · bayang violet",
            85, 14, 246, -4, -29, 26, 5, -5, -4, -4, 16, 5, 5),
        look("fc-clear", "Bright Clear", "Olive and cobalt · bright whites", "Zaitun dan kobalt · putih terang",
            110, -4, 265, -3, 6, 4, 5, -12, -18, 12, 8, 4, 0),
    ) }

    private fun negativeLab() = looks("Kodak-inspired") { listOf(
        look("kn-sunprint", "Sun Print", "Honey light · blue shadows", "Cahaya madu · bayang biru",
            113, 2, 266, -17, 2, 34, 16, 12, 8, -8, 22, 9, 4),
        look("kn-portrait", "Portrait Negative", "Warm skin · subdued greens", "Kulit hangat · hijau tenang",
            83, 13, 253, 5, 5, 21, 4, 19, -11, -6, 13, 5, 2),
        look("kn-saturated", "Saturated Print", "Crimson and cyan · fine grain", "Merah tua dan sian · grain halus",
            138, -8, 265, -8, -8, 3, -6, 12, 19, 25, 7, 5, 2),
        look("kn-400", "Journeyman 400", "Bright colour · warm mids", "Warna terang · nada hangat",
            124, 6, 250, 14, 18, 9, 9, 14, -18, -8, 28, 7, 6),
        look("kn-tungsten", "Tungsten Scan", "Icy tungsten · rose red", "Tungsten dingin · merah mawar",
            111, -8, 247, -18, 5, -32, -4, 18, 1, 17, 24, 18, 3),
        look("kn-aged", "Late Lab", "Rust red · faded cyan", "Merah karat · sian pudar",
            71, 26, 245, -27, 12, 25, 12, 17, -13, 6, 28, 13, 11),
    ) }

    private fun pocketCcd() = looks("Pocket CCD") { listOf(
        look("ccd-school", "School Trip", "Sky cyan · hard whites", "Langit sian · putih tegas",
            119, 1, 278, -19, 2, -15, 11, -8, 16, 16, 10, 6, 0),
        look("ccd-party", "Party Compact", "Magenta shadows · flash white", "Bayang magenta · putih flash",
            112, -10, 281, -9, -23, 4, 8, -17, 2, -3, 17, 18, 0),
        look("ccd-el", "Elevator Mirror", "Fluorescent jade · sharp grey", "Hijau neon · kelabu tajam",
            86, -3, 261, -5, 29, -1, 25, -12, 13, 4, 12, 7, 2),
        look("ccd-blue-hour", "Blue Hour", "Electric blue · dark red", "Biru elektrik · merah gelap",
            114, -14, 242, -28, -7, -36, 8, -18, 3, 27, 13, 12, 1),
        look("ccd-sun", "Beach Compact", "Punched orange · chalk cyan", "Jingga tegas · sian kapur",
            127, 11, 273, 4, 3, 21, 21, 16, 2, -16, 7, 7, 0),
        look("ccd-web", "Web Album", "Pale green wash · lifted blacks", "Baur hijau pucat · hitam terangkat",
            74, 29, 247, 6, 31, 6, 11, -14, 19, -20, 20, 10, 10),
    ) }

    private fun instantFlash() = looks("Instant & Flash") { listOf(
        look("if-direct", "Direct Flash", "Cold flash · dense edges", "Flash dingin · tepi pekat",
            108, -10, 279, -24, -12, -7, -4, 4, 20, 7, 14, 30, 0),
        look("if-milk", "Milk Print", "Cream print · lifted blacks", "Cetak krem · hitam terangkat",
            67, 36, 244, 11, 10, 19, 6, -3, 5, -7, 26, 17, 18),
        look("if-expired", "Expired Pack", "Lilac shadows · pink whites", "Bayang lilak · putih merah muda",
            75, 32, 241, -15, -23, 19, -17, 12, 18, -3, 28, 20, 14),
        look("if-front", "Doorstep Flash", "Hard coral · cyan greys", "Koral tegas · kelabu sian",
            107, -2, 275, -16, 21, -8, 1, 22, 15, -14, 24, 24, 4),
        look("if-lobby", "Lobby Print", "Golden flash · violet shade", "Flash emas · teduh violet",
            95, 5, 266, -5, -30, 32, 9, -14, 14, -12, 18, 18, 6),
    ) }

    private fun limarayaEditions() = looks("Limaraya Editions") { listOf(
        look("utara-es", "Utara Es", "Ice-blue windows", "Biru es di kaca",
            86, 3, 253, -16, 1, 2, -8, -2, 0, 4, 15, 5, 4),
        look("pintu-laut", "Pintu Laut", "Prussian blues", "Biru Prusia",
            113, -5, 257, -17, -1, 19, -17, -4, 2, -3, 10, 8, 8),
        look("lembar-pagi", "Lembar Pagi", "Clean blue-grey paper", "Kertas kelabu biru",
            73, 15, 250, -6, 1, -5, -14, -1, -2, 2, 8, 3, 4),
        look("blok-kaca", "Blok Kaca", "Silvery reds and cyan", "Merah perak dan sian",
            99, 6, 264, -13, 11, 13, 4, -8, -9, 12, 5, 3, 3),
        look("embun-jendela", "Embun Jendela", "Blue-grey against peach", "Kelabu biru dan persik",
            81, 12, 246, -21, -4, 20, 10, 1, 2, 6, 7, 6, 4),
        look("kolam-atap", "Kolam Atap", "Deep blue, lifted teal", "Biru pekat, toska terang",
            125, 13, 260, -22, 8, -1, -16, -9, -7, 18, 10, 7, 6),
        look("langit-abang", "Langit Abang", "Brick red against slate", "Merah bata dan kelabu batu",
            113, 3, 248, -11, -6, 15, 4, 18, -8, -9, 11, 6, 7),
        look("terminal-awan", "Terminal Awan", "Mauve air and cream", "Ungu muda dan krem",
            78, 9, 255, 1, -17, 33, 14, -8, 3, 13, 8, 8, 4),
        look("asap-biru", "Asap Biru", "Deep blue ink on grey", "Tinta biru di atas kelabu",
            42, 0, 251, -26, 8, 9, -9, -11, 0, 17, 22, 13, 7),
        look("pesisir-kapur", "Pesisir Kapur", "Chalky teal, bright cream", "Toska kapur, krem terang",
            89, 22, 247, -19, 9, 12, 17, 0, 7, -12, 16, 11, 8),
        look("sore-di-atap", "Sore di Atap", "Periwinkle and faded rose", "Biru lembayung dan mawar pudar",
            77, 16, 244, -8, -12, -14, 4, 11, 0, 15, 17, 10, 6),
        look("tirai-kelabu", "Tirai Kelabu", "Cool neutrals, quiet ochre", "Netral dingin, oker lembut",
            52, 5, 257, -12, 4, 12, -5, 2, -19, 4, 12, 5, 2),
        look("debu-koral", "Debu Koral", "Muted slate against coral", "Kelabu batu dan koral",
            97, -1, 254, -8, -8, 22, 17, 10, -7, -9, 11, 9, 5),
        look("jalur-nila", "Jalur Nila", "Ink indigo and violet", "Tinta nila dan ungu",
            108, -8, 265, -20, -13, 7, -11, -1, 2, 20, 14, 10, 8),
        look("sela-hujan", "Sela Hujan", "Cool stone and clay", "Batu dingin dan tanah liat",
            70, 7, 240, -18, 5, 24, 5, 7, -13, -1, 10, 5, 6),
        look("ubin-timur", "Ubin Timur", "Clear turquoise tile", "Toska ubin bening",
            117, 6, 250, -17, 9, 28, -2, -12, 4, 3, 11, 8, 5),
    ) }

    private fun everyday() = looks("Everyday") { listOf(
        look("siang-jujur", "Siang Jujur", "Clear everyday colour", "Warna harian jernih",
            104, 0, 254, 1, 1, 0, 1, 0, 0, 0, 0, 0, 0),
        look("siang-ternaung", "Siang Ternaung", "Cool open shade", "Teduh biru lembut",
            92, 11, 260, 4, 5, 19, 15, -3, 1, -4, 0, 0, 2),
        look("beras-putih", "Beras Putih", "Bright off-white interiors", "Interior putih gading",
            80, 4, 275, -5, 3, 12, 8, -9, -3, 3, 2, 0, 1),
        look("jalan-bebas", "Jalan Bebas", "A crisp street snapshot", "Potret jalan yang tegas",
            109, -6, 266, -3, 0, 7, -6, 13, 5, -4, 5, 3, 2),
        look("gelas-soda", "Gelas Soda", "Lime, orange and cold blue", "Limau, jingga, biru dingin",
            123, -1, 266, -5, 8, 1, 5, 15, 12, -1, 5, 2, 2),
        look("siang-simpang", "Siang Simpang", "Stronger reds with blue air", "Merah tegas dengan udara biru",
            115, 7, 250, -11, -4, 18, 3, 11, -7, 4, 4, 4, 2),
        look("toko-cahaya", "Toko Cahaya", "Balanced mixed light", "Cahaya campur yang seimbang",
            90, 10, 251, 9, -11, -9, 14, -4, -3, 6, 1, 2, 2),
        look("sapuan-awal", "Sapuan Awal", "Gentle high-key daylight", "Siang lembut dan terang",
            78, 16, 254, 3, 4, 9, -4, -8, 0, -8, 2, 2, 2),
        look("angin-meja", "Angin Meja", "Cool greys, lively greens", "Kelabu dingin, hijau hidup",
            98, 3, 253, -5, 10, -3, -1, -1, 10, -2, 2, 0, 1),
        look("kopi-pagi", "Kopi Pagi", "Tan stone and rich detail", "Batu kecoklatan, detail kaya",
            99, -2, 258, 11, 1, 13, 2, 6, -9, 1, 6, 4, 2),
        look("bata-teduh", "Bata Teduh", "Muted red, neutral whites", "Merah redup, putih netral",
            87, 7, 258, 10, -3, -1, -2, 10, 1, -2, 3, 3, 3),
        look("saku-sore", "Saku Sore", "Soft contrast, lavender shade", "Kontras lembut, teduh lavender",
            83, 18, 243, -6, -9, 10, -4, 3, -2, 5, 7, 3, 4),
        look("koridor-putih", "Koridor Putih", "Clean whites, cool shadows", "Putih jernih, bayangan dingin",
            86, -3, 271, -14, 4, 14, -7, 0, -7, -4, 3, 1, 1),
        look("ubin-mint", "Ubin Mint", "Mint cast, restrained reds", "Semburat mint, merah lembut",
            88, 11, 256, -9, 15, 6, 2, -9, 5, 0, 3, 1, 2),
        look("serambi-senja", "Serambi Senja", "Cream light, peach shadows", "Cahaya krem, bayangan persik",
            101, 2, 252, 20, -2, 29, 4, 0, -9, -2, 3, 4, 1),
        look("linen-kering", "Linen Kering", "Low chroma, soft wheat", "Warna lembut, krem gandum",
            60, 8, 249, 12, 2, 13, 10, 4, -8, -5, 4, 1, 2),
    ) }

    private fun portrait() = looks("Portrait") { listOf(
        look("wajah-terang", "Wajah Terang", "Clear daylight and warm skin tones", "Siang jernih dan warna kulit hangat",
            95, 3, 261, 5, 0, 11, 0, -6, -4, 5, 0, 0, 1),
        look("buku-pasfoto", "Buku Pasfoto", "Neutral studio contrast", "Kontras studio netral",
            82, -6, 266, 2, 1, 7, -2, -3, -2, -3, 2, 3, 2),
        look("mata-air", "Mata Air", "Soft cyan in shaded portraits", "Sian lembut pada potret teduh",
            91, 13, 254, -13, 6, 14, 5, -7, -9, 3, 2, 3, 1),
        look("ruang-nila", "Ruang Nila", "Lavender bounce, warm white", "Pantulan lavender, putih hangat",
            94, 5, 250, -7, -13, 17, 18, -5, 4, 7, 5, 5, 1),
        look("lensa-lembut", "Lensa Lembut", "Quiet contrast, rose tint", "Kontras tenang, rona merah muda",
            83, 20, 244, 9, -5, 11, -5, 3, -7, 6, 4, 5, 3),
        look("kulit-kapas", "Kulit Kapas", "Cream whites, neutral shadows", "Putih krem, bayangan netral",
            88, 8, 264, 1, 2, 19, 4, -8, -4, -4, 1, 2, 2),
        look("beranda-sore", "Beranda Sore", "Copper sunlight, cool shadows", "Cahaya tembaga, bayangan dingin",
            96, -1, 259, -8, 4, 24, 7, 4, -6, -5, 4, 3, 2),
        look("keteduhan", "Keteduhan", "Gentle shadows, pink daylight", "Bayangan lembut, siang merah muda",
            78, 14, 254, 9, -4, 16, -8, 0, -7, -6, 2, 2, 2),
        look("lampu-rias", "Lampu Rias", "Neutral warmth with pinkish whites", "Hangat netral, putih kemerahan",
            106, 3, 251, 6, 2, 14, -12, -6, 2, 1, 2, 3, 1),
        look("wajah-tegas", "Wajah Tegas", "Defined contrast, desaturated colour", "Kontras tegas, warna diredam",
            69, -9, 269, 4, -6, 17, 3, 5, -2, -1, 5, 4, 1),
        look("pasir-abu", "Pasir Abu", "Pale grey with taupe", "Kelabu pucat dengan nuansa tanah",
            75, 19, 241, 16, 5, 4, 1, 4, 2, -7, 6, 3, 2),
        look("sinar-madu", "Sinar Madu", "Amber daylight, cool off-white", "Siang amber, putih dingin",
            102, 6, 254, 23, 2, 3, 8, -3, 2, -4, 2, 3, 2),
        look("cermin-bening", "Cermin Bening", "Light blue fill without a strong cast", "Pantulan biru tipis tanpa warna dominan",
            91, 1, 263, -9, -1, -4, -2, -4, 5, -8, 2, 2, 2),
        look("merah-muda-netral", "Merah Muda Netral", "Balanced skin, restrained green", "Kulit seimbang, hijau lembut",
            104, 11, 255, 5, -5, -1, 1, 4, -9, 7, 2, 2, 1),
        look("warna-bisik", "Warna Bisik", "Near-pastel portrait", "Potret nyaris pastel",
            50, 15, 247, 1, -8, 8, 3, 2, 4, 2, 2, 3, 1),
        look("kaca-pasir", "Kaca Pasir", "Dusky neutral portrait", "Potret netral redup",
            86, 0, 242, 14, 1, -10, -2, -1, -2, -5, 4, 5, 2),
    ) }

    private fun editorial() = looks("Editorial") { listOf(
        look("jarak-merah", "Jarak Merah", "Red over desaturated neutrals", "Merah di atas warna netral redup",
            98, -3, 264, -1, -3, 20, 6, 23, -17, -4, 11, 6, 3),
        look("lemari-kobalt", "Lemari Kobalt", "Strong cobalt accents", "Aksen kobalt tegas",
            119, -8, 259, -21, 2, 9, -19, -15, 17, 15, 9, 8, 5),
        look("lipstik-dingin", "Lipstik Dingin", "Peony red and cool white", "Merah peoni dan putih dingin",
            115, 7, 259, -12, -15, 2, -11, 14, 5, 14, 9, 5, 3),
        look("apel-mentah", "Apel Mentah", "Yellow-green over mute red", "Hijau limau, merah diredam",
            111, 1, 257, -3, 18, 4, 12, -13, 17, -10, 7, 6, 3),
        look("kain-perak", "Kain Perak", "Silver, black, faint colour", "Perak, hitam, sedikit warna",
            42, -14, 279, -5, -3, 0, 4, 3, 3, 2, 17, 10, 4),
        look("baja-persik", "Baja Persik", "Steel blue with peach highlights", "Biru baja dengan terang persik",
            99, 7, 263, -27, 4, 26, 8, 19, -8, -3, 12, 12, 6),
        look("kuning-peron", "Kuning Peron", "Warm yellow, deep cobalt", "Kuning hangat, kobalt pekat",
            128, -3, 255, -12, 6, 34, 8, -7, 3, 12, 8, 6, 5),
        look("kertas-ungu", "Kertas Ungu", "Dusty lilac page", "Halaman ungu berdebu",
            66, 14, 250, -8, -22, -8, -6, 2, -5, 3, 7, 4, 4),
        look("lampu-putih", "Lampu Putih", "Pale highlights, blue black", "Terang pucat, hitam kebiruan",
            75, -6, 275, -19, 1, -7, 9, -9, -6, 0, 13, 8, 2),
        look("gincu-bata", "Gincu Bata", "Terracotta with green contrast", "Terakota dan kontras hijau",
            98, 5, 248, 16, -6, 29, 9, 11, 1, -8, 10, 6, 5),
        look("bunga-listrik", "Bunga Listrik", "Electric fuchsia alongside cyan", "Fuksia elektrik dan sian",
            133, 5, 258, -12, -9, 0, 0, 6, 12, 19, 11, 6, 5),
        look("hijau-krom", "Hijau Krom", "Chrome green on ink", "Hijau krom di atas tinta",
            103, -10, 260, -14, 20, -10, 5, -11, 17, 9, 13, 13, 5),
        look("dingin-kapur", "Dingin Kapur", "Pastel cool paper", "Kertas pastel dingin",
            70, 23, 257, -18, -7, -5, 11, -11, 13, 14, 4, 3, 4),
        look("panggung-merah", "Panggung Merah", "Hard crimson and graphite", "Merah tua tegas, grafit",
            120, -12, 275, 12, -10, 23, -5, 23, -10, 3, 15, 16, 5),
        look("lembayung-studio", "Lembayung Studio", "Lavender with a soft green countertone", "Lavender dengan imbangan hijau lembut",
            95, 13, 250, 4, 7, -19, -19, 6, 0, 11, 6, 5, 5),
        look("batu-navy", "Batu Navy", "Neutral middle tones, navy low end", "Nada tengah netral dan gelap biru navy",
            82, -8, 259, -25, 6, 11, -3, 0, 8, 15, 10, 15, 6),
    ) }

    private fun printNegative() = looks("Print & Negative") { listOf(
        look("cetakan-lokal", "Cetakan Lokal", "Warm consumer negative", "Negatif konsumen hangat",
            112, 12, 248, 9, 1, 22, 7, 6, -3, -4, 17, 9, 6),
        look("amplop-lama", "Amplop Lama", "Warm paper and lifted black", "Kertas hangat, hitam terangkat",
            72, 21, 239, 23, 4, 20, -1, 0, -9, -4, 21, 13, 8),
        look("warna-pasar", "Warna Pasar", "Bold orange and green in daylight", "Jingga dan hijau mencolok di siang hari",
            124, 8, 252, 13, 3, 27, 11, 13, 9, -10, 19, 9, 7),
        look("cerah-pindai", "Cerah Pindai", "Bright print scan, light peach", "Pindai cetakan terang, persik muda",
            104, 18, 264, 11, -2, 17, 4, -11, -7, 2, 15, 7, 6),
        look("plastik-foto", "Plastik Foto", "Cool cast, saturated edges", "Rona dingin, warna tegas",
            128, 8, 252, -18, -4, -4, -4, 6, 11, 8, 20, 12, 6),
        look("tujuh-menit", "Tujuh Menit", "Fast-lab cyan with green paper", "Hasil lab cepat, kertas kehijauan",
            98, 13, 243, -14, 15, -14, 12, 4, -10, 9, 20, 14, 8),
        look("album-embun", "Album Embun", "Pale blue-grey print", "Cetakan kelabu biru pucat",
            72, 19, 246, -9, -7, -15, -1, 4, 2, 8, 19, 10, 7),
        look("foto-vila", "Foto Vila", "Sun-bleached warm print", "Cetakan hangat pudar kena matahari",
            79, 15, 249, 31, 8, 19, 1, -7, -4, -3, 21, 12, 10),
        look("hijau-suram", "Hijau Suram", "Olive cast and matte black", "Rona zaitun, hitam matte",
            67, 13, 244, 8, 21, 16, 11, 3, 0, -14, 20, 17, 7),
        look("ubin-instan", "Ubin Instan", "Soft cyan and porcelain white", "Sian lembut dan putih porselen",
            93, 17, 254, -19, 19, 8, 2, -8, 8, -5, 17, 13, 9),
        look("foto-beranda", "Foto Beranda", "Peach cast against faded shadows", "Rona persik dalam bayangan pudar",
            105, 21, 244, 24, -7, 8, 7, 6, -1, -9, 22, 14, 8),
        look("positif-gelap", "Positif Gelap", "Warm dark tones, cool highlights", "Gelap hangat, terang dingin",
            112, -5, 250, 17, 3, -20, -8, 9, 5, 0, 18, 10, 8),
        look("arsip-lavender", "Arsip Lavender", "Soft magenta cast and old-paper whites", "Rona magenta lembut, putih kertas lama",
            72, 25, 240, -8, -15, 23, -7, -2, -3, 6, 21, 12, 9),
        look("hampir-sepia", "Hampir Sepia", "Muted brown editorial print", "Cetakan coklat redup",
            36, 22, 242, 20, 3, 32, 6, 0, -4, 0, 21, 10, 9),
        look("jendela-lab", "Jendela Lab", "Balanced negative with mint shadows", "Negatif seimbang, bayangan mint",
            97, 17, 260, -12, 16, 10, -9, 2, 18, -3, 18, 8, 9),
        look("klasik-ceri", "Klasik Ceri", "Cherry red with dense print colour", "Merah ceri, warna cetak pekat",
            118, 14, 255, 14, -10, 9, 4, 19, -5, -1, 22, 11, 7),
    ) }

    private fun documentary() = looks("Documentary") { listOf(
        look("pasar-pukul-enam", "Pasar Pukul Enam", "Pale green shadows, bright detail", "Bayangan hijau pucat, detail terang",
            92, 2, 266, -12, 17, 7, 0, 7, 3, -5, 17, 6, 2),
        look("buku-catatan", "Buku Catatan", "Neutral reportage print", "Cetakan reportase netral",
            81, -4, 265, 0, 0, 0, 0, 2, -3, 5, 16, 7, 1),
        look("payung-di-jalan", "Payung di Jalan", "Muted grey with red contrast", "Kelabu redup, kontras merah",
            88, -2, 252, -7, -2, 12, 2, 19, -13, 8, 18, 8, 3),
        look("pelabuhan-sepi", "Pelabuhan Sepi", "Blue hour before sunrise", "Biru sebelum matahari terbit",
            73, 1, 243, -19, -5, 4, 10, -1, 15, -3, 19, 9, 4),
        look("kaca-warung", "Kaca Warung", "Counteracting green fixtures", "Menetralkan nuansa lampu hijau",
            89, 3, 259, 10, -19, 11, -11, -5, -11, 8, 15, 4, 5),
        look("tanah-basah", "Tanah Basah", "Low chroma, cool wet earth", "Warna redup, tanah basah dingin",
            64, 8, 246, -12, 8, 8, -8, 1, 8, -2, 19, 8, 3),
        look("bagasi-bus", "Bagasi Bus", "Cool blacks, yellow paint", "Hitam dingin, cat kuning",
            102, -9, 250, -20, -5, 20, 9, 8, 1, -8, 20, 11, 5),
        look("terik-pasir", "Terik Pasir", "Dry warm whites, firm blacks", "Putih hangat kering, hitam tegas",
            106, -7, 267, 15, 11, 12, 4, 2, -3, 2, 16, 9, 4),
        look("lampu-peron", "Lampu Peron", "Concrete grey and warm lights", "Kelabu beton, lampu hangat",
            70, 10, 260, -9, 2, 27, 7, -6, 7, -1, 19, 7, 3),
        look("halaman-jalan", "Halaman Jalan", "Dusty green and vivid warm hues", "Hijau berdebu, warna hangat tegas",
            103, 8, 263, 14, 12, 5, 3, -3, -8, -14, 16, 9, 4),
        look("sudut-kota", "Sudut Kota", "Cool contrast for overcast scenes", "Kontras dingin untuk cuaca mendung",
            93, -8, 266, -12, 3, -3, -8, 5, 5, 10, 17, 8, 2),
        look("pesisir-mendung", "Pesisir Mendung", "Grey-blue and wet stone", "Kelabu biru dan batu basah",
            62, 16, 251, -11, -1, -15, 2, -7, 2, 9, 18, 7, 6),
        look("rumah-kaca", "Rumah Kaca", "Cyan whites, warm dark greens", "Putih sian, hijau gelap hangat",
            90, 1, 257, 13, 5, -19, 4, 7, -9, -1, 16, 6, 4),
        look("jeda-kuning", "Jeda Kuning", "Faded yellow and neutral midtones", "Kuning pudar, nada tengah netral",
            77, 7, 251, 18, 9, 7, -1, 5, -7, 7, 18, 6, 4),
        look("sisi-rel", "Sisi Rel", "Tough neutral contrast, magenta air", "Kontras netral tegas, rona magenta",
            78, -10, 273, 6, -13, -10, -4, 7, 7, -3, 21, 11, 5),
        look("lapak-awan", "Lapak Awan", "Open shadows and crisp ochre", "Bayangan terbuka, oker jernih",
            99, 18, 260, 2, 4, 21, -8, 6, 9, -3, 18, 7, 5),
    ) }

    private fun availableLight() = looks("Available Light") { listOf(
        look("lampu-dapur", "Lampu Dapur", "Incandescent warm white", "Putih hangat lampu pijar",
            98, 3, 258, 13, 2, 28, -3, -10, -1, 2, 8, 9, 2),
        look("kaca-malam", "Kaca Malam", "Blue window spill, neutral lamps", "Pantulan jendela biru, lampu netral",
            97, -5, 258, -27, 6, 3, 5, 2, 5, 11, 8, 8, 2),
        look("koridor-neon", "Koridor Neon", "Neutralised fluorescent green", "Hijau fluoresen diredam",
            91, 6, 252, 11, -24, 3, -15, -1, -10, 5, 13, 7, 2),
        look("bohlam-madu", "Bohlam Madu", "Golden light and smoky blue", "Cahaya keemasan, biru berasap",
            79, 8, 248, -20, -4, 33, 2, 6, 6, -10, 12, 11, 4),
        look("lampu-ungu", "Lampu Ungu", "Magenta spill and warmer highlights", "Rona magenta, terang hangat",
            94, 10, 256, -2, -24, 21, -3, 13, -3, 6, 11, 12, 3),
        look("pagi-sebelum", "Pagi Sebelum", "Cool predawn softness", "Lembut dingin sebelum fajar",
            81, 11, 245, -18, 4, -29, -4, -3, 3, 2, 8, 6, 3),
        look("jalan-natrium", "Jalan Natrium", "Sodium amber and dense reds", "Amber natrium, merah pekat",
            106, 0, 249, 28, 4, 36, 12, 14, -6, -11, 15, 13, 5),
        look("dingin-lift", "Dingin Lift", "Cool tint with pink steel", "Rona dingin dan baja kemerahan",
            91, 8, 258, -6, -11, -16, -9, 5, 6, 1, 7, 6, 2),
        look("kipas-tangga", "Kipas Tangga", "Tungsten compensation, muted greens", "Koreksi tungsten, hijau redup",
            82, -5, 259, -24, -5, -11, -8, 8, -6, 5, 9, 8, 2),
        look("lampu-mandi", "Lampu Mandi", "Cool glass and yellow-green paper", "Kaca dingin, kertas hijau kekuningan",
            89, 12, 257, -21, 13, 15, 19, -8, 4, -7, 9, 6, 2),
        look("kilas-putih", "Kilas Putih", "Hard white direct-flash contrast", "Kontras putih kuat ala flash langsung",
            112, -13, 279, -1, -6, 6, 2, 0, -3, 3, 10, 12, 4),
        look("mika-pink", "Mika Pink", "Raspberry shadow cast", "Bayangan merah rasberi",
            111, -4, 259, 16, -19, 7, -4, 6, -4, 13, 10, 9, 3),
        look("pantulan-led", "Pantulan LED", "Cyan spill against white", "Pantulan sian di atas putih",
            103, 5, 268, -25, 10, -8, 3, -5, -2, 10, 8, 5, 3),
        look("kelip-pucat", "Kelip Pucat", "Muted indoor tungsten", "Tungsten interior redup",
            67, 8, 250, 18, 2, 26, 8, 4, -8, 0, 9, 5, 4),
        look("ruang-redam", "Ruang Redam", "Flattened mixed-light cast", "Rona lampu campur yang diredam",
            63, 18, 245, 10, -9, -13, -4, 8, 5, -13, 10, 6, 3),
        look("senja-buangan", "Senja Buangan", "Warm magenta high end, blue low end", "Terang magenta hangat, gelap biru",
            116, 3, 247, -24, -4, 29, -8, 4, 7, 4, 9, 8, 3),
    ) }

    private fun slide() = looks("Slide") { listOf(
        look("kaca-siang", "Kaca Siang", "Transparent daylight saturation", "Saturasi siang sejernih kaca",
            123, -4, 267, 0, 2, -1, 0, 3, 7, 5, 5, 7, 0),
        look("biru-dalam", "Biru Dalam", "Rich ultramarine", "Ultramarin pekat",
            137, -8, 267, -13, 3, -10, -3, 1, 1, 21, 6, 9, 2),
        look("hutan-baru", "Hutan Baru", "Fresh greens and warm yellows", "Hijau segar, kuning hangat",
            126, -3, 264, 4, 15, 16, 9, -9, 17, -8, 6, 7, 2),
        look("merah-bersih", "Merah Bersih", "True bright reds in daylight", "Merah cerah di cahaya siang",
            130, -4, 271, 5, -4, 9, -5, 18, -7, 5, 5, 8, 1),
        look("punggung-bukit", "Punggung Bukit", "Deep landscape contrast", "Kontras lanskap dalam",
            118, -17, 274, -6, 3, 6, 3, 4, 6, -5, 8, 10, 1),
        look("lembar-bening", "Lembar Bening", "Soft slide contrast in pale light", "Kontras slide lembut di cahaya pucat",
            111, 4, 263, -9, 1, 7, 5, 1, 1, -7, 4, 5, 1),
        look("siklamen", "Siklamen", "Cyclamen red and lively violet", "Merah siklamen dan ungu hidup",
            124, 4, 261, 13, -13, 11, -5, 12, 13, 7, 5, 7, 2),
        look("warna-pasir", "Warna Pasir", "Clean earth tones and lively blue", "Nada bumi bersih, biru hidup",
            117, -6, 261, 13, 9, -4, 5, 1, -9, 11, 6, 7, 2),
        look("panas-kaca", "Panas Kaca", "Boosted amber and sunlight", "Amber dan cahaya matahari kuat",
            135, -1, 254, 14, 9, 27, 7, 4, 5, -5, 7, 7, 3),
        look("hijau-pualam", "Hijau Pualam", "Cyan-green detail", "Detail hijau sian",
            132, -1, 259, -18, 15, -8, 6, -11, 16, 9, 6, 8, 3),
        look("balik-sinar", "Balik Sinar", "Light low contrast, strong colour", "Kontras ringan, warna mencolok",
            129, 15, 257, 7, -3, 11, -5, 9, 4, 5, 5, 6, 3),
        look("pasir-biru", "Pasir Biru", "Blue-leaning whites, red earth", "Putih kebiruan, tanah merah",
            123, 2, 265, -3, 3, -19, -4, 12, -6, 7, 6, 7, 2),
        look("lensa-jernih", "Lensa Jernih", "Strong clean primary colours", "Warna primer bersih dan tegas",
            148, -5, 274, 3, 0, 2, 0, 0, 0, 0, 5, 6, 0),
        look("galur-karang", "Galur Karang", "Warm coral and blue-green water", "Koral hangat, air biru kehijauan",
            134, 0, 262, -13, 2, 27, 7, 11, 13, 2, 6, 7, 2),
        look("tipis-pekat", "Tipis Pekat", "Subdued white, deep chroma", "Putih redup, warna pekat",
            140, -8, 245, 10, 6, -7, -5, -2, 7, 13, 7, 10, 3),
        look("urat-daun", "Urat Daun", "Green and yellow without blue push", "Hijau dan kuning tanpa luapan biru",
            115, -4, 261, 3, 15, 1, 1, -10, 11, -16, 6, 7, 3),
    ) }

    private fun night() = looks("Night") { listOf(
        look("halte-biru", "Halte Biru", "Cobalt shadows, soft neutral whites", "Bayangan kobalt, putih netral lembut",
            118, -6, 253, -27, -3, -12, -3, -1, 10, 20, 19, 16, 4),
        look("tutup-kota", "Tutup Kota", "Dark blue-green with amber highs", "Biru hijau gelap, terang amber",
            87, -13, 266, -28, 17, 29, 8, -1, -5, 11, 21, 19, 5),
        look("lampu-perahu", "Lampu Perahu", "Turquoise reflection and faded white", "Pantulan toska, putih pudar",
            109, 11, 237, -26, 12, 0, 5, -17, 14, 2, 19, 11, 5),
        look("peta-neon", "Peta Neon", "Raspberry against electric blue", "Rasberi dan biru elektrik",
            135, -4, 260, -16, -20, 8, -13, 12, 8, 17, 19, 15, 4),
        look("hotel-gelap", "Hotel Gelap", "Amber light with deep green", "Cahaya amber, hijau dalam",
            92, -7, 247, 12, 15, 32, 4, 2, -6, 0, 18, 15, 5),
        look("tiket-malam", "Tiket Malam", "Muted blue shift with pink white", "Biru redup, putih kemerahan",
            69, 11, 250, -10, -13, 23, -3, 5, -7, 9, 22, 14, 5),
        look("terang-merah", "Terang Merah", "Red-black street colour", "Warna jalan merah-hitam",
            114, -9, 265, 23, -18, 27, 9, 22, -8, -6, 23, 19, 6),
        look("aspal-emulsi", "Aspal Emulsi", "Deep murky cyan", "Sian gelap berkabut",
            77, -6, 246, -33, 7, -22, 5, -8, 14, 3, 25, 17, 6),
        look("abu-depot", "Abu Depot", "Pale grey navy at night", "Kelabu navy pucat di malam hari",
            51, 11, 257, -20, -5, -6, 3, -9, -1, 8, 21, 13, 8),
        look("kuning-trem", "Kuning Trem", "Deep black with yellow signs", "Hitam pekat, papan kuning",
            122, -9, 265, 9, 20, 24, 10, 8, 3, -9, 20, 17, 5),
        look("kota-hening", "Kota Hening", "Muted warmth in a blue scene", "Hangat redup dalam adegan biru",
            68, 8, 240, -9, 3, 29, 4, -3, 6, 9, 19, 13, 6),
        look("sinyal-hijau", "Sinyal Hijau", "Saturated green in dark cyan", "Hijau tegas dalam sian gelap",
            117, -6, 252, -19, 20, -16, 7, -17, 23, -6, 20, 18, 5),
        look("stadion-larut", "Stadion Larut", "Bright stadium blue-white", "Putih biru terang ala stadion",
            127, -3, 273, -18, -12, -24, -3, 4, 10, 13, 17, 13, 4),
        look("lemari-lampu", "Lemari Lampu", "Purple low end, blue highlights", "Gelap ungu dan terang biru",
            107, 5, 249, 5, -17, -22, -10, 4, 5, 12, 21, 18, 4),
        look("lintas-kabel", "Lintas Kabel", "Sodium-violet dual cast", "Rona ganda natrium dan ungu",
            113, -7, 257, 2, -17, 30, 11, 14, 1, -2, 21, 18, 5),
        look("marmer-malam", "Marmer Malam", "Pale cyan highlights over amber shadows", "Terang sian pucat, bayangan amber",
            83, 8, 248, 22, 6, -17, 10, 3, 13, -8, 22, 16, 8),
    ) }

    private fun monochrome() = monos("Monochrome") { listOf(
        mono("tinta-netral", "Tinta Netral", "Pure grey, balanced luma", "Kelabu murni, luminansi seimbang",
            21, 72, 7, 0, 255, 0, 0, 10, 8),
        mono("kertas-pers", "Kertas Pers", "Punchy press print", "Cetakan pers kontras",
            30, 62, 8, -12, 266, 0, 0, 29, 15),
        mono("saring-kuning", "Saring Kuning", "Darker skies, lighter warm details", "Langit lebih gelap, detail hangat lebih terang",
            39, 56, 5, -6, 260, 0, 0, 13, 8),
        mono("saring-jingga", "Saring Jingga", "Deep skies, brighter reds", "Langit dalam, merah lebih terang",
            54, 43, 3, -9, 266, 0, 0, 14, 11),
        mono("saring-merah", "Saring Merah", "Near-black blue, pale red", "Biru hampir hitam, merah pucat",
            74, 24, 2, -12, 263, 0, 0, 12, 13),
        mono("saring-hijau", "Saring Hijau", "Foliage separation, darker red", "Pisah rona dedaunan, merah lebih gelap",
            12, 84, 4, -5, 258, 0, 0, 12, 10),
        mono("saring-biru", "Saring Biru", "Blue detail, deeper skin and reds", "Detail biru, kulit dan merah lebih gelap",
            13, 43, 44, -4, 263, 0, 0, 18, 10),
        mono("nada-perak", "Nada Perak", "Cool silver with soft black", "Perak dingin, hitam lembut",
            21, 68, 11, 14, 244, -11, 0, 18, 8),
        mono("buku-gelap", "Buku Gelap", "Low-key graphite print", "Cetakan grafit bernada gelap",
            26, 63, 11, -10, 229, 0, 0, 25, 20),
        mono("nada-beras", "Nada Beras", "Bright whites and airy greys", "Putih terang dan kelabu ringan",
            36, 58, 6, 20, 266, 5, 0, 11, 6),
        mono("hampir-litograf", "Hampir Litograf", "Hard black and white litho feel", "Nuansa litografi hitam putih tegas",
            28, 49, 23, -20, 280, 0, 0, 29, 15),
        mono("potret-abu", "Potret Abu", "Soft warm portrait grey", "Kelabu potret lembut hangat",
            41, 54, 5, 17, 241, 9, 1, 12, 9),
        mono("saring-sian", "Saring Sian", "Deep reds, luminous green and blue", "Merah dalam, hijau dan biru terang",
            3, 54, 43, -7, 251, -3, 4, 18, 12),
        mono("kertas-susu", "Kertas Susu", "Lifted blacks, warm print whites", "Hitam terangkat, putih kertas hangat",
            30, 51, 19, 26, 237, 14, 2, 19, 10),
        mono("biru-pualam", "Biru Pualam", "Deep cool tint", "Rona dingin pekat",
            32, 44, 24, 2, 248, -22, -3, 23, 17),
        mono("rumput-pucat", "Rumput Pucat", "Light greens, muted warm colours", "Hijau terang, warna hangat redup",
            6, 93, 1, 19, 249, 5, 3, 15, 10),
    ) }

    // Bind family once when baking each group, rather than by reflection or mutable state.
    private fun looks(family: String, block: ColorFamily.() -> List<FilmFilter>) =
        ColorFamily(family).block()

    private fun monos(family: String, block: MonoFamily.() -> List<FilmFilter>) =
        MonoFamily(family).block()

    private class ColorFamily(private val family: String) {
        // Chroma, neutral black/white, two endpoint casts (warm/green),
        // independent opponent-channel cross-talk (R-G/G-B/B-R), and renderer defaults.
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
    }

    private class MonoFamily(private val family: String) {
        // RGB responsivity changes which real colours read light or dark.
        // Warmth/green tint tone the resulting grey; they are not grain or a spectral simulation.
        fun mono(
            id: String, name: String, en: String, local: String,
            red: Int, green: Int, blue: Int, black: Int, white: Int,
            warm: Int, tint: Int, grain: Int, vignette: Int,
        ): FilmFilter {
            val r = red / 100f
            val g = green / 100f
            val b = blue / 100f
            val m = floatArrayOf(
                r, g, b, 0f, 0f,
                r, g, b, 0f, 0f,
                r, g, b, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
            tone(m, 0, black + warm * 0.50f, white + warm * 0.30f)
            tone(m, 1, black + tint * 0.55f, white + tint * 0.25f)
            tone(m, 2, black - warm * 0.50f, white - warm * 0.30f)
            return FilmFilter(id, name, family, en, local, m, grain / 100f, vignette / 100f, 0f)
        }
    }

    private fun tone(matrix: FloatArray, row: Int, black: Float, white: Float) {
        val i = row * 5
        val gain = (white - black) / 255f
        for (col in 0..2) matrix[i + col] *= gain
        matrix[i + 4] = black
    }
}
