# Settings audit

Baseline: Nightly `74a69d1`, 22 Dec 2026; static audit of stored settings, real call sites, UI, serialization, reset and recommendation paths. Runtime/visual checks are separate; this is not a claim that every setting passed on a physical device.

| Area | Real consumer / behavior |
| --- | --- |
| Appearance | Theme, I18n, gallery grid/album density, badges, rail/bar labels, tab ordering, launcher aliases and motif. System font and window size influence density; launcher refresh still depends on OEM. |
| Motion & touch | Theme motion policy, gallery/viewer haptics, swipe sensitivity and double tap; slideshow interval feeds actual slideshow. OS reduced motion takes priority. |
| Viewer & video | Filmstrip, info panel, zoom, HDR display (Android 14+ compatible media), playback loop/mute/PiP/seek/gestures/keep-awake, animated media. The old autoplay switch had no effect; new opt-in key defaults off, never inherits legacy true. |
| Privacy & sharing | Safe/Void output path, GPS/EXIF and file naming, Void format/size/quality, original GPS warning. XMP/IPTC/C2PA are never preserved after this re-encoding; legacy keys remain for backup compatibility, not visible switches. Visible watermarks remain. PNG quality is not selectable. |
| Lock, delete & search | App lock, auto-lock, screenshots, hidden albums, search history and fuzzy matching, Trash confirmation. Permanent deletion always asks. Old `confirmPermanentDelete` is compatibility data, not a user-facing bypass. |
| Organize | Automatic collections, pinch month and actual burst/similar grouping; grouping availability remains constrained by Moments sort/view. Central settings now expose both stack controls and its reset restores them. |
| Storage | Disk cache preference persists through the small startup mirror; local thumbnails mainly use memory cache. Clear reports failures instead of unconditional success. Backup restores settings without changing the current lock credentials/method. |
| Updates | Channel and manual check use Updater. Required launch check is intentional; `updateAutoCheck` is a legacy serialized field with no visible switch. |

## Recommendation rules

Recommendations are per control, not a global reset or automatic modification. Defaults/choices favor quick browsing: video and animated grid autoplay off, similar/burst stacks off; GIF viewer autoplay on only when the device can handle it; mute video start on, privacy safeguards kept, Safe suggested only against Original; no advice to lower existing accessibility or lock safeguards. RAM/storage constrain disk-cache and Void sizes, 60Hz/low RAM/accessibility requests reduce motion, and wide screens use their adaptive density without counting extra columns twice. Album density follows usable gallery width and text/tap size. Slider and segmented recommendations for slideshow and double tap now actually use their real controls.

Settings subpages are a centered readable column on wide screens; controls compose lazily per row. Multi-option choices use compact selectors to reduce overflow risk on compact or scaled-text layouts. Slider edits are committed alongside a subsequent setting change if the debounce has not completed.

## Verification

- Static trace from `RayaSettings` and `SettingsScreen` to actual consumers, plus candidate comparisons.
- Regression cases added for legacy autoplay safe migration, new-key serialization/export/reset, stack reset scope, recommended density and performance defaults, preserving existing large touch-target preference.
- Follow up with CI and physical/emulator QA: compact phone, larger phone, landscape/tablet, font scale, TalkBack, device/theme and launcher dark/light timing, partial media permission, actual playback and app-lock flows. No Android runtime or device screenshots were available in this audit environment.
