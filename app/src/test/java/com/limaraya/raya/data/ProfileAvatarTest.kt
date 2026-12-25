package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileAvatarTest {
    @Test fun builtinAvatarsAreGroupedAndUnique() {
        // Bobby masuk Limaraya (26 Des 2026): tiga grup seimbang 6/6/6
        // agar grid 3 kolom picker selalu penuh tanpa yatim di tengah.
        assertEquals(
            listOf("sarah", "kirana", "aluna", "naya", "keira", "bobby"),
            ProfileStore.LIMARAYA_AVATARS,
        )
        assertEquals(6, ProfileStore.ANIMAL_AVATARS.size)
        assertEquals(6, ProfileStore.CREATURE_AVATARS.size)
        assertEquals(
            ProfileStore.LIMARAYA_AVATARS + ProfileStore.ANIMAL_AVATARS +
                ProfileStore.CREATURE_AVATARS,
            ProfileStore.BUILTIN_AVATARS,
        )
        assertEquals(18, ProfileStore.BUILTIN_AVATARS.toSet().size)
        assertTrue("kitsune" in ProfileStore.CREATURE_AVATARS)
        assertTrue("unicorn" in ProfileStore.CREATURE_AVATARS)
        assertTrue("axolotl" in ProfileStore.CREATURE_AVATARS)
    }

    @Test fun defaultBuiltinIsValid() {
        assertTrue(ProfileStore.DEFAULT_BUILTIN in ProfileStore.BUILTIN_AVATARS)
    }
}
