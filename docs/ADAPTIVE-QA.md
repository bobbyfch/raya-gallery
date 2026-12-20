# Adaptive Raya: device QA

Use generated fixtures, not a personal library. Record app commit, device, OS, window dimensions in dp, text scale, input device, and whether each result is from hardware or emulator.

- 320 × 568 dp (or comparable Android 11+ small window): Search, Tools, modal, Vault, and 200% text. No blocked back, save, or scan actions. Query, typing focus and visible item return survive.
- 390 × 844 dp portrait and 844 × 390 dp landscape: photo-to-video browse, fullscreen, seek, rotate mid playback, external CC selection, invalid caption and close/picker cancel. Motion JPEG test with and without real appended video. No promise for HEIC or Apple Live Photo pairs.
- 600dp split window and 840dp+ wide window: rail versus bottom navigation, same tab order, selection mode, no gestures stealing mouse/trackpad actions. Repeated resizing without losing photo selection, collage crop or settings. Verify large text and talkback.
- Palette: Material You with purple wallpaper, every fixed accent with day/night/OLED, custom near-white or near-black, legibility/contrast, saved legacy Limaraya accent and matching settings preview. No effect on photo pixels.
- Grid: 2–9 photos, fit/fill, different profile presets per photo, reorder then undo, portrait/landscape, JPEG export equals preview.
- Vault: test wrong PIN, cancel, disabled and re-enabled empty vault, no disable on nonempty/corrupt storage, album/single/batch restores to Raya and Camera, failure preserves Vault originals.
- Update: trusted fresh digest and only selected channel; offline first run, late response while editing, recently cached confirmed update, cancellation during Android installation, candidate changed, and installed version checked on next opening.
