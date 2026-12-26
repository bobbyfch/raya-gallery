# Raya Gallery device checks

Run unit tests, Android lint and a debug build first:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

## Phone and tablet

- 320–359dp: timeline actions, viewer details, editor, welcome, and Tools at normal and enlarged text.
- 360–599dp: repeat on a typical phone in portrait and landscape; include POCO/HyperOS when available.
- 600dp, 840dp, 1200dp: resize or rotate; grid density, editor preview/control split, tool rows, large touch targets, edge-to-edge insets.
- Android 11/12: allow, deny, deny twice, and restore media access through app settings.
- Android 13: grant only photo or video access; later add the other type.
- Android 14+: grant a few photos, edit the selected set, switch to full access, revoke from settings, then return.

## Touch and library

- Tap opens a photo. Hold marks it. Hold then sweep adds a range without lifting; sweep backwards restores items outside the range.
- While marked: tap toggles; a fresh swipe scrolls; a fresh hold on a marked tile can remove a range. Hold near the top/bottom and keep the finger still to test edge scrolling.
- Test pinch, release one finger, cancel, pull to refresh, TalkBack clicks, then repeat in Timeline, an album, search and a collection.
- Switch day/month/year/none and verify dates near midnight, month/year rollover, old-to-new, size/name sort, and returning from an offscreen photo.
- Use at least 10,000 synthetic media rows. Compare first tiles, sustained forward/reverse fling, fast scrub, frames over budget and peak memory before/after on the same device. Use Android Studio Profiler or Perfetto; CI unit tests do not measure scrolling.

## Regression: library scope and recovery

- Seed distinct synthetic photos in a normal album, hidden album, and Archive plus a trashed item. Check Memories, Smart Albums, Favorites, Cleanup and Tools: Collage starts in visible photos, optional Archive never reveals hidden albums, and explicitly opening an archived photo still works. Open a content URI from another app and make sure swiping cannot expose neighboring photos.
- Search between different queries with the same result count, then tap/hold or run an existing selection action during debounce. No stale media opens or changes. Change Timeline grouping during a drag. Scroll and selection should work again once the new rows are ready.
- Photo editor: commit crop, grain/stamp and exposure, then use Undo. Background the app and force-stop it. Reopen the same photo, resume, and verify crop and redo. Repeat using Start over. Replace/reindex the source and make sure its old draft is not offered. Verify no draft for external or Vault URIs. Save a copy and check no stale draft remains.
- Folder Organizer: an approved move plus a readable/writable failure in the same run; reopen the receipt, retry only eligible failures, revoke permissions or change the source/destination before retry. Confirm no duplicate copy, overwrite or automatic replay. Reopen after interrupted transfer; uncertain files must not replay automatically. AI Sources: scan a batch, close/reopen, then edit/replace an item and verify its result is rescanned.
- From Inbox, add a checked item to a collection, then repeat with mark reviewed switched off. Collection links must not move files. Compare original and edited copy from Versions only while both are accessible. Verify Compress and Collage result size and Open after export, and cancel Android Trash approval in Cleanup.
- Slideshow: pause from the icon, lock or leave the app mid-slide, return, and verify it did not advance offscreen. Compare normal, reduced and motion-off settings. On video, start/end at the playhead and verify the existing range, export copy, and Back behavior on a short landscape screen.

## Photo editor workspaces

- Open a photo at 320dp, 360dp and 390dp, then rotate: Filter starts on All even with no suggestions. All and Brands remain direct actions. Swipe the secondary shelf for Favorites and Recent; select a current or older brand/style, then search an exact code without punctuation. The chosen tile should be visible and selected. Leave the editor, open another photo; confirm it starts in All.
- Tap a filter twice, change strength, apply; confirm the selected thumbnail matches that strength. Repeat with cancel, original, Undo and Redo. Suggestions must not apply themselves. Try long-press and button comparison with crop and grade applied.
- From the main dock open Adjust, Grading, Crop and Film. Verify pipette, HSL/curves, fit/perspective, grain/light leak/stamp and large text without losing access to the slider or reset. Copy/paste a tone between photos: crop and date stamp must stay with the destination. Export, press Back during save, confirm only one copy appears and the original is untouched.

