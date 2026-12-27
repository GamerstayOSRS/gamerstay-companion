# Third-party material

Gamerstay Assistant's own code uses the root LICENSE. Existing adapted code retains its source notices.

- **Quest Helper 4.17.1** — bundled roadmap and quest-item facts, order and requirement descriptions; commit `75b623a6bc14237831fddc10b44765c0910a4eb0`. BSD-2-Clause. License: `licenses/quest-helper-LICENSE`; retained quest-item source notices: `src/main/resources/META-INF/quest-helper-NOTICES.txt`. Source: https://github.com/Zoinkwiz/quest-helper
- **RuneLite 1.13.0 Time Tracking** — owned farming prediction/summary model and adapted panel. BSD-2-Clause source headers are retained, with binary redistribution notices in `src/main/resources/META-INF/runelite-NOTICES.txt`. See RUNELITE-COMPATIBILITY.md for the exact source JAR and checksum. Source: https://github.com/runelite/runelite
- **Easy Farming** — existing adapted farming UI; license in `licenses/easy-farming-LICENSE` and source notices in the adapted files. Binary copy: `src/main/resources/META-INF/easy-farming-NOTICES.txt`.
- **Gradle 8.10 wrapper** — unmodified launcher scripts and wrapper JAR from the Gradle `v8.10.0` tag, Apache-2.0. License: `licenses/gradle-LICENSE`. The project-specific wrapper properties pin the distribution and checksum. Source: https://github.com/gradle/gradle/tree/v8.10.0

Dependency artifacts are resolved by Gradle and are not bundled in this source ZIP. The offline Quest Helper exporter uses test/build tooling only; the distributed plugin has no runtime Quest Helper dependency.

## Achievement Diary data
Requirement/reward descriptions and reward flag IDs are adapted from Quest Helper's Achievement Diary helpers at commit `75b623a6bc14237831fddc10b44765c0910a4eb0`. See DIARY-DATA.md and licenses/diary-data-NOTICES.txt. The same notice is included in the runtime JAR. Quest Helper remains optional.
