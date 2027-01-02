<p align="center">
  <a href="https://github.com/bobbyfch/raya-gallery/releases/latest"><img src="docs/assets/social-preview.png" width="760" alt="Raya Gallery — Your photos stay with you. A local Android gallery and photo editor by Limaraya."></a>
</p>

<p align="center">
  <a href="https://github.com/bobbyfch/raya-gallery/releases/latest"><img alt="Latest stable version" src="https://img.shields.io/github/v/release/bobbyfch/raya-gallery?label=stable&amp;color=2948B8"></a>
  <a href="#install"><img alt="Android 11 or later" src="https://img.shields.io/badge/Android-11%2B-2948B8"></a>
  <a href="https://github.com/bobbyfch/raya-gallery/actions/workflows/ci.yml"><img alt="CI on main" src="https://img.shields.io/github/actions/workflow/status/bobbyfch/raya-gallery/ci.yml?branch=main&amp;label=CI"></a>
  <a href="LICENSE"><img alt="Apache 2.0 license" src="https://img.shields.io/github/license/bobbyfch/raya-gallery?color=2948B8"></a>
</p>

<p align="center">
  <strong><a href="https://github.com/bobbyfch/raya-gallery/releases/latest">Download the latest APK</a></strong> &nbsp; · &nbsp;
  <a href="docs/CHANGELOG.md">What's new</a> &nbsp; · &nbsp;
  <a href="PRIVACY.md">Privacy</a> &nbsp; · &nbsp;
  <a href="#build-from-source">Build from source</a>
</p>

## Raya Gallery

Remember the day you took a photo, but not the folder it landed in? Start in **Moments**. Jump to the date, pick a few shots and put them in a collection alongside photos from other folders. The originals stay where they are.

Raya works offline on Android 11 and later. No account or ads.

| In your library | What you can do |
| --- | --- |
| **Browse** | Switch between a regular grid and a mosaic. Zoom into a photo or watch a video with external subtitles. |
| **Organize** | Pin a collection, mark favorites or remove an entry without deleting the photo. |
| **Cleanup** | Find exact duplicates, similar shots and possibly blurry photos; review before moving anything to Trash. Indexing yields to browsing. |
| **Edit** | Start with a film preset, fine-tune the curves and save a separate copy. |
| **Share** | Make a collage or cover sensitive details before sending a copy. |
| **Personalize** | Reorder the tabs, pick a Limaraya mascot or your own photo, and choose a light, dark or AMOLED theme. |

## Development candidate

**1.3.6** hardens the Info sheet and every restored-data boundary against crashes, on top of the release that brought the fat kalav2 flower (centre hole, red logo dot) to the launcher and every in-app motif, real refractive liquid glass on the floating dock, Material You dynamic color beside the six kalav2 theme colors, and five soft plush Limaraya mascot avatars (about 32 KB total). [Engineering and QA status](docs/NEXT-GENERATION-2027.md).

## Install

1. Open the [latest stable release](https://github.com/bobbyfch/raya-gallery/releases/latest) and download the universal **.apk** under **Assets**.
2. Compare its SHA-256 with the entry in `SHA256SUMS.txt`. Open the APK and confirm the Android prompt.
3. Choose which photos and videos Raya can access.

> **Already using Raya?** Install over your current official build to keep your settings and collections. If Android rejects the update, keep the app installed and check the [upgrade guide](docs/UPDATER.md).

Browsing and editing stay on your device. You can switch off GitHub update checks and Indonesian holiday lookups. [How Raya handles your data →](PRIVACY.md)

## Build from source

Use JDK 21, Android SDK Platform 37.2 and Build Tools 36.1.0. Set `ANDROID_HOME`, then run the Gradle wrapper from the repository root.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Debug builds use a local debug certificate. Use a separate test device without the official installation.

Raya uses a single Kotlin application module. Compose and Navigation 3 render the screens. MediaStore supplies the library, DataStore holds preferences and Media3 handles playback. See [development](docs/DEVELOPMENT.md) and [device checks](docs/QA.md).

## Maintenance

Raya is independently maintained. Please read the [contribution policy](CONTRIBUTING.md) and [security reporting guide](SECURITY.md).

The app is licensed under [Apache 2.0](LICENSE). See [NOTICE](NOTICE), [bundled credits](docs/ABOUT-CONTENT.md) and [dependency notices](docs/DEPENDENCY-NOTICES.md) for separately licensed material.

Crafted by [Limaraya](https://limaraya.com/).
