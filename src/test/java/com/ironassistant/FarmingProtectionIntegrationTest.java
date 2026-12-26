package com.ironassistant;

import com.ironassistant.model.*;
import com.ironassistant.routines.*;
import java.util.*;
import java.lang.reflect.Field;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.timetracking.Tab;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class FarmingProtectionIntegrationTest
{
    static final FarmingRunPreset TREES = FarmingRunPreset.single(Tab.TREE, "Tree run");
    static FarmingPatchSnapshot tree(String name, FarmingPatchSnapshot.State state)
    { return new FarmingPatchSnapshot(Tab.TREE, name, "Tree", "", state, new WorldPoint(3200,3200,0), ""); }
    static void set(Object target, String name, Object value)
    {
        try { Field f = IronAssistantPlugin.class.getDeclaredField(name); f.setAccessible(true); f.set(target,value); }
        catch(ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }
    static IronAssistantPlugin plugin(List<FarmingPatchSnapshot> patches, ItemStackSnapshot... stock)
    {
        IronAssistantPlugin plugin = spy(new IronAssistantPlugin());
        FarmingIntegrationService service = mock(FarmingIntegrationService.class);
        when(service.getContractName()).thenReturn(""); when(service.getContractSummary()).thenReturn("None active");
        set(plugin,"farmingIntegrationService",service);
        set(plugin,"farmingPlantingRecommendationService",new FarmingPlantingRecommendationService());
        set(plugin,"farmingAccessProfile",new FarmingAccessProfile(99,99,99,true,Collections.emptySet(),Collections.emptySet()));
        ContainerSnapshot bank = new ContainerSnapshot(); bank.items.addAll(Arrays.asList(stock)); set(plugin,"bankCache",bank);
        doReturn(patches).when(plugin).getFarmingPatchSnapshots(TREES);
        doReturn(null).when(plugin).getFarmingAccessBlockReason(any());
        return plugin;
    }
    static ItemStackSnapshot item(String name, int count) { return new ItemStackSnapshot(0,0,name,count); }
    @Test public void mixedSaplingsUseActualStockAndCuringDoesNotConsumeSaplings()
    {
        List<FarmingPatchSnapshot> patches = Arrays.asList(tree("Lumbridge",FarmingPatchSnapshot.State.DISEASED),
            tree("Varrock",FarmingPatchSnapshot.State.READY),tree("Falador",FarmingPatchSnapshot.State.READY));
        IronAssistantPlugin p = plugin(patches,item("Maple sapling",1),item("Willow sapling",1),item("Oranges(5)",1));
        FarmingProtectionPlan plan = p.getFarmingProtectionPlan(TREES,patches,false);
        assertEquals(2,plan.trees.size()); assertEquals("Maple tree",plan.trees.get(0).payment.crop);
        assertEquals("Willow tree",plan.trees.get(1).payment.crop); assertEquals(0,plan.trees.get(0).missingSaplings);
        assertEquals(1,plan.totals.get(0).owned);
    }
    @Test public void lockedExcludedAndUnmappedPatchesDoNotAddPayments()
    {
        FarmingPatchSnapshot allowed = tree("Lumbridge",FarmingPatchSnapshot.State.READY);
        FarmingPatchSnapshot locked = tree("Locked",FarmingPatchSnapshot.State.READY);
        FarmingPatchSnapshot excluded = tree("Excluded",FarmingPatchSnapshot.State.READY);
        FarmingPatchSnapshot unmapped = new FarmingPatchSnapshot(Tab.TREE,"Unmapped","Tree","",FarmingPatchSnapshot.State.READY,null,"");
        List<FarmingPatchSnapshot> patches = Arrays.asList(allowed,locked,excluded,unmapped);
        IronAssistantPlugin p = plugin(patches,item("Maple sapling",10));
        doReturn("Locked").when(p).getFarmingAccessBlockReason(locked); doReturn(false).when(p).isFarmingPatchIncluded(excluded);
        FarmingProtectionPlan plan = p.getFarmingProtectionPlan(TREES,patches,false);
        assertEquals(1,plan.trees.get(0).trees); assertEquals(1,plan.totals.get(0).needed);
    }
    @Test public void activeRouteOnlyCountsRemainingAssignedPlantings()
    {
        List<FarmingPatchSnapshot> patches = Arrays.asList(tree("Done",FarmingPatchSnapshot.State.READY),tree("Next",FarmingPatchSnapshot.State.READY));
        IronAssistantPlugin p = plugin(patches,item("Apples(5)",2));
        set(p,"activeFarmingRun",new FarmingRunState(TREES,false,patches,1,0));
        set(p,"activeFarmingPlantingAssignments",Arrays.asList(
            new FarmingPlantingAssignment(Tab.TREE,"Done","Magic sapling","Magic",1,true,false),
            new FarmingPlantingAssignment(Tab.TREE,"Next","Willow sapling","Willow",1,true,false)));
        FarmingProtectionPlan plan = p.getFarmingProtectionPlan(TREES,patches,false);
        assertTrue(plan.active); assertEquals(1,plan.trees.size()); assertEquals("Apples(5)",plan.totals.get(0).ingredient.itemName);
        assertEquals(1,plan.totals.get(0).needed); assertEquals("1 × full apple basket",p.getActiveFarmingProtectionPayment());
    }
    @Test public void futureCircuitIsLabelledAndMissingPaymentsStayOptional()
    {
        List<FarmingPatchSnapshot> patches = Collections.singletonList(tree("Varrock",FarmingPatchSnapshot.State.GROWING));
        IronAssistantPlugin p = plugin(patches,item("Maple sapling",1),item("Spade",1),item("Ultracompost",1));
        FarmingRunPrep prep = p.getFarmingRunPrep(TREES,patches,false);
        assertTrue(prep.getProtectionPlan().planningAhead); assertEquals(1,prep.getProtectionPlan().totals.get(0).missing());
        assertTrue(prep.isReady());
        assertTrue(prep.getItems().stream().anyMatch(i -> i.getMatcher().equals("Oranges(5)") && !i.isRequired()));
    }
    @Test public void contractKeepsItsSaplingAndAddsItsOwnPayment()
    {
        List<FarmingPatchSnapshot> patches = Arrays.asList(tree("Varrock",FarmingPatchSnapshot.State.READY),tree("Farming Guild",FarmingPatchSnapshot.State.EMPTY));
        IronAssistantPlugin p = plugin(patches,item("Magic sapling",1),item("Maple sapling",1));
        FarmingIntegrationService service = mock(FarmingIntegrationService.class);
        when(service.getContractName()).thenReturn("Magic tree"); when(service.getContractTab()).thenReturn(Tab.TREE);
        set(p,"farmingIntegrationService",service);
        FarmingProtectionPlan plan = p.getFarmingProtectionPlan(TREES,patches,true);
        assertEquals(2,plan.trees.size()); assertEquals("Maple tree",plan.trees.get(0).payment.crop);
        assertEquals("Magic tree",plan.trees.get(1).payment.crop); assertEquals(0,plan.trees.get(1).missingSaplings);
        assertEquals(25,plan.totals.get(1).needed);
    }
}
