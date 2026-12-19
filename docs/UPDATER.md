# Self-updater

Added 2026-12-19 at Bobby's explicit request. This supersedes the
old "no internet permission" positioning.

- Permissions: `INTERNET` (check/download from GitHub Releases of
  `bobbyfch/raya-gallery` only) and `REQUEST_INSTALL_PACKAGES`.
- No analytics/tracking; photos never uploaded. Auto-check can be
  disabled in Settings → About; channel Nightly (default) or Release.
- Auto-check at most once/day on open; popup at most once per
  version per day; manual check in Settings → About.
- Flow: popup → Update → install permission first (system settings
  if needed, nothing downloaded before) → download to private cache
  → verify trusted GitHub URL for this repo, size, SHA-256 digest
  when GitHub provides it, package name, newer versionCode, signer
  certificate identical to installed app → system install intent.
  Any failure: honest message + manual GitHub Releases path.
- versionCode: nightly = base*1000 + workflow run number (always
  increasing); milestone Release = base*1000 + 999 (above nightlies
  of the same base). Build identity stays in versionName
  (`0.5.0-nightly.YYYYMMDD+sha7`) and APK file name.
