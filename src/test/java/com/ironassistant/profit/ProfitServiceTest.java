package com.ironassistant.profit;

import com.google.gson.Gson;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import net.runelite.client.config.ConfigManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static com.ironassistant.profit.ProfitLedgerTest.*;

public class ProfitServiceTest
{
    private final Map<String,String> saved=new HashMap<>();
    private final AtomicLong time=new AtomicLong(1000);
    private final ConfigManager config=mock(ConfigManager.class);
    private final ProfitState.Quote q=quote(1,"Ore",100,20,10);
    private ProfitService service()
    {
        when(config.getConfiguration(eq("ironassistant"),anyString(),eq("profitTrackerV1"))).thenAnswer(i->saved.get(i.getArgument(1)));
        doAnswer(i->{saved.put(i.getArgument(1),(String)i.getArgument(3));return null;}).when(config).setConfiguration(eq("ironassistant"),anyString(),eq("profitTrackerV1"),any());
        when(config.getConfiguration(eq("ironassistant"),anyString(),eq("profitTrackerRecoveryV1"))).thenAnswer(i->saved.get("backup:"+i.getArgument(1)));
        doAnswer(i->{saved.put("backup:"+i.getArgument(1),(String)i.getArgument(3));return null;}).when(config).setConfiguration(eq("ironassistant"),anyString(),eq("profitTrackerRecoveryV1"),any());
        return new ProfitService(config,new Gson(),time::get);
    }
    private static void action(ProfitService s,String action,String value) {s.action(s.view().profile,s.view().sessionId,action,value);}
    private void gain(ProfitService s)
    {action(s,"toggle","");s.tick(holding(q,0),false,"");time.addAndGet(600);s.tick(holding(q,2),false,"");}
    @Test public void savedSessionRestartsPausedAndKeepsItsPricesAndTotals()
    {
        ProfitService s=service();s.connect("a");gain(s);s.disconnect();
        ProfitService reload=service();reload.connect("a");assertFalse(reload.view().running);assertTrue(reload.view().started);
        amount("40",reload.view().net);assertEquals(600,reload.view().elapsedMillis);
    }
    @Test public void accountSwitchCannotExposeOrMutateThePreviousCharactersLedger()
    {
        ProfitService s=service();s.connect("a");gain(s);String old=s.view().sessionId;
        s.connect("b");amount("0",s.view().net);assertFalse(s.view().running);
        try{s.action("a",old,"new","");fail();}catch(IllegalStateException expected){}
        s.connect("a");amount("40",s.view().net);
    }
    @Test public void hopRetainsSessionWithoutCountingDisconnectedTimeOrInventoryResync()
    {
        ProfitService s=service();s.connect("a");gain(s);s.suspend(true);s.suspend(true);time.addAndGet(60000);
        s.tick(holding(q,50),false,"");assertTrue(s.view().running);amount("40",s.view().net);assertEquals(600,s.view().elapsedMillis);
        time.addAndGet(600);s.tick(holding(q,51),false,"");amount("60",s.view().net);
    }
    @Test public void newSessionCanBeUndoneAndRejectsOldControls()
    {
        ProfitService s=service();s.connect("a");gain(s);String old=s.view().sessionId;
        action(s,"new","");assertTrue(s.view().running);assertTrue(s.view().started);assertTrue(s.view().canUndo);amount("0",s.view().net);
        try{s.price("a",old,1,"900");fail();}catch(IllegalStateException expected){}
        action(s,"undo","");amount("40",s.view().net);assertFalse(s.view().running);assertFalse(s.view().canUndo);
    }
    @Test public void customPricesAreSeparateForGeAndIronmanAndBlankRestoresDefaults()
    {
        ProfitService s=service();s.connect("a");gain(s);s.price("a",s.view().sessionId,1,"25");amount("50",s.view().net);
        action(s,"ironman","false");amount("200",s.view().net);s.price("a",s.view().sessionId,1,"90");amount("180",s.view().net);
        action(s,"ironman","true");amount("50",s.view().net);s.price("a",s.view().sessionId,1,"");amount("40",s.view().net);
    }
    @Test public void manualCostsAndGainsAreEditableWithoutTouchingAutomaticQuantities()
    {
        ProfitService s=service();s.connect("a");gain(s);s.adjustment("a",s.view().sessionId,"Weapon charges","-25");amount("15",s.view().net);
        s.adjustment("a",s.view().sessionId,"Bag loot","50");amount("65",s.view().net);
        action(s,"removeAdjustment",s.view().adjustments.get(0).id);amount("90",s.view().net);assertEquals(2,s.view().rows.get(0).gained);
    }
    @Test public void corruptOrFutureSavedDataIsPreserved()
    {
        saved.put("a","{\"version\":9,\"session\":{}}");ProfitService s=service();s.connect("a");
        assertTrue(s.view().status.contains("kept"));try{action(s,"new","");fail();}catch(IllegalStateException expected){}
        s.disconnect();assertEquals("{\"version\":9,\"session\":{}}",saved.get("a"));
    }
    @Test public void recoveryStartsASeparatePersistedSessionWithoutReplacingOriginal()
    {
        saved.put("a","broken");
        ProfitService s=service(); s.connect("a");
        assertTrue(s.view().needsRecovery);
        String failed=s.view().sessionId;
        action(s,"recover","");
        assertTrue(s.view().running); assertTrue(s.view().overlay); assertFalse(s.view().needsRecovery);
        assertNotEquals(failed,s.view().sessionId);
        s.adjustment("a",s.view().sessionId,"Drop","53");
        s.connect("b"); assertFalse(s.view().started); amount("0",s.view().net);
        ProfitService next=service(); next.connect("a");
        assertFalse(next.view().running); amount("53",next.view().net);
        action(next,"toggle",""); assertTrue(next.view().running);
        assertEquals("broken",saved.get("a"));
    }