## Updates

Check Nightly with an older officially signed build and with the current build. Switch to Release with no stable APK, test offline, then restore the connection. A debug APK is not a replacement for a differently signed installed app. Verify the published Nightly tag matches a successful main CI commit.


## Smart albums and editor controls

- With no media, and with partial photo access, confirm existing smart rules remain visible. Create from a template and a custom search; edit and delete the rule without changing its source files.
- In a three-column grid at 320dp, fling and tap the last column away from the fast-scroll thumb. Drag only the visible thumb; verify its date matches the landing row.
- Long-press and drag-select across rows, reverse direction, interrupt with a library refresh, then release. A new swipe should scroll normally. Check TalkBack labels.
- Edit the same JPG/WebP in portrait and short landscape. Pick two preset codes, tap the active swatch to adjust strength, cancel once and apply once; Compare, Undo, and Save copy should preserve their meanings.
- Cold-start with network unavailable, then open a shared media URI with a permitted but empty library. The update check must not block ordinary offline use when no trusted required update is cached.

### Settings alignment and upgrade from Nightly 467dfe1

- At 320 and 390 dp, landscape, and tablet widths, open Appearance, Timeline & albums, gestures, and storage settings. Choices with short values (such as 4, Grid or System) end at the same section inset as switches and the slider values. Retest with larger text and longer English/Indonesian labels.
- Update over Nightly 467dfe1 with the detector previously enabled. The detector controls are gone; gallery previews open normally. Confirm Vault, Share settings, albums, and any original download are untouched.
- Nightly and Stable must pass the 25 MB signed universal APK budget before publishing (APK Nightly terukur 18,3 MB (dex, native lib, lisensi runtime ±0,95 MB); batas 25 MB).

### Editor, collection routes, and photo sequences

- From Timeline and Albums, open a portrait JPEG and a landscape WebP. Try Filter → Adjust → Crop, hold Compare, undo, redo, and save a copy. At 320/390 dp and tablet widths, the photo and active slider/controls remain reachable. Test dark/light themes, large text, TalkBack and reduced motion.
- Favorite a preset, use another, and reopen the editor. Original and recent looks remain available; removing a favorite does not delete the preset or alter a photo.
- Copy tone from one edited photo, then paste to different orientations from Tools. A failed or revoked item must be reported; cancellation leaves already-saved copies valid. Originals and their geometry stay untouched. New items appear after the gallery refresh.
- From Timeline, open Search and App settings. From Albums, open Vault and a folder slideshow. From Collections, open Favorites, Trash, Archive and Memories. From Tools, open only task-based utilities.
- Turn burst grouping on/off and restart. Test a matched capture sequence, an unrelated pair, mixed photo/video dates, a deleted or inaccessible cover, and drag marking with grouping active. Opening a stack exposes every frame; no grouping decision may move or delete media.

### Compact details, framing, and local video edit

- Open Details on an ordinary photo, an AI-labeled image with only a filename hint, a video, and trashed media. Summary fits above Organize; verify both file action locations and no accidental writes when backing out of dirty tags or notes.
- Set a noncentered crop, switch between 4:5 and 9:16, turn it 90°, and export. Compare the subject and aspect ratio in the preview with the saved file. Repeat with a very small photo.
- Open any local video from Viewer → Edit. Set nonzero start/end, preview, mute and save a copy. Verify audible vs muted output, visible duration, original path/size, cancel/insufficient storage, and portrait, short, HEVC, or unsupported input. Capture a frame at the playhead and verify JPEG orientation in the library.
- Compress a transparent photo as WebP and JPEG. Keep transparency in WebP, flatten to white for JPEG, and do not save any output that is not smaller than the known original.

