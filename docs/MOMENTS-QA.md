# Moments Nightly — QA

This checklist describes the release candidate. CI and a signed APK do not certify physical-device performance.

- Moments, Albums, Tools and You: EN/ID, zero/one/many visible items, 320dp, landscape/tablet, 200% font, TalkBack. Verify edge-docked chrome, muted faux frosting and opaque high-contrast fallback; no live screenshot blur.
- Appearance: System/Light/Dark/AMOLED with Raya Blue and Monochrome; all font modes, import and section reset; no change to photo pixel colors or launcher icon.
- Vault: wrong PIN, biometric opt-in and cancel, background lock, two file types, batch restore with one expected failure, then restart and verify failed originals stay private. Permanent delete must be separate and confirmed. Verify target paths on real Android media providers.
- Raya lock: separate PIN and device lock setup; change/disable only after verification; legacy PIN path; cold launch, external media received while backgrounded, immediate and 30-second lock; no recents or PiP image when protected. Default off. Manual settings import must preserve authentication preferences.
- Incoming: VIEW, SEND, and mixed SEND_MULTIPLE from Files, HyperOS Gallery and a messaging app. Test canceled, expired and invalid URI grants, existing Raya session, missing library permissions, copy result with an unsupported item, no automatic copy.
- Video: on POCO F6 test 4K30/60 SDR and known supported HDR samples, first frame, A/V sync, pause, left/right seek, bounded scrub previews, fast repeated scrubs, edge controls and rotation. On incompatible devices verify readable fallbacks and no false HDR claim.
- Photo HDR: JPEG/R with verified gain map, plain JPEG, device without HDR, capture disabled, scroll away while decoding and close; SDR mode on all devices. Editor Auto/Filter suggestions on/off, manual sliders and original unchanged. No edited HDR export guarantee.
- Suggestions: verify no background scan, separate apply/undo from destructive actions, 10k-item library, constrained RAM/storage, motion/accessibility toggles and preserved user preferences.


## Dedicated video player
- In portrait and landscape, at 320dp width and increased font size: center playback, seek preview, back/fullscreen and CC/mute/speed remain accessible; no photo filmstrip is drawn over video.
- Play/pause, skip, seek then rotate without resetting position, mute, speed or subtitle. Bars hide while playing, not while paused, scrubbing, showing a sheet, or with TalkBack touch exploration.
- Pick genuine .srt, .vtt, .ass/.ssa and .ttml/.dfxp samples; include embedded text in MKV/MP4 where supported, multi-language, unreadable file, wrong format, provider returning a generic MIME, and Off. Test cues remain legible when controls are up. Don't infer runtime compatibility from parser unit tests.
