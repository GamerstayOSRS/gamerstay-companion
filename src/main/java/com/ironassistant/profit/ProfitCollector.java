package com.ironassistant.profit;

import java.util.*;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;

/** Inventory and equipment are sampled together after the tick, never as separate gains/losses. */
@Singleton
public final class ProfitCollector
{
    private static final Set<Integer> TRANSFER_INTERFACES = new HashSet<>(Arrays.asList(
        InterfaceID.BANKMAIN, InterfaceID.BANK_DEPOSITBOX, InterfaceID.BANK_DEPOSIT_IMP,
        InterfaceID.SEED_VAULT, InterfaceID.SEED_VAULT_DEPOSIT, InterfaceID.SHARED_BANK,
        InterfaceID.RAIDS_STORAGE_PRIVATE, InterfaceID.RAIDS_STORAGE_SHARED, InterfaceID.CLANS_STORAGE_MAIN,
        InterfaceID.GE_OFFERS, InterfaceID.GE_COLLECT, InterfaceID.GE_PRICECHECKER,
        InterfaceID.TRADEMAIN, InterfaceID.TRADECONFIRM, InterfaceID.WILDERNESS_LOOTINGBAG));
    private static final int[] RUNE_TYPES = {VarbitID.RUNE_POUCH_TYPE_1,VarbitID.RUNE_POUCH_TYPE_2,VarbitID.RUNE_POUCH_TYPE_3,
        VarbitID.RUNE_POUCH_TYPE_4,VarbitID.RUNE_POUCH_TYPE_5,VarbitID.RUNE_POUCH_TYPE_6};
    private static final int[] RUNE_AMOUNTS = {VarbitID.RUNE_POUCH_QUANTITY_1,VarbitID.RUNE_POUCH_QUANTITY_2,VarbitID.RUNE_POUCH_QUANTITY_3,
        VarbitID.RUNE_POUCH_QUANTITY_4,VarbitID.RUNE_POUCH_QUANTITY_5,VarbitID.RUNE_POUCH_QUANTITY_6};
    private final Client client;
    private final ProfitPrices prices;
    private int guardTicks;
    @Inject public ProfitCollector(Client client, ProfitPrices prices) { this.client = client; this.prices = prices; }
    public void reset() { guardTicks = 0; prices.clear(); }
    public void containerChanged(int id)
    {
        if (id == InventoryID.BANK.getId() || id == InventoryID.GROUP_STORAGE.getId() || id == InventoryID.SEED_VAULT.getId())
            guardTicks = Math.max(guardTicks,2);
    }
    public void menu(String option, String target, int widgetId)
    {
        if (TRANSFER_INTERFACES.contains(widgetId >>> 16)) { guardTicks = Math.max(guardTicks,2); return; }
        String action = option == null ? "" : option.toLowerCase(Locale.ROOT);
        String item = target == null ? "" : target.toLowerCase(Locale.ROOT);
        if (!(action.contains("fill") || action.contains("empty") || action.contains("store") || action.contains("withdraw"))) return;
        for (String name : Arrays.asList("sack","seed box","coal bag","fish barrel","looting bag","gem bag","plank sack","log basket","tackle box","huntsman","essence pouch"))
            if (item.contains(name)) { guardTicks = Math.max(guardTicks,3); return; }
    }
    public boolean transferring()
    {
        boolean result = guardTicks > 0;
        if (guardTicks > 0) guardTicks--;
        for (int group : TRANSFER_INTERFACES)
        {
            Widget root = client.getWidget(group, 0);
            if (root != null && !root.isHidden()) return true;
        }
        return result;
    }
    public Map<Integer,ProfitLedger.Holding> capture()
    {
        ItemContainer inventory = client.getItemContainer(InventoryID.INVENTORY);
        ItemContainer equipment = client.getItemContainer(InventoryID.EQUIPMENT);
        if (inventory == null || equipment == null) return null;
        Map<Integer,ProfitLedger.Holding> counts = new HashMap<>();
        addContainer(counts,inventory); addContainer(counts,equipment);
        boolean pouch = false;
        for (Item item : inventory.getItems())
            if (item != null && (item.getId() == ItemID.BH_RUNE_POUCH || item.getId() == ItemID.BH_RUNE_POUCH_TROUVER
                || item.getId() == ItemID.DIVINE_RUNE_POUCH || item.getId() == ItemID.DIVINE_RUNE_POUCH_TROUVER)) pouch = true;
        if (pouch)
        {
            EnumComposition runes = client.getEnum(EnumID.RUNEPOUCH_RUNE);
            if (runes != null) for (int i=0;i<RUNE_TYPES.length;i++)
            {
                int type = client.getVarbitValue(RUNE_TYPES[i]), count = client.getVarbitValue(RUNE_AMOUNTS[i]);
                if (type > 0 && count > 0) add(counts,runes.getIntValue(type),count);
            }
        }
        return counts;
    }
    private void addContainer(Map<Integer,ProfitLedger.Holding> counts, ItemContainer container)
    { for (Item item : container.getItems()) if (item != null && item.getId() >= 0 && item.getQuantity() > 0) add(counts,item.getId(),item.getQuantity()); }
    private void add(Map<Integer,ProfitLedger.Holding> counts, int id, int quantity)
    {
        ProfitPrices.Resolved item = prices.resolve(id);
        if (item == null) return;
        ProfitLedger.Holding prior = counts.get(item.quote.id);
        long count = Math.addExact(prior == null ? 0 : prior.quantity, Math.multiplyExact((long)quantity,item.units));
        counts.put(item.quote.id,new ProfitLedger.Holding(item.quote,count));
    }
}