### Collections and navigation

- Create a collection, follow five folders, and add the same file directly. Counts, covers, and grids deduplicate a 10k synthetic library. New folder contents appear; unrelated folders with identical names on different volumes stay separate.
- Remove a folder-derived file, re-add it, unfollow a folder, rename and delete a collection. No collection action rewrites, renames, trashes, or deletes any physical file.
- With partial permission or an SD card ejected, see only available items. Restore access and verify existing references resolve again. Vault items never appear in these lists or global search.
- Search from Timeline, open a result, back to preserved query and scroll; check Favorites/Trash from You. Reorder the bottom bar by drag and by accessibility buttons, then restart and Reset.
- Compare exactly two distinct still photos; compare action is disabled for video, animated or trashed items. Toggle favorites independently and test narrow portrait, landscape, and tablet.

### Vault album copy

- Hold a device album and choose Vault. Cancel before PIN, after unlock, and before confirmation; no copy starts automatically. Check the second entry from the unlocked Vault picker.
- Copy a mixed album containing visible photos and videos. Vault shows one named group only when unlocked; originals remain, and failed/inaccessible files are reported.
- Stop after multiple checkpoints or simulate a failed metadata commit. Previous verified groups remain readable and source files untouched. Test time/copy sizes on the physical device before claiming big-album performance.
- An older Vault/backup without album metadata remains readable. Export and import a grouped album using the existing protected backup format; metadata and contents remain protected.

### Move or save from selection

- From Timeline, Search, a device album and a collection, long-press a mixed photo/video selection and find Move or save without truncating the count. Confirm search and previously used destinations remain visible.
- Copy to another supported storage volume; check matching file bytes, MIME, original still present, and no partially written output after failure. Move within one volume and confirm Android's write prompt; cancel the prompt and check original paths. Cross-volume move must not silently copy or delete.
- Add to multiple collections, then move references from within one collection. Dynamic folder inheritance remains excluded only in the origin collection; verify the original path and file are unchanged.

### AI metadata and physical transfer checks

- Check generated, edited, generic credentialed camera, named workflow, filename-only and blank metadata in both light/dark and with TalkBack. A missing signal does not establish human origin. Use an untouched vendor-exported photo and video, not social-media screenshots.
- On physical HyperOS, use two throwaway files inherited from folder A and add one explicitly to a different collection. Cancel the Android move once, then move both to unlinked folder B on the same volume. Refresh and restart: both leave the folder-based collection, manual membership keeps the explicitly added item if the URI is stable. Copying creates a separate item and does not inherit its manual membership.

### Layout audit (ten POCO captures)

- At 320/360/390 dp and large text, selection count, transfer and delete stay readable. Timeline exposes one view sheet; grouping returns to date sort when needed. Favorites opens from Collections, not Timeline.
- Albums shows device folders before any saved smart albums; just one create action and one Vault shortcut. Collections owns Favorites, Archive, Memories and Trash.
- Preset families open inside a bounded, scrollable sheet. In Collage the preview stays separate from photo selection, and drag/reorder, ratio and export remain available.
- Tools shows only actions. Check compression export, privacy scan cancel/retry, and Cleanup keep/review across tabs on physical Android.

### Film and visual identity

- Compare preview and saved copy of bright, dark, and mixed-light images. Test Grain zero on a preset, near-neutral slider changes, EV versus brightness, cropped and rotated photos, and the same color grade at both preview and export sizes.
- On 320/360/390 dp, short landscape, and tablet, the editor has one active control and all preset families are reachable through Browse/search. Check Smart Look does not auto-apply and reopening preserves recipes.
- Verify launcher in square/circle masks, themed icons, dark/light onboarding and a permission-denied retry. Confirm export never replaces the source.
- Measure cold editor open, p95 slider preview latency, peak memory and 12 MP export on a physical device. APK size (25 MB signed cap; measured Nightly 18.3 MB) does not prove runtime smoothness.

