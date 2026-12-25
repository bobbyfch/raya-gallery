package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileAvatarTest {
    @Test fun builtinAvatarsAreFiveMembers() {
        assertEquals(
            listOf("sarah", "kirana", "aluna", "naya", "keira"),
            ProfileStore.BUILTIN_AVATARS,
        )
        assertEquals(5, ProfileStore.BUILTIN_AVATARS.toSet().size)
    }

    @Test fun defaultBuiltinIsValid() {
        assertTrue(ProfileStore.DEFAULT_BUILTIN in ProfileStore.BUILTIN_AVATARS)
    }
}
