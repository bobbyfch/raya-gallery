# Runtime license evidence
Maintainers: the bundled asset notices and the Apache-2.0 project license are separate from dependency-specific obligations. The exact upstream supplemental text sources are in RUNTIME-LICENSE-SOURCES.json. These are not an exhaustive runtime bill of materials.

Generate the inventory against the resolved release runtime graph, not merely the direct dependency catalog:
```sh
./gradlew --no-configuration-cache -I scripts/runtime-license-inventory.init.gradle :app:rayaRuntimeLicenseInventory
python3 scripts/collect-runtime-license-notices.py app/build/reports/raya-license-review/resolved-input.json app/build/reports/raya-license-review/evidence
python3 scripts/test-runtime-license-notices.py
python3 scripts/check-asset-notices.py
python3 scripts/check-apk-license.py path/to/release.apk
```

The collector uses coordinate, file name and artifact SHA-256 as its key. Byte-identical duplicate observations are merged only when all POM and notice evidence also matches; contradictory evidence fails closed, and different bytes under identical coordinate/file names remain distinct. Input and deduplication counts are recorded. The collector scans original AAR/JAR files, including nested classes.jar and libs/*.jar, records exact SHA-256 for archives, POMs and notice entries, and saves deduplicated raw notice bytes. Parent POM inheritance, SPDX expressions, actual notices not embedded in archives, shaded/native components and source offers require independent review. A missing POM is not an automatic exemption. The input includes machine-local absolute paths and must not be published or bundled.

Before making a full compliance claim, inspect the exact graph, retrieve missing upstream copyright/NOTICE/license/source-offer material for each resolved version, and assess redistribution requirements. The DataStore 1.3.0 shaded protobuf exact version remains unresolved; the supplied upstream BSD text has identical bytes at multiple relevant upstream releases but does not prove that version. Record the complete reviewed inventory with local paths removed and any supplemental notice texts, and bundle the approved inventory/texts under app/src/main/assets/licenses/runtime/. Confirm that every bundled text survives packaging by checking its SHA-256 in the signed APK. Keep the app's own NOTICE separately (generated assets/about/notice.txt), and preserve all existing LUT attribution and OFL notices.

For an explicit reviewed graph lock, add JSON with artifacts array entries containing coordinate, artifact_name, artifact_sha256, pom_sha256 (null only with documented manual provenance), notice_hashes (array of [entry, sha256]), review="approved", license, and provenance. Re-run the collector with --review-lock path/to/reviewed-lock.json. This gate checks identity and review metadata, not the legal adequacy of the review. Never generate approvals automatically from notice presence or a POM license name. Revise the lock and reassess obligations when the exact graph changes.

The standalone Python tests exercise synthetic evidence collection and review gating; the Gradle resolver itself has not been executed in the isolated review environment. Run it on the existing Android CI runner before relying on the report.

## Exact graph snapshot (23 Dec 2026)

CI candidate 51366947595 on 68c639c produced the verified evidence artifact (ZIP SHA-256 10a565b3243b35ee6a3fe51da6e0fb71da5a12b04ec2dcbb0dad30a0aeaa9f39). 123 input observations, one identical duplicate, 122 distinct artifacts, all POMs resolved. 120 Apache-2.0, one BSD-3-Clause (DataStore's shaded protobuf), one MIT (Checker Qual); three Guava POMs had inherited license declarations, verified against exact Maven parent sources in RUNTIME-LICENSE-INHERITANCE.json. Kotlin runtime resolves 2.5.0, distinct from the build plugin version. No declared GPL/LGPL license or corresponding embedded notice detected.

83 detected notice entries from 73 artifacts map to three exact preserved texts in `assets/licenses/runtime/texts/`. The sanitized inventory, human-readable dependency index and original text bytes ship in the APK, without a separate in-app technical page. 49 artifacts lack embedded notices; their license metadata is recorded, but this does not certify exhaustive source copyright/notice coverage. Exact shaded protobuf source version remains unconfirmed. The CI compares the resolved graph and notice hashes with the bundled evidence using `verify-bundled-runtime-evidence.py`; drift requires review and refresh rather than silent approval.

Compared the exact graph against the RC2 baseline: Backdrop Android 2.0.2 and Shapes Android 1.2.1 were added, and JetBrains annotations moved from 23.0.0 to 26.1.0. All other artifact, POM, and notice evidence is byte-identical. Supplemental Apache-2.0 license and copyright texts from the exact upstream tags are pinned in RUNTIME-LICENSE-SOURCES.json and bundled in the APK. Root NOTICE/NOTICE.txt were not present at those three tags; this is source-evidence review, not blanket approval.

## Exact graph update (24 Dec 2026)

CI 51527515403 on 68e8e99 collected artifact 17744807021 (verified ZIP SHA-256 b9675b98ac3e78bc6ba14d9c33b4232f96de52574cc025d76d617c3fb5645249). The graph remains 122 distinct artifacts, 123 observations, 83 detected notice entries and 3 byte-identical notice texts; 49 artifacts have no embedded notice detected. Exactly eleven Media3 1.11.1 artifacts were replaced with 1.11.2. Each new POM declares Apache-2.0; the exact tag LICENSE is byte-identical to 1.11.1 (see updated source map); the tag contains no root NOTICE/NOTICE.txt. All other artifact/POM/embedded-notice evidence is identical. Kotlin 2.5.0 is now also the compiler plugin version (runtime was already 2.5.0). This is source and distribution evidence, not an exhaustive legal approval; the shaded protobuf source-version limitation remains.

## Opaque navigation candidate (24 Dec 2026)

Backdrop and its Shapes dependency were removed from the application. The bundled candidate graph subtracts those two exact artifact identities from the last verified inventory and restores the previously evidenced JetBrains annotations 23.0.0 identity from RC2 commit 4dd2ef9 (inventory blob 4dd8d0e76da5bd78787a5a80eb252f52d09d33d7) (its official tag LICENSE is byte-identical to the 26.1.0 tag). The candidate has 120 distinct artifacts and 47 without embedded notices; the unchanged CI exact-graph comparator must independently confirm the resolution before release. Historical evidence above is retained.
