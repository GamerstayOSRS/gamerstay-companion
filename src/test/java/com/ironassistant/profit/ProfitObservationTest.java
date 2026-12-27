package com.ironassistant.profit;

import java.util.*;
import net.runelite.api.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static com.ironassistant.profit.ProfitLedgerTest.amount;

/** Real resolver and collector, with RuneLite's bundled variation mapping. */
public class ProfitObservationTest
{
    private final Client client=mock(Client.class);
    private final ItemManager items=mock(ItemManager.class);
    private final ProfitPrices prices=new ProfitPrices(items);
    private final ProfitCollector collector=new ProfitCollector(client,prices);
    private final ProfitLedger ledger=new ProfitLedger();
    private final ProfitState state=new ProfitState();

    private ItemComposition item(int id,String name,long ge,int base,String... actions)
    {
        ItemComposition c=mock(ItemComposition.class);
        when(c.getId()).thenReturn(id);when(c.getName()).thenReturn(name);
        when(c.getPlaceholderTemplateId()).thenReturn(-1);when(c.getNote()).thenReturn(-1);
        when(c.isTradeable()).thenReturn(true);when(c.getPrice()).thenReturn(base);when(c.getHaPrice()).thenReturn(base*3/5);
        when(c.getInventoryActions()).thenReturn(actions);
        when(items.getItemComposition(id)).thenReturn(c);when(items.canonicalize(id)).thenReturn(id);
        when(items.getItemPriceWithSource(id,false)).thenReturn(ge);return c;
    }
    private void container(InventoryID id,Item... values)
    {
        ItemContainer c=mock(ItemContainer.class);when(c.getItems()).thenReturn(values);
        when(client.getItemContainer(id)).thenReturn(c);
    }
    private void inventory(Item... values) { container(InventoryID.INVENTORY,values); }
    private void observe() { ledger.observe(state.session,collector.capture(),true,collector.transferring()); }
    @Test public void equippingAndUnequippingAreNeitherIncomeNorExpense()
    {
        item(4151,"Abyssal whip",1_200_000,120001,"Wield");
        inventory(new Item(4151,1));container(InventoryID.EQUIPMENT);observe();
        inventory();container(InventoryID.EQUIPMENT,new Item(4151,1));observe();
        inventory(new Item(4151,1));container(InventoryID.EQUIPMENT);observe();
        assertTrue(state.session.items.isEmpty());
    }
    @Test public void notesAndUnnotedStacksHaveOneIdentity()
    {
        item(440,"Iron ore",100,17);item(441,"Iron ore",100,17);when(items.canonicalize(441)).thenReturn(440);
        inventory(new Item(441,10),new Item(440,1),null);container(InventoryID.EQUIPMENT);observe();
        inventory(new Item(440,11));observe();assertTrue(state.session.items.isEmpty());
    }
    @Test public void fullAndPartialPotionsShareOneDosePrice()
    {
        item(2434,"Prayer potion(4)",10001,200,"Drink");item(139,"Prayer potion(3)",8000,150,"Drink");
        item(141,"Prayer potion(2)",6000,100,"Drink");item(143,"Prayer potion(1)",4000,50,"Drink");
        ProfitState.Quote drop=prices.dropQuote(139);
        assertEquals("Prayer potion(3)",drop.name);
        assertEquals(1,drop.divisor);
        assertEquals(8000,drop.ge);
        state.ironman=false;inventory(new Item(2434,1));container(InventoryID.EQUIPMENT);observe();
        inventory(new Item(139,1));observe();
        assertEquals(1,state.session.items.size());assertEquals(1,state.session.items.get(2434).spent);
        amount("-2500.25",new ProfitView("a",state,true,"").net);
        assertEquals("dose",prices.resolve(139).quote.unit);
    }
    @Test public void chargedGearVariantsStayOneItem()
    {
        item(12924,"Toxic blowpipe (empty)",1000,120000,"Wield");
        item(12926,"Toxic blowpipe",1000,120000,"Wield");
        inventory();container(InventoryID.EQUIPMENT,new Item(12926,1));observe();
        container(InventoryID.EQUIPMENT,new Item(12924,1));observe();assertTrue(state.session.items.isEmpty());
    }
    @Test public void bankInterfaceAndClosingTickNeverBecomeAProfitOrLoss()
    {
        item(440,"Iron ore",100,17);inventory(new Item(440,10));container(InventoryID.EQUIPMENT);observe();
        Widget bank=mock(Widget.class);when(client.getWidget(InterfaceID.BANKMAIN,0)).thenReturn(bank);
        inventory();observe();inventory(new Item(440,20));observe();
        when(bank.isHidden()).thenReturn(true);observe();assertTrue(state.session.items.isEmpty());
        inventory(new Item(440,21));observe();assertEquals(1,state.session.items.get(440).gained);
    }
    @Test public void storageEventsAndBagMenusAllowLateContainerUpdatesToSettle()
    {
        for(InventoryID id:Arrays.asList(InventoryID.BANK,InventoryID.GROUP_STORAGE,InventoryID.SEED_VAULT))
        {collector.containerChanged(id.getId());assertTrue(collector.transferring());assertTrue(collector.transferring());assertFalse(collector.transferring());}
        collector.menu("Empty","<col=ff9040>Coal bag</col>",0);
        assertTrue(collector.transferring());assertTrue(collector.transferring());assertTrue(collector.transferring());assertFalse(collector.transferring());
        collector.menu("Drink","Prayer potion(4)",0);assertFalse(collector.transferring());
    }
    @Test public void runePouchTransfersAreNeutralButCastsConsumeRunes()
    {
        item(ItemID.BH_RUNE_POUCH,"Rune pouch",0,0);item(561,"Nature rune",180,180);
        EnumComposition runes=mock(EnumComposition.class);when(client.getEnum(EnumID.RUNEPOUCH_RUNE)).thenReturn(runes);
        when(runes.getIntValue(1)).thenReturn(561);when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(1);
        inventory(new Item(ItemID.BH_RUNE_POUCH,1),new Item(561,10));container(InventoryID.EQUIPMENT);observe();
        inventory(new Item(ItemID.BH_RUNE_POUCH,1));when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(10);observe();
        assertTrue(state.session.items.isEmpty());
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(9);observe();
        assertEquals(1,state.session.items.get(561).spent);amount("-108",new ProfitView("a",state,true,"").net);
    }
    @Test public void quotesUseGeGuideAlchAndExplicitShopEstimateAndStayStableUntilRefresh()
    {
        item(440,"Iron ore",100,17);ProfitState.Quote q=prices.resolve(440).quote;
        assertEquals(100,q.ge);assertEquals(10,q.highAlch);assertEquals(6,q.shop);
        when(items.getItemPriceWithSource(440,false)).thenReturn(200L);
        assertSame(q,prices.resolve(440).quote);prices.clear();assertEquals(200,prices.resolve(440).quote.ge);
    }
    @Test public void cashIsFaceValueAndUnknownItemsAreFlagged()
    {
        item(ItemID.COINS,"Coins",0,1);item(ItemID.PLATINUM,"Platinum token",0,1000);
        for(ProfitBasis b:ProfitBasis.values())
        {amount("1",prices.resolve(ItemID.COINS).quote.unitPrice(b));amount("1000",prices.resolve(ItemID.PLATINUM).quote.unitPrice(b));}
        ItemComposition c=item(440,"Untradeable",0,0);when(c.isTradeable()).thenReturn(false);
        assertFalse(prices.resolve(440).quote.known(ProfitBasis.HIGH_ALCH));assertFalse(prices.resolve(440).quote.known(ProfitBasis.GE));
    }
    @Test public void unavailableContainersDeferTrackingAndPlaceholdersAreIgnored()
    {
        assertNull(collector.capture());
        ItemComposition c=item(440,"Placeholder",100,17);when(c.getPlaceholderTemplateId()).thenReturn(14401);
        inventory(new Item(440,1));container(InventoryID.EQUIPMENT);assertTrue(collector.capture().isEmpty());
    }
}
