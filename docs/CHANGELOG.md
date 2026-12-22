# Changelog

## Nightly — License simplicity
- About shows Raya’s Apache 2.0 license first; required third-party notices remain accessible separately and offline.
- README uses concise illustrated features, emoji headings and technology badges.

## Nightly — About and documentation
- About is simpler: release notes, update checks, and open-source licenses. Historical filter photography credits are preserved in the repository, not packaged or displayed. Current Film Lab, font and icon notices remain available offline.
- README now presents the current gallery, viewer, editor, organization, privacy and native technology stack.

## Nightly — External media
- Android Open with resolves one granted content URI directly, without requiring whole-gallery access or competing with a cold-start library scan. Generic document types use safe filename/MIME aliases; non-media and playlists are rejected. Supported photo/video decoding still depends on the device.
- Repeated external opens replace stale viewer routes; an incoming request waits until the existing editor closes normally. External previews do not reuse cached pixels from expired grants. Unsupported or damaged video and photo files offer Open with another app, excluding Raya itself.
- Share review and explicit Save copy remain separate from VIEW. Originals stay untouched.

## Nightly — Fast Browse
- Every Tools tile occupies one of two columns, even when its group contains only one tool. Group labels span both columns.
- Media thumbnails appear immediately after decode, without entrance or crossfade animations. Tab switching and scroll-aware headers no longer animate the full gallery; intentional viewer transitions and touch feedback remain.
- Animated grid thumbnails are opt-in, and pause while scrolling or selecting. Viewer autoplay remains independent. Idle prefetch and AI/GPS badge scans are bounded; thumbnail cache keys track media revisions.
- Gallery filtering and album/timeline projections avoid unnecessary full-list copies and inactive work; MediaStore queries support cancellation. Search ranks candidates in one pass and prepares filter facets only on request. Device-level frame timing and startup gains still require measurement.

## Nightly — Raya Fluid Motion
- Sky/Langit joins the eight signature icons, paired light/dark; all 36 alias IDs survive upgrades. Five multicolor choices remain.
- About keeps release notes, credit records, and licenses offline in searchable native pages. Update checks still use GitHub Releases.
- Motion follows touch with native springs and elapsed-time drag scroll, consistent reduced/off modes, adaptive navigation and haptic feedback. Reorder tools from the visible sort order.
- Inbox offers Quick Review and Undo for reviewed labels; Smart Search and saved automatic collections use the same matching logic with tags, dates, recently added/changed, format, size, ratings and folder-derived source. Batch local tags and numbered verified copies leave originals untouched; batch date correction edits only the Android MediaStore index after system approval (not EXIF).
- Compare two to four photos with synchronized zoom and favorite pick; media inspector reports confirmed local HDR/Motion Photo evidence and decoder boundaries. Slideshow advances under every motion mode; collage remembers a reusable layout per photo count.
- Void prepares and verifies copies before preview/approval; shows what remains in pixels, separates skipped/unreadable items and verifies copies before publishing. Shortcuts and a private-content-free widget open ordinary tabs through existing security gates.
- Device validation remains separate from source tests. See [Fluid Motion QA](FLUID-MOTION-QA.md).

## Nightly — Adaptive Bloom
- Twelve curated launcher choices: seven signature colors and Color 01, 02, 05, 07, 09. Artistic Blue is the default.
- Each choice has white light artwork and matched chromatic/midnight dark artwork using native Android night resources. No automatic component switch; launchers that ignore night resources use the light fallback, and some may cache the previous artwork.
- Signature choices set matching interface accents; multicolor selects Material You on Android 12+, while Android 11 retains the current accent. Light/dark/OLED and manual accent changes stay independent.
- Previously enabled launcher aliases remain valid across updates and can be replaced from Appearance.

