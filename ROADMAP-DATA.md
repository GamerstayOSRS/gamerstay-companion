# Quest suggestions in Plan

The sidebar uses [17 quest unlock paths](RECOMMENDATIONS.md) and their 121 distinct quests and stages. Only the data needed for those paths is included. There is no separate roadmap, diary or bank cleanup page.

Requirement facts were reviewed from [Quest Helper](https://github.com/Zoinkwiz/quest-helper), commit `75b623a6bc14237831fddc10b44765c0910a4eb0`, on 2026-09-26. The relevant sources are `QuestHelperQuest`, each helper's `getGeneralRequirements`, declared skill/access requirements and combat summaries. Quest Helper's redistribution notice is included in `licenses/quest-helper-LICENSE`.

[The bundled catalogue](src/main/resources/com/ironassistant/roadmap/goals.json) contains RuneLite quest keys, prerequisite edges, base levels and reminders. It does not download data or load Quest Helper classes. Quest Helper remains optional for walkthroughs.

[AccountQuestGoals](src/main/java/com/ironassistant/roadmap/AccountQuestGoals.java) reads progress from the current character. Each path skips completed branches. An unknown state does not count as completed or startable. If a known next step has unmet skill levels, the smallest observed XP gap can become a training goal. The guide links to the next quest, which may be a prerequisite of the ultimate goal. Shared steps are deduplicated.

Check partial stages, alternatives, quest points, boosts, equipment, combat and other requirements in a guide. A recommendation does not certify readiness. Finishing a session step does not mark the quest complete. Session bookmarks from the former Quest tab keep their original title, notes and time budget, without a shortcut to the removed page.

When changing the catalogue, review alternative requirements and stage mappings against the source. Run the readiness checker to catch cycles or missing prerequisites and the packaged sidebar tests to check account switching.
