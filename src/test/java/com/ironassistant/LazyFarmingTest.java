package com.ironassistant;

import com.ironassistant.model.*;
import com.ironassistant.routines.*;
import java.util.*;
import javax.swing.*;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.timetracking.Tab;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static com.ironassistant.FarmingProtectionIntegrationTest.*;
import static com.ironassistant.routines.FarmingPatchSnapshot.State.*;
import static com.ironassistant.routines.LazyFarming.Focus.*;

public class LazyFarmingTest
{
    private static final FarmingRunPreset LAZY=FarmingRunPreset.of("lazy","Lazy Farming",Tab.TREE,Tab.HERB);
    private static FarmingPatchSnapshot herb(FarmingPatchSnapshot.State state,String compost)
    { return new FarmingPatchSnapshot(Tab.HERB,"Catherby","Ranarr","",state,new WorldPoint(2800,3460,0),compost); }
    private static FarmingPatchSnapshot ready(String name,String crop)
    { return new FarmingPatchSnapshot(Tab.TREE,name,crop,"",READY,new WorldPoint(3200,3200,0),""); }
    private static FarmPacking pack(AccountSnapshot a,FarmingRunPrepItem... items)
    { return new FarmPacking(new FarmingRunPrep(Tab.HERB,1,1,Arrays.asList(items),""),a); }
    private static FarmingRunPrepItem need(String name,int n)
    { return new FarmingRunPrepItem(name,name,n,n,true,""); }

    @Test public void focusLimitsAndExclusionsApplyBeforeRouteOrdering()
    {
        List<FarmingPatchSnapshot> input=List.of(ready("West","Maple"),ready("North","Magic"),herb(READY,""),
            herb(GROWING,""),herb(UNKNOWN,""),ready("South","Yew"),ready("Locked","Magic"),
            new FarmingPatchSnapshot(Tab.TREE,"No endpoint","Magic","",READY,null,""));
        List<FarmingPatchSnapshot> stops=LazyFarming.select(input,EFFORT,null,false,null,
            p->!p.getTitle().equals("Locked"),p->true);
        assertEquals(3,stops.size());
        assertEquals("North",stops.get(0).getTitle());
        assertEquals(List.of(input.get(2)),LazyFarming.select(input,SUPPLY,null,false,null,p->true,p->true));
        assertTrue(LazyFarming.select(input,CONTRACT,null,false,null,p->true,p->true).isEmpty());
        assertEquals(4,LazyFarming.select(input,XP,null,false,null,p->!p.getTitle().equals("Locked"),p->true).size());
        assertEquals(0,LazyFarming.treeXp(herb(READY,"")),0.001);
    }

    @Test public void contractKeepsLastSaplingAndDoesNotExpandWhenBanking()
    {
        FarmingPatchSnapshot guild=tree("Farming Guild",EMPTY);
        List<FarmingPatchSnapshot> patches=List.of(ready("Lumbridge","Maple"),guild);
        IronAssistantPlugin p=plugin(patches,item("Magic sapling",1),item("Maple sapling",1));
        doReturn("a").when(p).getPlanningProfile();
        doReturn(EFFORT).when(p).farmFocus();
        FarmingIntegrationService service=mock(FarmingIntegrationService.class);
        when(service.getContractName()).thenReturn("Magic tree");
        when(service.getContractSummary()).thenReturn("Active contract: Magic tree");
        when(service.getContractTab()).thenReturn(Tab.TREE);
        set(p,"farmingIntegrationService",service);
        LazyFarming.Plan plan=p.lazyPlan(LAZY,patches,false);
        assertSame(guild,plan.stops.get(0));
        assertTrue(plan.guild);
        assertEquals(3403,plan.potentialXp);
        assertEquals("Magic sapling",plan.assignments.get(0).getPlantingItem());
        assertEquals("Maple sapling",plan.assignments.get(1).getPlantingItem());
        FarmingRunPrep prep=p.lazyPrep(plan);
        assertEquals(2,prep.getProtectionPlan().totals.size());
        List<FarmingPatchSnapshot> more=List.of(guild,patches.get(0),ready("Falador","Magic"));
        assertTrue(plan.canKeep(p.lazyPlan(LAZY,more,false),more,i->true));
        assertFalse(plan.canKeep(plan,more,i->i!=guild));
        doReturn("b").when(p).getPlanningProfile();
        assertFalse(plan.canKeep(p.lazyPlan(LAZY,more,false),more,i->true));
    }

    @Test public void focusIsBoundToProfile()
    {
        IronAssistantPlugin p=spy(new IronAssistantPlugin());
        ConfigManager c=mock(ConfigManager.class);
        set(p,"profileConfig",c);
        doReturn("a").when(p).getPlanningProfile();
        when(c.getConfiguration("ironassistant","a","farmFocus")).thenReturn("SUPPLY");
        assertEquals(SUPPLY,p.farmFocus());
        p.saveFarmFocus("a",XP);
        verify(c).setConfiguration("ironassistant","a","farmFocus","XP");
        doReturn("b").when(p).getPlanningProfile();
        assertEquals(EFFORT,p.farmFocus());
        try { p.saveFarmFocus("a",BALANCED); fail("Stale control should be rejected"); }
        catch (IllegalStateException expected) { }
    }

