package com.limaraya.raya.data

/**
 * Identitas avatar Raya: lima member Limaraya plus [You] untuk
 * foto/nama kustom sendiri. Avatar adalah identitas visual
 * saja — memilih avatar tidak mengubah warna tema, ikon, atau loading.
 *
 * Warna tema adalah pilihan terpisah (enam warna Kala). Tiap avatar
 * punya warna pasangan yang disarankan ([suggestedAccent]): di welcome
 * warna mengikuti saran itu sampai pengguna memilih warna sendiri,
 * sesudah itu warna terkunci pilihan pengguna. Di Pengaturan keduanya
 * sepenuhnya terpisah; aksi "Samakan warna dengan avatar" menerapkan
 * saran itu satu ketuk bila pengguna mau. Ikon aplikasi dan bunga
 * loading mengikuti warna tema terpilih.
 *
 * Nama berkas Persona dipertahankan internal agar refactor tidak
 * berisiko; label UI adalah Avatar + Warna tema, tanpa janji bundel.
 */
internal enum class RayaPersona(
    val slug: String,
    val displayName: String,
    /** Warna pasangan yang disarankan; null untuk You. */
    val suggestedAccent: AccentMode?,
) {
    Sarah("sarah", "Sarah", AccentMode.BenangMerah),
    Kirana("kirana", "Kirana", AccentMode.Matahari),
    Aluna("aluna", "Aluna", AccentMode.CahayaPersik),
    Naya("naya", "Naya", AccentMode.Glasier),
    Keira("keira", "Keira", AccentMode.RuangHijau),
    You("you", "You", null);

    val label: String
        get() = if (this == You) t("You", "Kamu") else displayName

    /** Metafora warna pasangannya; You menjelaskan dirinya. */
    val metaphor: String
        get() = when (this) {
            You -> t("Your own photo and name", "Foto dan namamu sendiri")
            else -> suggestedAccent?.meaning.orEmpty()
        }

    companion object {
        /** Koleksi yang ditawarkan: Orang + Pet saja (Bobby 28 Des 2026). */
        val offered = listOf(Orang, Pet)
        val members: List<RayaPersona> = listOf(Sarah, Kirana, Aluna, Naya, Keira)
        val choices: List<RayaPersona> = members + You
        // Slug avatar keenam lama ("bobby", dihapus 26 Des 2026)
        // dimigrasi ke Sarah, default bawaan; mode avatar dan warna
        // tema pengguna tidak ikut berubah.
        fun fromSlug(slug: String?): RayaPersona? =
            if (slug == "bobby") Sarah else entries.firstOrNull { it.slug == slug }
    }
}

/** Mode presentasi avatar: orang, pet, atau tumbuhan pasangannya, gaya sama. */
internal enum class AvatarMode(val slug: String) {
    Orang("orang"), Pet("pet"), Tumbuhan("tumbuhan"), Instrumen("instrumen");

    val label: String get() = when (this) {
        Orang -> t("Person", "Orang")
        Pet -> "Pet"
        Tumbuhan -> t("Plant", "Tumbuhan")
        Instrumen -> t("Instrument", "Instrumen")
    }

    companion object {
        /** Koleksi yang ditawarkan: Orang + Pet saja (Bobby 28 Des 2026). */
        val offered = listOf(Orang, Pet)
        fun fromSlug(slug: String?): AvatarMode =
            entries.firstOrNull { it.slug == slug && it in offered } ?: Orang
    }
}

/** Identitas avatar dari slug bawaan yang tampil; foto sendiri -> You. */
internal fun deriveAvatarIdentity(avatarSlug: String?): RayaPersona =
    RayaPersona.fromSlug(avatarSlug)?.takeIf { it != RayaPersona.You } ?: RayaPersona.You

/**
 * Saran warna welcome: selama pengguna belum memilih warna sendiri,
 * warna mengikuti avatar; sekali memilih manual, saran berhenti dan
 * warna pengguna dipertahankan apa pun avatar berikutnya.
 */
internal fun welcomeSuggestedAccent(
    avatar: RayaPersona,
    currentAccent: AccentMode,
    colorChosenManually: Boolean,
): AccentMode =
    if (colorChosenManually) currentAccent
    else avatar.suggestedAccent ?: currentAccent
