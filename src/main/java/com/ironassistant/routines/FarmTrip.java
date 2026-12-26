package com.ironassistant.routines;

import java.util.List;
import java.util.function.IntFunction;
import net.runelite.client.plugins.timetracking.Tab;

/** A prefix of the reviewed route that fits alongside the player's own carried gear.
 * No yield is guaranteed: leave working room, then prompt to note produce as needed.
 */
public final class FarmTrip
{
    public final FarmingRunPrep prep;
    public final FarmPacking pack;
    public final int count, reserve, freeUp, paymentSlots;
    public final boolean split;

    private FarmTrip(FarmingRunPrep prep, FarmPacking.Stock snapshot, int count, int total,
        int reserve, boolean includePayments)
    {
        this.prep=prep;
        this.pack=new FarmPacking(prep,snapshot);
        this.count=count;
        this.reserve=reserve;
        this.split=count<total;
        paymentSlots=includePayments ? pack.paymentSlots : 0;
        freeUp=Math.max(0,pack.extraSlots+paymentSlots+reserve-pack.openSlots);
    }

    /** As the prefix grows, requirements and the peak working-space allowance never decrease.
     * Return one stop with an explicit deposit prompt if even that stop doesn't fit.
     */
    public static FarmTrip plan(List<FarmingPatchSnapshot> stops, FarmPacking.Stock account,
        boolean payments, IntFunction<FarmingRunPrep> supplies)
    {
        int n=stops.size();
        if (n==0 || account==null) return null;
        int[] space=new int[n+1];
        for (int i=0;i<n;i++)
        {
            FarmingPatchSnapshot p=stops.get(i);
            boolean harvest=p.getState()==FarmingPatchSnapshot.State.READY &&
                (p.getTab()==Tab.HERB || p.getTab()==Tab.FRUIT_TREE);
            space[i+1]=Math.max(space[i],harvest ? 6 : FarmingPlantingBudget.needsPlanting(p) ? 1 : 0);
        }
        int low=1, high=n;
        FarmTrip best=null;
        while (low<=high)
        {
            int k=high==n ? n : (low+high)/2;
            FarmTrip trial=new FarmTrip(supplies.apply(k),account,k,n,space[k],payments);
            if (trial.freeUp==0)
            {
                best=trial;
                low=k+1;
            }
            else
            {
                if (k==1) return trial;
                high=k-1;
            }
        }
        return best;
    }

    public String spaceHint()
    {
        if (freeUp>0) return "Deposit "+freeUp+" more item"+(freeUp==1 ? "" : "s")+" for room";
        String text=pack.openSlots+" free";
        if (reserve>0) text+=" · keep "+reserve+" clear";
        if (paymentSlots>0) text+="\n"+paymentSlots+" slot"+(paymentSlots==1 ? "" : "s")+" for noted payments";
        return text;
    }
}
