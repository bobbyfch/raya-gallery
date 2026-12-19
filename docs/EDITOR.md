# Raya photo editor

Edit a photo in the gallery and tap **Save copy**. Raya leaves the source untouched. The preview stays local and uses a bounded decode; the exported copy uses a separate, larger decode and the same crop, orientation and filter settings.

## Four editing shelves

- **Crop:** frame, rotate and flip. Maintain the full image on a neutral canvas instead of trimming it, or correct horizontal and vertical perspective. Story (9:16) and the other ratios keep their shape when rotating.
- **Film:** grain amount, size and roughness; light leak amount, color and side; glow and halation; date stamp; border. Zero grain overrides grain from a look. A stamp uses the shot date when it can be read or a date entered explicitly; no default to today's date.
- **Adjust:** Light separates exposure in EV from brightness and white/black endpoints. Color provides basic controls, a neutral white balance sampler, tonal grading, six hue bands, and master/RGB curves. Detail has sharpening, fade, and vignette. The panel shows the selected control and its reset, not every slider at once.
- **Preset:** top shelves for this photo, Favorites and Recent. Browse groups by family and brand inspiration, and search by look name or code. Suggestions inspect a small local color sample and never apply themselves. **Original (00)** removes the preset, not your manual edits.

**Saved recipes** stores your look and adjustments only on this device. Crop, file identity and per-photo date are not saved to a recipe. **Save copy** offers JPEG or WebP, quality and a device-bounded size, with optional original camera date and no copied GPS. The source is untouched. Details → Versions links the resulting photo back to its source.

Roll 35 contains 15 original recipes across Negative, Slide, Monochrome, Cinema and Experimental. The catalog has no imported third-party LUTs or textures. Its grouping takes cues from [Shot on 35](https://apps.apple.com/id/app/shot-on-35/id6828997498), not its proprietary settings or branding. The editing interaction takes cues from [Snapseed](https://support.google.com/snapseed/answer/6158233) and [Lightroom](https://helpx.adobe.com/lightroom/mobile/adjust-light-and-color/adjust-effects-in-lightroom-for-mobile.html).

Use **More → Copy tone**, then **Tools → Paste tone** to batch export independent copies. Crop and orientation are not pasted. Advanced preview uses a bounded, cancellable worker and the same color/effect math as export. Full-resolution export, platform decoder differences and physical-device frame timing still require measurement.

## Regression check

1. Open and edit a regular JPEG, rotated EXIF JPEG, PNG or WebP, and a large camera photo. Test one photo from Android's selected-photos access mode.
2. Try a missing or inaccessible URI and a malformed file. A message with **Retry** must replace the loading state; **Save copy** must stay disabled.
3. Compare original, change filter strength, crop/rotate, undo, redo, then save. Reopen the copy and check the original is still unchanged.
4. Check 320dp and 390dp portrait, short phone landscape, and a wide tablet window. Scan at least one preset family at large font scale.

### Camera-inspired looks

**IP**: phone snapshot; **FC**: Fuji-inspired color; **KN**: Kodak-inspired negatives; **CC**: pocket CCD; **IF**: instant and direct flash. The code is an index, not a device model or a calibrated camera profile. Each preset shows a short visual cue before you apply it.


### Framing and local video

Story (9:16) and other fixed aspect ratios keep their shape when you rotate. The crop tries to keep the same subject in view when you switch ratios.

From a video in Viewer, choose **Edit**. Trim the range, mute the copy if needed, or save a still from the playhead. The video export is a separate MP4 and the still is a JPEG. Export stays on the device; Raya does not download video links.
