package com.ironassistant.profit;

import java.util.*;
import java.util.regex.*;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.ItemComposition;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemVariationMapping;

/** Resolves observed client items only. Prices are cached until explicitly refreshed. */
@Singleton
public final class ProfitPrices
{
    public static final class Resolved
    {
        public final ProfitState.Quote quote;
        public final int units;
        Resolved(ProfitState.Quote quote, int units) { this.quote = quote; this.units = units; }
    }
    private static final Pattern DOSES = Pattern.compile("^(.*)\\(([1-6])\\)$");
    private final ItemManager items;
    private final Map<Integer,Resolved> resolved = new HashMap<>();
    @Inject public ProfitPrices(ItemManager items) { this.items = items; }
    public void clear() { resolved.clear(); }
    public Resolved resolve(int rawId)
    {
        if (resolved.containsKey(rawId)) return resolved.get(rawId);
        ItemComposition raw = items.getItemComposition(rawId);
        if (raw == null || raw.getPlaceholderTemplateId() != -1) return null;
        int id = items.canonicalize(rawId);
        ItemComposition item = items.getItemComposition(id);
        if (item == null) return null;
        int units = 1, divisor = 1;
        String name = item.getName();
        if (name == null || name.equals("null")) return null;
        Matcher dose = DOSES.matcher(name);
        boolean drink = action(item, "Drink");
        if (drink && dose.matches())
        {
            String family = dose.group(1); units = Integer.parseInt(dose.group(2)); divisor = units;
            for (int siblingId : ItemVariationMapping.getVariations(ItemVariationMapping.map(id)))
            {
                ItemComposition sibling = items.getItemComposition(siblingId);
                if (sibling == null || sibling.getNote() != -1 || sibling.getName() == null || !action(sibling,"Drink")) continue;
                Matcher other = DOSES.matcher(sibling.getName());
                if (other.matches() && other.group(1).equals(family) && Integer.parseInt(other.group(2)) > divisor)
                { id = siblingId; item = sibling; divisor = Integer.parseInt(other.group(2)); }
            }
            name = family.trim();
        }
        else if (action(item,"Wear") || action(item,"Wield"))
        {
            // Charge/degradation variants stay one piece of gear, not a sale and repurchase.
            int base = ItemVariationMapping.map(id);
            ItemComposition baseItem = items.getItemComposition(base);
            if (baseItem != null && baseItem.getName() != null) { id = base; item = baseItem; name = item.getName(); }
        }
        ProfitState.Quote q = quote(id, item, name);
        q.divisor = divisor;
        q.unit = drink && dose.matches() ? "dose" : "item";
        Resolved value = new Resolved(q, units); resolved.put(rawId,value); return value;
    }

    /** Count a dropped potion as one bottle, not a change in carried doses. */
    public ProfitState.Quote dropQuote(int rawId)
    {
        int id = items.canonicalize(rawId);
        ItemComposition item = items.getItemComposition(id);
        if (item == null || item.getPlaceholderTemplateId() != -1 || item.getName() == null
            || "null".equals(item.getName())) return null;
        return quote(id, item, item.getName());
    }

    private ProfitState.Quote quote(int id, ItemComposition item, String name)
    {
        ProfitState.Quote q = new ProfitState.Quote(); q.id = id; q.name = name;
        if (id == ItemID.COINS || id == ItemID.PLATINUM)
        {
            long value = id == ItemID.COINS ? 1 : 1000;
            q.ge = value; q.highAlch = value; q.shop = value; q.cashValueKnown = true;
        }
        else
        {
            q.ge = Math.max(0, items.getItemPriceWithSource(id, false));
            q.cashValueKnown = item.isTradeable();
            q.highAlch = q.cashValueKnown ? Math.max(0, item.getHaPrice()) : 0;
            // General-store starting buyback estimate; stock and shop exceptions vary.
            q.shop = q.cashValueKnown ? Math.max(0, (long)item.getPrice() * 2 / 5) : 0;
        }
        return q;
    }
    private static boolean action(ItemComposition item, String name)
    {
        String[] actions = item.getInventoryActions();
        if (actions != null) for (String action : actions) if (name.equals(action)) return true;
        return false;
    }
}
