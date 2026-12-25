package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
            peopleScanErrorKind(NullPointerException("something else was null")),
        )
    }

    @Test fun playServicesModuleFailuresNoLongerGeneric() {
        // Pesan asli Play services yang dulu lolos jadi banner generik
        // di POCO Bobby (25 Des 2026 malam).
        assertEquals(
            PeopleScanError.ModuleUnavailable,
            peopleScanErrorKind(RuntimeException(
                "Waiting for the face detection module to be downloaded. Please wait.")),
        )
        assertEquals(
            PeopleScanError.ModuleUnavailable,
            peopleScanErrorKind(PeopleModuleNotReadyException("modules not ready")),
        )
        assertEquals(
            PeopleScanError.Permission,
            peopleScanErrorKind(SecurityException("Permission Denial: reading media")),
        )
    }

    @Test fun registrarNpeIsModuleFailureNotUnknown() {
        // Diagnostik POCO Bobby 26 Des 2026: R8 membuang registrar ML Kit
        // yang ditemukan lewat nama kelas di manifest, FaceDetection
        // .getClient() meledak NPE getClass() on null.
        assertEquals(
            PeopleScanError.ModuleUnavailable,
            peopleScanErrorKind(NullPointerException(
                "Attempt to invoke virtual method " +
                    "'java.lang.Class java.lang.Object.getClass()' " +
                    "on a null object reference")),
        )
    }

    @Test fun systemicVsPerPhotoFailures() {
        assertTrue(peopleScanFailureIsSystemic(
            PeopleModuleNotReadyException("not ready")))
        assertFalse(peopleScanFailureIsSystemic(
            IllegalArgumentException("x + width must be <= bitmap.width()")))
        assertFalse(peopleScanFailureIsSystemic(
            SecurityException("Permission Denial")))
    }

    @Test fun diagnosticSanitizesUrisAndPaths() {
        val report = formatPeopleScanDiagnostic(
            timeIso = "2026-12-25T22:45:00+0700",
            appVersion = "0.5.0 (1)",
            androidVersion = "16 (API 36)",
            device = "Xiaomi POCO F6",
            stage = PeopleScanStage.ModuleInstall,
            error = RuntimeException(
                "failed content://media/external/images/123 at /storage/emulated/0/DCIM/a.jpg"),
            processed = 0, total = 4450, skipped = 0,
        )
        assertTrue("ModuleInstall" in report)
        assertFalse("content://media" in report)
        assertFalse("/storage/emulated" in report)
    }
}