### Crop, white balance, and export

- Check 4:5 and 9:16 Crop vs Fit, orientation, and both perspective edges on square and ultrawide sources. A fit-canvas padding tap must not change white balance. Try a midtone neutral, blocked highlight, and clipped shadow.
- Save each format at reduced and maximum sizes; check actual MIME, dimensions, metadata date options, undo, cancellation, and version linkage. JPEG/WebP compression is never a replacement for the source.

### Album, Collections, Tools and filter browsing
- At 320dp, 360dp and 390dp, open Tools and verify one utility-row list column (circled icon, title, one-line subtitle, chevron); at landscape/tablet width verify two row columns. Paste tone appears only when a tone is copied.
- Open About from Timeline options and as the first Settings card. Check Back returns to the initiating screen; version, updates, release notes and licenses remain reachable.
- Select a mix of photos and videos. Search and choose an album by cover, verify same-name albums show storage details, and make sure Copy and Move require review. Cancel the Android write prompt and confirm originals are unchanged.
- Create a new album from the transfer sheet: cancel the Android location picker, then retry with a writable Pictures/DCIM destination. The new album should be selected without starting transfer.
- Create a collection, switch between Photos and Albums, then add an entire album and selected photos. Removing a collection album must not delete files. Test empty albums, unavailable SD storage, and hidden/archived media not showing in covers.
- Open the filter browser, verify phone, camera and film illustrations, then search by exact code. Selection, preview and export should still use the same preset.

### Launcher appearance
- Fresh install: only one Raya launcher entry, with the blue flower on white. Welcome and About match the default.
- From Settings → Appearance → App icon, select each option and return home. Wait for the launcher to refresh, then open the app and verify its selection. Repeat after update and reboot.
- On POCO F6 / HyperOS 3, set system Dark, choose fixed Dark and return Home. Toggle system Light: the icon must stay dark. Choose fixed Light, then Auto; check the selected mode after app restart/reboot, verify one launcher entry and quick links, and confirm changing appearance leaves the app accent alone. Note any launcher refresh delay or pinned shortcut changes. Physical-device verification remains outstanding.
- Check both Android 11/12 and 13+, HyperOS and an AOSP-style launcher; test round and squircle masks and Android themed icons. Make sure the external photo/video viewer still opens media.

### Photo metadata, Void, and viewer polish
- In photo Info, verify an EXIF Software or XMP CreatorTool example shows recorded software only; only a matching edit event in XMP earns “Edited with.” AI attribution remains separate. Include Adobe Photoshop and a non-editor camera firmware sample.
- In Share → Void, turn off the separate Safe filename/GPS options and verify they cannot affect Void. Inspect a real exported JPEG, PNG, and WebP for embedded metadata, trailing payload and a source-derived filename. Orientation and visible content should survive subject to the configured resizing/format.
- Select a still photo plus a video/GIF. Confirm the latter are skipped rather than sent unchanged. In selection → Remove metadata, verify only the checked copies are added to Pictures/Raya and the originals remain. Cancel/dismiss without writing when no permission or input is available.
- In Setel → Otomatis, verify tuning changes modestly on dark/bright photos, does not stack on repeat, leaves filters/crop/user-set values in place and undoes as one step.
- Play a bright video with filmstrip active: duration stays on one line, playback buttons and time remain legible, and all footer actions align. Check 320/360/390 dp, large fonts, landscape and existing Trash Restore/Delete behavior.

