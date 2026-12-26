# Production catalogue and calculation rules

Checked 2026-09-25. Each preview considers one recipe independently. It does not consume inventory or share reservations with other players.

## Potion recipes

Every listed action makes one three-dose potion. Use an existing unfinished potion first. Otherwise clean the matching grimy herb if needed, combine the clean herb with one vial of water, then add one secondary. XP below is for mixing the finished potion only. All potion recipes require Druidic Ritual and a members' world.

| Output | Herblore | XP per potion | Ingredients per potion |
| --- | ---: | ---: | --- |
| Attack potion | 3 | 25 | Guam potion (unf) + Eye of newt |
| Antipoison | 5 | 37.5 | Marrentill potion (unf) + Unicorn horn dust |
| Strength potion | 12 | 50 | Tarromin potion (unf) + Limpwurt root |
| Energy potion | 26 | 67.5 | Harralander potion (unf) + Chocolate dust |
| Prayer potion | 38 | 87.5 | Ranarr potion (unf) + Snape grass |
| Super attack | 45 | 100 | Irit potion (unf) + Eye of newt |
| Super energy | 52 | 117.5 | Avantoe potion (unf) + Mort myre fungus |
| Super strength | 55 | 125 | Kwuarm potion (unf) + Limpwurt root |
| Super restore | 63 | 142.5 | Snapdragon potion (unf) + Red spiders' eggs |
| Super defence | 66 | 150 | Cadantine potion (unf) + White berries |
| Antifire potion | 69 | 157.5 | Lantadyme potion (unf) + Dragon scale dust |
| Ranging potion | 72 | 162.5 | Dwarf weed potion (unf) + Wine of zamorak |
| Magic potion | 76 | 172.5 | Lantadyme potion (unf) + Potato cactus |
| Saradomin brew | 81 | 180 | Toadflax potion (unf) + Crushed nest |

## Glassblowing

Each action uses one molten glass and a reusable glassblowing pipe. Molten-glass production, Superglass Make and orb charging are outside this calculation.

| Output | Crafting | XP per item |
| --- | ---: | ---: |
| Beer glass | 1 | 17.5 |
| Empty candle lantern | 4 | 19 |
| Empty oil lamp | 12 | 25 |
| Vial | 33 | 35 |
| Empty fishbowl | 42 | 42.5 |
| Unpowered orb | 46 | 52.5 |
| Lantern lens | 49 | 55 |
| Empty light orb | 87 | 70 |

## Calculation details

- Available stock combines observed inventory, equipment and bank. Group Storage is included only when selected.
- Positive quantities only; placeholder removal is handled by the existing snapshot capture. Names match exactly after normalisation.
- Other supply budgets are deducted from their exact ingredient variant. Over-budgeting a clean herb cannot consume its grimy alternative. A reusable tool is not deducted per crafted item.
- Unfinished potions are allocated before raw herbs. Remaining batches require both herb and water, then the secondary limits the complete batch count.
- Missing output potion doses are divided by three and rounded up. Ordinary batch entry always means new items to produce, not the desired total including finished items already owned.
- Target-level batches use current XP and RuneLite's level thresholds, rounding up to whole actions. Projections stop at level 99. They assume every planned action is completed with its requirements met.
- XP excludes cleaning, outfits, boosts, bonus doses, special-mode multipliers and processing unprepared secondaries. Potions requiring extra mechanics or quests are deliberately outside this first catalogue.
- Stored recipe bookmarks reopen against current stock. The generated reminder is a snapshot and may be outdated; Open recipe recalculates it.

## Data references

Levels and XP are covered by a regression test against RuneLite 1.12.39's `HerbloreAction` and `CraftingAction`. Production code keeps its own small immutable catalogue and does not depend on another plugin's internal classes at runtime.

- [RuneLite skill-calculator source](https://github.com/runelite/runelite/tree/master/runelite-client/src/main/java/net/runelite/client/plugins/skillcalculator/skills)
- [OSRS Wiki: Herblore](https://oldschool.runescape.wiki/w/Herblore)
- [OSRS Wiki: Herblore experience table](https://oldschool.runescape.wiki/w/Herblore/Experience_table)
- [OSRS Wiki: Potion calculator](https://oldschool.runescape.wiki/w/Calculator:Herblore/Potions)
- [OSRS Wiki: Molten glass](https://oldschool.runescape.wiki/w/Molten_glass)

Recipe facts were cross-checked with RuneLite's supplied sources and indexed Wiki recipe tables. No live Wiki data is downloaded by the plugin. Each recipe has an explicit Wiki button for the player.
