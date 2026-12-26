# Banked XP

Open **Plan → More → Supplies → Banked XP**. The forecast answers: “What training order can these materials support, and what level would that reach?” It uses your current skill XP, inventory/equipment, last bank scan and optional Group Storage scan. The first release covers the existing 14-potion and 8-glassblowing catalogue in PRODUCTION-DATA.md. Other bank contents are not valued as XP.

## Training order

The default selects the currently usable recipe with the highest base XP per action. You can prefer a particular product instead. It uses complete ingredient sets, stops at a supported recipe unlock, reevaluates the priority, and continues with the remaining stock. It never spends XP from a locked recipe to unlock that same recipe. Follow the steps in order; a later batch may depend on earlier training.

The priority is deliberately explicit. Highest XP per action is not always the globally best allocation of competing inputs, and useful supplies can be worth more than extra XP. Choosing a preferred recipe affects it once usable; other recipes may be used first to reach its level. There is no time, gold-cost or XP/hour estimate.

Each physical input is allocated once across the forecast. Potions use existing unfinished potions first, then clean herbs, then grimy herbs, with water vials only for raw herbs. Every finished potion still needs its secondary. Glassblowing needs a reusable pipe; the pipe is not consumed or reserved per action. Finished outputs are not recycled into another recipe. Unprepared secondaries, purchasing ingredients and making molten glass are outside this first catalogue.

## Budgets and stock

**Keep supply budgets** is on by default. The forecast subtracts the exact ingredient quantities already budgeted across all your goals. A budget for a finished potion is not automatically turned into an ingredient reservation. **Include Group Storage scan** is off by default; enabling it adds last-seen shared supplies but makes no reservation against teammate use. All forecasts are local and read-only.

Bank and shared scans can be stale; their age is shown. Opening the relevant storage updates it. Noted items are included as owned training materials; unnote them manually before production. Missing scans are labelled, and only observed items contribute. Clear or adjust obsolete budgets in Supplies if they no longer represent your plans.

## Unused materials

These are alternative uses of primary materials remaining after the forecast. The panel shows level gates, missing tools, secondaries or water vials needed to use that remainder. Different alternatives can refer to the same materials; their potential is not added to the headline XP. Unlocked alternatives appear first.

## Review a batch

Choose a step and click **Review selected batch**. This opens the existing Make supplies screen with that recipe and quantity. It does not craft, equip, withdraw, reserve resources or silently add a queue entry. Ingredient highlighting and **Save to session** are available there. After you complete a batch, reopen/recalculate Banked XP for the remaining stock. A later step's recipe screen checks your current level, not the forecasted future level.

If your XP or relevant materials changed since the displayed forecast, Review refreshes it first. Character switches reject actions from the previous character. Display choices last while using this view on the same character; they reset across account changes and client restarts. No separate stored training plan is created.

## Calculation limits and implementation

- Base recipe XP only; herb-cleaning XP, boosts, outfits, special-mode multipliers and bonus output are excluded. Cleaning can make the forecast conservative.
- Druidic Ritual must be observed complete for Herblore. A missing/inconsistent skill snapshot asks for refresh instead of assuming unlocks. Temporary boosted levels are not used.
- Levels cap at 99; earned XP and material use stop at the 200m skill XP cap. The last action's XP is limited by the cap.
- Each recipe contributes at most 1,000,000 items per forecast. The view reports when the limit leaves eligible stock unused.
- The shared-stock allocator is pure: it copies stock before planning, never mutates snapshots or saved budgets, and uses long quantities/double XP. Its recipe facts reuse the independently tested production catalogue.
- Only the visible panel polls, every five seconds. Unchanged forecasts do not rebuild selectors; open dropdowns are left alone until the next refresh. Existing scroll preservation is reused.
- No new external service, runtime dependency, reflection or gameplay automation is introduced.

Verification: 208 passing tests include shared herbs/secondaries/vials/glass, partial and grimy inputs, budget protection, optional group stock, level-by-level recipe transitions, recipe preferences, missing tools/quests/XP, exact item names, stock immutability, quantity/XP caps, UI choice retention, stale handoffs and account changes. The full previous route/scroll test coverage remains included.
