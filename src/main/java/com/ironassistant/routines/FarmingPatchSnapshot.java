package com.ironassistant.routines;

import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.timetracking.Tab;

/**
 * Beginner-readable view of one RuneLite Time Tracking farming patch.
 * It exposes only the stored prediction and routing fields so Gamerstay Assistant does
 * not depend on RuneLite's package-private FarmingPatch implementation class.
 */
public class FarmingPatchSnapshot
{
    public enum State
    {
        READY,
        GROWING,
        DISEASED,
        DEAD,
        EMPTY,
        UNKNOWN,
        OTHER
    }

    private final Tab tab;
    private final String title;
    private final String crop;
    private final String estimate;
    private final State state;
    private final WorldPoint destination;
    private final String compostLabel;
    private final boolean healthChecked;

    public FarmingPatchSnapshot(Tab tab, String title, String crop, String estimate, State state, WorldPoint destination, String compostLabel)
    {
        this(tab,title,crop,estimate,state,destination,compostLabel,false);
    }

    public FarmingPatchSnapshot(Tab tab, String title, String crop, String estimate, State state,
                                WorldPoint destination, String compostLabel, boolean healthChecked)
    {
        this.healthChecked=healthChecked;
        this.tab = tab;
        this.title = title;
        this.crop = crop;
        this.estimate = estimate;
        this.state = state;
        this.destination = destination;
        this.compostLabel = compostLabel == null || compostLabel.isBlank() ? "Not detected" : compostLabel;
    }

    public boolean isHealthChecked() { return healthChecked; }
    public boolean needsRake() { return state==State.EMPTY && "Weeds".equalsIgnoreCase(crop); }
    public Tab getTab() { return tab; }
    public String getTitle() { return title; }
    public String getCrop() { return crop; }
    public String getEstimate() { return estimate; }
    public State getState() { return state; }
    public WorldPoint getDestination() { return destination; }
    public String getCompostLabel() { return compostLabel; }
    public boolean hasCompostDetected()
    {
        return "Compost".equalsIgnoreCase(compostLabel) || "Supercompost".equalsIgnoreCase(compostLabel)
            || "Ultracompost".equalsIgnoreCase(compostLabel);
    }

    public boolean isActionable(boolean includeEmpty)
    {
        return state == State.READY || state == State.DISEASED || state == State.DEAD
            || (includeEmpty && state == State.EMPTY);
    }

    public String getStateLabel()
    {
        switch (state)
        {
            case READY: return "READY";
            case DISEASED: return "DISEASED";
            case DEAD: return "DEAD";
            case EMPTY: return "EMPTY";
            case GROWING: return estimate == null || estimate.isEmpty() ? "growing" : estimate;
            case UNKNOWN: return "unknown";
            default: return estimate == null || estimate.isEmpty() ? state.name().toLowerCase() : estimate;
        }
    }
}
