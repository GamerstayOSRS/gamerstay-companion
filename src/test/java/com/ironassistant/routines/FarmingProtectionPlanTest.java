package com.ironassistant.routines;

import java.util.*;
import net.runelite.client.plugins.timetracking.Tab;
import org.junit.Test;
import static org.junit.Assert.*;

public class FarmingProtectionPlanTest
{
    private static FarmingPatchSnapshot patch(String crop, FarmingPatchSnapshot.State state)
    { return new FarmingPatchSnapshot(Tab.SPECIAL, crop + " patch", crop, "", state, null, ""); }
    private static FarmingPlantingAssignment plant(String crop, boolean available)
    { return new FarmingPlantingAssignment(Tab.SPECIAL, "Patch", crop + " sapling", crop, 1, available, false); }
    private static FarmingProtectionPlan plan(String... crops)
    {
        List<FarmingPatchSnapshot> patches = new ArrayList<>();
        List<FarmingPlantingAssignment> assignments = new ArrayList<>();
        for (String crop : crops) { patches.add(patch(crop, FarmingPatchSnapshot.State.EMPTY)); assignments.add(plant(crop, true)); }
        return FarmingProtectionPlan.build(patches, assignments, false, false, item -> 0);
    }
    @Test public void differentTreesShareOnePackingTotalForTheSameIngredient()
    {
        FarmingProtectionPlan p = plan("Magic", "Dragonfruit", "Dragonfruit", "Willow", "Banana", "Banana");
        assertEquals(4, p.trees.size()); assertEquals(2, p.totals.size());
        assertEquals("Coconut", p.totals.get(0).ingredient.itemName); assertEquals(55, p.totals.get(0).needed);
        assertEquals("Apples(5)", p.totals.get(1).ingredient.itemName); assertEquals(9, p.totals.get(1).needed);
    }
    @Test public void fullBasketsAreCountedAsBasketsRatherThanLooseFruit()
    {
        Map<String,Integer> bank = new HashMap<>();
        bank.put("Apples", 1000); bank.put("Apples(4)", 40); bank.put("Apples(5)", 3);
        FarmingProtectionPlan p = FarmingProtectionPlan.build(Collections.singletonList(patch("Banana", FarmingPatchSnapshot.State.EMPTY)),
            Collections.singletonList(plant("Banana", true)), false, false, name -> bank.getOrDefault(name, 0));
        assertEquals(4, p.totals.get(0).needed); assertEquals(3, p.totals.get(0).owned); assertEquals(1, p.totals.get(0).missing());
        assertTrue(p.totals.get(0).ingredient.basket);
    }
    @Test public void compoundSpiritPaymentMultipliesEveryIngredient()
    {
        FarmingProtectionPlan p = plan("Spirit", "Spirit");
        assertEquals(3, p.totals.size());
        assertEquals(10, p.totals.get(0).needed); assertEquals(2, p.totals.get(1).needed); assertEquals(2, p.totals.get(2).needed);
    }
    @Test public void unknownCropsAreNotPresentedAsFreeAndCrystalIsExplicitlyFree()
    {
        FarmingProtectionPlan p = plan("Unknown crop", "Crystal");
        assertEquals(1, p.trees.size()); assertTrue(p.trees.get(0).payment.isFree()); assertTrue(p.totals.isEmpty());
        assertNull(FarmingProtectionPayment.lookup("Unknown crop"));
        assertNotNull(FarmingProtectionPayment.lookup(" Maple tree seed "));
        assertNotNull(FarmingProtectionPayment.lookup("Crystal acorn"));
    }
    @Test public void curingAndPersistentHealthyTreesDoNotNeedAnotherPayment()
    {
        List<FarmingPatchSnapshot> patches = Arrays.asList(patch("Magic", FarmingPatchSnapshot.State.DISEASED),
            patch("Spirit", FarmingPatchSnapshot.State.READY), patch("Redwood", FarmingPatchSnapshot.State.GROWING));
        List<FarmingPlantingAssignment> assignments = Arrays.asList(plant("Magic", true), plant("Spirit", true), plant("Redwood", true));
        assertTrue(FarmingProtectionPlan.build(patches, assignments, false, false, n -> 0).trees.isEmpty());
        assertTrue(FarmingProtectionPlan.build(patches, assignments, true, false, n -> 0).trees.isEmpty());
    }
    @Test public void futureCircuitIncludesGrowingReplaceableTreesAndMarksMissingSaplings()
    {
        List<FarmingPatchSnapshot> patches = Collections.singletonList(patch("Calquat", FarmingPatchSnapshot.State.GROWING));
        List<FarmingPlantingAssignment> assignments = Collections.singletonList(plant("Calquat", false));
        assertTrue(FarmingProtectionPlan.build(patches, assignments, false, false, n -> 0).trees.isEmpty());
        FarmingProtectionPlan p = FarmingProtectionPlan.build(patches, assignments, true, false, n -> 0);
        assertTrue(p.planningAhead); assertEquals(1, p.trees.get(0).missingSaplings); assertEquals(8, p.totals.get(0).needed);
    }
    @Test public void readyHardwoodTreesAreIncludedWhenPlanningAReplacement()
    {
        List<FarmingPatchSnapshot> patches = Collections.singletonList(patch("Mahogany", FarmingPatchSnapshot.State.READY));
        List<FarmingPlantingAssignment> assignments = Collections.singletonList(plant("Mahogany", true));
        assertEquals(Long.valueOf(1), FarmingPlantingBudget.quantities(patches, assignments).get("Mahogany sapling"));
        assertEquals(25, FarmingProtectionPlan.build(patches, assignments, false, false, n -> 0).totals.get(0).needed);
    }
}