### Editor layout and app navigation
- Check Crop at 320/360/390 dp, larger system fonts, gesture/three-button navigation and landscape. Rotate, flip, fit, straighten and both perspective sliders remain available; the dock and system navigation never cover the active slider. Screen reader must announce each icon and its selected state.
- Open Timeline with a cold library and Albums with a fresh/empty scan. Initial loaders should sit in the content center on both axes; manual pull-to-refresh stays at the top. Run a slow search and open smart/custom collections to check the same rule.
- Timeline Search opens search; the sliders button has sort, group and burst stack only; the hamburger has app Settings and About only. Check no duplicate shortcuts in the local options sheet and Back returns to Timeline.
- Open Settings → Appearance at 320 dp with font scaling. Swipe all three rows (theme, accent, app icon); choose a tile and verify the selected state and launcher changes persist. Ensure only one Raya entry remains and that all fourteen variants look correct under the launcher mask.
- Hold each bottom tab and release without moving; only the reorder popup opens. Reorder there and verify it persists. Hold and sweep left/right; the preview follows the finger and release opens the destination without reordering. Cancel a vertical/multi-touch gesture and ensure nothing opens. Return to a visited tab and check the scroll position. Repeat in RTL and with accessibility reorder actions. In reduced motion, ensure route and zoom transitions avoid extra scaling and thumbnails don't fade in continuously while scrolling.

### You, scroll-away header and deletion
- 320/360/390dp and tablet, light/dark/high contrast: both personal shortcuts and the first collection covers are visible without scrolling at standard font scale. TalkBack announces each labelled tab, selection and reorder actions. The Vault shortcut never displays cover art or counts.
- Timeline and Albums: long list, short list, diagonal swipe, pull to refresh, pinch, fast fling and reverse scroll. Header leaves on scrolling down and reappears on reverse without shifting the current tile. Selection actions stay available. Recheck with reduced motion and RTL.
- Use disposable local photos and videos, never personal fixtures: Android 11/12 (legacy read), 13 (split permissions), 14–17 (full/selected/revoked), and POCO/HyperOS for system Gallery interoperability. Confirm system Trash, restore, decline, and permanent delete; old Trash remains available after switching modes. No app-only trash is offered.
- Both collection types: delete membership only, review contents before trashing, cancel, modify the gallery while review is open, verify partial batches or unavailable URIs retain the collection, and retry. Verify permissions change mid-session and open collection contains no hidden, archived or Vault items outside the reviewed scope. Confirm switching modes does not delete existing files.


### Connected solid navigation and media canvas
- Timeline: title centered, Search to start and View Options to end. Albums: Sort to start and New Album to end. Headers hide on downward scroll and return on reverse without moving the current grid anchor. Navigation chrome and the status strip remain opaque at every scroll position and theme. Repeat in RTL and large text.
- Select photos on Timeline, album detail, Search, Favorites, and Cleanup. The selection bar touches the bottom safe area without a gap; All routes use opaque navigation chrome. Tap More and scroll to the last action on a 320dp phone and in landscape. Back/outside touch only dismisses the menu. Destructive actions remain labelled and open their expected confirmation.
- In forced Light, open a tall photo and a letterboxed video: fitted background is white. Pinch photo in, pan, and pinch out; only the fitted state returns to white. Tap to enter and exit fullscreen and verify nav icon contrast. Recheck Dark and AMOLED, rotate with the filmstrip hidden, then Back to the original thumbnail.
- Compare fast fling and entry/exit on a 10,000-item library before/after on device. Compare the last shipped build and this solid-only build with p50/p95/p99 frame overrun, startup, temperature and battery. Verify all themes and high contrast across API 30+, battery saver and low-RAM. No captured media layer, blur, refraction or per-cell effects. Emulator timing is diagnostic, not evidence of physical POCO 120 Hz performance.


