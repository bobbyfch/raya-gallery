<div align="center">
<img src="docs/assets/raya-icon.svg" width="96" alt="Raya Gallery's blue, five-petal icon">

# Raya Gallery

An offline photo gallery for Android 11 and newer.

[Get the Nightly APK](https://github.com/bobbyfch/raya-gallery/releases/tag/nightly) · [Changelog](docs/CHANGELOG.md) · [Feature map](docs/FEATURE-MATRIX.md) · [Photo editor](docs/EDITOR.md) · [Organize](docs/ORGANIZE.md)

[![CI](https://github.com/bobbyfch/raya-gallery/actions/workflows/ci.yml/badge.svg)](https://github.com/bobbyfch/raya-gallery/actions/workflows/ci.yml)
</div>

## Gallery

- Browse device albums or build collections from photos, videos, and live folders without making duplicate files. Search from Timeline. Open Favorites, Archive, Memories and Trash from Collections.
- Pin and sort albums or arrange them yourself. Edit photos with presets, or organize with favorites, tags, captions, and archive.
- Photo and video details show readable [AI source metadata](docs/AI-LABELS.md), including the model when declared.
- Compress a photo to a smaller WebP copy. Make a collage with mixed layouts and five aspect ratios.
- Keep private files in the encrypted Vault. Copy a whole device album after unlocking, or export and restore with `.rayavault`.

**Bagikan Aman** removes supported metadata from a copy. **Aman+** can also resize and convert it. Neither changes your original. Video metadata and marks baked into the pixels aren't removed.

## Updates and permissions

Nightly is the signed prerelease channel. Stable builds, when available, appear under [Releases](https://github.com/bobbyfch/raya-gallery/releases). Use **Settings → About** to check for updates or download the APK from GitHub. Android may ask you to approve the install.

No account, ads, analytics, or photo uploads. The app uses the network for its GitHub updater. Media access shows your gallery; optional media location access reads existing GPS tags in your photos. Biometrics unlock the Vault if enabled. See the [Android manifest](app/src/main/AndroidManifest.xml).

## Build locally

JDK 21 and the Android SDK platform and build tools specified in [the app Gradle config](app/build.gradle.kts).

```sh
git clone https://github.com/bobbyfch/raya-gallery.git
cd raya-gallery
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Kotlin and Jetpack Compose, with MediaStore, Coil, and Media3. Raya is a [Limaraya](https://limaraya.com) project by [Bobby Fajar Christian](https://github.com/bobbyfch). [Apache 2.0](LICENSE) · [Bundled fonts](docs/licenses) · [Contributing](CONTRIBUTING.md)
