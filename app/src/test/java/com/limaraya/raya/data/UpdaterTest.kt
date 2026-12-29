package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test

class UpdaterTest {
    private val digest = "a".repeat(64)
    private val body = """{"tag_name":"v1.0.0","draft":false,"prerelease":false,
        "assets":[{"name":"SHA256SUMS.txt"},{"name":"RayaGallery-1.0.apk","state":"uploaded",
        "size":12345678,"digest":"sha256:$digest",
        "browser_download_url":"$RELEASES_PAGE/download/v1.0.0/RayaGallery-1.0.apk"}]}"""

    @Test fun upgradeAndNoRepeat() {
        assertEquals(10000999L, stableCode("v1.0.0"))
        assertTrue(resolveUpdate(10000033, 200, body) is UpdateCheck.Available)
        assertEquals(UpdateCheck.UpToDate, resolveUpdate(10000999, 200, body))
        assertEquals(UpdateCheck.UpToDate, resolveUpdate(10001999, 200, body))
        assertTrue(stableCode("v1.10.0")!! > stableCode("v1.9.99")!!)
        assertNull(stableCode("v1.100.0"))
        assertNull(stableCode("v1.00.0"))
        assertNull(stableCode("v999.0.0"))
    }

    @Test fun rejectUntrustedOrMalformed() {
        for (bad in listOf("{}", body.replace("draft\":false", "draft\":true"),
            body.replace("prerelease\":false", "prerelease\":true"),
            body.replace("v1.0.0", "v1.0.0-rc.1"), body.replace("github.com", "github.com.bad"),
            body.replace(digest, "abc"), body.replace("12345678", "67108865"),
            body.replace("12345678", "0"), body.replace("uploaded", "open"),
            body.replace("1.0.apk", "1.0-debug.apk"), body.repeat(1000))) {
            assertEquals(UpdateCheck.InvalidManifest, resolveUpdate(1, 200, bad))
        }
    }

    @Test fun errorsAndCooldown() {
        assertEquals(UpdateCheck.ManifestUnavailable, resolveUpdate(1, 404, ""))
        for (code in listOf(403, 429, 503)) assertEquals(UpdateCheck.ServerError(code), resolveUpdate(1, code, body))
        assertFalse(shouldAutoCheck(10, 100))
        assertTrue(shouldAutoCheck(10, 86400010))
    }
}
