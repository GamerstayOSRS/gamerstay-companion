package com.ironassistant;

import com.ironassistant.model.*;
import com.ironassistant.routines.*;
import java.util.*;
import javax.swing.*;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.timetracking.Tab;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static com.ironassistant.FarmingProtectionIntegrationTest.*;
import static com.ironassistant.routines.FarmingPatchSnapshot.State.*;

/** Mixed route, trip capacity and real plugin state transitions with a simulated inventory. */
public class MixedFarmTest
{
    private static final FarmingRunPreset MIX=FarmingRunPreset.treesAndHerbs(false);
    private static FarmingPatchSnapshot herb(String name)
    {
        return new FarmingPatchSnapshot(Tab.HERB,name,"Ranarr","",READY,new WorldPoint(3201,3201,0),"");
    }
    private static AccountSnapshot bag(int occupied)
    {
        AccountSnapshot a=new AccountSnapshot();
        a.bank=new ContainerSnapshot();
        for(int i=0;i<occupied;i++) a.inventory.add(item("Food",1));
        return a;
    }
    private static IronAssistantPlugin runner(AccountSnapshot a,List<FarmingPatchSnapshot> stops)
    {
        IronAssistantPlugin p=plugin(stops,item("Maple sapling",12),item("Ranarr seed",12),item("Ultracompost",12));
        set(p,"currentSnapshot",a);
        set(p,"clientThread",mock(ClientThread.class));
        set(p,"config",mock(IronAssistantConfig.class));
        doReturn("a").when(p).getPlanningProfile();
        doReturn(LazyFarming.Focus.EFFORT).when(p).farmFocus();
        doReturn(stops).when(p).getFarmingPatchSnapshots(MIX);
        return p;
    }

    @Test public void fullCircuitHasNoLazyCapAndOnlyAddsFruitWhenSelected()
    {
        FarmingPatchSnapshot guild=tree("Farming Guild",EMPTY);
        FarmingPatchSnapshot fruit=new FarmingPatchSnapshot(Tab.FRUIT_TREE,"Catherby","Apple","",READY,new WorldPoint(2813,3450,0),"");
        List<FarmingPatchSnapshot> patches=List.of(herb("Catherby"),tree("West",READY),tree("East",READY),
            herb("South"),tree("Later",GROWING),tree("Skip",READY),tree("Unknown",UNKNOWN),
            tree("Spare",EMPTY),guild,fruit,new FarmingPatchSnapshot(Tab.FLOWER,"Flower","", "",READY,new WorldPoint(2800,3450,0),""));
        List<FarmingPatchSnapshot> first=LazyFarming.treesAndHerbs(MIX,patches,guild,false,null,p->!p.getTitle().equals("Skip"));
        assertSame(guild,first.get(0));
        assertEquals(5,first.size());
        assertFalse(first.contains(fruit));
        List<FarmingPatchSnapshot> all=LazyFarming.treesAndHerbs(FarmingRunPreset.treesAndHerbs(true),patches,guild,true,null,
            p->!p.getTitle().equals("Skip"));
        assertEquals(7,all.size());
        assertTrue(all.contains(fruit));
        assertTrue(all.containsAll(first));
    }

    @Test public void stackedSeedsOneSpadeAndNotedPaymentsAreCountedOnce()
    {
        List<FarmingPatchSnapshot> stops=List.of(tree("West",READY),tree("East",READY),herb("A"),herb("B"));
        AccountSnapshot a=bag(14);
        IronAssistantPlugin p=runner(a,stops);
        LazyFarming.Plan plan=p.lazyPlan(MIX,stops,false);
        FarmTrip trip=p.farmTrip(plan,true);
        assertEquals(4,trip.count);
        assertEquals(6,trip.reserve);
        assertEquals(7,trip.pack.extraSlots); // Spade, dibber, one seed stack, two buckets and two saplings
        assertEquals(1,trip.paymentSlots);
        assertEquals(2,trip.prep.getProtectionPlan().totals.get(0).needed);
        a.inventory.add(item("Food",1));
        assertEquals(3,p.farmTrip(plan,true).count);
        assertEquals(4,p.farmTrip(plan,false).count);
        a.inventory.add(item("Ranarr seed",100));
        a.bank.items.add(item("Bottomless compost bucket",1));
        assertEquals(4,p.farmTrip(plan,true).count);
        ItemStackSnapshot notes=item("Oranges(5)",1);
        notes.noted=true;
        a.inventory.add(notes);
        FarmTrip topped=p.farmTrip(plan,true);
        assertEquals(4,topped.count);
        assertEquals(0,topped.paymentSlots);
        assertEquals(1,topped.pack.optionalShort);
    }

