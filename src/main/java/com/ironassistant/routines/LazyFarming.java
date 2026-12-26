package com.ironassistant.routines;

import java.util.*;
import java.util.function.Predicate;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.timetracking.Tab;
import static com.ironassistant.routines.FarmingPatchSnapshot.State;

/** Select a limited circuit before assigning finite seed stock. Travel time is a planning allowance. */
public final class LazyFarming
{
    public static final String ID = "lazy";
    public enum Focus
    {
        EFFORT("Minimum effort",3), XP("Maximum XP",12), SUPPLY("Ironman supplies",8),
        CONTRACT("Contracts",1), BALANCED("Balanced",6);
        public final String label;
        public final int limit;
        Focus(String label,int limit) { this.label=label; this.limit=limit; }
        @Override public String toString() { return label; }
    }

    public static final class Plan
    {
        public final String profile, contract;
        public final Focus focus;
        public final List<FarmingPatchSnapshot> stops;
        public final List<FarmingPlantingAssignment> assignments;
        public final boolean includeEmpty;
        public final int minutes, potentialXp;
        public final boolean guild;
        public Plan(String profile, Focus focus, String contract, boolean includeEmpty,
                    List<FarmingPatchSnapshot> stops, List<FarmingPlantingAssignment> assignments, boolean guild)
        {
            this.profile=profile;
            this.focus=focus;
            this.contract=contract;
            this.includeEmpty=includeEmpty;
            this.stops=List.copyOf(stops);
            this.assignments=List.copyOf(assignments);
            this.guild=guild;
            double xp=0;
            int seconds=0;
            WorldPoint last=null;
            for (FarmingPatchSnapshot p:stops)
            {
                xp+=treeXp(p);
                seconds+=work(p)+(near(last,p.getDestination()) ? 10 : 45);
                last=p.getDestination();
            }
            minutes=(seconds+59)/60;
            potentialXp=(int)Math.round(xp);
        }

        public Plan first(int n)
        {
            if (n==stops.size()) return this;
            return new Plan(profile,focus,contract,includeEmpty,stops.subList(0,n),assignments.subList(0,n),guild);
        }

        public boolean canKeep(Plan next,List<FarmingPatchSnapshot> latest,Predicate<FarmingPatchSnapshot> allowed)
        {
            if (next==null || !profile.equals(next.profile) || focus!=next.focus || includeEmpty!=next.includeEmpty ||
                !Objects.equals(contract,next.contract) || stops.isEmpty()) return false;
            for (FarmingPatchSnapshot p:stops)
                if (!allowed.test(p) || latest.stream().noneMatch(q->q.getTab()==p.getTab() &&
                    q.getTitle().equals(p.getTitle()) && p.getState()==q.getState() && p.isHealthChecked()==q.isHealthChecked() && Objects.equals(p.getCrop(),q.getCrop()))) return false;
            return true;
        }

        public String summary()
        {
            return stops.size()+(stops.size()==1 ? " stop" : " stops")+"  ·  ~"+minutes+" min"+(guild ? "  ·  Contract" : "");
        }

        public String reason()
        {
            if (potentialXp>0) return String.format(Locale.US,"Up to %,d tree check XP",potentialXp);
            if (guild) return "Guild contract first";
            if (focus==Focus.SUPPLY) return "Herbs & allotments";
            if (focus==Focus.EFFORT) return "Quick stops first";
            return "Ready patches first";
        }
    }

    // OSRS Wiki Farming training: checking XP, excluding planting and variable yields.
    private static final Map<String,Double> TREE_XP=Map.ofEntries(
        Map.entry("oak",467.3),Map.entry("willow",1456.5),Map.entry("maple",3403.4),
        Map.entry("yew",7069.9),Map.entry("magic",13768.3),Map.entry("apple",1199.5),
        Map.entry("banana",1750.5),Map.entry("orange",2470.2),Map.entry("curry",2906.9),
        Map.entry("pineapple",4605.7),Map.entry("papaya",6146.4),Map.entry("palm",10150.1),
        Map.entry("dragonfruit",17335.0));

    public static double treeXp(FarmingPatchSnapshot p)
    {
        if (p.getState()!=State.READY || p.isHealthChecked() || p.getCrop()==null ||
            (p.getTab()!=Tab.TREE && p.getTab()!=Tab.FRUIT_TREE)) return 0;
        return TREE_XP.getOrDefault(p.getCrop().toLowerCase(Locale.ROOT).replace(" tree","").trim(),0.0);
    }

