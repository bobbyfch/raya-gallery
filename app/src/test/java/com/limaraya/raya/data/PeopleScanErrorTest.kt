package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PeopleScanErrorTest {
    @Test fun moduleFailuresAreActionable() {
        assertEquals(
            PeopleScanError.ModuleUnavailable,
            peopleScanErrorKind(IllegalStateException("ML Kit model not downloaded")),
        )
        assertEquals(
            PeopleScanError.ModuleUnavailable,
            peopleScanErrorKind(RuntimeException("LiteRT module unavailable")),
        )
    }

    @Test fun modelAndNetworkFailuresSplit() {
        assertEquals(
            PeopleScanError.ModelInvalid,
            peopleScanErrorKind(IllegalArgumentException("CompiledModel create failed")),
        )
        assertEquals(
            PeopleScanError.Network,
            peopleScanErrorKind(java.net.UnknownHostException("host")),
        )
        assertEquals(
            PeopleScanError.Unknown,
            peopleScanErrorKind(NullPointerException("getClass on null")),
        )
    }
}
