package com.ironassistant.profit;

import java.math.BigDecimal;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProfitLedgerTest
{
    static ProfitState.Quote quote(int id, String name, long ge, long alch, long shop)
    {
        ProfitState.Quote q=new ProfitState.Quote();q.id=id;q.name=name;q.ge=ge;q.highAlch=alch;q.shop=shop;q.cashValueKnown=true;return q;
    }
    static Map<Integer,ProfitLedger.Holding> holding(ProfitState.Quote q, long n)
    { return Collections.singletonMap(q.id,new ProfitLedger.Holding(q,n)); }
    static void amount(String expected, BigDecimal actual) { assertEquals(0,new BigDecimal(expected).compareTo(actual)); }
    @Test public void firstSnapshotIsStartingStockAndOnlyLaterChangesAreProfit()
    {
        ProfitState s=new ProfitState();s.ironman=false;ProfitLedger l=new ProfitLedger();ProfitState.Quote q=quote(1,"Ore",100,20,10);
        assertFalse(l.observe(s.session,holding(q,10),true,false));assertTrue(s.session.items.isEmpty());
        l.observe(s.session,holding(q,13),true,false);l.observe(s.session,holding(q,11),true,false);
        ProfitView v=new ProfitView("a",s,true,"");amount("300",v.gained);amount("200",v.spent);amount("100",v.net);
    }
    @Test public void bankingAndTheClosingTickRebaseWithoutCreatingProfit()
    {
        ProfitState s=new ProfitState();ProfitLedger l=new ProfitLedger();ProfitState.Quote q=quote(1,"Ore",100,20,10);
        l.observe(s.session,holding(q,10),true,false);
        l.observe(s.session,holding(q,0),true,true);l.observe(s.session,holding(q,100),true,true);
        l.observe(s.session,holding(q,101),true,false);assertTrue(s.session.items.isEmpty());
        l.observe(s.session,holding(q,102),true,false);assertEquals(1,s.session.items.get(1).gained);
    }
    @Test public void pauseResumeDoesNotBackfillUnobservedItems()
    {
        ProfitState s=new ProfitState();ProfitLedger l=new ProfitLedger();ProfitState.Quote q=quote(1,"Ore",100,20,10);
        l.observe(s.session,holding(q,10),true,false);l.observe(s.session,holding(q,20),false,false);l.rebase();
        l.observe(s.session,holding(q,30),true,false);l.observe(s.session,holding(q,31),true,false);
        assertEquals(1,s.session.items.get(1).gained);
    }
    @Test public void switchingModesRevaluesAllQuantitiesWithoutChangingThem()
    {
        ProfitState s=new ProfitState();ProfitLedger l=new ProfitLedger();ProfitState.Quote q=quote(1,"Rune item",30000,20000,13333);
        l.observe(s.session,holding(q,0),true,false);l.observe(s.session,holding(q,2),true,false);
        amount("40000",new ProfitView("a",s,true,"").net);
        s.ironBasis=ProfitBasis.SHOP;amount("26666",new ProfitView("a",s,true,"").net);
        s.ironman=false;amount("60000",new ProfitView("a",s,true,"").net);assertEquals(2,s.session.items.get(1).gained);
    }
    @Test public void potionDoseChangesChargeOnlyTheDoseConsumed()
    {
        ProfitState s=new ProfitState();s.ironman=false;ProfitLedger l=new ProfitLedger();ProfitState.Quote q=quote(1,"Prayer potion",10001,120,80);q.divisor=4;q.unit="dose";
        l.observe(s.session,holding(q,4),true,false);l.observe(s.session,holding(q,3),true,false);
        amount("-2500.25",new ProfitView("a",s,true,"").net);assertEquals(1,s.session.items.get(1).spent);
    }
    @Test public void alchingAddsCoinsAndSubtractsTheItemAndNatureRuneOnce()
    {
        ProfitState s=new ProfitState();ProfitLedger l=new ProfitLedger();
        ProfitState.Quote item=quote(1,"Rune item",45000,38400,25600),rune=quote(2,"Nature rune",180,108,72),coin=quote(3,"Coins",1,1,1);
        Map<Integer,ProfitLedger.Holding> before=new HashMap<>();before.putAll(holding(item,1));before.putAll(holding(rune,1));before.putAll(holding(coin,0));
        l.observe(s.session,before,true,false);l.observe(s.session,holding(coin,38400),true,false);
        amount("-108",new ProfitView("a",s,true,"").net);
    }
    @Test public void missingPricesRemainVisibleAndAnExplicitZeroCanExcludeAnItem()
    {
        ProfitState s=new ProfitState();ProfitLedger l=new ProfitLedger();ProfitState.Quote q=quote(1,"Unknown",0,0,0);q.cashValueKnown=false;
        l.observe(s.session,holding(q,0),true,false);l.observe(s.session,holding(q,1),true,false);
        assertEquals(1,new ProfitView("a",s,true,"").unknownItems);
        s.session.items.get(1).overrides.put(ProfitBasis.HIGH_ALCH,BigDecimal.ZERO);
        assertEquals(0,new ProfitView("a",s,true,"").unknownItems);
    }
    @Test public void valuationDoesNotOverflowForLargeStacksAndPrices()
    {
        ProfitState s=new ProfitState();s.ironman=false;ProfitLedger l=new ProfitLedger();ProfitState.Quote q=quote(1,"Expensive",10_000_000_000L,1,1);
        l.observe(s.session,holding(q,0),true,false);l.observe(s.session,holding(q,2_000_000_000L),true,false);
        amount("20000000000000000000",new ProfitView("a",s,true,"").net);
    }
    @Test public void arithmeticFailureCannotPartiallyWriteATick()
    {
        ProfitState s=new ProfitState();ProfitLedger l=new ProfitLedger();ProfitState.Quote q=quote(1,"Ore",1,1,1);
        l.observe(s.session,holding(q,0),true,false);l.observe(s.session,holding(q,1),true,false);s.session.items.get(1).gained=Long.MAX_VALUE;
        try {l.observe(s.session,holding(q,2),true,false);fail();}catch(ArithmeticException expected){}
        assertEquals(Long.MAX_VALUE,s.session.items.get(1).gained);
    }
}
