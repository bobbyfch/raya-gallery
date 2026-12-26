# Raya photo editor

Edit a photo in the gallery and tap **Save copy**. Raya leaves the source untouched. The preview stays local and uses a bounded decode; the exported copy uses a separate, larger decode and the same crop, orientation and filter settings.

## Two workflows, one editor

How you enter decides the workflow; the editing engine (Preset, Light, Color, Effects, Crop) is identical. From the viewer the editor is standalone and **Export** saves a new copy to Pictures/Raya. From a collage cell the same editor opens in collage mode: the top bar returns to the collage and **Done** applies the edit to that cell, with no per-photo Export and no copy in the album. The edited cell lives in the app's private cache until the collage itself is saved; the visible export is always the final collage.

## Auto Enhance

Tap the sparkle in the editor toolbar. Raya reads a small on-device preview and recommends only tone or white balance changes that can still be adjusted by hand. It protects the mood of low-light photos and does not neutralize the color of a chosen preset. Set the amount, compare with the original, then apply or cancel. Apply creates one undo step; export still creates a separate copy.

## Four editing shelves

- **Crop:** frame, rotate and flip. Maintain the full image on a neutral canvas instead of trimming it, or correct horizontal and vertical perspective. Story (9:16) and the other ratios keep their shape when rotating.
- **Effects → Film:** grain amount, size and roughness; light leak amount, color and side; glow and halation; date stamp; border. Zero grain overrides grain from a look. A stamp uses the shot date when it can be read or a date entered explicitly; no default to today's date.
- **Light:** Basic exposure controls and RGB point curves. Tap the graph to add a point, drag to adjust it, and remove/reset from the controls below the graph. **Color:** white balance and its neutral picker, HSL and split tone. **Effects → Detail:** sharpening, fade and vignette. Crop stays in the editor header.
- **Preset:** top shelves for this photo, Favorites and Recent. Browse shows a brand carousel with pins and previews from the current photo. Search by name, code, or brand. Suggestions inspect a small local color sample and never apply themselves. **Original (00)** removes the preset, not your manual edits.

**Saved recipes** stores your look and adjustments only on this device. Crop, file identity and per-photo date are not saved to a recipe. **Save copy** offers JPEG or WebP, quality and a device-bounded size, with optional original camera date and no copied GPS. The source is untouched. Details → Versions links the resulting photo back to its source.

