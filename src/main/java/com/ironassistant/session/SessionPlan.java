package com.ironassistant.session;

import java.util.ArrayList;
import java.util.List;

/** A personal queue, separate from daily completion and item budgets. */
public final class SessionPlan
{
    public int version = 1;
    public List<Entry> entries = new ArrayList<>();
    public Entry lastRemoved;
    public int lastRemovedIndex;
    // Optional fields keep existing v1 goal queues readable without a migration/reset.
    public SessionTimerState timer;
    public SessionTimerState lastRemovedTimer;
    public boolean lastRemovedWasCurrent;

    public Entry find(String id)
    {
        for (Entry entry : entries) if (entry.id.equals(id)) return entry;
        return null;
    }

    public int plannedMinutes()
    {
        return entries.stream().mapToInt(entry -> entry.minutes).sum();
    }

    public static final class Entry
    {
        public String id;
        public String taskId;
        public String title;
        public String methodId;
        public String methodTitle;
        public String combatLoadoutId;
        public String note = "";
        public int minutes;
        public int queuedCurrent = -1;
        public int queuedTarget = -1;
        public String addedAtUtc;
        public String roadmapKey;
        public String productionRecipeId;
        public int productionBatches;
        public boolean productionIncludeGroup;
        public boolean productionRespectBudgets = true;

        public boolean isCustom() { return taskId == null; }
        public boolean isDiary() { return roadmapKey != null && roadmapKey.startsWith("diary:"); }
        public boolean isRoadmap() { return roadmapKey != null; }
        public boolean isProduction() { return productionRecipeId != null; }
    }
}
