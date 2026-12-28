# Gamerstay Assistant · Release candidate review

Scope: 0.30.0-RC7, public author **Gamerstay**, internal name **gamerstay-companion**. This is a maintainer review. [RuneLite's review](https://github.com/runelite/runelite/wiki/Plugin-Hub-Review) and [feature policy](https://github.com/runelite/runelite/wiki/Rejected-or-Rolled-Back-Features) apply to the submitted commit. Recheck them before submitting.

## RC7 review notes

The [original size warning](https://github.com/runelite/plugin-hub/pull/23272#issuecomment-8128977405) predates RC7. The [same local estimate](CONTRIBUTING.md#review-size) gives 294,987 tokens for [RC6](https://github.com/GamerstayOSRS/gamerstay-companion/tree/3a615e9dc010eec4f35facbb533315e3d7948ede) and 191,603 for [RC7](https://github.com/GamerstayOSRS/gamerstay-companion/tree/6777c204021e07c9167a27429a6a8195c72193d6). The [Plugin Hub build for RC7](https://github.com/runelite/plugin-hub/actions/runs/52200473886) passed. The build and local size estimate do not determine approval.

Gamerstay Assistant is the display name. The existing `gamerstay-companion` Hub ID, repository URL, data directory and `ironassistant` setting keys stay the same. There is no migration and no second plugin.

The review covered the [Jagex client guidelines](https://secure.runescape.com/m=news/third-party-client-guidelines?oldschool=1) and [RuneLite restrictions](https://github.com/runelite/runelite/wiki/Rejected-or-Rolled-Back-Features). The planner presents equipment, spell weaknesses and requirements. It does not detect boss mechanics, predict attacks, give live prayer instructions or suggest where to stand in a fight. Destinations mark travel locations. Farm auto-advance updates the itinerary and route, not player movement. The session overlay's menu changes the planner only.

RC7 removes the Quest tab, diary planner, quest-item scan and bank cleanup overlay. [Quest suggestions](ROADMAP-DATA.md) remain in Plan. Session bookmarks retain notes and timers. The automatic farm run, patch predictions and birdhouses remain; obsolete manual tree and herb controls are gone.

Game data such as crop state ranges, patch coordinates, gear paths and training milestones is packaged as [read-only JSON](src/main/resources/com/ironassistant). Java still handles scoring, requirements, snapshot reads, actions and UI. The source checker checks references and ranges. No remote data or executable scripts are loaded from these files.

The planner reuses the prerequisite graph without keeping account data there. Slayer builds an item-name index for one loadout comparison. Farming reads validated, precomputed patch states and uses per-patch coordinates rather than matching translated or formatted titles.

## Data access

| Path | Behavior |
| --- | --- |
| Account input | Skills, equipment, carried items, quest completion and a farming diary unlock, observed Slayer assignment and inventory changes are read through RuneLite. The live snapshot is held in memory. |
| Character storage | ProfileFiles uses RuneLite's plugin directory, a separate encoded profile folder and fixed filenames for bank and Group Storage counts, daily completions, task order and farming exclusions. Encoding separates paths; it is not encryption. Older preference import is user-selected, limited to two recognized filenames and validated lists up to 64 KiB. |
| RuneLite configuration | Plans, timers, history, journal, supply and profit data use Gamerstay settings under the existing ironassistant group. Profile data may sync through RuneLite. The optional recovery ledger uses a separate key on the same character. Avoid sharing config, scans, or logs. |
| Outbound | Refresh boss KC defaults to off. Enabling it looks up the character name via RuneLite Hiscores on account load/refresh. Price estimates use RuneLite's ItemManager. Wiki buttons open OSRS Wiki links in a browser. No separate Gamerstay server, account login, group broadcast or telemetry. |
| Integrations | Reads Slayer and Time Tracking data. Optional Shortest Path messages contain a target or clear request; a Not Enough Runes search passes an item name. No edits to those plugins' settings. |

## Behavior and packaging

Start with the [plugin entry point and event handlers](src/main/java/com/ironassistant/IronAssistantPlugin.java) and [settings and defaults](src/main/java/com/ironassistant/IronAssistantConfig.java). The [character file handler](src/main/java/com/ironassistant/ProfileFiles.java), [Slayer drop matching](src/main/java/com/ironassistant/slayer/SlayerDropWindow.java) and [overlays](src/main/java/com/ironassistant/overlay) cover storage, loot attribution and on-screen guidance respectively. See [development and support](README.md#development-and-support) for AI assistance during development.

- Guidance consists of panels, item highlights, status overlays, reminders, route markers and messages. The player travels, fights, uses items and banks manually. The review checked runtime source for input synthesis, menu invocation, process launches, reflection, arbitrary file access and writes to other plugins' configuration. Test fixtures and local packaging scripts are separate from runtime.
- Profit reuses calculated item rows when only time or status changes. Paused ledgers do not rebuild on idle ticks. A missing inventory is a break in observation, never a zero-value inventory. Failed saves warn and retry; changes still unsaved at logout may be lost.
- Account reads have generation guards. A failed first snapshot retries at ten-tick intervals; ordinary XP ticks do not rebuild goals. A character switch clears the prior filter and daily state before showing the new plan.
- Java 11 runtime target. Gradle supplies compile-time RuneLite and Lombok dependencies. Test tools and Windows launcher files do not go in the runtime JAR. See [source attributions](THIRD-PARTY.md), [icon provenance](BRANDING.md) and [verification procedure](CONTRIBUTING.md). The readiness checker checks the bundled notices and compares packaged resources with source. No new external runtime dependency in RC7.

## Repeatable checks and boundaries

RC6 counts goal supplies in one pass per snapshot when needed. [Item matchers](src/main/java/com/ironassistant/ItemHighlights.java) are prepared on selection. Tests visit 1,000 item IDs with both overlays idle, check that no item definitions are requested, and exercise duplicate names, key-ring access, loadout changes and clearing highlights. The packaged tests also check the Construction level and separate regular dragon bones from other bone types.

RC5 pairs RuneLite’s ServerNpcLoot and NpcLootReceived reports for recognized assignment NPCs near Slayer credit. Server reports take priority over the estimate from NPC deaths. A test replays an item spawn and NPC despawn through RuneLite’s LootManager with and without a matching server report. It stores at most 256 item types each for the current and most recently completed assignment in the character’s existing slayerHuntV1 configuration. Older results retain only the existing summaries. No additional network requests or files are needed. Tests replay drops on either side of credit, switches between profiles and repeat assignments, plus sidebar navigation at both widths.

RC3 adds weapon goals to Gear. The path reads existing snapshots, uses base levels and exact weapon names, and opens a fixed OSRS Wiki article only when the player clicks the guide. No additional networking, saved data, game actions or client hooks. The sidebar reuses unchanged plans. The packaged checks exercise style changes, returning to a previous profile, item variants, wield and quest gates, highlights and scrolling. For a live check, open the bank then switch between all three styles. Check a known weapon and its next goal before and after changing equipment.

RC2 adds an offscreen sidebar replay across four simulated characters. Quest progress counts completed catalogue entries (including stages and miniquests), not quest points. Changing characters with Quest open now reloads that character's saved goals. An all-complete catalogue and an account with every remaining quest already selected have different empty states. No new saved keys or external services.

The planner regression loads bank data, daily completions and task order from a temporary profile directory. The first character has 17 willow seeds. The next has none, earns 58 Slayer and unlocks Moons of Peril. The third has Gauntlet access. Returning to the first restores its original suggestions. Separate Swing tests cover Today and switching from task details into Profit. The simulated profiles exist only in tests.

For a live check, one player can confirm Plan after login, observe an appropriate progression change, use Route before and after toggling gear, and check Profit through a pickup, world hop, logout and resume. Record both version numbers from Data → Storage. Check Trees + herbs banking when convenient. The automated runs cannot verify live server behavior, third-party route availability or an individual desktop's display scaling.

Before public submission, review the [Hub submission instructions](https://github.com/runelite/plugin-hub#submitting-a-plugin), publish the reviewed source, verify the public commit and hosted build, and submit only the repository and commit manifest. Local packaging is not approval.
