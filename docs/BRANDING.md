# Raya Bloom · 2027

Raya uses the five-petal Bloom geometry and negative space from the existing app. **Artistic Blue Gradient** is the default (A01), with the [Kala](https://kala.limaraya.com/) brand colors #2948B8, #111B42, #BAC7F4 and #8195E7. The source is the supplied December 22, 2026 icon brief and four reference grids; no generated mockup crops or shadows are baked into production assets.

| Group | Variants | Backing |
| --- | --- | --- |
| Chromatic background | 9, including the default | Coordinated gradient |
| White monochrome | 9 | Neutral white |
| Midnight multicolor | 9 | Kala navy |
| White multicolor | 9 | Neutral white |

**36 selectable variants total.** The Artistic Blue default is the first chromatic option, not a redundant extra alias. Colors outside the canonical Kala blue are decorative, reference-derived icon palettes, not semantic UI color tokens.

![The 36 Raya Bloom icon variants](assets/raya-icon-catalog.svg)

- **Settings → Appearance → App icon.** Four preview carousels, accessible selected state, reset to Artistic Blue. Choices change only the launcher icon; the color scheme, theme, wallpaper colors and font preferences are unchanged.
- **Android 11+.** Every variant has separate 108 dp foreground/background layers and the same 66 dp-safe, five-petal monochrome layer. Android applies launcher masks including circles. There is an explicit default round resource; pre-Android 8 legacy launcher files are unnecessary for Raya's minimum Android 11.
- **Stable IDs.** All 18 previously shipped alias suffixes remain (Blue, Spectrum, Coral, Aurora, Gold, Nebula, Eclipse, Ink, Midnight, Color01–09). They now display their nearest corresponding reference edition. Blue defaults to the new canonical backing; Spectrum/Coral/Aurora/Gold/Nebula/Eclipse/Ink remain white monochrome choices; Midnight and Color09 remain dark; Color01–08 remain light multicolor. 18 new aliases complete the catalog. Only Blue is enabled by the manifest by default.
- **Switching.** PackageManager persists enabled state across process recreation and in-place updates. API 33+ changes all aliases atomically. API 30–32 enables the new entry before disabling others; a failed switch attempts restoration and reports an error. Selecting an icon again or Reset reconciles duplicate alias states. A launcher may cache/move an icon or invalidate pinned shortcuts on component change; there is no guarantee of immediate refresh, especially across OEM launchers.
- **In-app brand.** Welcome and About reuse the default artwork; splash and a dedicated monochrome notification-ready vector share the same petal geometry. No app theme change is implied by the selected launcher icon.
- **Production files.** [Artwork master](assets/raya-icon.svg), [catalog recipe](assets/raya-icon-catalog.json) and [store-sized square PNG](assets/raya-store-icon.png). Rounded tiles in the catalog are previews only.

Regenerate vectors, manifest aliases, enum catalog and previews with:

```sh
python3 scripts/generate-launcher-icons.py
python3 scripts/generate-launcher-icons.py --check
```

Reference: [Android adaptive icons](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive), [PackageManager atomic alias API](https://developer.android.com/reference/android/content/pm/PackageManager#setComponentEnabledSettings(java.util.List)). The generated catalog, alias parity, static paths and paint resources are verifiable without a device. Actual launcher refresh, pinned shortcut behavior, icon switching after update/recreation and TalkBack require an Android device.
