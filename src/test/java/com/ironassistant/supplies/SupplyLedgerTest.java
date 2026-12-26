package com.ironassistant.supplies;

import com.ironassistant.model.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SupplyLedgerTest
{
    private AccountSnapshot snapshot()
    {
        AccountSnapshot s = new AccountSnapshot();
        s.bank = new ContainerSnapshot("bank", "2026-09-24T12:00:00Z");
        s.groupStorage = new ContainerSnapshot("group", "2026-09-24T12:00:00Z");
        return s;
    }
    private void budget(SupplyPlan p, String name, String item, long qty)
    {
        SupplyPlan.Goal g = new SupplyPlan.Goal(name, name);
        g.items.put(item, qty);
        p.goals.add(g);
    }
    @Test public void twoGoalsCannotEachSpendTheSameStack()
    {
        AccountSnapshot s = snapshot();
        s.bank.items.add(new ItemStackSnapshot(0, 100, "Shark", 10));
        s.inventory.add(new ItemStackSnapshot(0, 100, "Shark", 2));
        SupplyPlan p = new SupplyPlan();
        budget(p, "Slayer", "Shark", 8);
        budget(p, "Boss", "shark", 8);
        SupplyLedger.Row row = SupplyLedger.analyze(s, p).get(0);
        assertEquals(12, row.owned);
        assertEquals(16, row.planned);
        assertEquals(4, row.missing());
        assertEquals(0, row.spare());
        assertEquals(2, row.goals.size());
    }
    @Test public void potionDosesAreCombinedButJewelleryChargesAreNot()
    {
        AccountSnapshot s = snapshot();
        s.bank.items.add(new ItemStackSnapshot(0, 100, "Prayer potion(4)", 2));
        s.inventory.add(new ItemStackSnapshot(1, 101, "Prayer potion(2)", 1));
        s.bank.items.add(new ItemStackSnapshot(2, 102, "Amulet of glory(4)", 1));
        assertEquals(Long.valueOf(10), SupplyLedger.stock(s, false).get("prayer potion"));
        assertEquals(Long.valueOf(1), SupplyLedger.stock(s, false).get("amulet of glory(4)"));
        assertFalse(SupplyLedger.inDoses("Amulet of glory(4)"));
    }
    @Test public void groupStorageIsOptInAndEmptyPlaceholdersAreIgnored()
    {
        AccountSnapshot s = snapshot();
        s.bank.items.add(new ItemStackSnapshot(0, 100, "Shark", 0));
        s.groupStorage.items.add(new ItemStackSnapshot(0, 100, "Shark", 20));
        SupplyPlan p = new SupplyPlan();
        budget(p, "Boss", "Shark", 10);
        assertEquals(10, SupplyLedger.analyze(s, p).get(0).missing());
        p.includeGroupStorage = true;
        assertEquals(10, SupplyLedger.analyze(s, p).get(0).spare());
    }
    @Test public void noScanIsUnknownAndExactNamesDoNotCountIngredients()
    {
        AccountSnapshot s = new AccountSnapshot();
        s.inventory.add(new ItemStackSnapshot(0, 101, "Broad arrowheads", 100));
        SupplyPlan p = new SupplyPlan();
        budget(p, "Slayer", "Broad arrows", 50);
        assertFalse(SupplyLedger.hasCompleteScan(s, false));
        assertEquals(0, SupplyLedger.analyze(s, p).get(0).owned);
        assertTrue(SupplyLedger.scanSummary(s, false).contains("not scanned"));
    }
    @Test public void largeDoseStacksDoNotOverflow()
    {
        AccountSnapshot s = snapshot();
        s.bank.items.add(new ItemStackSnapshot(0, 100, "Prayer potion(4)", 1_000_000_000));
        assertEquals(Long.valueOf(4_000_000_000L), SupplyLedger.stock(s, false).get("prayer potion"));
    }
}