    private static boolean near(WorldPoint a,WorldPoint b)
    {
        return a!=null && b!=null && a.distanceTo(b)<=45;
    }

    private static int work(FarmingPatchSnapshot p)
    {
        if (p.getState()==State.DISEASED) return 10;
        if (p.getTab()==Tab.ALLOTMENT) return 55;
        if (p.getTab()==Tab.HERB || p.getTab()==Tab.FRUIT_TREE) return 35;
        return 25;
    }

    private static double score(FarmingPatchSnapshot p,Focus focus,WorldPoint origin,boolean stocked)
    {
        double score=treeXp(p);
        if (score==0)
        {
            score=p.getTab()==Tab.HERB ? 700 : p.getTab()==Tab.ALLOTMENT ? 450 : 200;
            if (p.getState()==State.DISEASED) score=500;
            if (p.getState()==State.DEAD || p.getState()==State.EMPTY) score=90;
        }
        if (focus==Focus.XP) return treeXp(p)>0 ? 10000+score : score;
        if (focus==Focus.BALANCED) score=Math.min(score,900);
        if (focus==Focus.EFFORT) score=score*70/(work(p)+(near(origin,p.getDestination()) ? 10 : 45));
        if (focus==Focus.SUPPLY && p.getTab()==Tab.HERB) score+=800;
        return score+(stocked ? 0 : -5000)+(near(origin,p.getDestination()) ? 250 : 0);
    }

    /** An uncapped circuit, keeping the Guild reservation ahead of ordinary plantings. */
    public static List<FarmingPatchSnapshot> treesAndHerbs(FarmingRunPreset preset,
        List<FarmingPatchSnapshot> patches, FarmingPatchSnapshot contract, boolean includeEmpty,
        WorldPoint origin, Predicate<FarmingPatchSnapshot> accessible)
    {
        List<FarmingPatchSnapshot> route=new ArrayList<>(), rest=new ArrayList<>();
        for (FarmingPatchSnapshot p:patches)
        {
            if (!preset.contains(p.getTab()) || p.getDestination()==null || !accessible.test(p)) continue;
            if (p==contract && p.isActionable(true)) route.add(p);
            else if (p.isActionable(includeEmpty)) rest.add(p);
        }
        route.addAll(FarmingIntegrationService.order(rest,route.isEmpty() ? origin : contract.getDestination()));
        return List.copyOf(route);
    }

    public static List<FarmingPatchSnapshot> select(List<FarmingPatchSnapshot> patches, Focus focus,
        FarmingPatchSnapshot contract, boolean includeEmpty, WorldPoint origin,
        Predicate<FarmingPatchSnapshot> accessible, Predicate<FarmingPatchSnapshot> stocked)
    {
        List<FarmingPatchSnapshot> result=new ArrayList<>(), candidates=new ArrayList<>();
        Map<FarmingPatchSnapshot,Double> scores=new HashMap<>();
        for (FarmingPatchSnapshot p:patches)
        {
            if (p.getDestination()==null || !accessible.test(p)) continue;
            if (p==contract && p.isActionable(true)) { result.add(p); continue; }
            if (focus==Focus.CONTRACT || !p.isActionable(includeEmpty)) continue;
            if (p.isHealthChecked() && (focus==Focus.EFFORT || focus==Focus.XP)) continue;
            if (focus==Focus.SUPPLY && p.getTab()!=Tab.HERB && p.getTab()!=Tab.ALLOTMENT) continue;
            boolean hasStock=!FarmingPlantingBudget.needsPlanting(p) || stocked.test(p);
            scores.put(p,score(p,focus,origin,hasStock));
            candidates.add(p);
        }
        candidates.sort(Comparator.comparingDouble((FarmingPatchSnapshot p)->scores.get(p)).reversed());
        List<FarmingPatchSnapshot> selected=candidates.subList(0, Math.min(candidates.size(),focus.limit-result.size()));
        result.addAll(FarmingIntegrationService.order(selected,result.isEmpty() ? origin : contract.getDestination()));
        return Collections.unmodifiableList(result);
    }

    private LazyFarming() {}
}
