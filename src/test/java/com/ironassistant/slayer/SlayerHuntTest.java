package com.ironassistant.slayer;

import com.google.gson.Gson;
import com.ironassistant.model.*;
import com.ironassistant.profit.*;
import java.util.*;
import net.runelite.client.config.ConfigManager;
import net.runelite.api.ItemComposition;
import net.runelite.api.NPCComposition;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.events.ServerNpcLoot;
import org.junit.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class SlayerHuntTest
{
    private final ConfigManager config=mock(ConfigManager.class);
    private final SlayerHunt hunt=new SlayerHunt(config,new Gson());
    private final SlayerStatus status=new SlayerStatus();
    private final Map<Integer,ProfitLedger.Holding> items=new HashMap<>();
    private long time=100000;
    private int xp=50000;
    private final ItemManager manager=mock(ItemManager.class);
    private final ProfitPrices resolver=new ProfitPrices(manager);

    private ServerNpcLoot drops(String name, ItemStack... items)
    {
        NPCComposition npc=mock(NPCComposition.class);
        when(npc.getName()).thenReturn(name);
        return new ServerNpcLoot(npc,new ArrayList<>(Arrays.asList(items)));
    }

    private void price(int id,String name,long ge)
    {
        ItemComposition item=mock(ItemComposition.class);
        when(item.getName()).thenReturn(name);
        when(item.getPlaceholderTemplateId()).thenReturn(-1);
        when(manager.getItemComposition(id)).thenReturn(item);
        when(manager.canonicalize(id)).thenReturn(id);
        when(manager.getItemPriceWithSource(id,false)).thenReturn(ge);
    }

    @Before public void start()
    {
        price(536,"Dragon bones",2000);
        price(995,"Coins",1);
        price(2468,"Untradeable drop",0);
        Map<String,String> saved=new HashMap<>();
        when(config.getConfiguration(eq("ironassistant"),anyString(),eq("slayerHuntV1")))
            .thenAnswer(i->saved.get(i.getArgument(1)));
        doAnswer(i->{saved.put(i.getArgument(1),i.getArgument(3));return null;}).when(config)
            .setConfiguration(eq("ironassistant"),anyString(),eq("slayerHuntV1"),anyString());
        hunt.connect("a");
        status.taskName="Blue dragons";
        status.initialAmount=100;
        status.streak=8;
        status.points=100;
        setItems(10);
        tick(80,0,false);
    }

    private void setItems(int count)
    {
        ProfitState.Quote q=new ProfitState.Quote(); q.id=2; q.name="Cannonball"; q.ge=200;
        items.put(2,new ProfitLedger.Holding(q,count));
    }

    private void tick(int left,int gained,boolean transfer)
    {
        status.amount=left;
        hunt.sample(status,left,5,xp+=gained,xp*4L,null,time+=1000,items,transfer,ProfitBasis.GE);
    }

    @Test public void creditsAreNotXpDropsAndIdlingStopsClock()
    {
        tick(77,315,false);
        assertEquals(3,hunt.view().run.credits);
        assertEquals(315,hunt.view().run.xp);
        assertFalse(hunt.view().run.ready());
        for(int i=0;i<60;i++) tick(77,0,false);
        assertEquals(30000,hunt.view().run.active);
        assertEquals("12:50",hunt.view().run.eta());
        tick(77,20,false);
        assertEquals(3,hunt.view().run.credits);
    }

    @Test public void eachLiveDecrementCanLeadTheSavedCountByOneTick()
    {
        for (int i=1; i<=3; i++)
        {
            for (int t=0; t<12; t++) tick(81-i,0,false);
            // The Slayer plugin posts the updated saved count after this game tick.
            hunt.sample(status,80-i,5,xp+=105,xp*4L,null,time+=1000,items,false,ProfitBasis.GE);
            tick(80-i,0,false);
        }
        SlayerHunt.Result result=hunt.view().run;
        assertEquals(3,result.credits);
        assertEquals(315,result.xp);
        assertTrue(result.ready());
        assertEquals("12:50",result.eta());
    }

    @Test public void savedCountCanLeadLiveProgressAndNeverCountsTwice()
    {
        assertEquals("0/3 credits",hunt.view().run.eta());
        status.amount=78;
        hunt.sample(status,80,5,xp+=105,xp*4L,null,time+=1000,items,false,ProfitBasis.GE);
        assertEquals(0,hunt.view().run.credits);
        tick(78,0,false);
        assertEquals("2/3 credits",hunt.view().run.eta());
        tick(77,105,false);
        assertEquals("27s more",hunt.view().run.eta());
        tick(77,0,false);
        assertEquals(3,hunt.view().run.credits);
        assertEquals(210,hunt.view().run.xp);
    }

    @Test public void missingItemsDoNotFreezeCreditsOrInventLoot()
    {
        hunt.sample(status,79,5,xp+=105,xp*4L,null,time+=1000,null,false,ProfitBasis.GE);
        setItems(20);
        tick(79,0,false);
        assertEquals(1,hunt.view().run.credits);
        assertEquals(105,hunt.view().run.xp);
        assertEquals(0,hunt.view().prices.net.intValue());
        setItems(19);
        tick(78,105,false);
        assertEquals(-200,hunt.view().prices.net.intValue());
    }

    @Test public void reconnectAndChangedAssignmentCannotClaimOldProgress()
    {
        tick(79,105,false);
        hunt.suspend();
        hunt.sample(status,64,5,xp+=1000,xp*4L,null,time+=1000,items,false,ProfitBasis.GE);
        tick(64,0,false);
        assertEquals(1,hunt.view().run.credits);
        status.taskName="Black dragons";
        hunt.sample(status,50,5,xp+=100,xp*4L,null,time+=1000,items,false,ProfitBasis.GE);
        tick(50,0,false);
        assertEquals("Black dragons",hunt.view().run.name);
        assertEquals(0,hunt.view().run.credits);
        assertEquals(0,hunt.view().run.xp);
    }

    @Test public void bankPauseAndProfileSwitchRebaseHoldings()
    {
        setItems(9); tick(79,105,false);
        assertEquals(-200,hunt.view().prices.net.intValue());
        setItems(200); tick(79,0,true);
        tick(79,0,false);
        hunt.settings("a",SlayerHunt.Focus.XP,true,true);
        setItems(500); tick(78,105,false);
        hunt.connect("b"); tick(78,0,false);
        assertEquals(0,hunt.view().run.credits);
        assertEquals(0,hunt.view().prices.net.intValue());
        assertFalse(hunt.view().overlay);
        hunt.connect("a"); tick(77,105,false);
        assertTrue(hunt.view().paused);
        assertTrue(hunt.view().overlay);
        assertEquals(1,hunt.view().run.credits);
        assertEquals(-200,hunt.view().prices.net.intValue());
        hunt.settings("b",null,null,false);
        assertTrue(hunt.view().paused);
    }

    @Test public void cancelDoesNotPayOutAndFinalLootIsIncluded()
    {
        tick(76,420,false);
        tick(0,0,false);
        assertNull(hunt.view().run);
        assertTrue(hunt.view().history.isEmpty());
        tick(3,0,false);
        tick(2,105,false);
        tick(0,210,false);
        setItems(11); tick(0,0,false);
        assertEquals(200,hunt.view().prices.net.intValue());
        for(int i=0;i<12;i++) tick(0,0,false);
        assertEquals(1,hunt.view().history.size());
        assertEquals(3,hunt.view().history.get(0).credits);
        assertEquals(315,hunt.view().history.get(0).xp);
    }

    @Test public void lootEitherSideOfCreditUsesDetachedStacksAndNeverCountsPickupsTwice()
    {
        ServerNpcLoot e=drops("Baby blue dragon",new ItemStack(536,1),new ItemStack(995,210));
        hunt.observeLoot("a",e,resolver);
        e.getItems().clear(); // RuneLite reuses the report collection.
        assertTrue(hunt.view().loot.rows.isEmpty());
        tick(79,105,false);
        TaskLoot.View first=hunt.view().loot;
        assertEquals(2210,first.value.intValueExact());
        assertEquals(0,hunt.view().prices.gained.intValueExact());
        when(manager.canonicalize(537)).thenReturn(536);
        hunt.observeLoot("a",drops("Vorkath",new ItemStack(537,3),new ItemStack(2468,1)),resolver);
        assertEquals(1,first.rows.get(0).quantity);
        TaskLoot.View actual=hunt.view().loot;
        assertEquals(4,actual.rows.get(0).quantity);
        assertEquals(3,actual.rows.size());
        assertEquals(1,actual.unpriced);
        assertEquals(8210,actual.value.intValueExact());
        setItems(14);
        tick(79,0,false);
        assertSame(actual,hunt.view().loot);
        assertEquals(800,hunt.view().prices.gained.intValueExact());
        setItems(0);
        tick(79,0,true);
        assertSame(actual,hunt.view().loot);
    }

    @Test public void pricingFailureKeepsItemCountAndDoesNotLoseTheNextDrop()
    {
        tick(79,105,false);
        when(manager.canonicalize(2468)).thenThrow(new IllegalStateException("unavailable"));
        hunt.observeLoot("a",drops("Blue dragon",new ItemStack(2468,3),new ItemStack(995,10)),resolver);
        TaskLoot.View loot=hunt.view().loot;
        assertEquals(10,loot.value.intValueExact());
        assertEquals(1,loot.unpriced);
        assertEquals(3,loot.rows.get(1).quantity);
        assertEquals("Item #2468",loot.rows.get(1).name);
    }

    @Test public void rejectsOffTaskPausedStaleAndOtherCharacterLoot()
    {
        ServerNpcLoot blue=drops("Blue dragon",new ItemStack(536,1));
        hunt.observeLoot("a",blue,resolver);
        for (int i=0;i<8;i++) tick(80,0,false);
        tick(79,105,false);
        hunt.observeLoot("b",blue,resolver);
        hunt.observeLoot("a",drops("Black dragon",new ItemStack(536,3)),resolver);
        hunt.settings("a",null,null,true);
        hunt.observeLoot("a",blue,resolver);
        tick(78,105,false);
        hunt.settings("a",null,null,false);
        tick(78,0,false);
        hunt.observeLoot("a",blue,resolver);
        hunt.suspend();
        tick(78,0,false);
        tick(77,105,false);
        assertTrue(hunt.view().loot.rows.isEmpty());
        hunt.observeLoot("a",blue,resolver);
        hunt.connect("b"); tick(77,0,false);
        assertTrue(hunt.view().loot.rows.isEmpty());
        assertNull(hunt.view().lastLoot);
        hunt.connect("a"); tick(77,0,false);
        assertEquals(2000,hunt.view().loot.value.intValueExact());
        assertEquals(1,hunt.view().loot.rows.get(0).quantity);
    }

    @Test public void lastKillPersistsAndSameMonsterGetsANewList()
    {
        ServerNpcLoot e=drops("Blue dragon",new ItemStack(536,2));
        tick(1,105,false);
        tick(0,105,false);
        hunt.observeLoot("a",e,resolver);
        for (int i=0;i<14;i++) tick(0,0,false);
        assertNull(hunt.view().loot);
        assertEquals(4000,hunt.view().lastLoot.value.intValueExact());
        hunt.observeLoot("a",e,resolver);
        hunt.disconnect();
        hunt.connect("a"); tick(100,0,false);
        assertEquals(4000,hunt.view().lastLoot.value.intValueExact());
        assertTrue(hunt.view().loot.rows.isEmpty());
        tick(99,105,false);
        hunt.observeLoot("a",e,resolver);
        tick(100,0,false);
        assertTrue(hunt.view().loot.rows.isEmpty());
        assertEquals(4000,hunt.view().lastLoot.value.intValueExact());
    }

    @Test public void pendingDropsCannotLeakThroughReplacementOrCancellation()
    {
        hunt.observeLoot("a",drops("Blue dragon",new ItemStack(536,99)),resolver);
        status.taskName="Black dragons";
        tick(80,0,false); tick(79,110,false);
        assertTrue(hunt.view().loot.rows.isEmpty());
        hunt.observeLoot("a",drops("King Black Dragon",new ItemStack(536,1)),resolver);
        assertEquals(1,hunt.view().loot.rows.size());
        tick(0,0,false);
        assertNull(hunt.view().loot);
        assertNull(hunt.view().lastLoot);
    }

    private void ratLoot(int quantity)
    {
        var npc=mock(net.runelite.api.NPC.class);
        when(npc.getId()).thenReturn(4501); // The name may be gone by despawn.
        var stacks=new ArrayList<>(List.of(new ItemStack(995,quantity)));
        hunt.observeLoot("a",new net.runelite.client.events.NpcLootReceived(npc,stacks),resolver);
        stacks.clear();
    }

    @Test public void duplicateReportsArePairedOnceButIdenticalKillsSurvive()
    {
        status.taskName="Brine rats";
        tick(30,0,false);
        tick(28,100,false);
        hunt.observeLoot("a",drops("Brine rat",new ItemStack(995,30)),resolver);
        ratLoot(30);
        ratLoot(30);
        for (int i=0;i<4;i++) tick(28,0,false);
        assertEquals(60,hunt.view().loot.value.intValueExact());
        assertTrue(hunt.view().loot.usedNpcReport);
        tick(27,50,false);
        hunt.observeLoot("a",drops("Brine rat",new ItemStack(995,30)),resolver);
        assertEquals(90,hunt.view().loot.value.intValueExact());
    }

    @Test public void trustedServerReportWinsAndMissingServerReportSurvivesAnImmediateBankTrip()
    {
        status.taskName="Brine rats";
        tick(30,0,false);
        ratLoot(999);
        tick(29,50,false);
        hunt.observeLoot("a",drops("Brine rat",new ItemStack(995,33)),resolver);
        for(int i=0;i<7;i++) tick(29,0,false);
        assertEquals(33,hunt.view().loot.value.intValueExact());
        assertFalse(hunt.view().loot.usedNpcReport);
        tick(28,50,false);
        ratLoot(12);
        tick(28,0,true);
        assertEquals(45,hunt.view().loot.value.intValueExact());
        ratLoot(999);
        tick(28,0,true);
        tick(27,50,false);
        for (int i=0;i<6;i++) tick(27,0,false);
        assertEquals(45,hunt.view().loot.value.intValueExact());
    }

    @Test public void finalNpcReportIsSavedToTheCorrectCharacterBeforeLogout()
    {
        status.taskName="Brine rats";
        tick(1,0,false);
        tick(0,50,false);
        ratLoot(37);
        hunt.connect("b");
        tick(30,0,false);
        tick(29,50,false);
        assertTrue(hunt.view().loot.rows.isEmpty());
        assertNull(hunt.view().lastLoot);
        hunt.connect("a");
        tick(0,0,false);
        assertEquals(37,hunt.view().lastLoot.value.intValueExact());
    }

    @Test public void aliasesAndWholeWordsCoverCommonAssignments()
    {
        assertTrue(SlayerLootSource.matches("Brine rats","Brine\u00a0rat"));
        assertFalse(SlayerLootSource.matches("Brine rats","Giant rat"));
        assertTrue(SlayerLootSource.matches("Bloodveld","Mutated Bloodveld"));
        assertTrue(SlayerLootSource.matches("Scabarites","Locust rider"));
        assertTrue(SlayerLootSource.matches("Ankou","Ankou"));
        assertTrue(SlayerLootSource.matches("Greater demons","K'ril Tsutsaroth"));
        assertTrue(SlayerLootSource.matches("Aberrant spectres","Deviant spectre"));
        assertTrue(SlayerLootSource.matches("Elves","Iorwerth Archer"));
        assertFalse(SlayerLootSource.matches("Rats","Pirate"));
        assertFalse(SlayerLootSource.matches("Blue dragons","Green dragon"));
        assertFalse(SlayerLootSource.matches("Ankou",null));
    }

    @Test public void prayerUsesBankAndHonorsLocation()
    {
        AccountSnapshot a=new AccountSnapshot();
        a.skills.put("prayer",new AccountSnapshot.SkillSnapshot(69,69,709000));
        a.bank=new ContainerSnapshot();
        a.bank.items.add(new ItemStackSnapshot(0,536,"Dragon bones",52));
        a.quests.finished.add("The Heart of Darkness");
        SlayerAdvice advice=new SlayerAdvice(hunt.view(),a,null);
        assertEquals(14103,advice.target.npcId);
        assertTrue(advice.reason.contains("48 adult"));
        status.location="Taverley Dungeon";
        tick(80,0,false);
        advice=new SlayerAdvice(hunt.view(),a,null);
        assertNull(advice.target);
        assertTrue(advice.reason.contains(status.location));
    }

    @Test public void overlayFollowsProfileToggleAndClearsBetweenFrames()
    {
        com.ironassistant.IronAssistantPlugin plugin=mock(com.ironassistant.IronAssistantPlugin.class);
        when(plugin.getHunt()).thenAnswer(i->hunt.view());
        com.ironassistant.overlay.SlayerHuntOverlay overlay=new com.ironassistant.overlay.SlayerHuntOverlay(plugin);
        java.awt.Graphics2D g=new java.awt.image.BufferedImage(400,300,2).createGraphics();
        try
        {
            assertNull(overlay.render(g));
            hunt.settings("a",null,true,null);
            tick(76,420,false);
            assertNotNull(overlay.render(g));
            assertEquals(overlay.render(g),overlay.render(g));
            assertTrue(overlay.getPanelComponent().getChildren().isEmpty());
            hunt.disconnect();
            assertNull(overlay.render(g));
        }
        finally { g.dispose(); }
    }

    @Test public void slowAssignmentsNeedRepeatedEvidenceAndMilestoneWins()
    {
        hunt.settings("a",SlayerHunt.Focus.XP,null,null);
        for(String name:new String[]{"Blue dragons","Bloodveld","Bloodveld","Blue dragons","Blue dragons"})
        {
            status.taskName=name;
            tick(100,0,false);
            for(int left=99;left>=0;left--) tick(left,name.equals("Bloodveld") ? 200 : 50,false);
        }
        tick(100,0,false);
        assertEquals("Consider blocking",new SlayerAdvice(hunt.view(),null,null).verdict);
        status.streak=9;
        tick(100,0,false);
        assertEquals("Prioritize",new SlayerAdvice(hunt.view(),null,null).verdict);
    }
}
