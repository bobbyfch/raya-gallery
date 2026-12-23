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
