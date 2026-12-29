<img src="docs/assets/raya-store-icon.png" width="88" alt="Raya Gallery icon">

# Raya Gallery

An offline-first photo and video gallery for Android 11 and later. Find a day in your camera roll, group photos from different folders, and save an edit as a separate copy.

[Latest stable release](https://github.com/bobbyfch/raya-gallery/releases/latest) · [Release notes](docs/CHANGELOG.md) · [Privacy](PRIVACY.md)

## Using Raya

- **Moments and Search** let you browse by date, narrow a selection and open photos or videos without leaving your place.
- **Albums and You** bring device folders, favorites and collections together. Removing a collection entry leaves the original file in place.
- **Tools** includes a photo editor with film presets and curves, a collage maker and redaction tools. Review a copy before sharing it.
- **Viewing** supports zoom, video playback and external subtitles. Choose a light, dark or AMOLED theme.

## Install or update

Choose the universal APK under Assets on the latest stable release. If no stable release is listed yet, wait for publication. Compare the file's SHA-256 with the entry in `SHA256SUMS.txt`. Open the APK and confirm the Android installation prompt. Allow installs from the app opening the file only if needed.

Already using an official build? Install over it to keep local settings and collections. If Android rejects the update, keep the installation and check the package and signing certificate in the [upgrade guide](docs/UPDATER.md). Never uninstall as an update workaround.

## Local by default

Browsing and editing work offline without an account. You choose which media Android makes available. Optional features include GitHub update checks, Indonesian holiday lookups and transfers between paired devices.

## Build from source

Use JDK 21, Android SDK Platform 37.2 and Build Tools 36.1.0. Set `ANDROID_HOME`, then run the Gradle wrapper from the repository root.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Debug builds use a local debug certificate. Use a separate test device or profile without the official installation.

Raya uses a single Kotlin application module. Compose and Navigation 3 render the screens. MediaStore supplies the library, DataStore holds preferences and Media3 handles playback. See [development](docs/DEVELOPMENT.md) and [device checks](docs/QA.md).

## Maintenance

Raya is independently maintained. Please read the [contribution policy](CONTRIBUTING.md) and [security reporting guide](SECURITY.md).

The app is licensed under [Apache 2.0](LICENSE). See [NOTICE](NOTICE), [bundled credits](docs/ABOUT-CONTENT.md) and [dependency notices](docs/DEPENDENCY-NOTICES.md) for separately licensed material.

Crafted by [Limaraya](https://limaraya.com/).
