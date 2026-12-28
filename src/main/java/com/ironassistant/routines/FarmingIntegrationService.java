package com.ironassistant.routines;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.timetracking.SummaryState;
import net.runelite.client.plugins.timetracking.Tab;
import net.runelite.client.plugins.timetracking.TimeTrackingPlugin;
import com.ironassistant.routines.stored.StoredFarmingPanel;
import com.ironassistant.routines.stored.Produce;
import com.ironassistant.routines.stored.StoredFarmingTracker;

/**
 * Reads the profile records written by RuneLite Time Tracking. Prediction state
 * belongs to Gamerstay Assistant; enabling this plugin never instantiates or injects
 * Time Tracking's private services.
 */
@Slf4j
@Singleton
public class FarmingIntegrationService
{
    private static final Tab[] DISPLAY_TABS =
    {
        Tab.HERB,
        Tab.ALLOTMENT,
        Tab.FLOWER,
        Tab.HOPS,
        Tab.BUSH,
        Tab.TREE,
        Tab.FRUIT_TREE,
        Tab.SPECIAL,
        Tab.GRAPE
    };

    private final StoredFarmingTracker farmingTracker;
    private final PluginManager pluginManager;

    private volatile FarmingContractStatus contractStatus = FarmingContractStatus.unknown();
    private volatile Tab rememberedContractTab;

    @Inject
    public FarmingIntegrationService(StoredFarmingTracker farmingTracker,
                                     PluginManager pluginManager)
    {
        this.farmingTracker = farmingTracker;
        this.pluginManager = pluginManager;
    }

    public synchronized void load() { refresh(); }

    /** Refresh completion summaries from RuneLite's stored patch state. */
    public synchronized void refresh()
    {
        try
        {
            farmingTracker.loadCompletionTimes();
        }
        catch (RuntimeException ex)
        {
            log.debug("Unable to refresh RuneLite farming completion times", ex);
        }
    }

    public boolean isTimeTrackingActive()
    {
        return pluginManager.getPlugins().stream()
            .filter(plugin -> plugin instanceof TimeTrackingPlugin)
            .anyMatch(pluginManager::isPluginActive);
    }

    public List<FarmingTimerSummary> getSummaries()
    {
        List<FarmingTimerSummary> out = new ArrayList<>();
        for (Tab tab : DISPLAY_TABS)
        {
            SummaryState summary = farmingTracker.getSummary(tab);
            long completionSeconds = farmingTracker.getCompletionTime(tab);
            FarmingTimerSummary.State state;
            if (summary == SummaryState.COMPLETED)
            {
                state = FarmingTimerSummary.State.READY;
            }
            else if (summary == SummaryState.IN_PROGRESS)
            {
                state = FarmingTimerSummary.State.GROWING;
            }
            else if (summary == SummaryState.EMPTY)
            {
                state = FarmingTimerSummary.State.EMPTY;
            }
            else
            {
                state = FarmingTimerSummary.State.UNKNOWN;
            }
            out.add(new FarmingTimerSummary(label(tab), state,
                completionSeconds > 0 ? completionSeconds * 1000L : 0L));
        }
        return Collections.unmodifiableList(out);
    }

    public StoredFarmingPanel createDetailPanel(Tab tab)
    {
        StoredFarmingPanel panel = farmingTracker.createTabPanel(tab, () -> isContractComplete() ? "" : getContractName());
        panel.update();
        return panel;
    }

    public void updateDetailPanel(StoredFarmingPanel panel)
    {
        if (panel != null)
        {
            panel.update();
        }
    }

    public synchronized List<FarmingPatchSnapshot> getPatchSnapshots(Tab tab)
    {
        if (tab == null) return Collections.emptyList();
        try { return farmingTracker.snapshots(tab); }
        catch (RuntimeException ex)
        {
            log.debug("Unable to read saved patches for {}", tab, ex);
            return Collections.emptyList();
        }
    }