### Extended editor and Media Inspector — Nightly
- On the disposable synthetic library, run `scripts/visual-gallery-editor-audit.py` after the ordinary visual smoke. Review every screenshot and `issues.json`; a missing target is not a visual pass. Cover 320/390 dp, short landscape, tablet, dark, and 200% text.
- Check Controls / Balanced / Canvas workspace modes and the tablet divider with real drags; test cancellation and orientation changes. Light/Curves, Color/Split tone/HSL, Effects, Crop and Camera Lab must stay reachable without clipped values. Export options can scroll; the action remains visible.
- Verify Media Inspector quick actions, tags/person chips, year/month picker and recorded source provenance. Metadata fields and audio must stay local and editing or cancelling them must not alter the original file or EXIF. Vault remains protected; never disable FLAG_SECURE for screenshots.
- Exercise opaque navigation in light and dark themes, scroll reversal and separately verify an actual JPEG export with MediaStore pending-state check and original SHA-256. This is not yet pixel-accurate preview/export, RAW/HDR, or real-device performance proof.

### Media tools — Nightly
- Convert & compress: JPG/PNG/WebP, MP4/H.264 or HEVC when encoder available; test a target size, cancellation, low disk, invalid URI, transparency, rotation, and preserved originals. See [compression QA](MEDIA-COMPRESSION.md).
- Batch rename: 1–100 visible files; check adaptive grid at 320/360/390 dp, tablet, landscape and large fonts; photo/video/search/selected filters, selection order and persistent bottom action. Preview all patterns, confirm Android consent, test denial, stale source, case-insensitive conflicts, identical file names in separate folders, and partial success. Only rename, never overwrite.
- Moments: optional Stack similar shots, newest-relative 14-day window and 192 candidate cap; compare on/off, choose cover, expand/unstack in view, selection cover-only until expanded; no file moves or deletions. Verify fast scroll remains responsive with 10,000+ items.


### Held system Back gesture — regression
- On POCO F6 HyperOS 3 gesture navigation, open Albums → any album with fewer than one screen of photos. Hold edge Back halfway, then cancel. No combined title, duplicated bars, or photos through empty cells; scroll position/selection stays.
- Commit from both edges, then repeat on Favorites, Archive, Search, Viewer and Settings. Full motion reveals the prior page behind the outgoing opaque surface; Reduced/Off remain still. Normal button Back and three-button navigation remain valid.
- While marking, Back clears selection rather than leaving; a predictive preview of the previous destination must not register its Back action; drag-select and pinch must still work. Repeat rapid back/open, scrolling, viewer return, dark/light/AMOLED. Physical QA pending.


### New local tools
- Long screenshot: test ordered 2–12 images, matching overlaps and unrelated images, manual seam corrections, large images and cancellation. Output as new PNG; original screenshots remain unchanged.
- Redact: choose up to six still photos in the gallery picker; draw rectangle, oval, freehand stroke; test solid black, mosaic and blur, zoom/pan, select/move/resize, undo/redo, and individual review before batch saving. Inspect the exact PNG at full zoom; use opaque black for secrets (blur/mosaic are cosmetic). Test oversized, transparent, permission-revoked and animated inputs. Verify clean container and original unchanged.
- Extract audio: choose video with AAC, other supported codec, no audio, multiple tracks and revoked access. Verify source/saved preview, actual M4A/AAC audio-only output under Music/Raya, Open/Share, cancel/error cleanup. Capture device codec limitations.

### Compact tool sheets — physical QA
- Batch rename: select two files, review a short bottom sheet with no forced blank space; choose each naming pattern, verify names before/after; test 100 files, long names, 320 dp, large fonts and keyboard, back to selection and Android refusal without renaming.
- Convert & compress: photo/video segment, source replacement, each option menu and selected value; review original size, codec availability and actual result. Test 320/360/390 dp, landscape, large fonts and TalkBack. No estimator is shown for still photos before encoding.
- Audio: tap Play once, confirm no audio starts before the tap; pause/resume, seek near 0/end, background/return, replace source, save, listen to saved M4A; ensure the 48 dp scrub control and elapsed/total labels remain readable. Check Dark/AMOLED/Light.
- Tool rows: check equal heights side by side in landscape, one-line subtitles, and long labels at large font scaling (back to one column); pin and reorder without changing action behavior.

#### Candidate evidence: 23 December 2026

