package com.ironassistant.routines;

import net.runelite.client.plugins.PluginManager;
import com.ironassistant.routines.stored.StoredFarmingTracker;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class FarmingContractStatusTest
{
    private FarmingIntegrationService service(StoredFarmingTracker tracker)
    {
        return new FarmingIntegrationService(tracker, mock(PluginManager.class));
    }

    @Test public void unknownDoesNotClaimNoContract()
    {
        FarmingIntegrationService service = service(mock(StoredFarmingTracker.class));
        assertFalse(service.isContractKnown());
        assertTrue(service.getContractSummary().contains("checking"));
        service.observeContractVarbits(0, 24);
        assertTrue(service.hasContract());
        assertEquals("Ranarr", service.getContractName());
        assertEquals("Active contract: Ranarr", service.getContractSummary());
    }

    @Test public void liveNoneClearsThePreviousContract()
    {
        FarmingIntegrationService service = service(mock(StoredFarmingTracker.class));
        service.observeContractVarbits(0, 9);
        service.observeContractVarbits(0, 0);
        assertTrue(service.isContractKnown());
        assertFalse(service.hasContract());
        assertEquals("No active contract", service.getContractSummary());
    }

    @Test public void completionSurvivesManagerClearingThenResetsAfterTurnIn()
    {
        FarmingIntegrationService service = service(mock(StoredFarmingTracker.class));
        service.observeContractVarbits(0, 9);
        service.observeContractVarbits(1, 0);
        assertTrue(service.isContractComplete());
        assertTrue(service.getContractSummary().contains("Maple"));
        assertTrue(service.getContractSummary().contains("Return to Jane"));
        service.observeContractVarbits(0, 0);
        assertFalse(service.isContractComplete());
        assertFalse(service.hasContract());
    }

    @Test public void newAndUnknownCropsNeverInheritOldNames()
    {
        FarmingIntegrationService service = service(mock(StoredFarmingTracker.class));
        service.observeContractVarbits(0, 9);
        service.observeContractVarbits(0, 9999);
        assertTrue(service.hasContract());
        assertEquals("", service.getContractName());
        assertTrue(service.getContractSummary().contains("not identified"));
        service.resetContract();
        assertFalse(service.isContractKnown());
        service.observeContractVarbits(1, 0);
        assertFalse(service.getContractSummary().contains("Maple"));
    }

    @Test public void cropReadyIsNotTheSameAsACompletedContract()
    {
        StoredFarmingTracker tracker = mock(StoredFarmingTracker.class);
        when(tracker.getSummary(any())).thenReturn(net.runelite.client.plugins.timetracking.SummaryState.COMPLETED);
        FarmingIntegrationService service = service(tracker);
        service.getSummaries();
        service.observeContractVarbits(0, 9);
        assertFalse(service.isContractComplete());
    }
}