    /**
     * Build an optimized open route through every currently actionable mapped
     * patch in the selected category. The stop order uses a nearest-neighbour
     * seed followed by 2-opt improvement from the player's current location.
     *
     * Shortest Path still computes the actual travel path for each leg, so its
     * enabled teleports/transports remain authoritative once a stop is active.
     */
    public synchronized List<FarmingPatchSnapshot> buildOptimizedRoute(Tab tab, boolean includeEmpty, WorldPoint start, FarmingAccessProfile access)
    {
        return buildOptimizedRoute(tab == null ? Collections.emptyList() : Collections.singletonList(tab),
            includeEmpty, start, access, Collections.emptySet());
    }

    /** Build one optimized route across one or more farming categories. */
    public synchronized List<FarmingPatchSnapshot> buildOptimizedRoute(Collection<Tab> tabs, boolean includeEmpty, WorldPoint start, FarmingAccessProfile access)
    {
        return buildOptimizedRoute(tabs, includeEmpty, start, access, Collections.emptySet());
    }

    /** Build an optimized route while honoring per-location Smart Farming exclusions. */
    public synchronized List<FarmingPatchSnapshot> buildOptimizedRoute(Collection<Tab> tabs, boolean includeEmpty,
                                                                         WorldPoint start, FarmingAccessProfile access,
                                                                         Set<String> excludedPatchKeys)
    {
        Set<String> excluded = excludedPatchKeys == null ? Collections.emptySet() : excludedPatchKeys;
        List<FarmingPatchSnapshot> candidates = new ArrayList<>();
        if (tabs != null)
        {
            for (Tab tab : tabs)
            {
                if (tab == null) continue;
                for (FarmingPatchSnapshot patch : getPatchSnapshots(tab))
                {
                    if (patch.isActionable(includeEmpty) && patch.getDestination() != null
                        && getAccessBlockReason(patch, access) == null
                        && !excluded.contains(FarmingLocationPreferenceService.key(patch)))
                    {
                        candidates.add(patch);
                    }
                }
            }
        }

        return order(candidates, start);
    }

    public static List<FarmingPatchSnapshot> order(List<FarmingPatchSnapshot> candidates, WorldPoint start)
    {
        if (candidates.size() <= 1)
        {
            return Collections.unmodifiableList(candidates);
        }

        List<FarmingPatchSnapshot> route = new ArrayList<>(candidates.size());
        List<FarmingPatchSnapshot> remaining = new ArrayList<>(candidates);
        WorldPoint cursor = start;

        while (!remaining.isEmpty())
        {
            FarmingPatchSnapshot best = null;
            double bestCost = Double.MAX_VALUE;
            for (FarmingPatchSnapshot candidate : remaining)
            {
                double cost = cursor == null ? 0.0 : routeDistance(cursor, candidate.getDestination());
                if (best == null || cost < bestCost)
                {
                    best = candidate;
                    bestCost = cost;
                }
            }

            route.add(best);
            remaining.remove(best);
            cursor = best.getDestination();
        }

        // Improve the greedy route without doing factorial work. Farming runs
        // are small, so a few 2-opt passes are inexpensive on the Swing thread.
        if (start != null && route.size() >= 4)
        {
            boolean improved = true;
            int passes = 0;
            while (improved && passes++ < 12)
            {
                improved = false;
                for (int i = 1; i < route.size() - 2; i++)
                {
                    for (int k = i + 1; k < route.size(); k++)
                    {
                        double before = segmentBoundaryCost(route, start, i, k);
                        reverse(route, i, k);
                        double after = segmentBoundaryCost(route, start, i, k);
                        if (after + 0.001 < before)
                        {
                            improved = true;
                        }
                        else
                        {
                            reverse(route, i, k);
                        }
                    }
                }
            }
        }

        return Collections.unmodifiableList(route);
    }

    private static double segmentBoundaryCost(List<FarmingPatchSnapshot> route, WorldPoint start, int i, int k)
    {
        WorldPoint before = i == 0 ? start : route.get(i - 1).getDestination();
        WorldPoint first = route.get(i).getDestination();
        WorldPoint last = route.get(k).getDestination();
        WorldPoint after = k + 1 < route.size() ? route.get(k + 1).getDestination() : null;

        double cost = before == null ? 0.0 : routeDistance(before, first);
        if (after != null)
        {
            cost += routeDistance(last, after);
        }
        return cost;
    }

