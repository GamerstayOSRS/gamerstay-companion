# Unlock Roadmap data — v0.17

## Coverage and provenance
The bundled catalogue contains **208 quest and subquest entries** and **278 direct dependency edges**. It is a planning catalogue, not a walkthrough or a catalogue of every possible account unlock. Quest names and completion states use RuneLite's public `Quest` API through the existing account snapshot.

Requirement facts were reviewed from [Quest Helper](https://github.com/Zoinkwiz/quest-helper), commit `75b623a6bc14237831fddc10b44765c0910a4eb0`, on 2026-09-26. The relevant sources are `QuestHelperQuest`, each helper's `getGeneralRequirements`, declared skill/access requirements and combat summaries. Quest Helper's redistribution notice is included in `licenses/quest-helper-LICENSE`.

The final data is explicit Java in `roadmap/RoadmapCatalog.java`; the plugin never downloads data or loads Quest Helper classes for this feature. It works with Quest Helper disabled. This keeps the new feature independent of the [Plugin Hub restriction on reflection](https://github.com/runelite/runelite/wiki/Rejected-or-Rolled-Back-Features#forbidden-language-features). Older integrations elsewhere in Gamerstay Assistant still require their own submission review.

## How a plan is calculated
- Walk unfinished prerequisite branches in dependency order for each selected goal. Shared prerequisites appear once and retain all associated goals.
- Stop expanding a completed branch. Never assume an unobserved quest state means complete or ready.
- Merge required levels by skill. Show the smallest unmet requirement as the next milestone and the maximum as the full roadmap target. Subtract current XP once from the relevant RuneLite XP threshold.
- Use base skill levels. Boostable requirements are labelled; boosts and future quest reward XP are not deducted from training projections.
- Check quest points, combat level and supported spellbook requirements against observed account data.
- A requirement to start another quest is a stage gate, not an instruction to finish that entire quest. Partial-varbit requirements that cannot be verified remain manual checks.
- Preserve compound alternatives, item/access conditions, Ironman-specific item acquisition and other unsupported checks as review text. They do not create invented mandatory training or quest branches. A manual check can remain displayed after it has been satisfied in game.
- Guard against dependency loops and bound traversal. Unknown goal IDs stay visible for review rather than being removed from saved data.

The full **Recipe for Disaster** goal includes the opening, all eight rescues and final battle. RuneLite's subquest enums are mapped separately; the overall quest ID is not reused as each rescue's completion flag. The Sir Amik Varze branch requires starting Legends' Quest, while Monkey Madness II uses the King Awowogei rescue as a full dependency.

**Checked gates met** means the tracked prerequisite/skill checks passed. Players must still review combat, quest items, equipment, travel and manual access details in a quest guide.

## Refresh and persistence
The snapshot refreshes on login, manual Refresh and the existing quest-update schedule. Opening or explicitly refreshing the roadmap requests current quest states. While visible, dirty roadmap data is rebuilt at most once per 15-second panel interval; ordinary XP events only mark it dirty. Saved goal edits request an immediate rebuild. The calculation runs on the client thread and publishes detached data to Swing.

The global display preference `roadmapHideCompleted` defaults to true and hides only quests positively observed finished. Hidden saved goals are retained and count toward the limit; uncheck the filter to manage them.

The progress bar counts all completed catalogue entries, including miniquests and individual stages. It is independent of the search filter and selected goals. It does not measure quest points or certify quest cape eligibility. When every unfinished entry is already selected, the picker stays hidden until a slot is available and there is a matching entry to add.

Only the selected goal IDs are saved in `unlockRoadmapV1`, using explicit per-character profile keys. At most three goals are retained. Invalid/newer saved data and conflicting goal edits are kept for review. Queued callbacks and displayed controls are guarded against account changes.

Session entries use stable `quest:<RuneLite enum>` or `skill:<name>:<level>` keys. Re-saving a bookmark preserves personal notes, queue order, time budget and the current countdown. Finishing a Session step is manual; it does not mark a game quest complete. A bookmark may outlive its originating goal, and **Open roadmap** opens the account's current goal selection.

## Maintenance and verification
When updating game data, review the source method's logic rather than flattening every nested requirement. Check alternate branches, partial stages, inherited requirements, account conditions and RFD mappings explicitly. The runtime catalogue has no generated code execution or external-plugin method calls.

Tests resolve all 208 IDs against RuneLite 1.12.39, check every dependency exists and every catalogue root is loop-free, and exercise shared skills, unknown states, boosts, complete branches, Recipe for Disaster, partial stages, alternatives and account/Session lifecycle behavior. Live requirements can change after the audit date; the catalogue must be reviewed in future releases.
