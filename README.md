<div align="center">

<img src="docs/assets/raya-icon.svg" width="96" alt="Raya Gallery icon — a five-petal Limaraya flower">

# Raya Gallery

**Your photos stay yours.**

A small, fast Android gallery that works entirely on your device.
No account. No cloud. No ads. Not even the internet permission.

[![CI](https://github.com/bobbyfch/raya-gallery/actions/workflows/ci.yml/badge.svg)](https://github.com/bobbyfch/raya-gallery/actions/workflows/ci.yml)
[![Latest release](https://img.shields.io/github/v/release/bobbyfch/raya-gallery?color=3D6FB4&label=stable)](https://github.com/bobbyfch/raya-gallery/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/bobbyfch/raya-gallery/total?color=3D6FB4)](https://github.com/bobbyfch/raya-gallery/releases)
![Android 11+](https://img.shields.io/badge/Android-11%2B-3D6FB4)
![No internet permission](https://img.shields.io/badge/internet%20permission-none-2E7D5B)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue)](LICENSE)

</div>

---

Most gallery apps want your photos in their cloud, behind their account,
feeding their AI. Raya takes the opposite bet: everything happens locally,
and the app physically cannot phone home — it doesn't hold the
`INTERNET` permission at all. You can verify that in Android Settings,
or in the [manifest](app/src/main/AndroidManifest.xml).

## Share Aman — share without the trail

Photos carry more than the picture: GPS coordinates, device details,
timestamps, sometimes AI-generation labels. Raya checks before you share.

- **Scan first.** GPS, EXIF/XMP/IPTC metadata, and AI/C2PA labels are
  detected locally and flagged before anything leaves the phone.
- **Three modes.** *Asli* sends the original. *Aman* (the default) sends a
  clean copy — metadata stripped, neutral filename, orientation kept.
  *Aman+* adds resize, recompress, and format conversion.
- **Verified, not promised.** The cleaned copy is re-scanned and the
  result reported as-is. Your original file is never touched.
- Batch shares go through the same door. Videos can't be cleaned locally
  yet, so Raya says so plainly instead of pretending.

## The gallery itself

- Timeline with date groups, pinch to change columns, fast-scroll scrubber
- Albums, favorites, trash with restore, archive, smart albums
- Viewer with shared-element transitions, predictive back, swipe-down to
  close, filmstrip, full EXIF panel
- Video playback with seek, PiP, and gesture volume/brightness
- Search that understands plain words — "video last week", ">50mb",
  "screenshot yesterday" (UI is in Indonesian)
- Encrypted vault (AES-256-GCM, PIN + biometrics) with portable
  `.rayavault` export/import
- Duplicate and similar-photo cleanup, memories, slideshow, collage
- Deep settings: themes incl. AMOLED, accent colors, grid density,
  motion, gestures, privacy defaults — with live preview and search

## Privacy model

| | |
|---|---|
| Internet permission | **None.** Not requested, not present |
| Account / sign-in | None |
| Analytics, ads, trackers | None |
| Where your data lives | On the device. Favorites, tags, settings in local storage |
| Permissions used | Media access (to show your photos), biometrics (vault unlock) |

## Status

Raya is young — **v0.3.1**, built in the open and tested on real hardware,
but not yet a polished 1.0. Known gaps, honestly: no photo editor or video
trimming yet, video metadata can't be stripped locally, and visual AI
watermarks (as opposed to metadata labels) are not removed.

Version history lives in [docs/CHANGELOG.md](docs/CHANGELOG.md); the full
feature map is in [docs/FEATURE-MATRIX.md](docs/FEATURE-MATRIX.md).

## Downloads

Two channels, both signed with the same official key, both install over
each other:

| Channel | What it is | Get it |
|---|---|---|
| **Stable** | Tagged `vX.Y.Z` releases, tested on a real device | [Latest release](https://github.com/bobbyfch/raya-gallery/releases/latest) |
| **Nightly** | Built from every push to `main`. Newest code, may break | [Nightly prerelease](https://github.com/bobbyfch/raya-gallery/releases/tag/nightly) |

Every release ships the APK plus a `.sha256` checksum. There is no
in-app updater — Raya has no internet permission, so it cannot check
for updates itself. Grab new builds from Releases.

## Tech stack

| Layer | Choice |
|---|---|
| Language | Kotlin 2.4 |
| UI | Jetpack Compose, Material 3 Expressive |
| Navigation | Navigation 3 (predictive back, shared elements) |
| Images | Coil 3, local sources only — no network artifacts |
| Video | Media3 / ExoPlayer |
| Storage | MediaStore, DataStore Preferences, Android Keystore |
| Metadata | AndroidX ExifInterface, local header scanning |
| Build | Gradle 9.9, AGP 9.5, JDK 21, R8 full mode |
| Targets | minSdk 30 (Android 11), targetSdk 36 (Android 16) |
| CI | GitHub Actions on this public repo |

## Build it yourself

Requires JDK 21 and the Android SDK (platform 37.1, build-tools 36.1).

```bash
git clone https://github.com/bobbyfch/raya-gallery.git
cd raya-gallery
./gradlew assembleDebug
```

Release builds sign with a local keystore if one is present in `signing/`
with passwords in `local.properties`; without them, debug builds use the
standard debug key. The official signing key is never in this repository.

Written from scratch in Kotlin with Jetpack Compose and Material 3
Expressive. Single module, no network stack to audit.

## Project notes

Raya Gallery is a personal project by
[Bobby Fajar Christian](https://github.com/bobbyfch), part of
[Limaraya](https://limaraya.com). The five-petal flower is the Limaraya mark.

External contributions aren't accepted — see
[CONTRIBUTING.md](CONTRIBUTING.md). Forks under the
[Apache License 2.0](LICENSE) are welcome.