    private static void reverse(List<FarmingPatchSnapshot> route, int from, int to)
    {
        while (from < to)
        {
            FarmingPatchSnapshot temp = route.get(from);
            route.set(from, route.get(to));
            route.set(to, temp);
            from++;
            to--;
        }
    }

    private static double routeDistance(WorldPoint a, WorldPoint b)
    {
        if (a == null || b == null)
        {
            return Double.MAX_VALUE / 4.0;
        }
        long dx = (long) a.getX() - b.getX();
        long dy = (long) a.getY() - b.getY();
        return Math.hypot(dx, dy);
    }


    /**
     * Returns null when the patch is safe to include in a route, otherwise a
     * short human-readable reason why the account cannot currently use it.
     */
    public String getAccessBlockReason(FarmingPatchSnapshot patch, FarmingAccessProfile access)
    {
        if (patch == null)
        {
            return "patch could not be identified";
        }
        if (access == null)
        {
            return "account unlocks are not loaded yet";
        }

        String title = patch.getTitle() == null ? "" : patch.getTitle().toLowerCase(Locale.ROOT);
        String crop = patch.getCrop() == null ? "" : patch.getCrop().toLowerCase(Locale.ROOT);
        Tab tab = patch.getTab();

        if (title.contains("morytania") && !access.hasFinishedQuest("Priest in Peril"))
        {
            return "requires Priest in Peril";
        }
        if (title.contains("troll stronghold") && !access.hasFinishedQuest("My Arm's Big Adventure"))
        {
            return "requires My Arm's Big Adventure";
        }
        if (title.contains("weiss") && !access.hasFinishedQuest("Making Friends with My Arm"))
        {
            return "requires Making Friends with My Arm";
        }
        if (title.contains("harmony"))
        {
            if (tab == Tab.HERB && !access.hasMorytaniaEliteDiary())
            {
                return "requires the Morytania Elite Diary";
            }
            if (tab == Tab.ALLOTMENT && !access.hasStartedQuest("The Great Brain Robbery"))
            {
                return "requires progress in The Great Brain Robbery";
            }
        }
        if (title.contains("prifddinas") && !access.hasFinishedQuest("Song of the Elves"))
        {
            return "requires Song of the Elves";
        }
        if (title.contains("lletya") && !access.hasStartedQuest("Mourning's End Part I"))
        {
            return "requires starting Mourning's End Part I";
        }
        if (title.contains("civitas illa fortis") && !access.hasFinishedQuest("Children of the Sun"))
        {
            return "requires Children of the Sun";
        }
        if ((title.contains("kastori") || title.contains("avium savannah") || title.contains("locus oasis"))
            && !access.hasFinishedQuest("Children of the Sun"))
        {
            return "requires Children of the Sun";
        }
        if ((title.contains("auburnvale") || title.contains("locus oasis"))
            && tab == Tab.SPECIAL && !access.hasFinishedQuest("The Ribbiting Tale of a Lily Pad Labour Dispute"))
        {
            return "requires The Ribbiting Tale of a Lily Pad Labour Dispute";
        }
        if ((title.contains("fossil island") || title.contains("seaweed"))
            && !access.hasFinishedQuest("Bone Voyage"))
        {
            return "requires Bone Voyage";
        }
        if (title.contains("anglers' retreat") && access.getSailingLevel() < 51)
        {
            return "requires 51 Sailing to reach Anglers' Retreat";
        }

        if (title.contains("farming guild"))
        {
            int required = farmingGuildRequirement(tab, title, crop);
            if (access.getFarmingLevel() < required)
            {
                return "requires " + required + " Farming";
            }
        }

        return null;
    }

    private static int farmingGuildRequirement(Tab tab, String title, String crop)
    {
        String combined = (title + " " + crop).toLowerCase(Locale.ROOT);
        if (combined.contains("redwood"))
        {
            return 90;
        }
        if (combined.contains("celastrus") || tab == Tab.FRUIT_TREE)
        {
            return 85;
        }
        if (tab == Tab.HERB || tab == Tab.TREE
            || combined.contains("hespori") || combined.contains("anima") || combined.contains("spirit"))
        {
            return 65;
        }
        return 45;
    }

