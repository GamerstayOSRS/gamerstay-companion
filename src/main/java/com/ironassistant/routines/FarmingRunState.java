package com.ironassistant.routines;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.runelite.client.plugins.timetracking.Tab;

/** Immutable runtime state for an active Smart Farming route. */
public final class FarmingRunState
{
    private final String runId;
    private final String runLabel;
    private final List<Tab> tabs;
    private final boolean includeEmpty;
    private final List<FarmingPatchSnapshot> stops;
    private final int currentIndex;
    private final int skipped;
    private final long startedAtMillis;
    private final int tripEnd, tripNumber;
    private final boolean banking, payments;

    public FarmingRunState(FarmingRunPreset preset, boolean includeEmpty, List<FarmingPatchSnapshot> stops,
                           int currentIndex, long startedAtMillis)
    {
        this(preset == null ? "" : preset.getId(), preset == null ? "Farming run" : preset.getLabel(),
            preset == null ? Collections.emptyList() : preset.getTabs(), includeEmpty, stops, currentIndex, startedAtMillis);
    }

    public FarmingRunState(String runId, String runLabel, List<Tab> tabs, boolean includeEmpty,
                           List<FarmingPatchSnapshot> stops, int currentIndex, long startedAtMillis)
    {
        this(runId, runLabel, tabs, includeEmpty, stops, currentIndex, startedAtMillis, 0, stops==null ? 0 : stops.size(), 1, false, false);
    }

    private FarmingRunState(String runId, String runLabel, List<Tab> tabs, boolean includeEmpty,
        List<FarmingPatchSnapshot> stops, int currentIndex, long startedAtMillis, int skipped,
        int tripEnd, int tripNumber, boolean banking, boolean payments)
    {
        this.tripEnd=tripEnd;
        this.tripNumber=tripNumber;
        this.banking=banking;
        this.payments=payments;
        this.skipped = skipped;
        this.runId = runId == null ? "" : runId;
        this.runLabel = runLabel == null ? "Farming run" : runLabel;
        this.tabs = Collections.unmodifiableList(new ArrayList<>(tabs == null ? Collections.emptyList() : tabs));
        this.includeEmpty = includeEmpty;
        this.stops = Collections.unmodifiableList(new ArrayList<>(stops == null ? Collections.emptyList() : stops));
        this.currentIndex = Math.max(0, currentIndex);
        this.startedAtMillis = startedAtMillis;
    }

    public String getRunId() { return runId; }
    public String getRunLabel() { return runLabel; }
    public List<Tab> getTabs() { return tabs; }

    /** Compatibility helper for older callers; mixed runs should use each stop's tab. */
    public Tab getTab()
    {
        return tabs.isEmpty() ? null : tabs.get(0);
    }

    public boolean containsTab(Tab tab) { return tab != null && tabs.contains(tab); }
    public boolean matchesPreset(FarmingRunPreset preset) { return preset != null && runId.equals(preset.getId()); }
    public boolean isIncludeEmpty() { return includeEmpty; }
    public List<FarmingPatchSnapshot> getStops() { return stops; }
    public int getCurrentIndex() { return currentIndex; }
    public long getStartedAtMillis() { return startedAtMillis; }

    public FarmingPatchSnapshot getCurrentStop()
    {
        return currentIndex >= 0 && currentIndex < stops.size() ? stops.get(currentIndex) : null;
    }

    public int getRemainingCount() { return Math.max(0, stops.size() - currentIndex); }

    public int getSkipped() { return skipped; }
    public int getCompleted() { return Math.max(0, currentIndex - skipped); }

    public boolean isMixed() { return FarmingRunPreset.MIXED.equals(runId); }
    public boolean isBanking() { return banking; }
    public boolean reservesPayments() { return payments; }
    public int getTripNumber() { return tripNumber; }
    public int getTripEnd() { return tripEnd; }
    public boolean bankNext() { return !banking && currentIndex+1==tripEnd && tripEnd<stops.size(); }

    public FarmingRunState depart(int count, boolean reservePayments)
    {
        if (count<=0 || count>getRemainingCount()) throw new IllegalArgumentException("Invalid trip length");
        return new FarmingRunState(runId,runLabel,tabs,includeEmpty,stops,currentIndex,startedAtMillis,
            skipped,currentIndex+count,tripNumber,false,reservePayments);
    }

    public FarmingRunState atBank()
    {
        if (banking || getCurrentStop()==null || !isMixed()) return this;
        return new FarmingRunState(runId,runLabel,tabs,includeEmpty,stops,currentIndex,startedAtMillis,
            skipped,currentIndex,tripNumber+1,true,payments);
    }

    public FarmingRunState skip() { return advance(currentIndex+1,skipped+1); }
    public FarmingRunState withCurrentIndex(int nextIndex) { return advance(nextIndex,skipped); }

    private FarmingRunState advance(int index, int skippedCount)
    {
        if (banking) return this;
        FarmingRunState next=new FarmingRunState(runId,runLabel,tabs,includeEmpty,stops,index,startedAtMillis,
            skippedCount,tripEnd,tripNumber,false,payments);
        return index>=tripEnd ? next.atBank() : next;
    }
}
