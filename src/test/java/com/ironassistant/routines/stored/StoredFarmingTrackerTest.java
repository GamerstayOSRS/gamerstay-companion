package com.ironassistant.routines.stored;

import com.ironassistant.routines.FarmingIntegrationService;
import com.ironassistant.routines.FarmingPatchSnapshot;
import java.awt.image.BufferedImage;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.WorldType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.timetracking.SummaryState;
import net.runelite.client.plugins.timetracking.Tab;
import net.runelite.client.plugins.timetracking.TimeTrackingConfig;
import net.runelite.client.util.AsyncBufferedImage;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class StoredFarmingTrackerTest
{
    private static final long NOW = 1767225600L;
    private final ConfigManager config = mock(ConfigManager.class);
    private final Client client = mock(Client.class);
    private final ItemManager items = mock(ItemManager.class);
    private final Map<String, String> records = new HashMap<>();
    private final FarmingWorld world = new FarmingWorld();
    private String profile = "account-a";
    private boolean soonest;
    private StoredFarmingTracker tracker;

    @Before public void setup()
    {
        when(config.getRSProfileKey()).thenAnswer(i -> profile);
        when(config.getConfiguration(eq("timetracking"), anyString(), anyString()))
            .thenAnswer(i -> records.get(i.getArgument(1) + "/" + i.getArgument(2)));
        when(config.getConfig(TimeTrackingConfig.class)).thenReturn(new TimeTrackingConfig()
        {
            @Override public void setActiveTab(Tab tab) { }
            @Override public boolean preferSoonest() { return soonest; }
        });
        when(client.getWorldType()).thenReturn(EnumSet.noneOf(WorldType.class));
        when(items.getImage(anyInt())).thenAnswer(i -> new AsyncBufferedImage(
            mock(ClientThread.class), 1, 1, BufferedImage.TYPE_INT_ARGB));
        tracker = new StoredFarmingTracker(config, items, client,
            Clock.fixed(Instant.ofEpochSecond(NOW), ZoneOffset.UTC));
    }

    @Test public void savedRanarrProgressesToReadyUsingTheExistingTimestamp()
    {
        FarmingPatch patch = herb();
        record(patch, "32:" + NOW);
        PatchPrediction growing = tracker.predictPatch(patch);
        assertEquals(Produce.RANARR, growing.getProduce());
        assertEquals(0, growing.getStage());
        assertEquals(NOW + 80 * 60, growing.getDoneEstimate());
        tracker.loadCompletionTimes();
        assertEquals(SummaryState.IN_PROGRESS, tracker.getSummary(Tab.HERB));
        record(patch, "32:" + (NOW - 120 * 60));
        tracker.loadCompletionTimes();
        assertEquals(SummaryState.COMPLETED, tracker.getSummary(Tab.HERB));
        verify(config, never()).setRSProfileConfiguration(anyString(), anyString(), any());
    }

    @Test public void switchingProfilesAndLoggingOutCannotReuseAnOldPatch()
    {
        record(herb(), "36:" + NOW);
        tracker.loadCompletionTimes();
        assertEquals(SummaryState.COMPLETED, tracker.getSummary(Tab.HERB));
        profile = "account-b";
        tracker.loadCompletionTimes();
        assertEquals(SummaryState.UNKNOWN, tracker.getSummary(Tab.HERB));
        assertNull(tracker.predictPatch(herb()));
        profile = null;
        assertNull(tracker.predictPatch(herb()));
    }

    @Test public void malformedUnrecognizedAndFutureRecordsRemainUnknown()
    {
        for (String value : new String[] { "bad:" + NOW, "32:bad", "32:0", "32", "32:" + NOW + ":extra",
            "99999:" + NOW, "32:" + (NOW + 3600) })
        {
            record(herb(), value);
            assertNull(value, tracker.predictPatch(herb()));
        }
    }

    @Test public void diseasedAndDeadCropsKeepTheirObservedState()
    {
        record(herb(), "140:" + (NOW - 100000));
        assertEquals(CropState.DISEASED, tracker.predictPatch(herb()).getCropState());
        record(herb(), "170:" + (NOW - 100000));
        assertEquals(CropState.DEAD, tracker.predictPatch(herb()).getCropState());
    }

    @Test public void autoweedAndSeasonalGrowthRulesArePreserved()
    {
        record(herb(), "3:" + NOW);
        records.put(profile + "/autoweed", "1");
        assertEquals(1, tracker.predictPatch(herb()).getStages());
        assertEquals(0, tracker.predictPatch(herb()).getDoneEstimate());
        record(herb(), "32:" + NOW);
        when(client.getWorldType()).thenReturn(EnumSet.of(WorldType.SEASONAL));
        assertEquals(NOW + 16 * 60, tracker.predictPatch(herb()).getDoneEstimate());
        when(client.getWorldType()).thenReturn(EnumSet.of(WorldType.SEASONAL, WorldType.DEADMAN));
        assertEquals(NOW + 80 * 60, tracker.predictPatch(herb()).getDoneEstimate());
    }

    @Test public void savedTickOffsetMovesThePredictionToTheObservedGrowthCycle()
    {
        record(herb(), "32:" + NOW);
        when(config.getConfiguration("timetracking", profile, "farmTickOffsetPrecision", int.class)).thenReturn(20);
        when(config.getConfiguration("timetracking", profile, "farmTickOffset", int.class)).thenReturn(7);
        assertEquals(NOW + 73 * 60, tracker.predictPatch(herb()).getDoneEstimate());
    }

    @Test public void overviewHonorsSoonestCompletionPreference()
    {
        FarmingPatch other = world.getTabs().get(Tab.HERB).stream()
            .filter(p -> p.getRegion().getRegionID() != 4922).findFirst().get();
        record(herb(), "32:" + NOW);
        record(other, "36:" + NOW);
        tracker.loadCompletionTimes();
        assertEquals(SummaryState.IN_PROGRESS, tracker.getSummary(Tab.HERB));
        soonest = true;
        tracker.loadCompletionTimes();
        assertEquals(SummaryState.COMPLETED, tracker.getSummary(Tab.HERB));
    }

    @Test public void readsExistingCompostAndProtectionKeys()
    {
        FarmingPatch patch = herb();
        when(config.getRSProfileConfiguration("timetracking", patch.configKey() + ".compost", CompostState.class))
            .thenReturn(CompostState.ULTRACOMPOST);
        when(config.getRSProfileConfiguration("timetracking", patch.configKey() + ".protected", Boolean.class))
            .thenReturn(true);
        assertEquals(CompostState.ULTRACOMPOST, tracker.getCompostState(patch));
        assertTrue(tracker.getProtectedState(patch));
        profile = null;
        assertNull(tracker.getCompostState(patch));
        assertFalse(tracker.getProtectedState(patch));
    }

    @Test public void savedPatchStillAppearsInTheFarmingRouteView() throws Exception
    {
        record(herb(), "36:" + NOW);
        FarmingIntegrationService service = new FarmingIntegrationService(tracker, mock(PluginManager.class));
        service.observeContractVarbits(0, 24);
        SwingUtilities.invokeAndWait(() ->
        {
            List<FarmingPatchSnapshot> patches = service.getPatchSnapshots(Tab.HERB);
            FarmingPatchSnapshot guild = patches.stream().filter(p -> p.getTitle().equals("Farming Guild"))
                .findFirst().orElseThrow(() -> new AssertionError("Missing Guild patch"));
            assertEquals("Ranarr", guild.getCrop());
            assertEquals(FarmingPatchSnapshot.State.READY, guild.getState());
            assertNotNull(guild.getDestination());
        });
        assertTrue(tracker.isContractPatch(herb(), tracker.predictPatch(herb()), "Ranarr"));
        assertFalse(tracker.isContractPatch(herb(), tracker.predictPatch(herb()), ""));
    }

    @Test public void weedsAreUnplantedEvenWhenTheWeedTimerIsDone()
    {
        record(herb(),"0:"+(NOW-3600));
        FarmingPatchSnapshot plot=guildSnapshot();
        assertEquals(FarmingPatchSnapshot.State.EMPTY,plot.getState());
        assertTrue(plot.needsRake());
        assertFalse(plot.hasCompostDetected());
        assertFalse(plot.isActionable(false));
        record(herb(),"3:"+NOW);
        assertFalse(guildSnapshot().needsRake());
        assertTrue(guildSnapshot().isActionable(true));
        verify(items,never()).getImage(anyInt());
    }

    @Test public void sameRegionDoesNotMergeNorthAndSouthOrInventMissingTargets()
    {
        List<FarmingPatchSnapshot> rows = tracker.snapshots(Tab.ALLOTMENT);
        for (String side : List.of("North", "South"))
        {
            FarmingPatchSnapshot row = rows.stream().filter(r -> r.getTitle().equals("Ardougne (" + side + ")"))
                .findFirst().orElseThrow();
            assertEquals(2667, row.getDestination().getX());
            assertEquals(side.equals("North") ? 3378 : 3371, row.getDestination().getY());
        }
        assertTrue(tracker.snapshots(Tab.TREE).stream()
            .filter(r -> r.getTitle().equals("Fossil Island (West)")).findFirst().orElseThrow().getDestination() == null);
    }

    private FarmingPatchSnapshot guildSnapshot()
    {
        return tracker.snapshots(Tab.HERB).stream()
            .filter(p->p.getTitle().equals("Farming Guild")).findFirst().orElseThrow();
    }

    @Test public void aCheckedMapleNoLongerCountsAsFreeHealthXp()
    {
        FarmingPatch tree=world.getTabs().get(Tab.TREE).iterator().next();
        record(tree,"32:"+NOW);
        assertEquals(3403.4,com.ironassistant.routines.LazyFarming.treeXp(treeSnapshot()),0.01);
        record(tree,"33:"+NOW);
        FarmingPatchSnapshot checked=treeSnapshot();
        assertTrue(checked.isHealthChecked());
        assertEquals(0,com.ironassistant.routines.LazyFarming.treeXp(checked),0.01);
        assertTrue(com.ironassistant.routines.LazyFarming.select(List.of(checked),
            com.ironassistant.routines.LazyFarming.Focus.EFFORT,null,false,null,p->true,p->true).isEmpty());
    }

    private FarmingPatchSnapshot treeSnapshot()
    {
        return tracker.snapshots(Tab.TREE)
            .stream().filter(p->p.getState()==FarmingPatchSnapshot.State.READY).findFirst().orElseThrow();
    }

    @Test public void remindersCanOnlyBeChangedInTimeTracking() throws Exception
    {
        SwingUtilities.invokeAndWait(() -> {
            StoredFarmingPanel panel = tracker.createTabPanel(Tab.HERB, () -> "");
            panel.update();
            boolean found = false;
            for (java.awt.Component row : panel.getComponents())
            {
                if (!(row instanceof net.runelite.client.plugins.timetracking.TimeablePanel)) continue;
                found = true;
                javax.swing.JToggleButton bell =
                    ((net.runelite.client.plugins.timetracking.TimeablePanel<?>) row).getNotifyButton();
                assertFalse(bell.isEnabled());
                bell.doClick(0);
            }
            assertTrue(found);
        });
        verify(config, never()).setRSProfileConfiguration(anyString(), anyString(), any());
    }

    private FarmingPatch herb()
    {
        return world.getTabs().get(Tab.HERB).stream().filter(p -> p.getRegion().getRegionID() == 4922)
            .findFirst().get();
    }

    private void record(FarmingPatch patch, String value)
    {
        records.put(profile + "/" + patch.configKey(), value);
    }
}
