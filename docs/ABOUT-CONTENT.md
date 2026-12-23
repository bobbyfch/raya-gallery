# Offline About documents

Settings → About opens release notes and the Raya application license (Apache 2.0) in native searchable Android document screens. No WebView or remote document is required. Canonical changelog, project Apache 2.0 license and project NOTICE are synchronized into generated APK assets on every Gradle build by `syncRayaAboutAssets`. The repository and APK retain the complete `film-stock/NOTICE.md`, including each source, adaptation, and SHA-256.

The native document reader deliberately supports the authoring conventions used by these files (headings, wrapped bullet items, paragraphs, attribution links, Film Lab table rows). Markdown syntax is not displayed. Relative documentation links are represented by their labels; optional absolute HTTPS source/license links (except raw or direct Markdown documents) can be opened separately, and source URLs remain selectable offline. Full legal texts keep punctuation and line breaks.

About is user-facing: the app-license screen contains only the Raya license. Third-party attribution and required license texts remain distributed as APK assets and are documented here, not shown as a separate in-app index. See the [Film Lab attribution and modifications](../app/src/main/assets/film-stock/NOTICE.md), [CC BY-SA 4.0](../app/src/main/assets/licenses/CC-BY-SA-4.0.txt), [CC0](../app/src/main/assets/licenses/CC0-1.0.txt), [font and icon licenses](../app/src/main/assets/licenses/) and [project Apache 2.0 license](../LICENSE). The repository README links here. UI glyphs use [Iconoir v7.12.1 (MIT)](https://github.com/iconoir-icons/iconoir/tree/v7.12.1), with [pinned source hashes, glyph mapping and Raya-specific adaptations](assets/iconoir/mapping.json). Brand and provider marks remain separate. The [original MIT text](../app/src/main/assets/licenses/iconoir-mit.txt) ships in the APK. Historical photography credits are repository-only in [FILTER-PHOTO-CREDITS.md](FILTER-PHOTO-CREDITS.md), with their two unused CC license texts under docs/licenses; they are not shown or bundled by the app.

The project copyright and scope are recorded in [NOTICE](../NOTICE). Direct dependency supplemental license texts and font attribution are distributed in the APK, with [pinned source records](RUNTIME-LICENSE-SOURCES.json). The resolved transitive graph and exact detected NOTICE materials are also bundled under assets/licenses/runtime and compared on CI for [maintainer review](DEPENDENCY-NOTICES.md); collecting evidence is not a full legal compliance certification.

CC legal text provenance, retrieved 22 December 2026:

| File | Source | SHA-256 |
| --- | --- | --- |
| CC-BY-SA-4.0.txt | [Creative Commons plain text](https://creativecommons.org/licenses/by-sa/4.0/legalcode.txt) | 28a9529c7d0bb4dc51f4bf5c116a3d16ef247a052f7591466768ddf563fd1cf5 |
| CC-BY-4.0.txt | [Creative Commons plain text](https://creativecommons.org/licenses/by/4.0/legalcode.txt) | 9ba9550ad48438d0836ddab3da480b3b69ffa0aac7b7878b5a0039e7ab429411 |
| CC0-1.0.txt | [Creative Commons plain text](https://creativecommons.org/publicdomain/zero/1.0/legalcode.txt) | a2010f343487d3f7618affe54f789f5487602331c0a8d03f49e9a7c547cf0499 |
| CC-BY-2.0.txt | [SPDX license-list-data](https://github.com/spdx/license-list-data/blob/main/text/CC-BY-2.0.txt), fallback because CC plain-text endpoint returned 404; [official legal code](https://creativecommons.org/licenses/by/2.0/legalcode) | f892996eb4b6f2e54241432ed67b743772224e191ba3a0ae595eb4feca3df4c5 |

[Creative Commons policy](https://creativecommons.org/policies/) dedicates its legal code and associated notices to the public domain under CC0. Required texts travel with the APK, not as an assertion of legal advice.

Verification: `python3 scripts/check-about-content.py` verifies source availability, all bundled license hashes, native route wiring, absence of third-party UI index, and absence of previous external document actions. `AboutDocumentTest` verifies the parser with wrapped release notes, parentheses in Wikimedia URLs, table source hashes, legal text and safe links. Device QA: airplane mode, scroll through all release sections, open and back from license details, rotate/recreate, TalkBack at high font scale, check optional source URLs and updater independently.
