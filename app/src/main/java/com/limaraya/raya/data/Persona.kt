package com.limaraya.raya.data

/**
 * Persona: satu pilihan yang mengikat avatar, warna tema, ikon aplikasi,
 * dan warna loading bunga (lewat warna tema). Enam persona member
 * (Bobby + lima Limaraya, palet Kala) plus [You]: kustom sendiri tanpa
 * bundel — avatar unggah/nama sendiri, warna dan ikon dipilih sendiri.
 *
 * Label persona tidak pernah disimpan sebagai label: yang disimpan hanya
 * pilihan terakhir, label diturunkan dari kecocokan nyata avatar + aksen
 * + ikon saat ini. Cocok persis satu bundel member -> persona itu;
 * selain itu -> [You]. Pengguna lama yang tidak cocok tidak diubah
 * diam-diam, mereka cukup berlabel You.
 */
internal enum class RayaPersona(
    val slug: String,
    val displayName: String,
    val accent: AccentMode?,
    /** Suffix komponen alias ikon; null untuk You (tanpa bundel). */
    val iconSuffix: String?,
) {
    Bobby("bobby", "Bobby", AccentMode.Samudra, "Blue"),
    Sarah("sarah", "Sarah", AccentMode.BenangMerah, "Sarah"),
    Kirana("kirana", "Kirana", AccentMode.Matahari, "Kirana"),
    Aluna("aluna", "Aluna", AccentMode.CahayaPersik, "Aluna"),
    Naya("naya", "Naya", AccentMode.Glasier, "Naya"),
    Keira("keira", "Keira", AccentMode.RuangHijau, "Keira"),
    You("you", "You", null, null);

    /** Nama tampil mengikuti bahasa app; member adalah nama diri. */
    val label: String
        get() = if (this == You) t("You", "Kamu") else displayName

    /** Metafora singkat dari warna Kala-nya; You menjelaskan dirinya. */
    val metaphor: String
        get() = when (this) {
            You -> t("Your own mix: avatar, color and icon your way",
                "Campuranmu sendiri: avatar, warna, dan ikon sesukamu")
            else -> accent?.meaning.orEmpty()
        }

    companion object {
        /** Enam persona member, urutan picker (Bobby dulu: kesan pertama brand). */
        val members: List<RayaPersona> = listOf(Bobby, Sarah, Kirana, Aluna, Naya, Keira)

        /** Semua pilihan welcome/pengaturan: enam member + You. */
        val choices: List<RayaPersona> = members + You

        fun fromSlug(slug: String?): RayaPersona? =
            entries.firstOrNull { it.slug == slug }
    }
}

/** Bundel yang diterapkan memilih persona member; null untuk You. */
internal data class PersonaBundle(
    val avatarSlug: String,
    val accent: AccentMode,
    val iconSuffix: String,
)

internal fun RayaPersona.bundle(): PersonaBundle? {
    val accentMode = accent ?: return null
    val suffix = iconSuffix ?: return null
    return PersonaBundle(slug, accentMode, suffix)
}

/**
 * Turunkan persona dari keadaan nyata. [avatarSlug] adalah avatar bawaan
 * yang sedang tampil (null bila foto sendiri), [iconSuffix] suffix alias
 * ikon yang sedang aktif. Varian terang/gelap ikon yang sama tetap ikon
 * persona itu; identitas ikonnya yang mengikat, bukan variannya.
 */
internal fun derivePersona(
    avatarSlug: String?,
    accent: AccentMode,
    iconSuffix: String?,
): RayaPersona = RayaPersona.members.firstOrNull { persona ->
    persona.slug == avatarSlug &&
        persona.accent == accent &&
        persona.iconSuffix == iconSuffix
} ?: RayaPersona.You