    @Test public void retryReadsTheOriginalAfterATemporaryFailure()
    {
        ProfitService s=service();s.connect("a");gain(s);s.disconnect();
        String intact=saved.put("a","{");
        s.connect("a"); assertTrue(s.view().needsRecovery);
        saved.put("a",intact); action(s,"retry","");
        assertFalse(s.view().needsRecovery); amount("40",s.view().net);
        assertFalse(saved.containsKey("backup:a"));
    }

    @Test public void twoUnreadableSlotsAllowTemporaryTrackingWithoutOverwritingEither()
    {
        saved.put("a","first");saved.put("backup:a","second");
        ProfitService s=service();s.connect("a");action(s,"recover","");
        assertTrue(s.view().running); assertTrue(s.view().status.contains("login only"));
        s.disconnect(); assertEquals("first",saved.get("a"));assertEquals("second",saved.get("backup:a"));
    }

    @Test public void failedWriteDoesNotStopTrackingAndRetriesAfterCheckpoint()
    {
        ProfitService s=service(); s.connect("a");
        doThrow(new IllegalStateException()).doAnswer(i->{saved.put("a",i.getArgument(3));return null;})
            .when(config).setConfiguration(eq("ironassistant"),eq("a"),eq("profitTrackerV1"),any());
        gain(s);assertTrue(s.view().running);assertTrue(s.view().status.contains("retrying"));
        time.addAndGet(16000);s.tick(holding(q,3),false,"");
        assertFalse(s.view().status.contains("retrying")); amount("60",s.view().net);
        ProfitService next=service();next.connect("a");amount("60",next.view().net);
    }

    @Test public void missingItemsRebaseOnReturnWithoutCountingTheGapOrResumingAManualPause()
    {
        ProfitService s=service();s.connect("a");gain(s);
        s.missingInventory();time.addAndGet(60000);
        s.tick(holding(q,99),false,"");assertTrue(s.view().running);amount("40",s.view().net);
        assertEquals(600,s.view().elapsedMillis);
        s.tick(holding(q,100),false,"");amount("60",s.view().net);
        action(s,"toggle","");s.missingInventory();s.tick(holding(q,105),false,"");
        assertFalse(s.view().running);amount("60",s.view().net);
    }

    @Test public void togglingOverlayDoesNotPauseTrackingOrResetTotals()
    {
        ProfitService s=service();s.connect("a");gain(s);action(s,"overlay","false");assertTrue(s.view().running);assertFalse(s.view().overlay);amount("40",s.view().net);
    }
}
