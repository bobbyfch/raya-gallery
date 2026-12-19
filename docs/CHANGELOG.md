# Changelog

## v0.3.1 — audit, fixes, performance

- Live settings preview: every visual setting now previews in real time
  while you change it, sliders included.
- Faster media loading: thumbnails decode at cell size, incremental
  refresh diffs (scroll position no longer jumps), pull-to-refresh.
- 39 bugs fixed from a full audit, including false duplicates for small
  files, an out-of-memory path in Share Aman, and vault edge cases.
  Details in [BUG-AUDIT.md](BUG-AUDIT.md) and
  [SETTINGS-AUDIT.md](SETTINGS-AUDIT.md).
- Release APK: 4.95 MiB.

## v0.3.0 — deep settings, vault, Share Aman+

- Settings grew up: grouped, searchable, reset per section, export/import
  as local JSON. Appearance, motion, viewer/video, privacy, organization,
  search, storage, accessibility.
- Encrypted vault: AES-256-GCM with Android Keystore keys, PIN +
  biometrics, screenshot blocking, portable `.rayavault` export/import.
- Share Aman+ mode (resize / recompress / convert) and a local privacy
  dashboard.
- Tags, star ratings, captions, smart albums, archive, rename,
  move/copy between albums.
- Cleanup tools: exact duplicates, similar photos, old screenshots,
  largest files. Memories, slideshow, collage.
- Can open photos/videos from other apps (VIEW intent).
- Release APK: 4.85 MiB.

## v0.2.0 — the modern rebuild

- Material 3 Expressive, Navigation 3, Coil 3, Media3; target Android 16.
- Shared-element viewer, predictive back, swipe-down close, liquid-glass
  selection bar, drag multi-select, fast-scroll date scrubber.
- Share Aman: local trail detection (GPS, EXIF/XMP/IPTC, AI/C2PA labels),
  Asli/Aman modes, re-scan verification.
- Natural-language local search, themes incl. AMOLED, Limaraya flower icon.
- Zero internet permission, verified in the built APK.
- Release APK: 4.46 MiB.

## v0.1.0 — first build

- Timeline, albums, viewer with pinch zoom, video, share, favorites,
  trash, EXIF, filename search. Written from scratch, no fork.
- Note: v0.1.0 was signed with a debug key that no longer exists, so it
  must be uninstalled once before installing v0.2.0 or later. Every
  release since v0.2.0 shares one signing key and updates in place.
