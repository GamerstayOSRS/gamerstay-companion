package com.ironassistant.routines;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.runelite.client.plugins.timetracking.Tab;

/**
 * A selectable Smart Farming circuit. A preset may contain one RuneLite
 * Farming tab or several tabs that should be optimized as one route.
 */
public final class FarmingRunPreset
{
    static final String MIXED = "combined:trees-herbs";

    public static FarmingRunPreset treesAndHerbs(boolean fruit)
    {
        return fruit ? of(MIXED, "Trees + herbs", Tab.TREE, Tab.HERB, Tab.FRUIT_TREE)
            : of(MIXED, "Trees + herbs", Tab.TREE, Tab.HERB);
    }

    public boolean isTreesAndHerbs() { return MIXED.equals(id); }

    private final String id;
    private final String label;
    private final List<Tab> tabs;

    public FarmingRunPreset(String id, String label, List<Tab> tabs)
    {
        this.id = id == null ? "" : id;
        this.label = label == null ? "Farming run" : label;
        this.tabs = Collections.unmodifiableList(new ArrayList<>(tabs == null ? Collections.emptyList() : tabs));
    }

    public static FarmingRunPreset single(Tab tab, String label)
    {
        return new FarmingRunPreset("tab:" + (tab == null ? "unknown" : tab.name()), label,
            tab == null ? Collections.emptyList() : Collections.singletonList(tab));
    }

    public static FarmingRunPreset of(String id, String label, Tab... tabs)
    {
        return new FarmingRunPreset(id, label, tabs == null ? Collections.emptyList() : Arrays.asList(tabs));
    }

    public String getId() { return id; }
    public String getLabel() { return label; }
    public List<Tab> getTabs() { return tabs; }
    public boolean isCombined() { return tabs.size() > 1; }

    public boolean contains(Tab tab)
    {
        return tab != null && tabs.contains(tab);
    }

    @Override
    public String toString()
    {
        return label;
    }
}
