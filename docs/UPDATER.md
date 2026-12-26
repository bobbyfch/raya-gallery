# Self-updater

Added 2026-12-19. This supersedes the old "no internet permission"
positioning.

- Permissions: `INTERNET` (update check/download from GitHub Releases of
  `bobbyfch/raya-gallery`, plus the optional Raya Day Indonesian public
  holiday list from Nager.Date) and `REQUEST_INSTALL_PACKAGES`.
- The holiday request contains only the year and country code `ID`, is
  cached on-device, has bundled 2026–2027 offline fallback, and can be
  disabled in Raya Day. It does not include cuti bersama.
- No analytics/tracking; photos and user data never uploaded. Channels: RC (default for new settings), Nightly, and Stable. Existing saved choices stay intact. RC also accepts a newer Stable.
- Cold launch checks the channel derived from the installed build's versionName (Nightly/RC/Stable); the channel is not a user setting, so each build keeps receiving its own line. An asset with trusted link, digest, plausible size, and publication newer than the installed version can require installation at Home. An offline launch without a recent confirmed candidate is not blocked. Once a new APK is identified, dismissing the dialog or cancelling Android's installer does not count as updating.
- Flow: popup → Update → install permission first (system settings
  if needed, nothing downloaded before) → download to private cache
  → verify trusted GitHub URL for this repo, size, SHA-256 digest
  when GitHub provides it, package name, newer versionCode, signer
  certificate identical to installed app → system install intent.
  Any failure: honest message. A retry on a required update refreshes the selected channel to avoid an obsolete download after an older RC becomes private. Transient network failure does not clear a previously trusted requirement.
- versionCode: Nightly/RC = base*1000 + (workflow run number − raya.nightlyRunBase),
  with offsets 1–998. Bump base and set run base to the last run of the
  previous base together; never reset within one base; Stable = base*1000 + 999 (above prereleases
  of the same base). Build identity stays in versionName
  (`0.5.0-nightly.YYYYMMDD+sha7`) and APK file name.

- Rolling Nightly: compare the prior APK signer/version, upload and verify candidate digest before advancing the lightweight tag by fast-forward. Preserve old APK until promotion succeeds.

## Release workflow

- One branch: main. CI succeeds on the exact commit before publication.
- Nightly publishes automatically to the rolling tag.
- RC: run **Nightly** manually with `rc_number=1` (then 2, 3, etc.). Uses the same monotonic workflow sequence and signing key. Numbered RC tags are immutable; check the matching Nightly/previous RC before publishing. Require the actual visual smoke step on the exact main SHA (not a skipped benchmark step); audit findings and device limitations must still be evaluated before requesting publication.
- Stable: deliberately push tag `vX.Y.Z` matching the configured base, after physical-device acceptance and green CI. Do not claim Stable before those checks.
- After Stable, bump the base and reset the workflow offset together before publishing another prerelease.

- Only the newest public release in each channel is visible. Once a new numbered RC or Stable is published and verified, older releases in that channel become owner-only drafts (tags and Git history remain). Nightly stays a rolling release. The public changelog contains current notes only.
