package com.ironassistant.routines;

import net.runelite.client.plugins.timetracking.Tab;

/** One stock-aware planting choice attached to a Smart Farming route stop. */
@lombok.Getter
public final class FarmingPlantingAssignment
{
    private final Tab tab;
    private final String patchTitle;
    private final String plantingItem;
    private final String cropName;
    private final int quantity;
    private final boolean available;
    private final boolean contractReserved;

    public FarmingPlantingAssignment(Tab tab, String patchTitle, String plantingItem, String cropName,
                                     int quantity, boolean available, boolean contractReserved)
    {
        this.tab = tab;
        this.patchTitle = patchTitle == null ? "" : patchTitle;
        this.plantingItem = plantingItem == null ? "" : plantingItem;
        this.cropName = cropName == null ? "" : cropName;
        this.quantity = Math.max(0, quantity);
        this.available = available;
        this.contractReserved = contractReserved;
    }

    public String getDisplayLabel()
    {
        if (!available || plantingItem.isEmpty())
        {
            return "No planting item available";
        }
        return quantity > 1 ? plantingItem + " x" + quantity : plantingItem;
    }
}