    @Test public void withdrawalsEquipmentNotesAndGroupAreDistinct()
    {
        AccountSnapshot a=new AccountSnapshot();
        a.equipment.add(item("Magic secateurs",1));
        ItemStackSnapshot note=item("Maple sapling",3); note.noted=true;
        a.inventory.add(note);
        a.bank=new ContainerSnapshot(); a.bank.items.add(item("Maple sapling",1));
        a.groupStorage=new ContainerSnapshot(); a.groupStorage.items.add(item("Maple sapling",2));
        FarmingRunPrepItem[] needs={need("Maple sapling",3),need("Magic secateurs",1)};
        FarmPacking before=pack(a,needs);
        assertEquals("0 / 3   ·   Bank 1 + Group 2",before.lines.get(0).label());
        assertFalse(before.ready());
        assertEquals(3,before.extraSlots);
        assertEquals(List.of("maple sapling"),before.highlights);
        for (int i=0;i<3;i++) a.inventory.add(item("Maple sapling",1));
        FarmPacking after=pack(a,needs);
        assertTrue(after.ready()); assertTrue(after.highlights.isEmpty());
        assertEquals(24,after.openSlots);
    }

    @Test public void mixedCompostDoesNotAssumeBucketCharges()
    {
        AccountSnapshot a=new AccountSnapshot();
        a.inventory.add(item("Bottomless compost bucket",1));
        a.inventory.add(item("Ultracompost",1));
        FarmPacking mixed=pack(a,need("Compost",3));
        assertFalse(mixed.ready());
        assertTrue(mixed.lines.get(0).label().contains("2 charges"));
        a.inventory.add(item("Supercompost",1)); a.inventory.add(item("Compost",1));
        assertTrue(pack(a,need("Compost",3)).ready());
    }

    @Test public void newCropAndCompostNeedEvidenceAtThePatch()
    {
        FarmingPatchSnapshot initial=herb(READY,"Ultracompost");
        FarmingPlantingAssignment seed=new FarmingPlantingAssignment(Tab.HERB,"Catherby","Ranarr seed","Ranarr",1,true,false);
        assertFalse(FarmStep.observe(initial,herb(GROWING,"Compost"),seed,true,false,true,false).done);
        assertTrue(FarmStep.observe(initial,initial,seed,true,true,false,true).prompt.contains("full"));
        FarmStep empty=FarmStep.observe(initial,herb(EMPTY,""),seed,true,true,false,false);
        assertFalse(empty.done); assertTrue(empty.highlights("Supercompost"));
        assertTrue(FarmStep.observe(initial,herb(EMPTY,"Compost"),seed,true,true,false,false).highlights("Ranarr seed"));
        assertFalse(FarmStep.observe(initial,herb(GROWING,""),seed,true,true,true,false).done);
        assertTrue(FarmStep.observe(initial,herb(GROWING,"Compost"),seed,true,true,true,false).done);
        assertFalse(FarmStep.observe(initial,herb(UNKNOWN,""),seed,false,false,false,false).done);
        assertTrue(FarmStep.observe(herb(DISEASED,""),herb(GROWING,""),null,true,true,true,false).done);
    }

    @Test public void skipsDoNotCountAsCompletions()
    {
        FarmingRunState run=new FarmingRunState(LAZY,false,List.of(herb(READY,""),ready("West","Oak"),ready("North","Magic")),0,1000);
        run=run.skip().withCurrentIndex(2);
        assertEquals(1,run.getCompleted()); assertEquals(1,run.getSkipped());
        assertEquals("North",run.getCurrentStop().getTitle());
    }

    @Test public void narrowBankViewKeepsReviewedStopsUntilDeparture() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            IronAssistantPlugin p=FarmingRunLayoutTest.plugin(READY);
            when(p.getFarmingRunPresets()).thenReturn(new FarmingRunPreset[]{LAZY});
            FarmingPatchSnapshot first=ready("West","Maple"), second=ready("East","Oak");
            List<FarmingPatchSnapshot> one=List.of(first), both=List.of(first,second);
            LazyFarming.Plan reviewed=new LazyFarming.Plan("a",EFFORT,"",false,one,List.of(),false);
            LazyFarming.Plan expanded=new LazyFarming.Plan("a",EFFORT,"",false,both,List.of(),false);
            when(p.getFarmingPatchSnapshots(LAZY)).thenReturn(one);
            when(p.lazyPlan(eq(LAZY),anyList(),anyBoolean())).thenReturn(reviewed);
            FarmingRunPrep prep=new FarmingRunPrep(Tab.TREE,1,1,List.of(need("Maple sapling",1)),"");
            AccountSnapshot a=new AccountSnapshot();
            when(p.lazyPrep(reviewed)).thenReturn(prep);
            when(p.farmPacking(prep)).thenAnswer(i->new FarmPacking(prep,a));
            doAnswer(i->{when(p.isFarmingPrepFocusActive()).thenReturn(true);return null;})
                .when(p).toggleFarmingPrepFocus(prep);
            IronAssistantPanel panel=new IronAssistantPanel(p);
            try
            {
                JTabbedPane tabs=FarmingRunLayoutTest.field(panel,"tabs");
                tabs.setSelectedIndex(1);
                JButton bank=FarmingRunLayoutTest.field(panel,"bankMode");
                JButton go=FarmingRunLayoutTest.field(panel,"smartGuideButton");
                JPanel remaining=FarmingRunLayoutTest.field(panel,"packNow");
                panel.setSize(225,620);
                for(int i=0;i<6;i++) FarmingRunLayoutTest.layout(panel);
                assertTrue(bank.getWidth()>0 && bank.getHeight()>=22);
                bank.doClick(0);
                assertTrue(remaining.isVisible() && remaining.getComponentCount()>0);
                a.inventory.add(item("Maple sapling",1));
                when(p.getFarmingPatchSnapshots(LAZY)).thenReturn(both);
                when(p.lazyPlan(eq(LAZY),anyList(),anyBoolean())).thenReturn(expanded);
                panel.refreshFarmingHub();
                assertEquals(0,remaining.getComponentCount());
                assertEquals("Depart",go.getText());
                go.doClick(0);
                verify(p).beginLazyRun(LAZY,reviewed);
            }
            finally { panel.shutdown(); }
        });
    }
}
