# Achievement Diary data — v0.21.0-alpha1

## Source and coverage
The bundled JSON covers 48 tiers across the 12 Achievement Diary areas. General requirements, combat checks, rewards and reward-claimed varbits were exported from Quest Helper source commit `75b623a6bc14237831fddc10b44765c0910a4eb0` (the same source snapshot used for the existing quest catalogue).

- Source: https://github.com/Zoinkwiz/quest-helper/tree/75b623a6bc14237831fddc10b44765c0910a4eb0/src/main/java/com/questhelper/helpers/achievementdiaries
- Reward flag definitions: https://github.com/Zoinkwiz/quest-helper/blob/75b623a6bc14237831fddc10b44765c0910a4eb0/src/main/java/com/questhelper/questinfo/QuestVarbits.java
- The canonical packaged JSON is `src/main/resources/com/ironassistant/diary/catalog.json`.
- Copyright and redistribution notices are retained in `licenses/diary-data-NOTICES.txt` and the JAR's `META-INF/diary-data-NOTICES.txt`.

The source snapshot was retrieved for the September 2026 development stage. This is bundled data; it does not automatically gain later game changes. Quest Helper is neither required nor inspected at runtime. No new runtime library or plugin dependency was added.

## Meaning of the results
- **Reward claimed** reads the tier's reward flag, not an item in the bank and not the task-completion flag. A tier with finished tasks but an unclaimed reward stays visible. Unknown or unreadable flags remain unknown.
- **Next tier** means the lowest tier with no observed claimed reward in that area. It does not promise that the next reward is immediately obtainable.
- **Skill gaps** use base levels. Boostable requirements are labelled; lower nonboostable requirements remain visible in the label. The same skill across unclaimed lower tiers contributes only its highest target once to XP.
- **Base XP** is the sum to those listed skill levels. It excludes future quest XP, boosts, alternatives, combat training and quest prerequisite chains. Sorting by this number is a planning comparison, not estimated completion time or a complete optimization.
- **Quest gaps** use RuneLite quest IDs and the account's observed finished/in-progress/not-started lists. An unknown mapping/state stays a check. Full completion satisfies a started-quest requirement.
- **Checks** retain source alternatives and conditions as text, including Raiments of the Eye options, fairy-ring access, combat encounters and partial quest progress. They are not treated as additional mandatory skill levels. Knight Waves Training Grounds remains a manual check.
- This first release uses **whole-tier requirements**. Requirements belonging to an already finished individual task can still appear until the reward is claimed. Check remaining tasks and items in game or in a guide before training or travelling.
- Rewards are source descriptions, not automatic activation claims. Some benefits require earlier tiers, equipped reward items or further conditions described in game.

## Refresh and Session behavior
Only the open diary page polls (at most once per five seconds); Refresh diaries requests a fresh read immediately. Skill/quest values use the current account snapshot, while reward flags are read live. Reads coalesce, unchanged results keep their controls, and profile/generation guards reject outdated results and saves.

Session bookmarks use the existing version-1 `roadmapKey` field with a `diary:` prefix. No data reset or migration is needed. Finishing a Session step never marks the game diary complete. Re-saving a bookmark preserves its note, time budget, order and countdown.

## Rebuilding the data
`tools/diaries/ExportDiaries.java` is an offline developer exporter, built against the pinned Quest Helper source/classes and its dependencies. It initializes the helpers without running game logic and writes `tools/diaries/export.json`. The exporter uses reflection only offline to read source metadata; it is outside `src/` and never shipped in the runtime JAR.

To produce the runtime JSON, add the area's `region` and tier name from each entry name/ID, strip display HTML, and convert quest requirements with no RuneLite game ID to manual checks. The conversion is deterministic and recorded in `tools/diaries/build_catalog.py`. Preserve the source notices when regenerating. Run the catalogue, requirement, reader, Session, account-lifecycle and sidebar tests before packaging.