The release-equivalent APK, JVM tests, lint, runtime inventory and disposable emulator seed passed at 68c639c (run 51366947595, artifact 17678527548, ZIP SHA-256 10a565b3243b35ee6a3fe51da6e0fb71da5a12b04ec2dcbb0dad30a0aeaa9f39). Review covered 100 captured screenshots and 103 accessibility XML files across six configurations, including an actual JPEG save with unchanged source SHA-256 and a finalized MediaStore row. No Raya fatal exception appeared in the captured diagnostic log. Five layout configurations completed all extended checks; the 200% editor HSL tab was clipped before scrolling, and the navigation material setting check did not reach Solid. The original performance script also failed its obsolete long-label check: the XML explicitly showed the correct “100 moments” compact count. No startup/scroll comparison is claimed for this run.

The follow-up candidate preserves exact count checks for both labels, scrolls the semantic grading strip before tapping a bounded target, presents material choices inline, saves diagnostic evidence on any failed mode check, and expands the Media Inspector instead of leaving a tiny partial sheet on short screens. Rerun the updated benchmark and visual checks before declaring those cases verified. Device GPU behavior, physical gestures, RAW/HDR, preview/export pixel fidelity, 100k scale and Stable remain unverified.


#### Follow-up candidate 7505799

Run 51375492453 on the exact app source passed release-equivalent APK, unit tests, lint, all 31 packaged notice files, exact graph comparison (122 artifacts/three embedded notice texts), 100-media startup and scroll benchmark, and the ordinary visual smoke (56 screenshots). The extended suite captured 107 screenshots and completed all six editor/detail layout configurations including 200% font and a real JPEG export with original SHA-256 unchanged. In the separate glass setting probe, the Solid chip did change from unchecked to checked in the actual XML and checkmark screenshot; the harness incorrectly required selected=true rather than the Android FilterChip checked state. The probe therefore stopped before Liquid Glass and Auto checks. The harness now accepts the actual checked state only on a checkable node and includes falsification fixtures. Forced Liquid Glass/Auto transitions still require runtime verification; the static policy and preference unit tests passed. No Raya fatal exception was present in captured logcat. This is sufficient for an experimental Nightly, not Stable. Software emulator timing remains diagnostic (100 media, five cold starts, median TotalTime 1489 ms, p50 frame 85 ms, p95 150 ms, p99 250 ms); do not infer physical-device performance.

### POCO feedback — 24 December

- Reproduce the reported header failure: scroll several rows, reverse a short distance. Moments and Albums header renders as a sibling overlay across its entire measured height; grid viewport remains fixed. Inspect true media under both bars, including initial position, reverse, and the end of the list. The opaque status strip and control header remain connected. Tools and You use the same overlay with a fixed header and true dock inset.
- Long hold at the right edge of the first visible synthetic thumbnail then drag into its neighbor without lifting. Assert two distinct selections in Moments and Album; repeat with backwards selection, scroll, pinch, partial access, and release/cancel on physical devices. The grid maps the parent touch to the current cell's flat index, including content padding, layout direction and editorial geometry.
- Tools: two cards in a row are equal heights with localized labels; odd counts do not stretch a tile across both columns. Collection creation remains one clear action; backup and restore remain available in options.
- Editor: square synthetic image preview uses available space, Grain and its parameters are named, Workspace selector is removed; system status and navigation bars use the editing canvas. Verify labels and reachable controls at standard and 200% fonts, narrow portrait, landscape and tablet.
- Automated checks cover geometry/state and continuous gesture on the synthetic corpus. These are acceptance checks, not physical POCO, full codec, or physical-device visual/performance certification.


### Photo widgets, connected chrome and clean copies

