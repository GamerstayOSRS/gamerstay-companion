package com.ironassistant.routines;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.runelite.client.plugins.timetracking.Tab;

/** Bank-aware, informational preparation summary for a farming circuit. */
public final class FarmingRunPrep
{
    private final Tab tab;
    private final int unlockedMappedPatches;
    private final int actionablePatches;
    private final int planningPatches;
    private final List<FarmingRunPrepItem> items;
    private final String contractSummary;
    private final FarmingProtectionPlan protectionPlan;

    public FarmingRunPrep(Tab tab, int unlockedMappedPatches, int actionablePatches,
                          List<FarmingRunPrepItem> items, String contractSummary)
    {
        this(tab, unlockedMappedPatches, actionablePatches,
            actionablePatches > 0 ? actionablePatches : unlockedMappedPatches,
            items, contractSummary);
    }

    public FarmingRunPrep(Tab tab, int unlockedMappedPatches, int actionablePatches, int planningPatches,
                          List<FarmingRunPrepItem> items, String contractSummary)
    {
        this(tab, unlockedMappedPatches, actionablePatches, planningPatches, items, contractSummary, null);
    }

    public FarmingRunPrep(Tab tab, int unlockedMappedPatches, int actionablePatches, int planningPatches,
                          List<FarmingRunPrepItem> items, String contractSummary, FarmingProtectionPlan protectionPlan)
    {
        this.tab = tab;
        this.unlockedMappedPatches = Math.max(0, unlockedMappedPatches);
        this.actionablePatches = Math.max(0, actionablePatches);
        this.planningPatches = Math.max(0, planningPatches);
        this.items = Collections.unmodifiableList(new ArrayList<>(items == null ? Collections.emptyList() : items));
        this.contractSummary = contractSummary == null ? "" : contractSummary;
        this.protectionPlan = protectionPlan;
    }

    public Tab getTab() { return tab; }
    public int getUnlockedMappedPatches() { return unlockedMappedPatches; }
    public int getActionablePatches() { return actionablePatches; }
    public int getPlanningPatches() { return planningPatches; }
    public List<FarmingRunPrepItem> getItems() { return items; }
    public String getContractSummary() { return contractSummary; }
    public FarmingProtectionPlan getProtectionPlan() { return protectionPlan; }

    public boolean isReady()
    {
        for (FarmingRunPrepItem item : items)
        {
            if (item.isRequired() && !item.isReady())
            {
                return false;
            }
        }
        return !items.isEmpty();
    }
}
