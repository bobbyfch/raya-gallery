package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileAvatarTest {
    @Test fun builtinAvatarsAreGroupedAndUnique() {
        assertEquals(
            listOf("sarah", "kirana", "aluna", "naya", "keira"),
            ProfileStore.LIMARAYA_AVATARS,
        )
        assertEquals(
            ProfileStore.LIMARAYA_AVATARS + ProfileStore.FRIEND_AVATARS +
                ProfileStore.CREATURE_AVATARS,
            ProfileStore.BUILTIN_AVATARS,
        )
        assertEquals(15, ProfileStore.BUILTIN_AVATARS.toSet().size)
        assertTrue("bobby" in ProfileStore.BUILTIN_AVATARS)
    }

    @Test fun defaultBuiltinIsValid() {
        assertTrue(ProfileStore.DEFAULT_BUILTIN in ProfileStore.BUILTIN_AVATARS)
    }
}
