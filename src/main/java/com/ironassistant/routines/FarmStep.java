package com.ironassistant.routines;

import java.util.*;
import net.runelite.client.plugins.timetracking.Tab;
import static com.ironassistant.routines.FarmingPatchSnapshot.State;

/** Observed phase of a single stop. Never infer harvesting or payment from an XP drop. */
public final class FarmStep
{
    public final FarmingPatchSnapshot stop;
    public final String prompt;
    public final boolean done, planted, atPatch;
    private final Set<String> highlight;

    private FarmStep(FarmingPatchSnapshot stop,String prompt,boolean atPatch,boolean done,boolean planted,String... highlights)
    {
        this.stop=stop;
        this.prompt=prompt;
        this.atPatch=atPatch;
        this.done=done;
        this.planted=planted;
        this.highlight=new HashSet<>(Arrays.asList(highlights));
    }

    public boolean highlights(String name) { return highlight.contains(FarmPacking.normalize(name)); }

    private static FarmStep compost(FarmingPatchSnapshot p,boolean planted,boolean near)
    {
        return new FarmStep(p,planted ? "Planted · add compost" : "Add compost, then plant",near,false,planted,
            "compost","supercompost","ultracompost","bottomless compost bucket");
    }

    public static FarmStep observe(FarmingPatchSnapshot p,FarmingPatchSnapshot live,
        FarmingPlantingAssignment assigned,boolean exact,boolean near,boolean growing,boolean full)
    {
        if (exact && !near) return new FarmStep(p,"Travel to "+p.getTitle(),false,false,false);
        if (live==null || live.getState()==State.UNKNOWN)
            return new FarmStep(p,"Check patch · state unknown",false,false,false);
        Tab tab=p.getTab();
        boolean compost=tab==Tab.HERB || tab==Tab.ALLOTMENT || tab==Tab.FLOWER;
        boolean cure=p.getState()==State.DISEASED;
        String item=assigned==null ? "" : FarmPacking.normalize(assigned.getPlantingItem());
        switch (live.getState())
        {
            case DISEASED:
                if (tab==Tab.TREE || tab==Tab.FRUIT_TREE)
                    return new FarmStep(p,"Prune the tree",near,false,false,"secateurs","magic secateurs");
                return new FarmStep(p,"Cure crop",near,false,false,"plant cure");
            case DEAD: return new FarmStep(p,"Clear the dead crop",near,false,false,"spade");
            case READY:
                if (cure) return new FarmStep(p,"Crop healthy",near,true,false);
                if (live.isHealthChecked()) return new FarmStep(p,
                    tab==Tab.TREE ? "Checked · replace or skip" : "Checked · harvest, replace or skip",near,false,false);
                if (full && (tab==Tab.HERB || tab==Tab.ALLOTMENT))
                    return new FarmStep(p,"Inventory full · note produce or bank",near,false,false);
                String prompt=tab==Tab.TREE || tab==Tab.FRUIT_TREE ? "Check health · harvest or replace"
                    : tab==Tab.BUSH ? "Harvest berries" : tab==Tab.SPECIAL ? "Check health / harvest" : "Harvest crop";
                return new FarmStep(p,prompt,near,false,false,"magic secateurs");
            case EMPTY:
                if (cure) return new FarmStep(p,"Patch empty · review or skip",near,false,false);
                if (live.needsRake()) return new FarmStep(p,"Rake weeds",near,false,false,"rake");
                if (compost && !live.hasCompostDetected()) return compost(p,false,near);
                return new FarmStep(p,item.isEmpty() ? "Plant the patch" : "Plant "+assigned.getPlantingItem(),
                    near,false,false,item,item.endsWith("sapling") ? "spade" : "seed dibber");
            default:
                if (!growing) return new FarmStep(p,"Check patch state",near,false,false);
                if (!cure && exact && compost && !live.hasCompostDetected()) return compost(p,true,near);
                return new FarmStep(p,cure ? "Crop healthy" : "Growing · stop confirmed",near,true,!cure);
        }
    }
}
