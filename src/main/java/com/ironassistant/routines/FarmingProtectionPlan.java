package com.ironassistant.routines;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/** A detached payment list for proposed plantings, or the remaining active route. */
public final class FarmingProtectionPlan
{
    public static final class TreeGroup
    {
        public final FarmingProtectionPayment.Payment payment;
        public final String plantingItem;
        public final boolean special;
        public final int trees, missingSaplings;
        private TreeGroup(FarmingProtectionPayment.Payment payment, FarmingPlantingAssignment assignment, int trees, int missingSaplings)
        {
            this.payment = payment;
            plantingItem = assignment.getPlantingItem();
            special = assignment.getTab() == net.runelite.client.plugins.timetracking.Tab.SPECIAL;
            this.trees = trees;
            this.missingSaplings = missingSaplings;
        }
    }
    public static final class Total
    {
        public final FarmingProtectionPayment.Ingredient ingredient;
        public final int needed, owned;
        private Total(FarmingProtectionPayment.Ingredient ingredient, int needed, int owned)
        { this.ingredient = ingredient; this.needed = needed; this.owned = Math.max(0,owned); }
        public int missing() { return Math.max(0,needed-owned); }
    }
    public final List<TreeGroup> trees;
    public final List<Total> totals;
    public final boolean planningAhead, active;
    private FarmingProtectionPlan(List<TreeGroup> trees, List<Total> totals, boolean planningAhead, boolean active)
    { this.trees=Collections.unmodifiableList(trees); this.totals=Collections.unmodifiableList(totals); this.planningAhead=planningAhead; this.active=active; }
    public static FarmingProtectionPlan build(List<FarmingPatchSnapshot> patches, List<FarmingPlantingAssignment> assignments,
        boolean planningAhead, boolean active, ToIntFunction<String> owned)
    {
        Map<String,TreeGroup> groups=new LinkedHashMap<>();
        for(int i=0;i<Math.min(patches.size(),assignments.size());i++)
        {
            FarmingPatchSnapshot patch=patches.get(i); FarmingPlantingAssignment assignment=assignments.get(i);
            if(patch==null || assignment==null || assignment.getQuantity()<=0)continue;
            if(!planningAhead && !FarmingPlantingBudget.needsPlanting(patch))continue;
            if(patch.getState()==FarmingPatchSnapshot.State.DISEASED)continue;
            FarmingProtectionPayment.Payment payment=FarmingProtectionPayment.lookup(assignment.getCropName());
            if(payment==null)continue;
            if ((payment.crop.equals("Spirit tree") || payment.crop.equals("Redwood tree"))
                && !FarmingPlantingBudget.needsPlanting(patch)) continue;
            TreeGroup previous=groups.get(payment.crop);
            groups.put(payment.crop,new TreeGroup(payment,assignment,previous==null?1:previous.trees+1,
                (previous==null?0:previous.missingSaplings)+(assignment.isAvailable()?0:1)));
        }
        Map<String,Total> totals=new LinkedHashMap<>();
        for(TreeGroup group:groups.values())for(FarmingProtectionPayment.Ingredient ingredient:group.payment.ingredients)
        {
            Total previous=totals.get(ingredient.itemName);
            int amount=Math.toIntExact((long)ingredient.quantity*group.trees+(previous==null?0:previous.needed));
            totals.put(ingredient.itemName,new Total(ingredient,amount,owned.applyAsInt(ingredient.itemName)));
        }
        return new FarmingProtectionPlan(new ArrayList<>(groups.values()),new ArrayList<>(totals.values()),planningAhead,active);
    }
}
