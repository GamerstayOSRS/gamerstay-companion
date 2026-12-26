# Lazy Farming, supplies and protection

Open **Runs → Farm run**. Keep RuneLite **Time Tracking** enabled. Unseen patches are unknown, not assumed ready. A saved record can be out of date until you visit again.

## Trees + herbs

1. Open a bank, then choose **Runs → Farm run → Trees + herbs**. Check **Include fruit trees** if you want those too. **Locations** controls exclusions and empty patches. This circuit uses every eligible mapped patch in those categories without Lazy Farming's stop cap. A matching actionable Guild contract leads the route.
2. Press **Prepare run** to hold the route and seed choices while you withdraw supplies. **Packing list** and **Planting & protection** show quantities for this trip. **Stops in run** marks the next bank break. **Plan planting supplies** budgets the entire remaining route.
3. Carry your travel items before leaving. The planner counts occupied inventory slots and equipment, shares tools between stops, stacks identical seeds, and counts each unnoted sapling and ordinary compost bucket separately. Herb replanting needs compost; verify bottomless bucket charges. Optional tree protection reserves one stack per payment type when **Room for noted payments** is on. Withdraw these as notes or pack loose payments first. Uncheck it if you skip payments.
4. The planner leaves six spaces for harvesting ready herbs or fruit, or one for other planting trips. This is working room, not a prediction of yield. Note produce at a tool leprechaun as needed. **Start run** allows a partial checklist when there is space. **Depart** means all essentials are packed.
5. At a planned break, deposit harvests and empty containers at any bank. The last ordinary bank opened on this character this login is the suggested return point when available. You can use a closer bank instead. The list recalculates as you deposit or withdraw. Press **Resume** to head for the next patch. If using alternative supplies, **••• → Leave early** bypasses the missing-item check, but you still need room.
6. For an unexpected banking trip use **••• → Bank now**. It preserves the current stop, even if you have partly harvested it. The checklist assumes that stop still needs its planned items. Check the patch before using any extra supplies. **Stop run** ends the route. The current run lasts for this login only.

Banking never adds a patch completion or skip. The plugin provides guidance; you travel, deposit, withdraw, note and plant yourself. No bank position is saved to disk.

![Sample 10-stop route: packing, last stop before banking and next withdrawal](previews/mixed-225px.png)

[Wide sidebar sample](previews/mixed-340px.png)

## Pick a priority

Lazy Farming remembers the priority per character. Each run uses mapped, accessible locations you have included. An actionable, recognized Guild contract takes the first slot, even if the contract plot is unplanted. A growing contract is left alone. Other empty patches follow **Include unplanted patches**.

| Priority | Stop limit | Selection |
| --- | ---: | --- |
| Minimum effort (default) | 3 | Weigh nearby stops, available planting stock, work and tree health XP. |
| Maximum XP | 12 | Prefer unchecked trees with the highest known health XP. |
| Ironman supplies | 8 | Prefer herbs and allotments, plus a recognized actionable contract. |
| Contracts | 1 | Focus on the matching Guild patch. Use the separate contract card for turn-in. |
| Balanced | 6 | Spread priority across nearby crops, available stock, trees and cures. |

The first two priorities omit already-checked regular and fruit trees from normal selection. Use a dedicated tree circuit if you want to replace those. Travel and time are estimates, not a teleport simulation. Neighbouring stops allow 10 seconds for travel, others 45 seconds, plus 10–55 seconds for patch work. Potential XP counts [tree and fruit tree health checks](https://oldschool.runescape.wiki/w/Farming_training) for recognized crops. It excludes planting XP and variable yields. The estimate is not XP already earned.

## Packing

**Prepare run** keeps the reviewed route and plant choices while you move supplies. If the account, focus, contract, selected patch states or exclusions change, review the updated preview. End prep and prepare again to choose from fresh stock. **Plan planting supplies** saves just the selected seeds/saplings to the supply planner.

- **Packed** counts inventory and equipment. Noted planting items do not count. A bottomless bucket requires a charge check. Essential highlights follow the item highlighting setting and disappear once packed.
- **Bank** and **Group** refer to the last storage scans. Refresh both before relying on them. Shared stock is not reserved. The slot estimate covers additional essentials only. Allow space for harvests, payments and transport.
- **Packing list** shows optional items as well. **Planting & protection** breaks down payments. Protection is optional and does not prevent **Depart**. **Start run** lets you leave before the checklist is complete.
- A manual circuit with nothing actionable can still show a planning estimate. In that estimate **Owned** includes stored stock.

## Protection

The existing protection section now provides three levels of detail:

- Each tree type and the number planned.
- The payment for one tree and the total for that type.
- A combined list of ingredients to pack, with owned quantities and shortages.

| Planned trees | Per tree | Combined payment |
| --- | --- | --- |
| 3 maple trees | 1 full orange basket | 3 full orange baskets (15 oranges in baskets) |
| 2 banana trees + 1 willow | 4 full apple baskets per banana; 1 per willow | 9 full apple baskets (45 apples in baskets) |
| 1 magic tree + 2 dragonfruit trees | 25 coconuts per magic; 15 per dragonfruit | 55 coconuts |
| 2 new spirit trees | 5 monkey nuts + 1 monkey bar + 1 ground tooth | 10 monkey nuts + 2 monkey bars + 2 ground tooth |

Only full Apples(5), Oranges(5), Bananas(5), Strawberries(5) or Tomatoes(5) count toward their basket payments. Loose fruit or partial baskets are not silently converted. Payment totals follow the actual assigned saplings, rather than multiplying a single recommended crop over every stop. A missing planned sapling is identified in the breakdown; its proposed payment is still shown so the whole run can be prepared.

Locked, unchecked and unmapped locations do not add payments. Active routes count the current and later assignments. With no actionable stops, future-circuit totals are labelled accordingly. Curing does not consume a sapling or require another payment. Established healthy Spirit/Redwood trees are retained. Supported replacement trees include normal trees, fruit trees, hardwoods, Calquat, Celastrus and Crystal; Crystal has no payment because it is disease immune. An unknown crop is not assigned a guessed payment.

Amounts are for **new planting/replacement**, not proof that an existing tree is unpaid. Keep a fruit tree if you only want to harvest it, and skip its proposed replacement/payment. The plugin cannot confirm farmer payments. Auto-advance still follows the existing patch/compost observations, not payment detection.

The local catalogue keeps the previous payment amounts. Reference pages: [OSRS Wiki Farming](https://oldschool.runescape.wiki/w/Farming), [tree patches](https://oldschool.runescape.wiki/w/Tree_patch), [fruit tree patches](https://oldschool.runescape.wiki/w/Fruit_tree_patch), and the official [Sailing resources and skilling poll](https://secure.runescape.com/m=news/sailing---resources--skilling-activities-poll?oldschool=1) for the additional hardwood species. Availability of a catalogue payment does not add a new route or planting option.

## On-screen guide

Enable **Show run overlay**. The guide follows the current patch, showing travel, harvest, clear, rake, cure/prune, compost or planting as appropriate. A full inventory prompts you to note produce or bank during herb and allotment harvests. The next location and optional protection appear separately.

A nearby exact target needs an observed healthy crop and, for replanted herb, flower and allotment targets, a compost reading. Areas without audited patch coordinates use less precise guidance. An empty patch, unknown state or XP drop alone cannot confirm replanting. If the tracker cannot verify your action, or you only want to keep a tree, use **Skip stop**. Skips are counted separately. Turn off **Auto-advance farming route** in settings to use **Next stop** after confirmation. No game actions or payments are performed by the plugin.
