package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersonaTest {
    @Test
    fun memberBundleBindsAvatarAccentAndIcon() {
        val bundle = RayaPersona.Sarah.bundle()
        assertEquals("sarah", bundle?.avatarSlug)
        assertEquals(AccentMode.BenangMerah, bundle?.accent)
        assertEquals("Sarah", bundle?.iconSuffix)
        // Bobby memakai alias biru induk yang sudah ada.
        assertEquals("Blue", RayaPersona.Bobby.bundle()?.iconSuffix)
        assertEquals(AccentMode.Samudra, RayaPersona.Bobby.bundle()?.accent)
    }

    @Test
    fun youHasNoBundleAndChangesNothing() {
        assertNull(RayaPersona.You.bundle())
        assertEquals(7, RayaPersona.choices.size)
        assertEquals(RayaPersona.You, RayaPersona.choices.last())
    }

    @Test
    fun exactMatchDerivesMemberPersona() {
        assertEquals(
            RayaPersona.Kirana,
            derivePersona("kirana", AccentMode.Matahari, "Kirana"),
        )
        assertEquals(
            RayaPersona.Bobby,
            derivePersona("bobby", AccentMode.Samudra, "Blue"),
        )
    }

    @Test
    fun manualMixOrOwnPhotoDerivesYou() {
        // Warna diganti manual sesudah memilih Sarah.
        assertEquals(
            RayaPersona.You,
            derivePersona("sarah", AccentMode.Glasier, "Sarah"),
        )
        // Avatar unggah sendiri: tidak ada slug bawaan yang tampil.
        assertEquals(
            RayaPersona.You,
            derivePersona(null, AccentMode.BenangMerah, "Sarah"),
        )
        // Ikon warisan lama bukan ikon persona mana pun.
        assertEquals(
            RayaPersona.You,
            derivePersona("naya", AccentMode.Glasier, "Spectrum"),
        )
    }

    @Test
    fun legacyUserStateIsDerivedNotRewritten() {
        // Pengguna lama: avatar bawaan lama Sarah, aksen biru, ikon biru.
        // Turunannya You dan tidak ada bundel yang diterapkan diam-diam:
        // derivePersona murni membaca, tidak menulis apa pun.
        assertEquals(
            RayaPersona.You,
            derivePersona("sarah", AccentMode.Samudra, "Blue"),
        )
        assertEquals(RayaPersona.You, RayaPersona.fromSlug("you"))
        assertNull(RayaPersona.fromSlug("campuran"))
        assertNull(RayaPersona.fromSlug(null))
    }
}