## Nightly — Kala 2027
- Kala Artistic Blue, Cal Sans headings, system text and more adaptive controls; 36 Bloom launcher variants with independent icon selection.
- Media views and album/search selection revalidate refreshed sources; compact and scaled layouts plus reduced-motion handling.
- Video audio focus, supported audio tracks, background decoder release. Collage uses the Camera Lab tone pipeline for preview and export, with bounded preview decoding.
- Vault import/restore and file-copy integrity tightened; authentication and original files preserved.
- Signed Nightly continuity and version range safeguards. [QA and limits](QA-2027.md).

## Nightly — Tools and You
- Tools uses aligned two-column tiles, with full-width rows for single-tool categories and narrow windows. Sorting, pins and long-press controls stay in place.
- You gives Favorites, Vault, Archive and Trash direct access. The empty Collections state has one clear create action; automatic collection options stay available.

## Nightly — Raya Bloom
- Momen punya judul dan filter ringkas. Navigasi dan rail memakai indikator yang sama. Atur nama dan urutan tab di Pengaturan.
- Album tersemat, koleksi, pencarian, dan alat dipisahkan berdasarkan tugas. Vault, Sampah, dan pemeriksaan sebelum berbagi tetap punya konfirmasi masing-masing.
- Potong dan Asli/Hasil lebih mudah ditemukan. Kolase punya mode Layout, Gaya, dan Foto; viewer merapikan subtitle serta metadata.
- Preset, draf, ekspor, izin, dan aturan konfirmasi tetap. Lihat [catatan desain dan matriks QA](BLOOM.md).

## Nightly — meaningful look codes, 2026 hype wave
- Look codes are no longer sequential numbers. Every code is the two-letter camera/family kind plus a one-or-two character mark from the look itself: IP-4, IP-5, IP-5S, IP-6, IP-6S, IP-7, CA-G7, SO-FL, SO-F2, EV-PB, 35-NP. Inserting a look never renumbers the others; search accepts codes with or without the dash.
- 18 new looks from current film-like and everyday-natural character research: Clean Neutral, Airy Clean, Clean Beige, Quiet Muted, Bright Clean, Analog Everyday, Luminous Rose, Coquette Soft, Cocoa Glow, Quiet Editorial, Pale Ethereal, Cozy Warm, Flash Clean, Flash Party, Portra Mist, Chrome Street, plus Pocket 5 and Pocket 6S completing the legend pocket line. All are original recipes (highlight rolloff, muted shifted greens, protected skin, small dense grain) written into the editor tools.

## Nightly — Atelier looks, legend pocket tones, recipes everywhere
- 45 new Atelier looks join the curated catalog (102 to 151 with the legend tones below), grouped into the existing family whose character they match: Everyday, Portrait, Editorial, Slide, Print & Negative, Documentary, Night and Monochrome. Each is a restrained core plus an authored recipe (tone curve, white balance, HSL bands, grading wheels, grain, vignette) written into the editor tools on selection, fingerprint-checked against every other look so none are near-twins, and verified on rendered contact sheets.
- Legend pocket-phone tones Pocket 4, Pocket 5S, Pocket 6 and Pocket 7 join the iPhone-inspired shelf, each with its era character: contrasty clipped highlights, balanced warm daylight, soft cool pastel, and wide-gamut vivid.
- Every look in the app now ships a recipe. Older matrix-only looks gained a family-character recipe (curve, HSL bands, wheels, grain, glow, halation, sharpness), so selecting any look shows real, editable values in the tool panels instead of hiding everything inside the filter.

## Nightly — Camera Lab rebuilt as real recipes
- The 60 Camera Lab looks were rebuilt from scratch after the first wave rendered garish. Each look is now a restrained simulation core plus an authored recipe — exposure, contrast, highlights/shadows, white-balance shift, curves, grading wheels, HSL bands (muted film greens, protected skin, deepened blues), grain, glow, halation and sharpness.
- Selecting a look writes its recipe into the editor tools, exactly like a camera film-simulation recipe: Light, Color, Curves, HSL/Grading and Film panels show the values and stay editable. Intensity scales core and recipe together; choosing Original resets the tools. Thumbnails, collage and Smart Look render the same recipe.
- Looks are verified on rendered photo contact sheets (portrait, landscape, cafe) plus the anti-clone fingerprint test over the full effective render, not just the matrix.

