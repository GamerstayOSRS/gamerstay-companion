# Gamerstay Assistant feature guide

## Sidebar and Slayer

- Shared account header and five main tabs across Plan, Runs, Quest, Gear and Data. Compact task cards, clearer priority and progress, highlighted active sections and more space for detail pages. Includes sample sidebar captures in previews/.
- **Plan → Slayer** shows assignment progress, goal-aware advice, supported monster variants, gear and routes, active XP rates, remaining time, loot, supplies and net GP. The movable overlay is off by default.
- **[Task loot](SLAYER.md#task-loot)** lists reported drops for the current and last completed assignment by stack value. The Live total is independent of carried gains and the Profit session.
- Per-character focus, pause, overlay and recent finishes. The previous XP-drop-per-kill estimate has been retired. The assignment counter supplies observed progress, including multi-credit kills.
- Choosing icy blue dragons shows manual travel to Tapoyauik instead of a route to the regular Taverley room. An assigned area overrides the suggestion. See SLAYER.md for details and limits.

## Main features

### Profit tracker
Open **Plan → More → Profit tracker**, select prices and press **Start**.
- Toggleable, movable overlay with net profit/loss, gains, supplies used, GP/hour and session time.
- GE guide prices or Ironman High Alch/shop estimates; per-item custom prices and labelled GP adjustments.
- Combined inventory, equipment and rune-pouch accounting; potion doses, noted items and gear variants are normalized.
- Bank/storage/GE/trade transfers are ignored; starting gear does not count as income.
- Searchable item breakdown, pause/resume, per-account saves and undo for starting a new session.
- Shop values are estimates. Hidden bags, internal weapon charges and direct-bank fees may need adjustments. See **PROFIT-TRACKER.md** for the exact scope.

### Plan
- **Banked XP**: an ordered forecast for supported potion recipes and glassblowing, with level unlocks, recipe priority, protected budgets and missing ingredients. See BANKED-XP.md.
- **Session**: save up to eight goals with the selected method, a next-step note and an optional time budget
- custom goals for plans outside the current recommendations; reorder, finish and undo one finished step
- a compact session card remembers the current goal across client restarts, separately for each RuneScape profile
- **Start / Pause / Resume** control its countdown; **Finish** starts the next goal with its saved time budget, including after an untimed step
- a movable, resizable overlay shows the task, remaining time, reminder and next goal; **Shift + right-click** opens its controls
- reaching zero sends one optional notification and waits for **Finish** or **+5 min**; untimed steps wait for you
- logout and restart preserve remaining time paused; ordinary world hops pause briefly and resume automatically
- saved goals reopen against current account data; unavailable goals remain for review rather than being silently removed
- account plan refreshes after login, with level progress updated when skills level up
- **Supply plans**: editable trip budgets, combined shortages and spare quantities across goals
- common potion variants counted in doses; exact names for other items
- profile-specific persistence and optional last-seen Group Storage counts
- bank/group scan ages shown; unscanned storage is treated as unknown
- account-aware recommendations across skilling, PvM, questing, and maintenance
- recurring Farming Contract, birdhouse and farm-run reminders are consolidated into one compact **Check Runs** card that opens the Runs tab
- draggable task-card ordering that is saved per account
- task details, methods, item focus/highlighting, Wiki links, and verified routing where supported
- Slayer dashboard with measured active pace, advice and ETA
- canonical singular creature Wiki links and compact weakness guidance
- Suggested plus Melee / Ranged / Magic owned loadouts, filtered by known requirements and scored from RuneLite equipment stats with known task-effect weighting
- 41 representative target variants across 29 assignment groups, with elemental percentages and lowest melee/Ranged defence types
- current-spellbook, skill and rune checks; spell choice, rune costs and observed cast counts under **Combat notes**
- Standard elemental spells, selected Ancient area spells, Magic Dart, Iban Blast and supported powered weapons have separate rules
- unavailable spell setups cannot displace a complete alternative simply because an elemental staff is owned
- known gear level/quest requirements are checked before scoring (for example, Crystal bow is never suggested below 70 Ranged or without Roving Elves)
- required Slayer and access items taking priority
- Steel key ring can be highlighted by name or ID, with a reminder to verify the Dusty key is stored
- creature-area destinations and Shortest Path routing where audited

### Make supplies
Open **Plan → More → Supplies → Make supplies**.
- 22 supported recipes: 14 useful potions and all eight glassblowing products
- see how many complete batches your observed materials cover and which ingredients are missing
- unfinished potions are used first; remaining batches account for clean/grimy herbs, vials of water and secondaries
- existing ingredient budgets are deducted by default; reusable tools stay reusable
- supply shortages open the matching recipe and convert missing potion doses into whole three-dose batches
- **Plan to level** calculates the batch needed for a chosen skill level and projects the full batch's XP and level
- **Use available materials** fills the batch from the selected scans
- exact ingredient highlights and a recipe Wiki link
- save the recipe, quantity and options to Session; **Open recipe** recalculates against current stock
- repeated saves update the same recipe goal while preserving its existing time budget and running countdown
- Group Storage remains an optional last-seen input; all planning stays local

### Runs / Farming

- **Trees + herbs** with optional fruit trees, location filters, combined route, inventory-aware packing, a bank break between trips and manual **Bank now**. See [the run guide](FARMING-RUNS.md#trees--herbs).
- focused Farm run / Birdhouses / All patches views
- current stop and Guide/Skip controls first, with expandable packing, planting and locations
- growing-only circuits are labelled as planning ahead; no active route is offered until a mapped, accessible stop needs attention
- Smart Farming runs with nearest-first routing
- exact physical-patch confirmation where audited
- teleport/transport continuation to the patch
- plant/replant completion tracking and auto-advance
- seed/sapling planning using inventory, bank, and Group Storage
- Farming Contract status under Runs: Active, Ready to turn in, None, or Checking
- contract status comes from live game state, with account/profile resets
- **Plan planting supplies** imports seed/sapling quantities from the selected actionable route
- optional farmer-protection payments
- compact Run Prep and per-location controls
- Farming overlay and Shortest Path hand-off

### Quest
Open **Quest → Diaries**:
- all 48 diary tiers, with live reward-claimed status and a next-tier-per-area view
- compare listed base XP gaps; search areas, skills, requirements or reward text
- skill levels and XP, completed/started quest checks, plus explicit alternative and access checks
- unclaimed lower-tier requirements included; shared skill requirements count once at the highest level
- separate Requirements / Rewards views keep the sidebar compact
- **To session** creates a bookmark with the existing notes and optional countdown; **Open diary** returns to that exact tier
- saving again preserves your note, queue position and running timer
- updates while the diary view is open preserve selection and scrolling; profile changes clear old data

Open **Quest → Roadmap**:
- choose up to three long-term quest or miniquest goals from 208 bundled quest/stage entries
- **Hide completed quests** is on by default and remembered; uncheck it to view completed quests and manage completed saved goals
- prerequisite chains are ordered and shared quests counted once; completed branches disappear
- shared skill gaps show the next useful level, XP remaining and the full roadmap's highest requirement
- review separate **Next steps**, **All remaining quests** and **Training goals** views
- quest points, combat level, spellbook and partial quest stages remain visible as gates; uncertain access conditions stay marked for review
- **To session** and **Add training to session** create reusable bookmarks with the existing notes and optional countdown
- repeated saves keep your personal notes, queue position and clock; **Open roadmap** rechecks live progress
- goals are saved per character, including across restarts; the roadmap works without Quest Helper enabled
- bundled data is dated September 2026; see **ROADMAP-DATA.md** for sources and limits

**Quest → Quest Items** works without Quest Helper. Quest Helper remains optional for walkthroughs:
- **Missing soon** — important upcoming quest requirements you do not own enough of
- **Keep for quests** — owned items with a possible future quest use, including alternatives and recommendations
- **No known use** — exact-ID completed-quest leftovers, available only when future-use coverage is complete
- **Future quest needs** — longer-term requirements kept out of the main workflow
- **Worth stockpiling** — selected Ironman-route supplies worth gathering in batches
- **Checks** — conditional requirements, alternatives and coverage gaps
- search across all item/quest names, Show more for full results, and an optional per-account Group Storage choice
- independent green keep marks and conservative red cleanup marks in the bank

### Gear
The Gear tab is a curated Ironman upgrade advisor rather than a BIS/DPS calculator.
- **Weapon goal** stays above other upgrades for Melee, Ranged and Magic. The path uses your equipped items, inventory and last bank and Group Storage scans. Refresh storage after trading or moving gear.
- A weapon you already own can show a level, quest, repair or charging step. Drop requirements are separate from wield requirements. The last tracked weapon stays visible as **Path complete**.
- Goals are suggestions for the selected style, not a universal ranking. Unrecognised equipped weapons are not marked for replacement. Check ammunition and remaining charges in game. For a task-specific setup use **Plan → Slayer**.
- owned improvements already visible in your account storage
- next realistic upgrade milestones
- requirements/readiness and normal acquisition source
- direct Wiki lookup
- later goals collapsed by default
- conservative handling of unknown or situational equipment

### Data
Open **Data → Journal** to see what you accomplished.
- **This visit**: observed XP, base-level gains and completed quests or quest stages
- **Previous visit** and the four visits before it, saved per character
- **Since checkpoint**: progress from a reference point across multiple visits
- **New checkpoint** and one-step **Undo checkpoint**, both saved across restarts
- ordinary world hops stay in the same visit; logout or disabling the plugin ends it
- interrupted visits are marked as recovered, showing only the last saved observation
- standard quest-completion screens trigger a refresh on the next game tick; other quest-state changes are checked at most once per 50 ticks (roughly 30 seconds)
- changed quest states also update recommendations and Quest Items

**Data → Storage** shows what is saved and lets you import v0.26 task order and farming exclusions separately. The plugin no longer creates full account files or offers clipboard exports. Legacy files are left in place.

The bell in **Runs → All patches** reflects RuneLite Time Tracking's own setting. Gamerstay's **Birdhouse ready alert** uses RuneLite notifications and does not require another notification plugin.

## Supporting RuneLite plugins
For the fullest experience, enable/install:
- **Time Tracking** — Farming patch/timer state
- **Shortest Path** — actual route calculation
- **Quest Helper** — optional walkthroughs; neither Roadmap nor Quest Items needs it
- **Not Enough Runes (NER)** — optional item/recipe/use lookup integrations

Gamerstay Assistant does not try to replace those plugins. It uses their strengths and adds Ironman-specific account planning around them.

## Fair play and privacy
Gamerstay Assistant reads, analyzes, recommends, highlights, routes, tracks, and notifies. It does **not** click, move, attack, switch prayers, equip, withdraw, plant, harvest, type, drop, destroy, or otherwise perform gameplay input for the player.

There is no custom Gamerstay Assistant server. Account snapshots stay in memory. Bank and Group Storage scans, daily completions, task order and farming exclusions use separate character folders in RuneLite's plugin data directory. **Refresh boss KC** is off by default. If enabled, it uses your character name to query official Hiscores through RuneLite on login and plan refresh. The roadmap goals, Slayer target choices, hunt history, progress journal, profit ledger, session, saved production batches and supply plans use RuneLite's per-character profile settings and follow RuneLite's own configuration-sync behavior if you use that service. The plugin does not send plans to teammates.

## Recommendation limits
Slayer rankings are estimates, not a DPS simulation. Choose the representative target variant you intend to fight; bosses, superiors and unlisted variants can differ. Weakness percentages apply to matching elemental spells, not to a staff's name, Ancient ice spells, Iban Blast or powered spells. Rune counts use observed loose runes in inventory/equipment and the last bank scan; rune pouch contents, tome pages, Group Storage and charges are excluded. Autocast support, membership, unknown item requirements, special sets and unusual weapon effects still need checking. Missing audited ammunition or unsupported/unfunded spell setups cannot win over a complete alternative. See **COMBAT-DATA.md**.

Diary planning uses whole-tier requirements, not a per-task walkthrough. Already completed individual tasks are not subtracted until the tier reward is claimed. Missing-base-XP totals exclude quest prerequisite chains, alternative requirements, boosts and quest reward XP; they are a comparison, not a time estimate. Combat, items, partial unlocks and alternative methods still need review. Claimed status comes from the reward flag, so finished tasks with an unclaimed reward still appear. Requirements and rewards are a bundled, dated catalogue; see DIARY-DATA.md.

Roadmap skill goals use base levels and known direct prerequisites. Boosts are labelled but not subtracted; future quest reward XP is not forecast. Partial-stage and alternative requirements are not expanded into invented mandatory completion chains. Manual access checks remain for review even when already satisfied. Quest bookmarks do not automatically finish themselves or the game quest; open the roadmap to recheck before starting.

Session time budgets are your own planned time. Starting a timed step counts down that budget; 0 minutes means untimed. Reaching zero does not finish the step. Finishing the current step starts the next timer without marking an account goal complete or removing its supply budget. The queue remembers the chosen method; it does not automatically resume routing, equip gear, or infer completion of disappeared recommendations.

**Undo last finished step** restores a finished current step with its remaining time paused and cancels the next countdown. **Stop** keeps the queue; a later **Start** uses the full saved budget again. Editing a running budget keeps the time already used; switching an untimed task to timed starts a fresh budget. The current task stays first until you Finish or Stop; upcoming tasks can still be reordered. Timer checkpoints are saved every 15 seconds while running, so an abrupt process exit can restore up to 15 extra seconds. A normal logout saves the current remaining time.

Supply plans are budgets, not consumption predictions. They do not withdraw, lock, or reserve Group Storage for teammates. Counts reflect the last storage scans; open storage again after playing on another client. Edit or remove budgets as you use supplies. Farming imports cover planting quantities only, assuming replanting on regular harvest/tree runs; travel, compost and protection payments remain in Run Prep.

Production totals use observed stock and standard recipe XP. They do not include herb-cleaning XP, outfits, special-mode multipliers, chemistry bonuses, unprocessed secondaries, or future recipe unlocks within a batch. Base levels are required, and potion recipes check Druidic Ritual. These are members' recipes; storage ages and missing scans are shown. The full-batch XP projection assumes you obtain any missing materials and meet the requirements. Recipe previews are alternatives, so their XP totals should not be added together. See **PRODUCTION-DATA.md** for coverage and sources.

The journal starts at the first live account scan; it cannot reconstruct older visits. It saves pending progress at most once per minute, plus at visit start, normal logout and checkpoint edits. After a crash, a recovered visit may omit the last minute; the longer-running checkpoint can still compare against the next live scan. Only skills observed in both scans are compared, and a quest counts as completed only if it was previously observed unfinished. Quest stages may appear separately, matching RuneLite's quest list. It does not estimate playtime, XP/hour, bank-value gains or boss kill deltas. Saved data from a newer version, unreadable data, or conflicting changes from another client pause journal tracking without replacing that data.
