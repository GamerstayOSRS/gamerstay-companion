package com.ironassistant.routines;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Budget planting stops only; curing and harvest-only stops do not consume a seed. */
public final class FarmingPlantingBudget
{
    private FarmingPlantingBudget() { }

    public static Map<String, Long> quantities(List<FarmingPatchSnapshot> route, List<FarmingPlantingAssignment> assignments)
    {
        Map<String, Long> result = new LinkedHashMap<>();
        for (int i = 0; i < Math.min(route.size(), assignments.size()); i++)
        {
            FarmingPatchSnapshot patch = route.get(i);
            FarmingPlantingAssignment assignment = assignments.get(i);
            if (patch == null || assignment == null || !needsPlanting(patch)) continue;
            String item = assignment.getPlantingItem();
            if (item != null && !item.isEmpty() && assignment.getQuantity() > 0)
                result.merge(item, (long) assignment.getQuantity(), Long::sum);
        }
        return result;
    }

    public static boolean plansPlanting(FarmingPatchSnapshot patch, boolean planningAhead)
    {
        if (!planningAhead) return needsPlanting(patch);
        if (patch.getState() == FarmingPatchSnapshot.State.DISEASED) return false;
        String crop = (patch.getTitle() + " " + patch.getCrop()).toLowerCase(java.util.Locale.ROOT);
        if (patch.getTab() == net.runelite.client.plugins.timetracking.Tab.SPECIAL
            && (crop.contains("spirit") || crop.contains("redwood"))) return needsPlanting(patch);
        return true;
    }

    public static boolean needsPlanting(FarmingPatchSnapshot patch)
    {
        if (patch.getState() == FarmingPatchSnapshot.State.EMPTY || patch.getState() == FarmingPatchSnapshot.State.DEAD) return true;
        if (patch.getState() != FarmingPatchSnapshot.State.READY || patch.getTab() == null) return false;
        switch (patch.getTab())
        {
            case HERB: case ALLOTMENT: case FLOWER: case HOPS: case TREE: case FRUIT_TREE: case GRAPE:
                return true;
            case SPECIAL:
                String crop = (patch.getTitle() + " " + patch.getCrop()).toLowerCase(java.util.Locale.ROOT);
                // Persistent spirit/redwood trees and harvest-only bushes/cacti do not need replanting.
                return crop.contains("calquat") || crop.contains("celastrus") || crop.contains("crystal")
                    || crop.contains("hardwood") || crop.contains("teak") || crop.contains("mahogany")
                    || crop.contains("camphor") || crop.contains("ironwood") || crop.contains("rosewood");
            default: return false;
        }
    }
}