## Nightly — Camera Lab brand shelves, 60 new looks
- The photo editor grows from 42 to 102 curated looks. New brand-pure shelves: Canon-inspired (G7X Party Flash, IXUS Mirror Flash, Charmera Lo-Fi), Nikon-inspired (Dream, Morning, Pop, Sunday, Denim, Toy, Charcoal, Graphite), Sony-inspired (PT, VV, FL, FL2, FL3, IN, SH, BW), Panasonic-inspired (L.Classic, L.ClassicNeo, L.ClassicGold, L.Mono), OM-inspired (Pop Art, Pale Light, Grainy Film, Pin Hole, Dramatic), Pentax-inspired, Sigma-inspired, and App Camera (GRD Flash-style, OFM Outdoor-style, FXN Temp-style, CPM35-style, CCD R-style, Dark Sunset, Red Flash).
- Grouping is brand-pure: one look, one home shelf; emulation targets stay tags in the name/description, never a second shelf. Existing codes, drafts, favorites and recipes are unchanged.
- All 60 are original Raya recipes (no manufacturer LUT/profile or extracted app asset) and must pass a fingerprint-distance test so no two are near-twins.

## Nightly — matching previews, collection editing and analog filters
- Appearance previews use the same grid geometry and badges as Moments and Albums.
- In a collection, use **Edit** to unlink albums or remove selected photos and videos. The original files stay.
- The photo editor shows compact brands, code-only cards, and a curated analog catalog with original Leica- and Ricoh-inspired profiles. Existing drafts and favorites retain their recipes. See [preset notes](ANALOG-PRESETS.md).
- Clearer editor exit, update and confirmation dialogs without changes to permissions or APK verification.

## Nightly — adaptive gallery workspace
- Canonical Samudra and shared preview colors across Light, Dark and OLED. Wide windows use a navigation rail and keep the same tab order.
- Search has fast templates, filters and automatic-collection rules. Tools supports pinning, manual order and sorting.
- One browse strip for photo and video; video starts on Play. Updated subtitle choices and local JPEG Motion Photo preview.
- Edge-to-edge collage with per-photo fit/fill and filter presets. Organize previews show source covers and the resulting collection.
- Vault restore destinations, safe empty-Vault disable, official About links and simpler adaptive app icon.
- Required update prompt for a verifiably newer GitHub asset; Android still confirms installation. See [adaptive QA](ADAPTIVE-QA.md).

## Nightly — dedicated video player
- Video uses a dedicated player instead of the photo filmstrip/footer: central playback, a slim scrubber with frame preview, and minimal chrome in portrait and landscape.
- Captions: use **CC → Add file** for SRT, VTT, ASS, SSA, TTML or DFXP (up to 4 MiB). Choose supported embedded text tracks or turn captions off. External caption files are session-only; the source video is unchanged.
- Speed, mute, picture-in-picture (when unlocked), and fullscreen stay separate from editing and deletion. The caption renderer supports Media3 formats, not every advanced subtitle effect.

## Nightly — Moments and device controls
- Moments replaces Timeline in visible navigation. Alat/You use aligned headers and edge-docked chrome.
- Monochrome is independent of light, dark and AMOLED. Use the existing brand fonts or switch to Android system fonts.
- Media from other apps opens by grant; saving a copy remains explicit. Add original Ultra HDR photo viewing where supported and seek thumbnail previews.
- Device-aware setting suggestions now consider available storage, window width and accessibility. Photo editor suggestions can be turned off.
- See [device test checklist](MOMENTS-QA.md) for physical verification beyond CI.

