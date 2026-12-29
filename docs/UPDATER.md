# Stable distribution

The GitHub build uses the public GitHub Releases latest endpoint. Automatic checks run at most once a day and can be disabled. Settings also allows a manual check. Loss of connectivity or a dismissed update must leave browsing available.

A published, non-preview tag must identify one uploaded universal APK with its exact repository URL, size and SHA-256 digest. Before opening Android's installer, Raya checks the bytes, package, expected version and installed signer. The system requires user confirmation.

## Upgrade history

The official package is `com.limaraya.raya`. RC2 (500130) and the 29 December 2026 build at 335eb84 (10000033) share the following signing certificate SHA-256.

```
bd23b40d82b5cf0add6284d13d9fca3d8810b18e2b67d26e3ab5a89152ff93d9
```

Older builds used separate feeds. Download the stable APK manually once and install it over the existing app. Keep the old installation if Android refuses the upgrade. Verify the download with `sha256sum -c SHA256SUMS.txt` and the signer with `apksigner verify --print-certs`.

## Maintainer procedure

Set raya.baseVersion to X.Y.Z and add the matching heading and release notes to CHANGELOG.md in this directory. The Android code is (X × 10000 + Y × 100 + Z) × 1000 + 999. Components Y and Z range from 0 to 99. Only 1.0.0 displays as 1.0.

After CI passes on main, run Release manually on the same revision or push a lightweight version tag on that commit. Manual dispatch creates a missing tag only after APK verification. Never move a published tag. Review any mismatched draft assets before retrying. The workflow uses the existing RAYA_KEYSTORE_BASE64, RAYA_STORE_PASSWORD and RAYA_KEY_PASSWORD secrets. Archive the encrypted R8 mapping privately before its 30-day retention expires.

For Google Play, remove the self-installer and REQUEST_INSTALL_PACKAGES from the Play build before submitting any bundle. Review media and local network grants, the data safety form, third-party SDK behavior, privacy URL, device screenshots and signing continuity with Play App Signing. The current GitHub build is not a Play submission.
