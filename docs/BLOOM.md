# Raya Bunga

Baseline: 248429e, [Android CI](https://github.com/bobbyfch/raya-gallery/actions/runs/50655481864), [signed Nightly](https://github.com/bobbyfch/raya-gallery/actions/runs/50655932346). Baseline APK: **7,321,662 bytes**, Android 11+, application ID com.limaraya.raya. This is a UI revision, not a new storage model, renderer, or release channel.

## Direction

| Direction | Upside | Tradeoff |
| --- | --- | --- |
| Organic Editorial | A clear title, distinct groups, photos are the largest elements | A tall masthead wastes space on small phones |
| Chromatic Minimalism | Memorable identity and active state | Strong colors bias photo evaluation and weaken hierarchy |
| Native Precision | Better touch density, accessible states and rail | Default controls alone look generic |

**Decision:** Editorial hierarchy, native density and interaction, chromatic accents only. The five-petal launcher does not become a layout motif. Different geometry for individual controls, panels and sheets. A card must carry meaning, e.g. identify the actual album being previewed. Neither chrome layer samples or blurs photos. Press, scroll and route motion respect Full, Reduced and Off.

Historical median samples from the original Raya Bunga reference board (not current UI tokens): petal **#2284FB**, backing **#FAFAFE**, orchid **#8F5CF5**, coral **#FE7587**, teal **#1EBFAD**, gold **#FEBC2F**, pink **#F95F97**, indigo **#857CF8**, slate **#627189**. These are reference colors, not literal text colors. Contrast correction remains; theme colors are exactly six Kala colors — Nila, Saga, Bulan, Pusaran, Tetes, Kencana (no Material You, no custom picker). Media workspaces stay neutral. The adaptive launcher, monochrome layer and icon variants remain Android-owned.

**Typography:** Cal Sans headings use two static Latin faces derived from the pinned variable font under OFL: display 700/GEOM 100/opsz 32; heading 600/GEOM 50/opsz 20. Dense controls use Android system type for readability and native script fallback; Font choices are Raya and System; DM Sans migrates to Raya. Fraunces italic is a small editorial accent, not body. See the font derivation script in `scripts/` for reproducible source hashing. Source: [Cal Sans v2.020](https://github.com/calcom/sans/tree/5f316830c1292e726ed2d619621091bd174ea406), [OFL license](licenses/OFL-CalSans.txt).

## Benchmarks

- [Apple Photos Collections](https://support.apple.com/en-asia/guide/iphone/iph4f36c4148/27/ios/27) and [Google Photos](https://support.google.com/photos/answer/18993146?hl=en-en): pinned and regular content should be distinct without a duplicate destination. Raya keeps its workspace under Kamu.
- [Photomator](https://www.pixelmator.com/photomator/) and [Lightroom mobile](https://helpx.adobe.com/lightroom/mobile/get-started/workspace-overview.html): give the photo the larger stage and surface the next tool; do not borrow their account workflow.
- [VSCO](https://support.vsco.co/en/articles/12698476-using-and-managing-presets) and [NOMO CAM](https://apps.apple.com/us/app/nomo-cam-point-and-shoot/id1362548649): choose a look first, tune it second. Analog camera apps inform discovery, not a fake camera shell or altered LUT output.
- [ChatGPT](https://help.openai.com/en/articles/6825453-chatgpt-release-notes), [Gemini](https://blog.google/products-and-platforms/products/gemini/gemini-3-gemini-app/) and [Muse](https://muse.ai/): keep brand and entry points legible; no need to borrow promotional effects.
- [Android adaptive layouts](https://developer.android.com/develop/ui/compose/layouts/adaptive), [adaptive icons](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive), and [Compose accessibility](https://developer.android.com/codelabs/jetpack-compose-accessibility): predictable rail, native back, descriptions and usable touch targets.

## Actual coverage and guardrails

- **Home:** Momen title/filter and less chrome; date grouping, zoom, drag selection, thumbnail path and media return anchor retained.
- **Album, Kamu, Search, Alat:** dedicated pinned shelf, lighter workspace hierarchy, search entry and tool groups; existing collection references, pickers and folder review stay intact.
- **Viewer, Info and Video:** clearer media and subtitle controls, flat metadata hierarchy, strip motion follows user preferences. Platform HDR, Motion Photos and codec coverage remain unchanged.
- **Photo editor and Collage:** neutral stage, Crop at top level, compare off the image, bounded inspector on wide windows and a scrollable export sheet. Layout, Style and Photo modes in Collage preserve per-photo tools. Same renderer and export math; no preset, draft or RAW behavior changes.
- **Permissions, Privacy, Vault and Cleanup:** more readable gate/review status, adaptive Vault grid and clearer cleanup sections. Source file ownership, permissions, Void rules, confirmation, restore and uninstall signing are not changed by the redesign.
- **Settings and About:** simple index, editable names/order for tabs, six theme colors and launcher icons. Update preserves the installer and signer checks.

## Device gate

Use the same fixtures and record APK SHA, Android version, density and screen size. Check 320–390dp, phone landscape, wide tablet and foldable; 1× and large system font; TalkBack; light/dark/OLED and the six theme colors; system reduce-motion. Prioritize onboarding deny/limited/full, Momen fast scroll/drag-select, pinned collections, video/subtitles, editor round trip, Void unsupported media and cancel, Vault lock/restore, and Trash vs permanent. Only use synthetic files for destructive testing. Cold/warm startup, battery, 4K playback, HDR, realistic collection sizes, and 100k scrolling require device measurements; a successful build or synthetic emulator library is not that evidence.


## Palette and native adaptation
Nila (Biru Rumah #2948B8) is the default of the six Kala theme colors (Nila, Saga, Bulan, Pusaran, Tetes, Kencana); white #FFFFFF, off-white #F7F8FC and navy ink #131A3A are the light foundation. Dark uses the Kala navy ramp (#0B1026 background, #161D42 card, #1E2757 raised, #F2F4FF text, #A6AED6 muted); OLED remains truly black. Photo backgrounds stay hue-free. Old accent values migrate to the nearest theme color; prior preference keys remain stable. Contrast assertions cover all six theme colors, including Kencana amber and Tetes coral.

Motion is calm standard Material 3 with a critically damped spring for the viewer hero transition; system reduce-motion always wins and the Android animator-duration setting is observed while the app is running. Design direction: Material 3 standard + Raya color tokens + Apple principles (clarity, deference, depth only where needed), not Material Expressive, not an iOS clone. The photo is the hero. Navigation height incorporates system + app text scaling. Screen-by-screen screenshot, TalkBack, large-font, orientation and timing measurements require real-device/emulator validation; source-level checks are not a substitute.