    public String getContractName() { return contractStatus.hasContract() ? contractStatus.getCrop() : ""; }
    public Tab getContractTab() { return contractStatus.hasContract() ? rememberedContractTab : null; }
    public boolean hasContract() { return contractStatus.hasContract(); }
    public boolean isContractComplete() { return contractStatus.isComplete(); }
    public boolean isContractKnown() { return contractStatus.isKnown(); }
    public String getContractSummary() { return contractStatus.summary(); }

    /** Called on logout/profile change. Never carry a crop into another character. */
    public synchronized void resetContract()
    {
        contractStatus = FarmingContractStatus.unknown();
        rememberedContractTab = null;
    }

    /** Game thread only. Live varbits take precedence over stale Time Tracking config. */
    public synchronized boolean observeContractVarbits(int complete, int type)
    {
        FarmingContractStatus previous = contractStatus;
        String name = "";
        Tab tab = null;
        if (type > 0)
        {
            Produce crop = Produce.contract(type);
            if (crop != null)
            {
                name = crop.getName();
                // Specialty tree contracts belong to the Special planting picker.
                tab = crop == Produce.REDWOOD || crop == Produce.CELASTRUS ? Tab.SPECIAL : crop.getPatchImplementation().getTab();
            }
        }
        else if (complete > 0 && previous.hasContract())
        {
            name = previous.getCrop();
            tab = rememberedContractTab;
        }
        rememberedContractTab = tab;
        contractStatus = FarmingContractStatus.observed(complete, type, name);
        return previous.getState() != contractStatus.getState() || previous.getCropId() != type
            || !previous.getCrop().equals(contractStatus.getCrop());
    }

    public Tab[] getDisplayTabs()
    {
        return DISPLAY_TABS.clone();
    }

    public static String label(Tab tab)
    {
        switch (tab)
        {
            case HERB: return "Herbs";
            case ALLOTMENT: return "Allotments";
            case FLOWER: return "Flowers";
            case HOPS: return "Hops";
            case BUSH: return "Bushes";
            case TREE: return "Trees";
            case FRUIT_TREE: return "Fruit trees";
            case SPECIAL: return "Special / hardwood";
            case GRAPE: return "Grapes";
            default: return tab.name();
        }
    }

    /**
     * True only for categories whose mapped destinations have been audited as
     * patch-side targets. Strict auto-advance uses this so an old area anchor
     * can never masquerade as an exact farming patch.
     */
    public boolean isExactPatchTarget(FarmingPatchSnapshot patch)
    {
        if (patch == null || patch.getDestination() == null)
        {
            return false;
        }
        Tab tab = patch.getTab();
        if (tab == Tab.HERB || tab == Tab.TREE || tab == Tab.FRUIT_TREE || tab == Tab.HOPS)
        {
            return true;
        }
        String title = patch.getTitle() == null ? "" : patch.getTitle().toLowerCase(Locale.ROOT);
        if (tab == Tab.FLOWER)
        {
            return title.contains("ardougne") || title.contains("catherby")
                || title.contains("falador") || title.contains("morytania");
        }
        if (tab == Tab.ALLOTMENT)
        {
            if (title.contains("harmony"))
            {
                return true;
            }
            boolean legacySite = title.contains("ardougne") || title.contains("catherby")
                || title.contains("falador") || title.contains("morytania");
            boolean directional = title.contains("north") || title.contains("south")
                || title.contains("east") || title.contains("west");
            return legacySite && directional;
        }
        if (tab == Tab.BUSH)
        {
            return title.contains("ardougne") || title.contains("champions' guild")
                || title.contains("rimmington") || title.contains("etceteria");
        }
        if (tab == Tab.SPECIAL)
        {
            return title.contains("tai bwo wannai") && title.contains("calquat");
        }
        return false;
    }

    private static String clean(String text)
    {
        return text == null ? "" : text.replaceAll("<[^>]+>", "").trim();
    }
}