    @Test public void scheduledBankStopsGuidanceUntilRestockedAndPreservesSkippedCount() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            List<FarmingPatchSnapshot> stops=List.of(tree("West",READY),herb("East"));
            AccountSnapshot a=bag(20);
            IronAssistantPlugin p=runner(a,stops);
            LazyFarming.Plan plan=p.lazyPlan(MIX,stops,false);
            WorldPoint bank=new WorldPoint(2900,3400,0);
            set(p,"lastFarmBank",bank);
            IronAssistantConfig config=mock(IronAssistantConfig.class);
            when(config.showSceneDestination()).thenReturn(true);
            when(config.highlightTaskItems()).thenReturn(true);
            set(p,"config",config);
            p.beginReviewedRun(MIX,plan,true);
            assertTrue(p.getActiveFarmingRunState().bankNext());
            p.skipFarmingRouteStop();
            FarmingRunState pause=p.getActiveFarmingRunState();
            assertTrue(pause.isBanking());
            assertEquals(1,pause.getSkipped());
            assertEquals(0,pause.getCompleted());
            assertSame(stops.get(1),pause.getCurrentStop());
            assertEquals(bank,p.getActiveDestination());
            assertTrue(p.shouldHighlightItem("Ranarr seed"));
            assertEquals(2,p.getFarmBankTrip().freeUp);
            assertTrue(p.getFarmBankTrip().prep.getProtectionPlan().totals.isEmpty());
            p.checkActiveFarmingRoute();
            p.skipFarmingRouteStop();
            p.resumeFarm(true);
            assertSame(pause,p.getActiveFarmingRunState());
            a.inventory.clear();
            p.resumeFarm(false);
            assertSame(pause,p.getActiveFarmingRunState());
            for(String name:List.of("Spade","Seed dibber","Ultracompost","Ranarr seed")) a.inventory.add(item(name,1));
            p.resumeFarm(false);
            FarmingRunState resumed=p.getActiveFarmingRunState();
            assertFalse(resumed.isBanking());
            assertNull(p.getFarmBankTrip());
            assertEquals(2,resumed.getTripNumber());
            assertSame(plan.assignments.get(1),p.getActiveFarmingPlantingAssignment());
            assertEquals(stops.get(1).getDestination(),p.getActiveDestination());
            assertEquals(1,resumed.getSkipped());
            p.skipFarmingRouteStop();
            assertNull(p.getActiveFarmingRunState());
        });
    }

    @Test public void fullBagBlocksDepartureAndAnEarlyBankKeepsTheUnfinishedPatch() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            List<FarmingPatchSnapshot> stops=List.of(herb("A"),tree("West",READY));
            AccountSnapshot a=bag(28);
            IronAssistantPlugin p=runner(a,stops);
            LazyFarming.Plan plan=p.lazyPlan(MIX,stops,false);
            p.beginReviewedRun(MIX,plan,false);
            assertNull(p.getActiveFarmingRunState());
            a.inventory.clear();
            p.beginReviewedRun(MIX,plan,false);
            p.bankNow();
            assertNull(p.getActiveDestination());
            assertTrue(p.getActiveFarmingRunState().isBanking());
            p.resumeFarm(true);
            assertEquals(0,p.getActiveFarmingRunState().getCurrentIndex());
            assertSame(stops.get(0),p.getActiveFarmingRunState().getCurrentStop());
            p.bankNow();
            p.toggleFarmingRoute(MIX,false);
            assertNull(p.getActiveFarmingRunState());
            assertNull(p.getFarmBankTrip());
        });
    }

    @Test public void narrowSidebarSwitchesFromPrepToBankingWithoutSkipping() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            IronAssistantPlugin ui=FarmingRunLayoutTest.plugin(READY);
            AccountSnapshot a=bag(19);
            List<FarmingPatchSnapshot> stops=List.of(tree("West",READY),herb("East"));
            IronAssistantPlugin real=runner(a,stops);
            LazyFarming.Plan plan=real.lazyPlan(MIX,stops,false);
            FarmTrip first=real.farmTrip(plan,true);
            when(ui.getFarmingRunPresets()).thenReturn(new FarmingRunPreset[]{MIX});
            when(ui.isTimeTrackingActive()).thenReturn(true);
            when(ui.getFarmingPatchSnapshots(any(FarmingRunPreset.class))).thenReturn(stops);
            when(ui.lazyPlan(any(),anyList(),anyBoolean())).thenReturn(plan);
            when(ui.farmTrip(any(),anyBoolean())).thenReturn(first);
            IronAssistantPanel panel=new IronAssistantPanel(ui);
            try
            {
                FarmingRunLayoutTest.showRuns(panel);
                JTextArea action=FarmingRunLayoutTest.field(panel,"smartNextAction");
                JCheckBox fruit=FarmingRunLayoutTest.field(panel,"fruitTrees");
                assertTrue(action.getText().contains("then bank"));
                fruit.doClick(0);
                verify(ui,atLeastOnce()).getFarmingPatchSnapshots(argThat((FarmingRunPreset x)->x.contains(Tab.FRUIT_TREE)));
                FarmingRunState bank=new FarmingRunState(MIX,false,stops,0,0).depart(1,true).skip();
                when(ui.getActiveFarmingRunState()).thenReturn(bank);
                when(ui.getFarmBankTrip()).thenReturn(first);
                panel.refreshFarmingHub();
                assertFalse(fruit.isVisible());
                JButton resume=FarmingRunLayoutTest.field(panel,"smartGuideButton");
                JButton stop=FarmingRunLayoutTest.field(panel,"smartSkipButton");
                assertEquals("Resume",resume.getText());
                assertFalse(resume.isEnabled());
                assertEquals("Stop run",stop.getText());
                assertTrue(action.getText().contains("East"));
                JPanel list=FarmingRunLayoutTest.field(panel,"packNow");
                assertTrue(list.isVisible() && list.getComponentCount()>0);
                verify(ui,never()).skipFarmingRouteStop();
            }
            finally { panel.shutdown(); }
        });
    }
}