## Nightly · Solid chrome and adaptive photo canvas

- Raya and Albums use centered titles and solid, scroll-away headers. Search or sort is on the left; view options or New Album is on the right. Navigation and selection are docked, without background capture or blur.
- The viewer docks controls at the edges. Light mode uses white around fitted media. Immersive mode and photo zoom use black; pinch back to fit restores the theme.
- Selection, Albums, editor, viewer, You, and Vault share a compact rounded menu.

## Nightly · Photo editor workspace

- Filter opens the full catalog. Recommendations are optional; brand browsing and code search are direct actions.
- Grading has its own workspace with a live RGB curve. Adjustments get full-width sliders, and pasted tones keep the destination crop and date stamp. Open the finished copy straight from the editor.
- Pinned albums display a high-contrast pin. Tools → Tidy up opens the folder organizer directly for merging or preserving subfolders.
- AI Sources reads more embedded fields and refreshes old classifications on the next scan. It distinguishes declared provenance from hints.

## Nightly · Library scope and editing recovery

- Memories, Smart Albums, Favorites, Cleanup and the default Collage picker stay within the visible library. Include archived photos explicitly in Collage. Search keeps its own visibility preference.
- Gallery actions pause while a new search or grouping is being prepared. Photo drafts can be resumed on the same original; exported files remain separate copies.
- Folder Organizer keeps its latest receipt and can retry eligible failures. AI Sources remembers completed local metadata checks across visits. Add Inbox items to Collections and mark them reviewed in one step.
- Compare accessible photo versions, open finished exports with their actual size, and set a video trim boundary at the playhead. Slideshow pauses in the background and respects reduced motion.

## Nightly · 19 Dec 2026 · Framing and export

- Crop includes fit-whole-photo framing and bounded horizontal/vertical perspective correction. Tap a neutral area in Adjust → Color for white balance.
- Save copy opens one JPEG/WebP sheet for quality, size, and optional camera date. Output stays in Raya and original files are never replaced.

## Nightly · 19 Dec 2026 · Photo finishing and Raya mark

- Crop, Film, Adjust and Preset are separate shelves. Added shared preview/export grain, light leaks, glow, halation, date stamp and border.
- Adjust adds exposure, white and black controls, tonal grading, HSL bands, and master/RGB curves. Save named looks locally or try one of the local suggestions for the current photo.
- Browse brand-inspired categories and fifteen original Roll 35 looks without replacing earlier preset codes.
- The five-petal icon now matches startup, the welcome screen, and in-app marks.

## Nightly · 19 Dec 2026 · Organize gallery

- Create a device folder with Android’s folder picker. Organize selected folders and individual items with a preview, optional nested layout, and explicit system approval for moves.
- Collections adds AI Sources and Inbox. Relink an unavailable folder explicitly without creating a duplicate collection.
- Photo Details shows Versions for editor, crop and compression copies recorded by Raya.

## Nightly · 19 Dec 2026 · Clearer gallery layouts

- Timeline owns search and view settings, Albums opens on device folders with one Vault entry, and Collections gives Favorites, Archive, Memories and Trash one home. Selection keeps room for the count on narrow screens.
- Tools groups actions by Create, Optimize and Check. Cleaner photo picker, preset families, collage controls, compression and privacy results.
- Cleanup has one scan control and a separate review before sending selected files to Android Trash.

## Nightly · 19 Dec 2026 · AI source details

- Photo and video details separate AI generation, AI editing, metadata hints, and Content Credentials. Explicit models are shown when readable; the grid still shows only AI.
- Reads bounded local metadata from photos and videos, including trailing MP4/MOV metadata and PNG workflow fields. No upload, signature verification, or watermark detection.

## Nightly · 19 Dec 2026 · Move and save

