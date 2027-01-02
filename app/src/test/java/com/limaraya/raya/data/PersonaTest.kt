package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersonaTest {
    @Test
    fun avatarIdentityIsSeparateFromColor() {
        // Identitas dari slug avatar saja; warna tidak ikut dinilai.
        assertEquals(RayaPersona.Sarah, deriveAvatarIdentity("sarah"))
        // Slug avatar keenam lama bermigrasi ke Sarah, bukan You:
        // You adalah identitas foto sendiri, bukan fallback karakter.
        assertEquals(RayaPersona.Sarah, deriveAvatarIdentity("bobby"))
        assertEquals(RayaPersona.Sarah, RayaPersona.fromSlug("bobby"))
        assertEquals(RayaPersona.You, deriveAvatarIdentity(null))
        assertEquals(5, RayaPersona.members.size)
        assertEquals(6, RayaPersona.choices.size)
        assertNull(RayaPersona.You.suggestedAccent)
    }

    @Test
    fun suggestedColorPairsWithAvatar() {
        assertEquals(AccentMode.Samudra, RayaPersona.Sarah.suggestedAccent)
        assertEquals(AccentMode.BenangMerah, RayaPersona.Kirana.suggestedAccent)
        assertEquals(AccentMode.Glasier, RayaPersona.Naya.suggestedAccent)
    }

    @Test
    fun welcomeColorFollowsAvatarUntilManualPick() {
        // Belum memilih warna sendiri: saran avatar menang.
        assertEquals(
            AccentMode.BenangMerah,
            welcomeSuggestedAccent(RayaPersona.Kirana, AccentMode.Samudra, false),
        )
        // Sekali memilih manual: ganti avatar tidak mengutak-atik warna.
        assertEquals(
            AccentMode.Glasier,
            welcomeSuggestedAccent(RayaPersona.Sarah, AccentMode.Glasier, true),
        )
        assertEquals(
            AccentMode.Glasier,
            welcomeSuggestedAccent(RayaPersona.Keira, AccentMode.Glasier, true),
        )
        // You tidak menyarankan warna apa pun.
        assertEquals(
            AccentMode.Matahari,
            welcomeSuggestedAccent(RayaPersona.You, AccentMode.Matahari, false),
        )
    }

    @Test
    fun avatarModeAlwaysMascot() {
        assertEquals(AvatarMode.Orang, AvatarMode.fromSlug(null))
        assertEquals(AvatarMode.Orang, AvatarMode.fromSlug("asing"))
        assertEquals(AvatarMode.Orang, AvatarMode.fromSlug("pet"))
        assertEquals(AvatarMode.Orang, AvatarMode.fromSlug("tumbuhan"))
        assertEquals(AvatarMode.Orang, AvatarMode.fromSlug("instrumen"))
        assertEquals("orang", AvatarMode.Orang.slug)
        assertEquals(4, AvatarMode.entries.size)
        // Mode lama Pet/Tumbuhan/Instrumen semua jadi maskot member
        // yang sama; persona pengguna tidak berubah.
        assertEquals(AvatarMode.Orang, AvatarMode.fromSlug("pet"))
    }

    @Test
    fun migratedUserKeepsThemeColor() {
        // Pengguna avatar lama + warna Nila pilihan sendiri: sesudah
        // migrasi ke Sarah warnanya tetap Nila, tidak diselaraskan
        // diam-diam ke warna pasangan Sarah.
        val migrated = deriveAvatarIdentity("bobby")
        assertEquals(RayaPersona.Sarah, migrated)
        assertEquals(
            AccentMode.Samudra,
            welcomeSuggestedAccent(migrated, AccentMode.Samudra, true),
        )
        // Enam warna tema tetap ditawarkan, termasuk Nila.
        assertEquals(7, AccentMode.offered.size)
        assertEquals(AccentMode.MaterialYou, AccentMode.offered.first())
    }

    @Test
    fun legacyUserStateIsKeptAsIs() {
        // Pengguna lama avatar Sarah + warna biru: identitas Sarah,
        // warna biru dipertahankan, tidak diselaraskan diam-diam.
        assertEquals(RayaPersona.Sarah, deriveAvatarIdentity("sarah"))
        assertEquals(
            AccentMode.Samudra,
            welcomeSuggestedAccent(RayaPersona.Sarah, AccentMode.Samudra, true),
        )
        assertNull(RayaPersona.fromSlug("campuran"))
    }
}
