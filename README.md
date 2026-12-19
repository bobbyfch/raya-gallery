<div align="center">

<img src="docs/assets/raya-icon.svg" width="96" alt="Raya Gallery icon — a five-petal Limaraya flower">

# Raya Gallery

**Your photos stay yours.**

A small, fast Android gallery that works entirely on your device.
No account. No cloud. No ads. Network only for app updates.

[![CI](https://github.com/bobbyfch/raya-gallery/actions/workflows/ci.yml/badge.svg)](https://github.com/bobbyfch/raya-gallery/actions/workflows/ci.yml)
[![Nightly](https://img.shields.io/github/v/release/bobbyfch/raya-gallery?include_prereleases&filter=nightly&color=3D6FB4&label=nightly)](https://github.com/bobbyfch/raya-gallery/releases/tag/nightly)
[![Downloads](https://img.shields.io/github/downloads/bobbyfch/raya-gallery/total?color=3D6FB4)](https://github.com/bobbyfch/raya-gallery/releases)
![Android 11+](https://img.shields.io/badge/Android-11%2B-3D6FB4)
![Local-first](https://img.shields.io/badge/local--first-updates%20only-2E7D5B)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue)](LICENSE)

</div>

---

Most gallery apps want your photos in their cloud, behind their account,
feeding their AI. Raya takes the opposite bet: everything happens
locally. The only network use is checking GitHub Releases for app
updates and downloading the update APK you approve — no analytics, no
tracking, photos are never uploaded. You can turn update checks off in
Settings. Read the [manifest](app/src/main/AndroidManifest.xml) to verify.

> **Early development.** Raya is young and moving fast. Builds are
> published as Nightly prereleases while the app matures; milestone
> Release builds will be tagged when a version earns it. Expect rough
> edges, and expect them to get fixed in the open.

## Download

| Channel | What it is | Get it |
|---|---|---|
| **Nightly** | Built automatically from the latest code. Newest features, may contain bugs | [Nightly prerelease](https://github.com/bobbyfch/raya-gallery/releases/tag/nightly) |
| **Release** | Tagged `vX.Y.Z` milestone builds, tested on a real device | Coming with the first milestone |

Every build is a single signed APK, under 6 MB, for Android 11 and
newer. Nightly and Release builds share one signing key and install
over each other, so switching channels never costs your data.

There is no in-app updater, on purpose: without the internet
permission, Raya cannot check for updates itself. New builds live on
the [Releases](https://github.com/bobbyfch/raya-gallery/releases) page.

## Share Aman — share without the trail

Photos carry more than the picture: GPS coordinates, device details,
timestamps, sometimes AI-generation labels. **Share Aman** (Indonesian
for "safe sharing") checks before anything leaves your phone.

1. **Scan first.** GPS, EXIF/XMP/IPTC metadata, and AI/C2PA labels are
   detected locally and flagged, per photo.
2. **Pick a mode.** *Asli* sends the original. *Aman* (the default)
   sends a clean copy — metadata stripped, neutral filename,
   orientation kept. *Aman+* adds resize, recompress, and format
   conversion.
3. **Verified, not promised.** The cleaned copy is re-scanned and the
   result reported as-is. Your original file is never touched.

Batch shares go through the same door. Videos can't be cleaned locally
yet, so Raya says so plainly instead of pretending.

## The gallery itself

- **Browse** — four menus (Timeline, Album, Tools, Search): timeline
  with date groups, pinch to change columns, fast-scroll date
  scrubber, albums and smart albums; everything that is not an album
  lives in the Tools hub
- **View** — shared-element transitions that return to the photo you
  actually swiped to, predictive back, swipe-down to close,
  filmstrip, full EXIF panel
- **Video** — Media3 playback with seek, picture-in-picture, and
  gesture volume/brightness
- **Search** — plain words, on-device: "video last week", ">50mb",
  "screenshot yesterday"
- **Organize** — tags, star ratings, captions, rename, move/copy
  between albums
- **Clean up** — exact duplicates, similar photos, old screenshots,
  largest files; plus memories, slideshow, and collage
- **Vault** — AES-256-GCM encrypted, PIN + biometrics, screenshot
  blocking, portable `.rayavault` export/import
- **Photo editor** — crop, straighten, adjustments, and film-look
  filters with parody names; always saves a new copy, originals
  untouched
- **Make it yours** — deep settings with live preview and search:
  themes including AMOLED, accent colors, grid density, motion,
  gestures, privacy defaults

The interface is bilingual English/Indonesian (English by default,
switchable in Settings, or follow the system language).

Type is Manrope (headings), DM Sans (interface), and Fraunces italic
(accents), bundled under the SIL Open Font License 1.1 — see
[docs/licenses](docs/licenses).

## Privacy model

| | |
|---|---|
| Internet permission | **None.** Not requested, not present |
| Account / sign-in | None |
| Analytics, ads, trackers | None |
| Where your data lives | On the device — favorites, tags, and settings in local storage |
| Permissions used | Media access (to show your photos), media location (to read photo GPS for Share Aman), biometrics (vault unlock) |

## Status and known gaps

Honestly: no video trimming yet, video metadata can't be stripped
locally, and visual AI watermarks (as opposed to metadata labels)
are not removed. The photo editor, bilingual UI, and AI source
badges are new in the latest Nightly and still being tested on a
real device.

Version history lives in [docs/CHANGELOG.md](docs/CHANGELOG.md); the
full feature map is in [docs/FEATURE-MATRIX.md](docs/FEATURE-MATRIX.md).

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

Release builds sign with a local keystore if one is present in
`signing/` with passwords in `local.properties`; without them, debug
builds use the standard debug key. The official signing key is never
in this repository. Single module, written from scratch, no network
stack to audit.

## Project notes

Raya Gallery is a personal project by
[Bobby Fajar Christian](https://github.com/bobbyfch), part of
[Limaraya](https://limaraya.com). The five-petal flower is the
Limaraya mark.

External contributions aren't accepted — see
[CONTRIBUTING.md](CONTRIBUTING.md). Forks under the
[Apache License 2.0](LICENSE) are welcome.
