package com.ironassistant.routines;
import java.util.Arrays;
import java.util.Map;
import net.runelite.client.plugins.timetracking.Tab;
import org.junit.Test;
import static org.junit.Assert.*;

public class FarmingPlantingBudgetTest
{
    private FarmingPatchSnapshot patch(Tab tab, FarmingPatchSnapshot.State state)
    {
        return new FarmingPatchSnapshot(tab, "Guild", "Crop", "", state, null, "");
    }
    private FarmingPlantingAssignment seed(Tab tab, String item, int qty)
    {
        return new FarmingPlantingAssignment(tab, "Guild", item, "Crop", qty, true, false);
    }
    @Test public void curingAndHarvestOnlyStopsDoNotReserveSeeds()
    {
        Map<String, Long> budget = FarmingPlantingBudget.quantities(
            Arrays.asList(patch(Tab.HERB, FarmingPatchSnapshot.State.DISEASED),
                patch(Tab.BUSH, FarmingPatchSnapshot.State.READY), patch(Tab.HERB, FarmingPatchSnapshot.State.READY)),
            Arrays.asList(seed(Tab.HERB, "Ranarr seed", 1), seed(Tab.BUSH, "Whiteberry seed", 1), seed(Tab.HERB, "Ranarr seed", 1)));
        assertEquals(Long.valueOf(1), budget.get("Ranarr seed"));
        assertFalse(budget.containsKey("Whiteberry seed"));
    }
    @Test public void deadAndUnplantedPatchesAggregateTheirQuantities()
    {
        Map<String, Long> budget = FarmingPlantingBudget.quantities(
            Arrays.asList(patch(Tab.ALLOTMENT, FarmingPatchSnapshot.State.DEAD), patch(Tab.ALLOTMENT, FarmingPatchSnapshot.State.EMPTY)),
            Arrays.asList(seed(Tab.ALLOTMENT, "Snape grass seed", 3), seed(Tab.ALLOTMENT, "Snape grass seed", 3)));
        assertEquals(Long.valueOf(6), budget.get("Snape grass seed"));
    }
}