- Add Foto Raya from the launcher widget catalog, then configure via Widget Studio (also Info → Widget or Settings). Select photos across albums/collections, mark and deduplicate, preview seven shapes, test single photo, slideshow and 2–4-photo collage. Verify two slots independently, resize, reconfigure, batch shape/interval/clear, legacy migration, callback denial/timeout and permission revocation. Existing copies remain visible when Raya is locked; no Vault/hidden sources or automatic inclusion of new album photos. Test shortcut widgets in compact, wide and grid layouts, including app lock; a successful request alone is not launcher acceptance.
- On light, dark and AMOLED, scroll Momen/Album down and reverse slightly; the connected top surface must match the status strip and never show header controls behind system icons. Check Sensor foto, compare, smart collections, video editor, About and permission-review surfaces. Verify cutouts and three-button navigation; regular dialog scrims remain intentional.
- Clean JPEG/PNG/WebP stills that include encoder color information and private metadata. The original stays unchanged; the independent structural verifier must pass on the new copy, with save readback. Review clear errors for unsupported media, revoked access, memory, storage and malformed outputs.
- The new Kotlin fixtures cover header offset, widget geometry and callback validation, and encoded metadata containers. Device/launcher and real visual validation are opt-in; do not claim physical POCO coverage from a CI pass.

### Flower stationery and thumbnail labels

- Compare collage preview and export for Flower colorways, washi and lace, custom image patterns, independent outer margin/gap, and 2–4-photo photostrip; reopen a saved v1 recipe and a new v2 recipe.
- Repeat postcard and zine in all six paper palettes at different ratios and photo counts. Inspect the same text, layout and photo crop in preview and output.
- App-sourced directory icons appear only for an exact Android/media package namespace and an installed, visible application. Test ordinary or mixed folders, hidden and uninstalled apps and disabled settings.
- Check duration and quality in all grid sizes, including narrow cells with enlarged text, rotated video, unknown dimensions and the 4K search filter.
- Album management: test move-all into a different same-volume folder, Android cancellation, partial results, hidden and archived media, incomplete media permission, and existing name conflicts. On Trash keep the original folder for recovery. For empty-folder removal choose the exact SAF tree; verify wrong folder, pending/trashed rows, subfolders, non-media files and denied access leave everything intact. Atomic empty-directory removal is intentionally unavailable when the OS/provider cannot guarantee it; use Files in that case.

- Provenance: use declared model examples for Muse Image/Video 2, Seedream/Seedance, Gemini, GPT Image, and current video families; negative examples include captions, bare “Muse”, SynthID without an issuer, invalid AIGC label, corrupted PNG CRC and truncated encoder data. Inspect action/model and confidence in details. Edit/export names only in detail, no new thumbnail badges.

- Collection workspace: automatic-only collections must not display a manual-empty message. Add control visible with existing cards. Long-press then sweep across root tiles, tap more, pin/unpin both kinds, exact-batch removal, verify source files unchanged. Manual merge retains sources and folder links; exclusions reject unsafe union. Select automatic results explicitly to save a manual snapshot. Detail grids use the shared settings, badge and marking path. Remove references vs Trash/permanent original deletion: count and names reviewed, warn other collections, revalidate selection at confirmation, and require Android permissions. Check pin roundtrip, legacy backups and duplicate import behavior.

### Less but More — source and regression gates

- Verify that solid navigation preserves insets and icon contrast in all themes, including restored older settings.
- Recheck picker across album/photos/videos, search and cross-tab selection, source overwrites, permission narrowing, and Android picker fallback.
- Paste tone copies use an in-memory, serial queue. Exit the tool, switch tabs, stop, rotate and resume only unstarted files; ambiguous/failed outputs are never replayed. Process death does not restore jobs. App lock cancels unfinished copy work, including independently granted inputs; an ambiguous final write is not replayed. Compression retains dedicated output controls.
- Check AI, GPS, favorites, formats, quality and long duration at every density and font scale; physically tiny cells may show fewer labels while full metadata remains accessible.
- Verify favorite batch Undo and selection on collections and grid, Ctrl+A with keyboard focus, edge-scroll and reduced-motion behavior. Actual device visual/performance/battery testing remains separate and opt-in.
