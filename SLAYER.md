# Slayer assistant

Open **Plan → Slayer** after loading the account. Leave RuneLite's built-in Slayer plugin enabled. If the assignment looks stale, check an enchanted gem or Slayer helm and refresh your plan. Turn on **Overlay** for a movable progress, ETA, XP and net GP readout. **Gear & routes** opens the existing equipment, spell and travel controls.

**Route** marks the selected destination without selecting gear. **Highlight gear** independently switches the item highlights on or off. To clear both, use **Plan → More → Clear focus**.

**Gear & routes** puts the creature variant, location and route above the equipment list. Adjust the loadout or expand **Combat notes** for spell and supply details. Use **More** for saving the setup, planning supplies, the Wiki or your level goal when available. Your location and style stay selected through ordinary XP and inventory changes. Choosing a different assignment starts a new view.

**Brine rats:** Route takes you to the [Brine Rat Cavern](https://oldschool.runescape.wiki/w/Brine_Rat_Cavern) surface dig spot (2748, 3732, 0), checked against the [Olaf’s Quest dig step](https://github.com/Zoinkwiz/quest-helper/blob/master/src/main/java/com/questhelper/helpers/quests/olafsquest/OlafsQuest.java). Reach that step first. Bring a spade, go north from fairy ring DKS and dig south of the windswept tree. Inside go east, then north, and look west for the rats.

## How to read the page

- The remaining number comes from the live Slayer count. When starting or reconnecting, the panel waits for RuneLite’s saved assignment to agree. Once synced, a live decrease on the same assignment counts immediately, even if the saved count follows a tick later. Credits are observed reductions in the count, not an NPC kill log. A multi-kill or bonus credit can count more than once. Starting partway through a task does not invent earlier XP or loot.
- Active time starts with a credit, a Slayer XP gain or combat XP while targeting a recognized monster. A 30-second grace period covers gaps between kills. Counting stops during recognized transfers, inactivity, disconnect or manual pause. The live count still follows your task during a pause; resume to start measuring again.
- ETA and rates need three observed credits and 30 active seconds. The ETA line shows credit progress (for example, **2/3 credits**), then any remaining warm-up time, then the estimated time left. A missing inventory scan pauses item accounting only. ETA assumes the same pace continues; it excludes future breaks. Combat XP covers Attack, Strength, Defence, Ranged, Magic and Hitpoints. XP not related to combat can enter the estimate during the activity window.
- **Carried gains**, **Used** and **Net GP** are estimated changes in carried items during these windows, including up to 12 seconds after a detected finish. Items left on the ground are not counted. Dropping, alching, unrelated actions and internal charges can affect the result. The * marker means incomplete pricing. See PROFIT-TRACKER.md for transfer and container limits.
- This is a separate ledger. It takes the GE, High Alch or shop basis from Profit when an assignment is first observed, without starting or clearing your regular tracker. Manual adjustments and price overrides stay with Profit.
- The last 16 observed finishes, current run, focus, pause and overlay preference use per-character RuneLite configuration. Unconfirmed cancellations are discarded. If the task finishes offline, there may be no result. No external service is used for this history.

## Task loot

Open **Plan → Slayer → Task loot** for the current assignment. **Live → Task drops** shows its estimated total. There is no separate start button. Items appear in order of total value, with quantity, unit price and stack value. An asterisk on Live means the total is partial. Unpriced items still show their quantities. Prices use the assignment’s GE, High Alch or shop setting from Profit.

Task drops include reported items left on the ground. Picking them up, banking them or alching them does not change that list. **Carried gains** and **Net GP** on Live reflect what changed in your inventory and equipment, so their values can differ from Task drops.

Each character keeps the current list and the last observed completion. Use **Last loot** between tasks or **View last finish** during the next one. A new assignment starts a fresh list, even for the same monster. Cancelling discards the unfinished list.

Tracking starts when the plugin observes your assignment. It prefers server reports. If none arrives within three game ticks, it can use RuneLite’s NPC death report. The two reports are paired by monster, timing and drop details. When an estimate is used, the list says so. Simultaneous nearby kills or delayed reports can affect attribution. An item with a zero or unknown price still appears in the list. It matches RuneLite NPC drop reports to the assigned monster or a recognized variant within six game ticks of a Slayer count decrease or Slayer XP gain. Earlier kills, pauses, unrecognized variants, delayed reports and separate rewards such as chest loot can be missing. Each list holds up to 256 item types.

## What drives advice

Balanced weighs milestones and historical Slayer XP. Prayer 70 leaves the dropdown when you reach base level 70. Balanced takes over if Prayer 70 was selected. Until then, Prayer 70 uses the saved personal bank and current Prayer XP to estimate how many adult dragon bones to keep for the Ectofuntus (288 XP per bone). The displayed gap does not include carried bones or prepared materials. Fast tasks favors credits per hour. Slayer XP considers your own XP rates. Profit emphasizes loot and supply value.

The page can suggest an audited variant when the assignment is unrestricted; the button applies that target to the gear planner, not the game. The last recognized NPC in a fast run is a hint, not proof that it was used for the whole task. The icy blue dragon setup lists Tapoyauik for manual travel. An assigned area takes priority. Check access and the setup before leaving.

Skip/block prompts are advisory. They require at least two measured finishes here, two elsewhere, a pace more than 30% below other tasks, at least 30 points and more than half the assignment left. A block suggestion needs three finishes here. Normal tenth-task milestones, special streaks and non-XP focuses are protected. Check current cost, block slots and unlocks in game. Nothing spends points or performs game actions.

Reference pages: [Dragon bones](https://oldschool.runescape.wiki/w/Dragon_bones), [Blue dragon](https://oldschool.runescape.wiki/w/Blue_dragon), [Tapoyauik](https://oldschool.runescape.wiki/w/Tapoyauik), [Slayer reward point](https://oldschool.runescape.wiki/w/Slayer_reward_point).