Roll 35 contains 15 original recipes across Negative, Slide, Monochrome, Cinema and Experimental. Roll 35 uses original recipes, not imported LUTs or textures. The separate Film Lab ships six adapted tables under CC BY-SA 4.0; see the [source and attribution](../app/src/main/assets/film-stock/NOTICE.md). Its grouping takes cues from [Shot on 35](https://apps.apple.com/id/app/shot-on-35/id6828997498), not its proprietary settings or branding. The editing interaction takes cues from [Snapseed](https://support.google.com/snapseed/answer/6158233) and [Lightroom](https://helpx.adobe.com/lightroom/mobile/adjust-light-and-color/adjust-effects-in-lightroom-for-mobile.html).

Use **More → Copy tone**, then **Tools → Paste tone** to batch export independent copies. Crop and orientation are not pasted. Advanced preview uses a bounded, cancellable worker and the same color/effect math as export. Full-resolution export, platform decoder differences and physical-device frame timing still require measurement.

## Regression check

1. Open and edit a regular JPEG, rotated EXIF JPEG, PNG or WebP, and a large camera photo. Test one photo from Android's selected-photos access mode.
2. Try a missing or inaccessible URI and a malformed file. A message with **Retry** must replace the loading state; **Save copy** must stay disabled.
3. Try Auto on a night photo and a daylight portrait. Compare with the original, move strength back to zero, cancel, reapply and undo. Then change filter strength, crop/rotate, and save a copy. The original should remain unchanged.
4. Check 320dp and 390dp portrait, short phone landscape, and a wide tablet window. Scan at least one preset family at large font scale.

### Camera-inspired looks

**IP**: phone snapshot; **FC**: Fuji-inspired color; **KN**: Kodak-inspired negatives; **CC**: pocket CCD; **IF**: instant and direct flash. The code is an index, not a device model or a calibrated camera profile. Each preset shows a short visual cue before you apply it.


### Framing and local video

Story (9:16) and other fixed aspect ratios keep their shape when you rotate. The crop tries to keep the same subject in view when you switch ratios.

From a video in Viewer, choose **Edit**. Trim the range, mute the copy if needed, or save a still from the playhead. The video export is a separate MP4 and the still is a JPEG. Export stays on the device; Raya does not download video links.

### RAW

Raya lists RAW files exposed by Android MediaStore, including DNG, CR2/CR3, NEF/NRW,
ARW, ORF, RW2, RAF, PEF, and SRW. Device/provider support varies. The gallery can
show an Android-rendered bitmap or an embedded JPEG preview; a file without either
shows its format and can be opened with another app. The thumbnail is **not** used
to export edits. The editor requires a platform-decodable source and currently
renders it as sRGB to a new image. Raya does not edit the sensor data or overwrite
the RAW original. A visible thumbnail does not guarantee the file is editable.

## Camera Lab 100

[Cek katalog](CAMERA-LAB-CATALOG.md): Film 36, Digital Retro 42, Flagship 14, Studio 8.
Kode preset tetap; merek dan kategori hanya untuk navigasi. Resep mengisi kontrol
editor, termasuk tone, white balance, HSL, kurva, grain, glow, dan halation.
Crop dan dekorasi tidak ikut berubah. Setelan manual tidak di-reset saat
intensitas digeser. ID preset lama tetap dibaca untuk favorit, draft dan resep
tersimpan. Pilihan kolase lama belum dimigrasikan ke resep editor ini.
Film Lab menawarkan enam tabel warna 3D tambahan: warna stok, bukan sekadar
slider global. Intensitas, grain, dan penyesuaian tetap bisa diubah.

Resep Raya bukan profil sensor atau LUT dari produsen. Uji lintas kamera
mengecek kondisi input yang berbeda; kalibrasi 1:1 perlu JPEG acuan dari setiap
mode kamera, atau scan film dengan stok, eksposur, proses, dan scanner yang diketahui.

### LUT .cube

Di editor foto: **Lainnya → Impor LUT** atau **Ekspor warna sebagai LUT**.
LUT impor masuk ke **LUT Saya**, tetap lokal, dan bisa dipakai ulang. Ekspor
merekam transformasi warna yang sedang aktif (preset, intensitas, exposure,
white balance, HSL, dan kurva) sebagai 3D LUT sRGB berukuran 33³. Grain,
glow/halation, vignette, cap tanggal, crop, dan tekstur tidak masuk file LUT.

Pakai file **3D .cube** berukuran 2–65 titik per sumbu. LUT 1D, gabungan 1D+3D,
gambar Hald, dan pencocokan log/HDR tidak diproses sebagai 3D LUT sRGB.
Thumbnail memakai tabel 17³ untuk menjaga strip tetap ringan. Preview dan
ekspor foto memakai tabel 33³ yang sama ketika sebuah preset dipilih.

Exported Film Lab tables include the RawTherapee source and CC BY-SA 4.0 attribution in portable .cube comments. Raya preserves its Film Lab provenance when reimporting these tables.

The preset browser shows a code and a film or camera reference when helpful. Film Lab attribution is distributed in the APK, documented in [Film Lab NOTICE](../app/src/main/assets/film-stock/NOTICE.md), and retained inside derived `.cube` files. Preset tiles use a bounded, per-photo memory cache (2 MiB), up to two rendering workers, and no disk cache. Photo recommendations are computed on demand when opening Suggested, not when opening the editor. Preview and full-resolution export behavior is otherwise unchanged.

[Studio presets](STUDIO-PRESETS.md) adds a direct Cities and Cinema filter in the existing browser. The new For This Photo scorer checks several intensities on a capped preview sample and can recommend the original.

Preset browsing uses one display layer: **All · Film · Cameras · Cities · Cinema · Studio · My LUTs**. Brands remain searchable, not a required layer. Groups do not alter stored preset IDs or source credits.
