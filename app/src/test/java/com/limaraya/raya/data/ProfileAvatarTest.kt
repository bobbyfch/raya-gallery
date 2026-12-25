package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileAvatarTest {
    @Test fun builtinAvatarsAreExactlyTheFiveMembersAndBobby() {
        assertEquals(
            listOf("sarah", "kirana", "aluna", "naya", "keira", "bobby"),
            ProfileStore.BUILTIN_AVATARS,
        )
        assertEquals(6, ProfileStore.BUILTIN_AVATARS.toSet().size)
    }

    @Test fun legacyAnimalAndCreatureSlugsMigrateToBobby() {
        for (legacy in listOf(
            "cat_orange", "cat_grey", "dog", "panda", "rabbit", "owl",
            "dragon", "leaf_spirit", "blob", "kitsune", "unicorn", "axolotl",
        )) {
            assertEquals("bobby", ProfileStore.normalizeBuiltinSlug(legacy))
        }
        assertEquals("sarah", ProfileStore.normalizeBuiltinSlug("sarah"))
        assertNull(ProfileStore.normalizeBuiltinSlug("ngawur"))
        assertNull(ProfileStore.normalizeBuiltinSlug(null))
    }

    @Test fun defaultBuiltinIsValid() {
        assertTrue(ProfileStore.DEFAULT_BUILTIN in ProfileStore.BUILTIN_AVATARS)
    }
}
