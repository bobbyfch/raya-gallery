# Raya photo editor

Edit a photo in the gallery and tap **Save copy**. Raya leaves the source untouched. The preview stays local and uses a bounded decode; the exported copy uses a separate, larger decode and the same crop, orientation and filter settings.

## Why it looks like this

- [Snapseed](https://play.google.com/store/apps/details?id=com.niksoftware.snapseed): keep the photo central and edits reversible.
- [Google Photos](https://blog.google/products-and-platforms/products/photos/google-photos-updates/): group tools by task instead of showing every control at once.
- [VSCO presets](https://support.vsco.co/en/articles/12698476-using-and-managing-presets): real-photo preview tiles, a browsable collection, and one strength control per look.

The 261 looks are original Raya color grades, not copies of branded presets. Use a code like `LR01`, `PT01`, or `BW01` to identify a look; `00` is the unfiltered photo. The selected look has a Strength slider. Favorite and Recent shelves stay on this device. Color, grain, vignette and sharpening are separate controls.

Use **More → Copy tone**, then **Tools → Paste tone** to apply the current look and color adjustments to up to 24 photos. Raya saves separate copies. Crop, rotation, flips, and perspective are not pasted; large photos can be downsampled for memory safety. The copied tone stays in Raya for the current app session.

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
