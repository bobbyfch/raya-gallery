# Raya Gallery · Development

| Lapisan | Implementasi |
| --- | --- |
| Bahasa & UI | Kotlin 2.4.21, Compose BOM 2026.12.00, Material 3, Navigation 3 1.2.2 |
| Navigation appearance | Backdrop 2.0.2, hardware blur/refraction support and safe fallback |
| State | Lifecycle/ViewModel 2.11.1, DataStore 1.3.0, Coroutines 1.11.0 |
| Media | Coil 3.7.0, Media3 1.11.1 (ExoPlayer/UI/Transformer), MediaStore, Storage Access Framework |
| Editor | Bitmap/Canvas, transformasi warna dan 3D LUT lokal, ExifInterface 1.4.2 |
| Keamanan | Android Keystore, AES-GCM, BiometricPrompt, scoped storage, URI grants |
| Android | min API 30 · target 36 · compile 37.2 |
| Build | AGP 9.5.3 · Gradle 9.9.4 · JDK 21 / JVM target 17 · JUnit 4 · lint · R8 |
| Rilis | GitHub Actions, signed rolling Nightly, numbered RC dan Stable, checksum, verifikasi signer/versionCode, target ringan 8 MiB, batas 12 MB |

Sumber versi: [version catalog](../gradle/libs.versions.toml) dan [build configuration](../app/build.gradle.kts).

Build with JDK 21 and the SDK specified above.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

See [Contributing](../CONTRIBUTING.md) and [QA](QA.md).
