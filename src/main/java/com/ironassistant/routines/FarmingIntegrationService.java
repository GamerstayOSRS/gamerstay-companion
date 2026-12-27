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

    public synchronized void load()
    {
        try
        {
            farmingTracker.loadCompletionTimes();
        }
        catch (RuntimeException ex)
        {
            log.debug("Unable to load RuneLite farming tracker state", ex);
        }
    }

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
        try { return farmingTracker.snapshots(tab, FarmingIntegrationService::destinationFor); }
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
            ContractVarbitCrop crop = ContractVarbitCrop.fromValue(type);
            if (crop != null) { name = crop.name; tab = crop.tab; }
            // Prefer names from the bundled RuneLite crop-data snapshot.
            for (com.ironassistant.routines.stored.Produce produce
                : com.ironassistant.routines.stored.Produce.values())
            {
                if (produce.getContractVarbitValue() == type)
                {
                    name = produce.getName();
                    break;
                }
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

    private static final class ContractVarbitCrop
    {
        private final String name;
        private final Tab tab;

        private ContractVarbitCrop(String name, Tab tab)
        {
            this.name = name;
            this.tab = tab;
        }

        private static ContractVarbitCrop fromValue(int value)
        {
            String[] bush = {"Redberry", "Cadavaberry", "Dwellberry", "Jangerberry", "Whiteberry", "Poison ivy"};
            if (value >= 1 && value <= 6) return new ContractVarbitCrop(bush[value - 1], Tab.BUSH);
            String[] trees = {"Oak", "Willow", "Maple", "Yew", "Magic"};
            if (value >= 7 && value <= 11) return new ContractVarbitCrop(trees[value - 7], Tab.TREE);
            String[] fruit = {"Apple", "Banana", "Orange", "Curry", "Pineapple", "Papaya", "Palm", "Dragonfruit"};
            if (value >= 12 && value <= 19) return new ContractVarbitCrop(fruit[value - 12], Tab.FRUIT_TREE);
            String[] herbs = {"Guam", "Marrentill", "Tarromin", "Harralander", "Ranarr", "Toadflax", "Irit", "Avantoe", "Kwuarm", "Snapdragon", "Cadantine", "Lantadyme", "Dwarf weed", "Torstol"};
            if (value >= 20 && value <= 33) return new ContractVarbitCrop(herbs[value - 20], Tab.HERB);
            String[] flowers = {"Marigold", "Rosemary", "Nasturtium", "Woad", "Limpwurt", "White lily"};
            if (value >= 34 && value <= 39) return new ContractVarbitCrop(flowers[value - 34], Tab.FLOWER);
            String[] allotments = {"Potato", "Onion", "Cabbage", "Tomato", "Sweetcorn", "Strawberry", "Watermelon", "Snape grass"};
            if (value >= 40 && value <= 47) return new ContractVarbitCrop(allotments[value - 40], Tab.ALLOTMENT);
            if (value == 48) return new ContractVarbitCrop("Cactus", Tab.SPECIAL);
            if (value == 49) return new ContractVarbitCrop("Potato cactus", Tab.SPECIAL);
            if (value == 50) return new ContractVarbitCrop("Redwood", Tab.SPECIAL);
            if (value == 51) return new ContractVarbitCrop("Celastrus", Tab.SPECIAL);
            return null;
        }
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
     * Navigation targets for common farming regions. Herbs, regular trees,
     * fruit trees and hops use audited patch-side points so Shortest Path keeps
     * routing beyond teleport landing tiles to the actual patch. Other categories
     * remain conservative area anchors until their exact tiles are verified.
     * RuneLite Time Tracking remains the source of truth for live crop state.
     */
    private static WorldPoint destinationFor(Tab tab, String title)
    {
        String t = title == null ? "" : title.toLowerCase(Locale.ROOT);

        // Herb runs use patch-side points instead of teleport/region anchors.
        // These keep Shortest Path aimed at the actual patch after any teleport
        // rather than considering the teleport landing area to be the stop.
        if (tab == Tab.HERB)
        {
            if (t.contains("ardougne")) return new WorldPoint(2670, 3374, 0);
            if (t.contains("catherby")) return new WorldPoint(2813, 3463, 0);
            if (t.contains("falador")) return new WorldPoint(3058, 3307, 0);
            if (t.contains("kourend")) return new WorldPoint(1738, 3550, 0);
            if (t.contains("morytania")) return new WorldPoint(3601, 3525, 0);
            if (t.contains("troll stronghold")) return new WorldPoint(2824, 3696, 0);
            if (t.contains("weiss")) return new WorldPoint(2847, 3931, 0);
            if (t.contains("farming guild")) return new WorldPoint(1238, 3726, 0);
            if (t.contains("harmony")) return new WorldPoint(3789, 2837, 0);
            if (t.contains("civitas illa fortis")) return new WorldPoint(1586, 3099, 0);
        }

        // Legacy allotment/flower sites now use patch-side points. RuneLite
        // names the two allotments with directional suffixes, so each stop can
        // be routed and confirmed independently. Newer sites remain conservative
        // anchors until their exact patch tiles are independently verified.
        if (tab == Tab.ALLOTMENT)
        {
            if (t.contains("ardougne"))
            {
                if (t.contains("north")) return new WorldPoint(2667, 3378, 0);
                if (t.contains("south")) return new WorldPoint(2667, 3371, 0);
                return new WorldPoint(2667, 3375, 0);
            }
            if (t.contains("catherby"))
            {
                if (t.contains("north")) return new WorldPoint(2810, 3467, 0);
                if (t.contains("south")) return new WorldPoint(2810, 3460, 0);
                return new WorldPoint(2810, 3464, 0);
            }
            if (t.contains("falador"))
            {
                if (t.contains("north") || t.contains("west")) return new WorldPoint(3051, 3310, 0);
                if (t.contains("south") || t.contains("east")) return new WorldPoint(3057, 3304, 0);
                return new WorldPoint(3054, 3308, 0);
            }
            if (t.contains("morytania"))
            {
                if (t.contains("north") || t.contains("west")) return new WorldPoint(3599, 3529, 0);
                if (t.contains("south") || t.contains("east")) return new WorldPoint(3605, 3524, 0);
                return new WorldPoint(3602, 3527, 0);
            }
            if (t.contains("kourend")) return new WorldPoint(1739, 3551, 0);
            if (t.contains("farming guild")) return new WorldPoint(1248, 3727, 0);
            if (t.contains("harmony")) return new WorldPoint(3794, 2836, 0);
            if (t.contains("civitas illa fortis")) return new WorldPoint(1586, 3097, 0);
            if (t.contains("prifddinas")) return regionCenter(13151);
        }

        if (tab == Tab.FLOWER)
        {
            if (t.contains("ardougne")) return new WorldPoint(2666, 3374, 0);
            if (t.contains("catherby")) return new WorldPoint(2809, 3463, 0);
            if (t.contains("falador")) return new WorldPoint(3054, 3307, 0);
            if (t.contains("morytania")) return new WorldPoint(3601, 3525, 0);
            if (t.contains("kourend")) return new WorldPoint(1739, 3551, 0);
            if (t.contains("farming guild")) return new WorldPoint(1248, 3727, 0);
            if (t.contains("civitas illa fortis")) return new WorldPoint(1585, 3097, 0);
            if (t.contains("prifddinas")) return regionCenter(13151);
            if (t.contains("kastori")) return regionCenter(5423);
        }

        if (tab == Tab.TREE)
        {
            // Audited patch-side points from Easy Farming location data.
            if (t.contains("varrock")) return new WorldPoint(3229, 3459, 0);
            if (t.contains("falador")) return new WorldPoint(3000, 3373, 0);
            if (t.contains("taverley")) return new WorldPoint(2936, 3438, 0);
            if (t.contains("lumbridge")) return new WorldPoint(3193, 3231, 0);
            if (t.contains("gnome stronghold")) return new WorldPoint(2436, 3415, 0);
            if (t.contains("farming guild")) return new WorldPoint(1232, 3736, 0);
            if (t.contains("auburnvale") || t.contains("nemus retreat")) return new WorldPoint(1366, 3321, 0);
        }

        if (tab == Tab.FRUIT_TREE)
        {
            // Audited patch-side points from Easy Farming location data.
            if (t.contains("gnome stronghold")) return new WorldPoint(2475, 3446, 0);
            if (t.contains("tree gnome village")) return new WorldPoint(2490, 3180, 0);
            if (t.contains("catherby")) return new WorldPoint(2860, 3433, 0);
            if (t.contains("brimhaven")) return new WorldPoint(2764, 3212, 0);
            if (t.contains("lletya")) return new WorldPoint(2346, 3162, 0);
            if (t.contains("farming guild")) return new WorldPoint(1243, 3759, 0);
            if (t.contains("kastori")) return new WorldPoint(1350, 3057, 0);
        }

        if (tab == Tab.SPECIAL)
        {
            if (t.contains("tai bwo wannai") && t.contains("calquat")) return new WorldPoint(2795, 3100, 0);
            if (t.contains("al kharid")) return regionCenter(13106);
            if (t.contains("auburnvale")) return regionCenter(5427);
            if (t.contains("brimhaven")) return regionCenter(11058);
            if (t.contains("etceteria")) return regionCenter(10300);
            if (t.contains("fossil island")) return new WorldPoint(3705, 3834, 0);
            if (t.contains("seaweed")) return regionCenter(15008);
            if (t.contains("farming guild")) return new WorldPoint(1248, 3727, 0);
            if (t.contains("draynor manor")) return regionCenter(12340);
            if (t.contains("morytania")) return regionCenter(13622);
            if (t.contains("kourend")) return regionCenter(6967);
            if (t.contains("port sarim")) return regionCenter(12082);
            if (t.contains("prifddinas")) return regionCenter(13151);
            if (t.contains("kastori")) return regionCenter(5423);
            if (t.contains("tai bwo wannai")) return regionCenter(11056);
            if (t.contains("great conch")) return regionCenter(12581);
            if (t.contains("avium savannah")) return regionCenter(6702);
            if (t.contains("anglers' retreat")) return regionCenter(9770);
        }

        if (tab == Tab.BUSH)
        {
            // Audited legacy bush-patch object tiles. Farming Guild remains a
            // conservative anchor until its individual patch tile is verified.
            if (t.contains("ardougne")) return new WorldPoint(2617, 3225, 0);
            if (t.contains("champions' guild")) return new WorldPoint(3181, 3357, 0);
            if (t.contains("rimmington")) return new WorldPoint(2940, 3221, 0);
            if (t.contains("etceteria")) return new WorldPoint(2591, 3863, 0);
            if (t.contains("farming guild")) return new WorldPoint(1248, 3727, 0);
        }

        if (tab == Tab.HOPS)
        {
            // Audited patch-side points from Easy Farming location data.
            if (t.contains("entrana")) return new WorldPoint(2811, 3337, 0);
            if (t.contains("lumbridge")) return new WorldPoint(3229, 3315, 0);
            if (t.contains("seers' village") || t.contains("seers village")) return new WorldPoint(2667, 3526, 0);
            if (t.contains("yanille")) return new WorldPoint(2576, 3105, 0);
            if (t.contains("aldarin")) return new WorldPoint(1365, 2939, 0);
        }

        if (tab == Tab.GRAPE && t.contains("kourend"))
        {
            return regionCenter(7223);
        }

        return null;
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

    private static WorldPoint regionCenter(int regionId)
    {
        int regionX = regionId >> 8;
        int regionY = regionId & 0xFF;
        return new WorldPoint(regionX * 64 + 32, regionY * 64 + 32, 0);
    }

    private static String clean(String text)
    {
        return text == null ? "" : text.replaceAll("<[^>]+>", "").trim();
    }

    private static String safe(String text)
    {
        return text == null || text.trim().isEmpty() ? "unknown crop" : text;
    }

    private static String pretty(SummaryState state)
    {
        if (state == null)
        {
            return "unknown";
        }
        return state.name().toLowerCase().replace('_', ' ');
    }

    private static String compactDuration(long millis)
    {
        long totalMinutes = (millis + 59999L) / 60000L;
        long days = totalMinutes / (24L * 60L);
        long hours = (totalMinutes % (24L * 60L)) / 60L;
        long minutes = totalMinutes % 60L;
        if (days > 0)
        {
            return days + "d " + hours + "h";
        }
        if (hours > 0)
        {
            return hours + "h " + minutes + "m";
        }
        return minutes + "m";
    }
}