- Hold a photo or video to select it, then choose **Move or save** from the selection menu.
- Pick a device folder to copy files or move them on the same storage volume. Android confirms move access before changing paths.
- Pick one or more collections to add references. Moving from a collection changes only collection membership, never the original file.
- Search destinations or choose a recently used one. Finished copies are kept when an operation stops; failures are reported per item.

## Nightly · 19 Dec 2026 · Collections and navigation

- Collections can follow device folders and include individual photos or videos without duplicating files. Favorites and Trash have their own shortcuts here.
- Search opens from Timeline. Hold a bottom tab to reorder Timeline, Albums, Collections, and Tools.
- Select two supported still photos to compare them from the selection menu.
- Hold a device album to copy it to Vault as one named group after unlocking. Originals stay where they are.

## Nightly · 19 Dec 2026 · Photo and video finishing

- Compact photo details with a single source row, optional Organize controls, and file actions in the menu.
- Added a 9:16 story crop. Changing ratios keeps the subject in view where possible; rotating no longer flips a fixed ratio.
- Edit local videos: trim, mute, and save a separate MP4. Save the playhead as a JPEG frame.
- Compress photos to WebP or JPEG with size and quality controls.

## Nightly · 19 Dec 2026 · Editor and collections

- Photo-first editor with Crop, Adjust, and Filter, a visible comparison control, and local Favorite/Recent preset shelves.
- Copy tone from an edit and apply it to a batch of separate photo copies. Crop and rotation are not pasted.
- Tools shows actions only. Albums keeps Memories and a collection manager for Trash, Archive, and Vault. Timeline keeps Favorites and Settings.
- Optional burst stacks keep related captures together; open a stack to inspect each frame. Media is never removed automatically.

## Nightly · 19 Dec 2026 · Smaller APK

- Setting choices and chevrons line up at the end of the row.
- Removed the experimental sensitive-preview detector and its native runtime. Albums, compression, collage, retro presets, and Vault are unchanged.


## Nightly · 19 Dec 2026 · Album & photo tools

- Hold a device album for options, pin it, or arrange it manually. Sort next to the single create button.
- Compact settings and photo details. Sources shown in details are metadata hints, not verification.
- Compress a static photo to WebP without replacing the original.
- Collage: five aspect ratios, mixed cell layouts, drag to swap; fixed an image decoder that stopped before export.
- 41 original camera-inspired presets. Existing recipes and codes remain available.
- Optional sensitive preview blur with a user-imported local model. No upload or preinstalled model.


What changed in each version, written for users. GitHub release
descriptions are taken automatically from the matching version section
in this file.

## Unreleased · Albums and Android controls

- Smart Albums now use a dedicated create control and show their matching photos, not a list of filenames. Existing rules can be edited or removed without deleting photos.
- The editor opens on Presets, with coded photo swatches and a dedicated Strength adjustment. Other editing tools open one control at a time.
- Search, cleanup, file actions and Settings use consistent Android controls. Taps near the gallery edge are no longer taken by an invisible fast-scroll track.
- Opening a shared photo works when the permitted library is empty. Automatic update checks wait for saved settings.

## Earlier Nightly · Photo editor

- Fixed an editor regression that left the photo stuck on a loading spinner. Unreadable photos now show an error and a retry action.
- More room for the photo, with a separate tool panel on larger windows and direct before/after comparison.
- Browse 220 original color looks by collection with real thumbnails and adjustable strength. Earlier looks are available in Archive.
- Saving still creates a new file in `Pictures/Raya`; the original stays untouched.

## Earlier Nightly changes

- Back behaves like you expect: while marking photos, back cancels
  the marking instead of leaving the app. In search it clears the
  query first, in Settings it steps back one level, and on other
  tabs it returns to Timeline before exiting.
- Fixed a crash when tapping More (⋯) in the selection bar.
- AI badges are one consistent small pill; photo details no longer
  show the same AI card twice.
- Accent colors have Limaraya names — Samudra, Rimba, Senja,
  Anggrek, Delima, Kunyit, Toska, Arang — and now recolor the whole
  app consistently, switches and sliders included.
