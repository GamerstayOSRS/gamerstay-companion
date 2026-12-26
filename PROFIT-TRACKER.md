# Profit tracker

Open **Plan → More → Profit tracker**, choose prices, then press **Start**. Starting stock is a baseline: bringing expensive gear does not count as profit. The following game ticks record changes to the combined inventory, equipment and rune-pouch contents.

**Net = gained item value + manual gains − used item value − manual expenses.** The overlay shows net, gained, used, GP/hour and session time. This is an estimate of value generated or consumed during the session, including unsold loot. It is not a full bank-wealth or GE flipping ledger. Pick up loot to count it; drops still on the ground are not owned inventory.

Use **More** inside Profit tracker to adjust GP, refresh prices or see which changes count.

## If the overlay disappears

1. Reopen **Plan → More → Profit tracker**. Turn on **Show overlay**. Press **Resume** for a saved session. Use **New session** only to reset totals; **Undo new session** restores the preceding ledger paused.
2. If items are temporarily unavailable, the tracker waits and then takes a new baseline. Item changes during the gap are unknown and do not count. A failed save is retried while connected. If the warning persists, changes since the last successful save may be lost on logout.
3. If the saved session cannot load, **Retry load** reads it again. **Start fresh** starts a separate session without deleting the original. Future logins prefer this recovery save. If that slot is also unreadable, the screen warns that the temporary session lasts only until logout.
4. If the panel still asks you to log in while playing, check that the account name appears on Plan. Try **Plan → More → Refresh account**. Record the exact status line and the two versions under **Data → Storage**.

## Prices

| Setting | Value used |
| --- | --- |
| Ironman prices off | RuneLite GE guide price, captured for each item |
| Ironman prices on → High Alch | Item's High Alch value; this is the initial default |
| Ironman prices on → Shop estimate | General-store starting buyback estimate: 40% of base item value, rounded down |
| Edit unit price | Your replacement price for that item and selected pricing mode |

Shop estimates are not guaranteed offers. Stock, shop type, special rules and actual buy/sell prices vary. Use **Edit unit price** for the shop price or supply cost you want to track. Blank restores the default; zero explicitly excludes the item's value. Overrides belong to the current session and pricing mode. Switching modes revalues the same item quantities; it does not reset them.

**Update prices** fetches the current RuneLite price values and revalues the session. It preserves custom prices. Ordinary background price changes do not create item gains/losses. Unavailable GE prices and untradeable cash values are marked unpriced until you supply a price. They are excluded from the totals, which remain incomplete while an unpriced net quantity exists. Coins and platinum tokens use face value in every mode.

Potion variants with a shared RuneLite family and a Drink action are counted as doses, using a full bottle's value divided by its dose count. Drinking a four-dose potion therefore consumes one dose instead of buying/selling two potion variants. Noted items share their unnoted identity. Equipped and carried gear share one pool, with mapped charge/degradation variants kept together. This does not measure the internal charge cost of that gear.

Quoted High Alch prices do not pre-subtract hypothetical future spell costs. Actually alching removes the item, adds coins, and subtracts the nature/fire runes observed being consumed, once. Infinite elemental runes have no consumed item. Shop purchases/sales similarly include observed coin and item changes.

## Transfers and gaps

Banking, deposit boxes, Group Storage, seed vaults, supported raid/clan storage, GE, price-checker and trade windows rebase the carried-item snapshot. The closing/settling tick is also excluded so delayed transfers do not become gains or expenses. Gains/consumption performed during those excluded ticks are not counted either. Finish banking and close transfer windows before doing the activity you want to measure.

Inventory and equipment are sampled together each tick. Equipping, unequipping and moving runes into/out of the rune pouch are neutral. Pouch rune consumption counts while the pouch is carried. Filling/emptying supported hidden bags pauses briefly to avoid inventing profit from the transfer, but their stored loot and internal changes cannot be fully tracked. Items gained and consumed entirely within one tick cancel at the snapshot level.

Use **Adjust GP** for labelled expenses or gains that were not observed: internal weapon charges, hidden-bag loot, fees taken straight from the bank, or corrections. Adjustments can be removed individually. Avoid adding an adjustment for coins/items the tracker already observed. Transfers through unsupported storage or unusual interfaces may require pausing first or a correction. Lost/dropped carried items count as expenses; recovering/picking them up counts as gains unless a transfer guard applies.

## Sessions and controls

- **Start / Pause / Resume** controls recording. Resuming establishes a fresh baseline and does not backfill activity while paused.
- **Show overlay** controls visibility independently of recording. Move/resize it with RuneLite's normal overlay controls.
- **New session** starts tracking immediately with a fresh baseline and keeps your overlay setting. **Undo new session** restores the one previous ledger, paused; it is not a multi-session history browser.
- The clock counts connected recording time, including banking. GP/hour uses that time. World hops and brief disconnects rebase and resume; logout/restart saves the ledger and leaves it paused.
- Data saves per RuneScape profile in the existing `ironassistant` configuration group, periodically and at control/lifecycle boundaries. It follows RuneLite's configuration-sync behavior if you use that service; this is not shared group accounting.
- Search filters the changed items and adjustments. Show more extends large lists. Updates preserve the item list's scroll position.

Source/API references: [RuneLite ItemManager](https://static.runelite.net/runelite-client/apidocs/net/runelite/client/game/ItemManager.html), [ItemComposition](https://static.runelite.net/runelite-api/apidocs/net/runelite/api/ItemComposition.html), and [OSRS Wiki general stores](https://oldschool.runescape.wiki/w/General_store). The tracker uses public local client observations and RuneLite's existing item-price service; it does not automate any gameplay action.
