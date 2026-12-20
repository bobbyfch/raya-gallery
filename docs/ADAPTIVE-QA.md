# Adaptive Raya: device QA

Use generated fixtures, not a personal library. Record app commit, device, OS, window dimensions in dp, text scale, input device, and whether each result is from hardware or emulator.

- 320 × 568 dp (or comparable Android 11+ small window): Search, Tools, modal, Vault, and 200% text. No blocked back, save, or scan actions. Query, typing focus and visible item return survive.
- 390 × 844 dp portrait and 844 × 390 dp landscape: photo-to-video browse, fullscreen, seek, rotate mid playback, external CC selection, invalid caption and close/picker cancel. Motion JPEG test with and without real appended video. No promise for HEIC or Apple Live Photo pairs.
- 600dp split window and 840dp+ wide window: rail versus bottom navigation, same tab order, selection mode, no gestures stealing mouse/trackpad actions. Repeated resizing without losing photo selection, collage crop or settings. Verify large text and talkback.
- Palette: Material You with purple wallpaper, every fixed accent with day/night/OLED, custom near-white or near-black, legibility/contrast, saved legacy Limaraya accent and matching settings preview. No effect on photo pixels.
- Grid: 2–9 photos, fit/fill, different profile presets per photo, reorder then undo, portrait/landscape, JPEG export equals preview.
- Vault: test wrong PIN, cancel, disabled and re-enabled empty vault, no disable on nonempty/corrupt storage, album/single/batch restores to Raya and Camera, failure preserves Vault originals.
- Update: trusted fresh digest and only selected channel; offline first run, late response while editing, recently cached confirmed update, cancellation during Android installation, candidate changed, and installed version checked on next opening.

### Manual collection workspace
- In You, open a manual collection. Default view must show linked Albums and individually selected Photos & videos separately. Switch to All media: the same file appears only once, and videos still open from the grid.
- Choose two albums and a photo/video across the picker tabs. Return to each tab: both checks and positions remain; the same Add button is always above system navigation, even at 320 dp, landscape and large text. Go back, keep choosing, and save once; reopen and verify existing references are distinct from pending additions.
- Add a linked album and an individual photo from that album in one action. Unlink the album: the individual photo remains. Re-link, remove only the individual pick: the photo remains accessible in the album. Cancel a draft, rotate with both tabs marked, and test device storage/limited media access changes before saving. No file may be copied, moved or removed by these actions.
- On About, confirm Nightly date and short commit, correct logo destinations for Bobby and Limaraya, and one Updates section with channel, check and release notes.

### Appearance preview parity
- In Settings → Appearance, compare Moments and Albums against the same window: 320 dp, 390 dp, landscape, a rail-width tablet, and large text. Confirm effective columns, mosaic shape, spacing, corners and album pins.
- Toggle each badge independently and together. On preview and gallery, AI and GPS are top-start, favorite top-end, format/burst bottom-start and duration/GIF bottom-end. Format and burst must not overlap; selecting media must keep its selection affordance readable.
- Compare Moments with date sort and non-date sort, explicit day/month/year/no grouping, hidden headers, and pinch-to-month. Flip modes and settings back-to-back; reopen to compare the persisted result. Preview must not load device photos or scan their metadata.

### Editor presets and popups
- Confirm Browse shows compact brand tiles and code-only preset cards, using the same codes on the editor rail, search, and collage. Search a brand, an active code and an older exact code; check archived Favorites and existing drafts remain usable.
- For each contrast and font setting, open, dismiss and reopen Editor exit. Keep draft, keep editing and discard must be distinct, with the original file untouched. Check resume, date stamp, collection unlink, app update available/required, and Android installation permission and retry on compact/landscape windows.