- English mode is English everywhere, Indonesian mode is
  Indonesian everywhere, including Clean up, Vault, and Memories.
- AI labels updated (database 2026-12-19): Seedream, Flux,
  Ideogram, Leonardo, Recraft, Runway, Kling, Veo, Pika, Luma,
  Hailuo, Wan, Hunyuan, and Qwen Image are recognized, and a
  Seedream file no longer gets mislabeled as Grok. Photo details
  show the software mark, the evidence, and how confident the
  detection is.
- More files show up in your library: JPEG XL, TIFF, DNG/RAW,
  SVG, MKV, and WebM are indexed instead of silently missing.
  Formats this device cannot decode show an honest format tile
  and can be opened in another app.
- Animated GIF and WebP play and loop in the grid and viewer.
  Turn it off in Settings → Viewer if you prefer still frames.
- Settings no longer pins a preview over the list; the preview sits
  at the top of visual sections and scrolls away. Settings now
  shows values recommended for your phone (RAM, refresh rate,
  screen density) with one button to apply them all, and every
  setting was audited to make sure it actually does something.
- The editor was rebuilt: pick one tool, drag one big slider
  (changed tools get a dot), hold the photo to see the original,
  undo and redo, and back asks before throwing edits away.
- Filters grew from 12 to 60 in eight families — Fujiyama,
  Leika, Kodok, Limaraya, Agpa, Ilpord, Sinestill, Polaris —
  tap a family, then pick a coded look (FJ-5, LK-3, KD-4…).
  All looks are Raya's own colour recipes, no borrowed presets.
- Raya can now update itself: it checks GitHub Releases (Nightly
  or Release channel, your choice in Settings → About), shows a
  popup when a newer build exists, asks for install permission
  first, then downloads and verifies the APK (source, package,
  version, and signer must match) before installing. This is the
  only network use in the app — no analytics, no tracking, photos
  are never uploaded — and automatic checks can be turned off.

## Earlier nightly — bilingual, smarter badges, photo editor

In the latest Nightly; these changes become the next milestone
Release only after they are tested on a real device.

- Raya now speaks English and Indonesian. English is the default;
  switch anytime in Settings → Appearance (or follow your system
  language) and the whole app changes instantly, dates included.
- Settings is no longer one long scroll: pick a category, then
  adjust inside it. Search still jumps straight to any setting,
  and the live preview has its own collapsible panel with a true
  1:1 grid preview.
- AI-generated photos and videos now wear a small badge naming
  their source when the file metadata says so — "AI · Gemini",
  "AI · ChatGPT", Midjourney, Firefly, and friends — instead of a
  generic mark. The location badge shrank to a quiet dot. Both
  can be switched off in Settings.
- Photo details are grouped: summary, origin and privacy traces,
  camera, location (with an open-in-maps button), file, and
  organizing — plus quick actions for safe share, edit, favorite,
  archive, and delete.
- New photo editor: crop (free, 1:1, 4:5, 3:2, 16:9, original),
  rotate, flip, straighten, eleven adjustments, and film-look
  filters with parody names (Fujiyama, Leika, Kodok…) built from
  our own colour matrices. Hold to compare, undo anytime, and
  saving always creates a new copy in Pictures/Raya — the
  original is never touched, GPS is not carried over, and an AI
  origin note is kept honest in the copy.
- About now shows the exact version (Nightly suffix included) and
  a check-for-updates button that opens GitHub Releases in your
  browser. (Superseded: Raya now updates in-app; see Unreleased.)

- Smoother browsing: the viewer preloads the neighbouring photos
  so swiping feels instant, and very large photos decode at a
  size that stays crisp when you zoom without eating memory.

- Four clear menus: Timeline, Album, Tools, Search. Album is only
  albums now — Trash, Vault, cleanup, Archive, Favorites, Memories,
  Slideshow, Collage, and the privacy dashboard moved to the new
  Tools hub, grouped so everything is one tap away. Nothing was
  removed; Favorites and Archive are full pages now instead of a
  filter chip and a small dialog.
