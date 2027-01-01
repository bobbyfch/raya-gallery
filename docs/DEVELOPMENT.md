# Raya Gallery · Development

| Lapisan | Implementasi |
| --- | --- |
| Bahasa & UI | Kotlin 2.5.0, Compose BOM 2026.12.00, Material 3 Expressive 1.5.0, Navigation 3 1.2.2 |
| Navigation appearance | Floating Kala pill (64dp, 12dp side / 10dp bottom margins), Haze 2.3.0 glass in Performance mode over the home content only, active tab as a full primary pill with filled icon + white label, left-aligned page titles with avatar left and actions right; five tabs (Moments, Search, Albums, You, Tools), avatar profile drawer on every root, You pill-segmented shelves (All/Albums/Collections/Smart/AI); selection morphs in the same pill; high contrast falls back to opaque surface |
| State | Lifecycle/ViewModel 2.11.1, DataStore 1.3.0, Coroutines 1.11.0 |
| Media | Coil 3.7.0, Media3 1.11.2 (ExoPlayer/UI/Transformer), MediaStore, Storage Access Framework |
| Editor | Bitmap/Canvas, transformasi warna dan 3D LUT lokal, ExifInterface 1.4.2 |
| Keamanan | Android Keystore, AES-GCM, BiometricPrompt, scoped storage, URI grants |
| Android | min API 30 · target 37 · compile 37.2 |
| Build | AGP 9.5.3 · Gradle 9.9.4 · JDK 21 / JVM target 17 · JUnit 4 · lint · R8 |
| Rilis | GitHub Actions, signed Stable APK, checksum, verifikasi signer/versionCode, sasaran produk sekitar 12 MB, peringatan CI 22 MB, batas CI 25 MB |

Sumber versi: [version catalog](../gradle/libs.versions.toml) dan [build configuration](../app/build.gradle.kts).

Build with JDK 21 and the SDK specified above.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

See [Contributing](../CONTRIBUTING.md) and [QA](QA.md).

### Refactor review — 24 December

Source baseline: main `af96b3ce436c727053954f81fe1c32eef1903b64`. Three complete cross-feature source review passes were performed on the working candidate, fixing findings between passes:

1. Fixed stale picker revisions, permission changes, queue cancellation, badge collisions, album cover labels and hot-path allocations.
2. Fixed obsolete Glass test references, selected-input preview caching, story source invalidation and repeated selection implementations.
3. Fixed queue ownership on app lock and invalidated deferred favorite changes when the authenticated/media scope changes; grouped navigation transitions and reversible-action UI into separate owners.

Checks: fast-browse source contract, Android ICU regex checker, visual harness self-tests, and focused JVM regression fixtures. Source review and harness self-tests do not prove visual, device performance, battery or runtime behavior; exact CI must verify the Kotlin tests, lint, build and runtime dependency graph. The copy queue currently handles Paste Tone; compression and audio extraction retain their dedicated result workflows. The Android system picker remains available for independently granted content. Physical-device motion and adaptive layout measurements remain unverified.
