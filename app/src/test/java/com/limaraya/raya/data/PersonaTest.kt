package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersonaTest {
    @Test
    fun avatarIdentityIsSeparateFromColor() {
        // Identitas dari slug avatar saja; warna tidak ikut dinilai.
        assertEquals(RayaPersona.Sarah, deriveAvatarIdentity("sarah"))
        assertEquals(RayaPersona.Bobby, deriveAvatarIdentity("bobby"))
        assertEquals(RayaPersona.You, deriveAvatarIdentity(null))
        assertEquals(7, RayaPersona.choices.size)
        assertNull(RayaPersona.You.suggestedAccent)
    }

    @Test
    fun suggestedColorPairsWithAvatar() {
        assertEquals(AccentMode.BenangMerah, RayaPersona.Sarah.suggestedAccent)
        assertEquals(AccentMode.Samudra, RayaPersona.Bobby.suggestedAccent)
        assertEquals(AccentMode.Glasier, RayaPersona.Naya.suggestedAccent)
    }

    @Test
    fun welcomeColorFollowsAvatarUntilManualPick() {
        // Belum memilih warna sendiri: saran avatar menang.
        assertEquals(
            AccentMode.BenangMerah,
            welcomeSuggestedAccent(RayaPersona.Sarah, AccentMode.Samudra, false),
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
    fun avatarModeDefaultsToOrangAndRoundTrips() {
        assertEquals(AvatarMode.Orang, AvatarMode.fromSlug(null))
        assertEquals(AvatarMode.Orang, AvatarMode.fromSlug("asing"))
        assertEquals(AvatarMode.Pet, AvatarMode.fromSlug("pet"))
        assertEquals("orang", AvatarMode.Orang.slug)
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
