# Quest Items — v0.20.0-alpha1

Quest Items works without Quest Helper installed. Gamerstay Assistant reads its own bundled catalogue and the current account snapshot through public RuneLite APIs. It does not inspect another plugin's classes, settings or private fields, and adds no runtime dependency or network data fetch.

## What the player sees

- **Missing soon**: fixed item quantities for in-progress quests and the next five unfinished entries in the Ironman guide order.
- **Keep for quests**: owned items listed for unfinished or unobserved quests. This includes alternatives and recommendations, so a green mark means retain for review, not that every item is mandatory.
- **Checks**: alternatives, conditional supplies, variable quantities, charged items, stored keys, followers and teleport unlocks. These are not converted into mandatory unit counts.
- **Future quest needs**: fixed budgets beyond the near-term list. Consumables add together; reusable tools use the largest requirement. A tool reserve is kept separately from consumed units.
- **No known use**: the existing curated cleanup rules, matched by exact item ID and completed quest, with a future-use check. Names alone never create red markers.
- **Review cleanup**: legacy name-only matches or completed-quest leftovers when future-use coverage is incomplete. Check the exact item with the Wise Old Man and consider other uses before removing anything.

Search matches item or quest names across every result, including rows beyond the current page. **Show more** reveals the next 25 rows. Refreshes preserve scrolling and expanded sections. Inventory/bank changes are coalesced into a scan at most once per five game ticks; account changes invalidate queued work.

Owned counts use inventory, equipment and the last bank scan. Group Storage is off by default and saved separately per RuneScape profile. Shared scans may be stale because teammates can use those supplies. Notes and worn variants use RuneLite's canonical item ID; placeholders and zero/negative stacks are ignored. Exact-ID requirements cannot be satisfied by a similarly named item.

## Scope and limits

This is a **whole-quest preparation budget**, not a remaining-step tracker: it does not subtract supplies already handed in. Quest Helper remains useful for walkthroughs. Two different requirements can accept overlapping item alternatives; their individual counts are not a global stock-allocation guarantee. No maximum-efficiency or complete-bank-cleanup claim is made. Diary, collection, combat, cosmetic and convenience uses are not comprehensively modelled.

The catalogue contains **207 distinct public RuneLite quest/stage entries**, including ten Recipe for Disaster stages and one merged Shield of Arrav entry. On RuneLite 1.13.0, these five quest entries have no upstream item catalogue in this snapshot: **The Frozen Door, Into the Tombs, Learning the Ropes, A Ruff Situation and Crab Quest**. Their unfinished/unknown states suppress red cleanup markers; review notes still appear. Unknown progress or a new unsupported quest is handled the same way. The RFD parent is covered by its ten stages. Balloon destination unlocks and Knight Waves are not public quest-state entries and are outside this catalogue.

## Provenance and reproducibility

Source: Quest Helper **4.17.1**, commit `75b623a6bc14237831fddc10b44765c0910a4eb0` (2026-09-16).

https://github.com/Zoinkwiz/quest-helper/tree/75b623a6bc14237831fddc10b44765c0910a4eb0

The offline exporter in `tools/quest-items/ExportQuestItems.java` initializes the upstream requirement objects in a mocked, fresh Ironman account. It exports the requirement structure, item IDs, quantities, consumed/reusable flags, recommendations and Ironman guide order. Fremennik Isles' public setup methods initialize its deferred item list. Heroes' Quest exports both gang branches; unique branch supplies remain checks. Cook's Assistant's three hide conditions are hand-in dialogue flags and remain whole-quest quantities. Requirements acquired during a quest may still be listed; these are preparation choices, not instructions to buy them.

The checked-in `export.json` and `quest-map.json` are the complete inputs for the deterministic conversion:

```sh
python3 tools/quest-items/build_catalog.py
```

The runtime resource is `src/main/resources/com/ironassistant/questitems/catalog.json`; the plugin loads it through `getResourceAsStream`, including inside a JAR. Routine plugin builds do not run the exporter or require a Quest Helper checkout. Exporter compilation uses the pinned Quest Helper source, RuneLite 1.13.0, Lombok 1.18.30, JetBrains annotations 23.0.0, Mockito 4.11.0 and the upstream compile dependencies. These are maintainer tools, not runtime plugin dependencies. On an upstream update, re-export, inspect account-dependent branches and nullable lists, regenerate, review the diff, and run the regression suite. Never treat an export initialization failure as an empty item list.

Quest Helper's BSD-2-Clause license is retained in `licenses/quest-helper-LICENSE` and its notices are included in the JAR's `META-INF` directory. The previous curated Wise Old Man and Ironman stockpile rules are retained as conservative guidance; they were not re-audited exhaustively in this release.