- The bottom bar is slimmer and truly frosted: photos blur behind
  it as you scroll. When you select photos, the same bar morphs
  into the selection bar — no more selection actions hiding under
  the navigation. Share, Favorite, Archive, and Delete are right
  there; the rest lives in the overflow menu.
- Motion everywhere, with springs: the active menu pill glides,
  menus fade and slide in the direction you tapped, buttons and
  cards press in softly with a light tick. Reduced-motion settings
  are still honored.
- New Limaraya type: Manrope for headings, DM Sans for everyday
  text, a touch of Fraunces italic for accents. Still a small APK.
- Going back from the viewer is smooth again: after swiping to
  another photo, Raya returns to that photo's thumbnail instead of
  jumping, videos no longer flash black on the way back, and the
  status bar no longer pops in at the end of the transition.

- Selecting photos one by one works again: tap to mark, tap again to
  unmark, and the count always matches what you see.
- Long-press and keep sweeping to select a whole range without lifting
  your finger. Sweeping adds to the photos you already marked instead
  of replacing them, and sweeping from a marked photo unmarks the range.
- Pinch the album list to change how many album columns you see
  (1–5), just like pinching the photo grid (2–6). Your choice is
  remembered, and pinching no longer scrolls the grid at the same time.
- Double-tap in the viewer now zooms back out, too. Pinch zoom stays
  under your fingers, a slight zoom springs back to fit when you let
  go, and panning still flings and stops at the photo's edge.
- Fast-scroll handle follows your position, its month label tracks
  your finger, and you feel a soft tick as the month changes.
- Selection in Trash no longer disappears when the library refreshes,
  and video gesture settings (seek step, volume/brightness swipes)
  apply immediately instead of after reopening the video.

## v0.3.1 — faster, tidier

- Live settings preview: every visual setting now shows its result in
  real time while you change it, sliders included.
- Faster gallery: thumbnails load at cell size, refresh no longer
  makes your scroll position jump, and pull-to-refresh is here.
- 39 bugs fixed from a full audit, including small photos wrongly
  flagged as duplicates, a Share Aman path that could run out of
  memory, and vault edge cases.
- Still tiny: under 5 MB.

## v0.3.0 — deep settings, vault, Share Aman+

- Settings grew up: grouped, searchable, reset per section, and
  export/import as a local JSON file.
- Encrypted vault with PIN and biometrics, screenshot blocking, and
  portable `.rayavault` export/import.
- Share Aman+: resize / recompress / convert before sharing, plus a
  local privacy dashboard.
- Tags, star ratings, captions, smart albums, archive, rename,
  move/copy between albums.
- Cleanup tools: exact duplicates, similar photos, old screenshots,
  largest files. Memories, slideshow, and collage.
- Can open photos and videos from other apps.

## v0.2.0 — the modern rebuild

- Fresh Material 3 Expressive look, modern navigation, and Android 16
  support.
- Photo viewer with smooth transitions, predictive back, swipe-down
  to close, and satisfying multi-select.
- Share Aman: on-device detection of hidden photo trails (GPS
  location, EXIF/XMP/IPTC data, AI labels), Asli/Aman modes, and the
  cleaned result is re-scanned before sharing.
- Local search in everyday language, themes including AMOLED, and the
  Limaraya flower icon.
- No network use in that version. (Superseded by the in-app updater.)

## v0.1.0 — first release

- Timeline, albums, pinch-zoom viewer, video, sharing, favorites,
  trash, EXIF info, filename search. Written from scratch, no fork.
- Note: v0.1.0 was signed with a debug key that no longer exists, so
  it must be uninstalled once before installing v0.2.0 or later.
  Every release since v0.2.0 shares one signing key and updates in
  place.
