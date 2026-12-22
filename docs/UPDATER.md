# Self-updater

Added 2026-12-19 at Bobby's explicit request. This supersedes the
old "no internet permission" positioning.

- Permissions: `INTERNET` (check/download from GitHub Releases of
  `bobbyfch/raya-gallery` only) and `REQUEST_INSTALL_PACKAGES`.
- No analytics/tracking; photos never uploaded. Channel Nightly (default) or Release.
- Cold launch checks the selected channel. An asset with trusted link, digest, plausible size, and publication newer than the installed version can require installation at Home. An offline launch without a recent confirmed candidate is not blocked. Once a new APK is identified, dismissing the dialog or cancelling Android's installer does not count as updating.
- Flow: popup → Update → install permission first (system settings
  if needed, nothing downloaded before) → download to private cache
  → verify trusted GitHub URL for this repo, size, SHA-256 digest
  when GitHub provides it, package name, newer versionCode, signer
  certificate identical to installed app → system install intent.
  Any failure: honest message + manual GitHub Releases path.
- versionCode: nightly = base*1000 + (workflow run number − raya.nightlyRunBase),
  with offsets 1–998. Bump base and set run base to the last run of the
  previous base together; never reset within one base; milestone Release = base*1000 + 999 (above nightlies
  of the same base). Build identity stays in versionName
  (`0.5.0-nightly.YYYYMMDD+sha7`) and APK file name.

- Rolling Nightly: compare the prior APK signer/version, upload and verify candidate digest before advancing the lightweight tag by fast-forward. Preserve old APK until promotion succeeds.
