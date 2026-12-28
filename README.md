# ![Gamerstay helmet](icon.png) Gamerstay Assistant

**What can I do with the time and supplies I have?** Gamerstay Assistant suggests a goal, shows what your character already has, and keeps the next step in the RuneLite sidebar. It works for regular accounts, Ironmen and Group Ironmen.

**v0.30.0-RC7 · Release candidate · Not yet listed on the Plugin Hub**

[Release checks and data access](RELEASE-REVIEW.md) · [How recommendations work](RECOMMENDATIONS.md)

## Try a short session

1. **Open your bank** and, if relevant, Group Storage. Open **Plan → Today** to see recommendations for your account. Choose a task to see why it helps and which supplies are missing.
2. For a quick farm run, choose **Runs → Farm run → Lazy Farming → Minimum effort**. Review up to three stops. Use **Prepare run** at the bank, withdraw the missing items, then press **Depart**.
3. For a Slayer assignment, open **Plan → Slayer**. Check the target variant, compare usable gear and spells, and open the route. Open **Task loot** for the drops and prices from that assignment, including items you left on the ground. The optional overlay shows the remaining assignment, time estimate and net GP.

**Trees and herbs in one run:** Choose **Runs → Farm run → Trees + herbs**, optionally include fruit trees, and press **Prepare run**. The packing list covers the next trip. When it is time to bank, restock and press **Resume** to return to your next patch. [Banking and inventory guide](FARMING-RUNS.md#trees--herbs) · [Sample trip](previews/mixed-225px.png)

**Quest goals** are part of [Plan recommendations](ROADMAP-DATA.md). Check the next prerequisite and open its guide from the task. Completed goals retire when your character updates.

**Plan → More** opens Supplies, Profit tracker, Refresh account and Clear focus. Each task has a **•••** menu for its available shortcuts. Find both build numbers under **Data → Storage**.

![Gamerstay Assistant showing two characters’ recommendations, a weapon goal and Slayer loot](previews/sidebar-225px.png)

These examples use simulated characters and drops.

[Wide sidebar preview](previews/sidebar-340px.png) · [Feature guide](FEATURES.md)

## Explore the plugin

| Where | What you can do |
| --- | --- |
| Plan | Choose a goal, time a session, compare [Slayer loadouts](SLAYER.md) or track [profit](PROFIT-TRACKER.md) at GE, High Alch or shop prices. |
| Runs | Check your contract, prepare [farm runs](FARMING-RUNS.md), see protection costs and track birdhouses. |
| Gear | Pick Melee, Ranged or Magic for a weapon goal. See what to train, where to get it and which owned upgrades you can equip. |
| Data | Review the progress journal and import older preferences. |

Enable **Time Tracking** for patch observations and **Slayer** for assignment details. **Shortest Path** provides optional routing. **Quest Helper** is optional for walkthroughs. Gamerstay provides guidance; you make the moves, withdrawals and combat decisions.

## Run locally

Use JDK 11 and the included Gradle wrapper. From this folder run `./gradlew run` on macOS/Linux or `.\gradlew.bat run` in Windows PowerShell. For Jagex Accounts use [RuneLite's developer sign-in panel](JAGEX-ACCOUNT-LOGIN.md). The separate Windows test ZIP also includes a double-click launcher.

**Upgrading from RC1–RC6, v0.29, v0.28 or v0.27:** Saved Session steps from the retired Quest tab keep their notes and timers. Your settings, task order and farming exclusions use the same keys and files. No migration is necessary.

**Coming directly from v0.26:** Before rearranging tasks or changing locations, use **Data → Storage → Import preferences**. Choose the appropriate character folder under `%USERPROFILE%\.runelite\iron-assistant`. Import `task_order.json` and `farming_locations.json` separately if present. Character folders use lowercase and underscores for spaces. Open your bank and optional Group Storage once to rebuild counts. Existing choices and old files are kept.

## Data and limits

Bank and Group Storage counts are local, per-character snapshots of the last scan. They can go stale when another player uses supplies. Reopen storage to refresh them. Plans use RuneLite profile settings, which may sync through RuneLite. **Refresh boss KC** is optional and defaults to off. Enable it in Gamerstay settings to send your character name through RuneLite's Hiscores client when loading or refreshing your plan. Gamerstay has no separate server or teammate sync.

## Development and support

Gamerstay designs the features, tests them in game and maintains the plugin. OpenAI's ChatGPT and Codex generated substantial portions of the code and automated tests. The plugin does not use an AI service at runtime.

[Report a bug](https://github.com/GamerstayOSRS/gamerstay-companion/issues/new?template=bug.yml) with the versions from **Data → Storage** and the steps that triggered it. Please crop screenshots and leave out character names, login details and full logs.

[Development and verification](CONTRIBUTING.md) · [Compatibility](RUNELITE-COMPATIBILITY.md) · [Credits and notices](THIRD-PARTY.md) · [BSD 2-Clause license](LICENSE)
