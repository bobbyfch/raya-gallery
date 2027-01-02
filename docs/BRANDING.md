# Raya Bunga · 2027

Raya keeps its five-petal geometry and negative space. **Nila** is the default on its blue field (a step deeper at night) in both appearances; picker icons never use a white or near-white field; the retired white alias stays registered only so an enabled launcher entry never vanishes, and devices on it migrate to the blue default. The six Kala theme colors are Nila, Saga, Bulan, Pusaran, Tetes, and Kencana. The launcher owns the outer mask; the production vector has no baked rounded corners.

![Six Raya Bunga icon pairs](assets/raya-icon-catalog.svg)

The six choices, in picker order: **Nila** (default, Biru Rumah),
**Saga**, **Bulan**, **Pusaran**, **Tetes**, and **Kencana** — the five
member-shape colors plus Kala amber.

Exactly six launcher icons and six theme colors, flower in one color
family over the theme-color field; Kencana's amber field takes navy
petals in light appearance and blue petals at night. Choosing an
icon selects the matching theme color after a successful switch;
switching never changes System/Light/Dark/AMOLED, font or other display
preferences. No Material You, no custom color.

- **Settings → Appearance → App icon:** one horizontal carousel with the six choices, all on colored fields. A previously installed legacy alias stays active until the user intentionally chooses a new icon; it is never force-changed.
- **Migration:** all 41 component IDs remain registered (36 shipped earlier plus five further editions), including compatibility-only legacy aliases. 40 opt-in fixed-appearance aliases supplement these IDs (81 total). The Sarah alias stays registered but is no longer offered, because Nila already carries Sarah's Biru Rumah. Only Blue is enabled by default. Do not silently disable a previously selected launcher alias or change an existing accent on upgrade. The Blue alias displays its blue field in both appearances; the retired white MonoBlue alias is not offered and migrates to blue on launch.
- **Appearance:** the 20 appearance aliases (six current, thirteen legacy curated including Sarah, retired MonoBlue) have paired `drawable` and `drawable-night` foreground/background resources referenced from the same adaptive icon. Android resource selection supports night qualifiers (API 8+); all Raya-supported devices can resolve them, but actual home-screen redraw is controlled by the launcher. An OEM that ignores night qualification gets the default blue resources; an OEM cache may temporarily keep the last image until its normal refresh. Auto keeps the selected component ID. Fixed Light uses a separate alias with unqualified artwork (no night resource override). The switch requests launcher refresh, not a guarantee of timing. Raya never silently switches component IDs, kills the launcher or polls the device theme. Legacy dark and automatic aliases remain registered for upgrades; appearance reset does not silently switch the launcher alias. If Android themed icons are enabled on a supporting launcher, the shared monochrome layer takes precedence. In-app light/dark/OLED is separate from device icon appearance.
- **Android 11+:** adaptive 108 dp foreground and background, common 66 dp-safe monochrome silhouette and round default. Android applies the mask. API 33+ switches aliases atomically; older versions enable first and attempt recovery on failure.
- **Assets:** [artwork master](assets/raya-icon.svg), [catalog recipe](assets/raya-icon-catalog.json), [store icon](assets/raya-store-icon.png). Welcome uses the default artwork; About reflects the selected launcher icon and appearance. A launcher may cache icons or invalidate shortcuts; device behavior still needs verification.

Regenerate and check:
```sh
python3 scripts/generate-launcher-icons.py
python3 scripts/check-launcher-icons.py
```

The six-pair SVG above is generated from the launcher catalog. The README
uses a separate social image. The obsolete 13-choice WebP has been retired.

[Android resource qualifiers](https://developer.android.com/guide/topics/resources/providing-resources) · [Android adaptive icons](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive) · [Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3)

## Profile avatars

The five members are soft plush mascots from the Kala master:
Sarah's blue flower, Kirana's red sun, Aluna's navy moon, Naya's soft-blue
swirl and Keira's coral drop, each with embroidered eyes, pink cheeks and
the red flower shirt. Five 288x288 WebP files ship in drawable-nodpi,
about 32 KB total. Old
Orang/Pet/Tumbuhan/Instrumen choices migrate to the same member's mascot;
the neutral You avatar uses the five-petal mark, and personal photo
selection stays local.
