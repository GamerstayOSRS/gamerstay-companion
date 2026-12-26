package com.ironassistant.slayer;

import com.google.gson.Gson;
import com.ironassistant.model.*;
import com.ironassistant.profit.*;
import java.util.*;
import net.runelite.client.config.ConfigManager;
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

    @Before public void start()
    {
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
