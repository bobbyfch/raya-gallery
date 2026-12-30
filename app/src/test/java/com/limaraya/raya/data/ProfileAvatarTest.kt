package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileAvatarTest {
    @Test fun builtinAvatarsAreExactlyTheFiveMembers() {
        assertEquals(
            listOf("sarah", "kirana", "aluna", "naya", "keira"),
            ProfileStore.BUILTIN_AVATARS,
        )
        assertEquals(5, ProfileStore.BUILTIN_AVATARS.toSet().size)
    }

    @Test fun removedSixthAndLegacySlugsMigrateToSarah() {
        // Avatar keenam lama dihapus: penggunanya pindah ke Sarah
        // (default bawaan), mode avatarnya tetap yang tersimpan.
        assertEquals("sarah", ProfileStore.normalizeBuiltinSlug("bobby"))
        for (legacy in listOf(
            "cat_orange", "cat_grey", "dog", "panda", "rabbit", "owl",
            "dragon", "leaf_spirit", "blob", "kitsune", "unicorn", "axolotl",
        )) {
            assertEquals("sarah", ProfileStore.normalizeBuiltinSlug(legacy))
        }
        assertEquals("sarah", ProfileStore.normalizeBuiltinSlug("sarah"))
        assertEquals("you", ProfileStore.normalizeBuiltinSlug("you"))
        assertNull(ProfileStore.normalizeBuiltinSlug("ngawur"))
        assertNull(ProfileStore.normalizeBuiltinSlug(null))
    }

    @Test fun defaultBuiltinIsValid() {
        assertTrue(ProfileStore.DEFAULT_BUILTIN in ProfileStore.BUILTIN_AVATARS)
    }
}
