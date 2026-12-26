package com.ironassistant.session;

import com.google.gson.Gson;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import net.runelite.client.config.ConfigManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static com.ironassistant.session.SessionTimerView.Action.*;

public class SessionTimerTest
{
    private static final String A = "rsprofile.a";
    private static final String B = "rsprofile.b";
    private final AtomicLong now = new AtomicLong();
    private final AtomicReference<String> active = new AtomicReference<>(A);
    private final Map<String, String> saved = new HashMap<>();
    private final ConfigManager config = mock(ConfigManager.class);
    private final SessionPlanService service;

    public SessionTimerTest()
    {
        when(config.getRSProfileKey()).thenAnswer(i -> active.get());
        when(config.getConfiguration(eq("ironassistant"), anyString(), eq("sessionPlanV1")))
            .thenAnswer(i -> saved.get(i.getArgument(1)));
        doAnswer(i -> { saved.put(i.getArgument(1), i.getArgument(3)); return null; })
            .when(config).setConfiguration(eq("ironassistant"), anyString(), eq("sessionPlanV1"), anyString());
        service = new SessionPlanService(config, new Gson(), now::get);
    }

    private String add(String title, int minutes)
    {
        service.addCustom(A, title);
        SessionPlan plan = service.load(A);
        String id = plan.entries.get(plan.entries.size() - 1).id;
        service.edit(A, id, "Next step", minutes);
        return id;
    }

    private void advance(long millis) { now.addAndGet(millis * 1_000_000L); }
    private SessionTimerView view() { return service.timerView(A); }
    private void action(SessionTimerView.Action action)
    {
        SessionTimerView shown = view();
        service.timerAction(A, shown.entryId, shown.runId, action);
    }

    @Test public void finishingAnUnstartedUntimedStepStartsTheNextAllocatedCountdown()
    {
        String prep = add("Bank prep", 0);
        String combat = add("Slayer", 30);
        assertEquals(SessionTimerView.Phase.IDLE, view().phase());
        service.finish(A, prep);
        assertEquals(combat, view().entryId);
        assertEquals(SessionTimerView.Phase.RUNNING, view().phase());
        assertEquals(1_800_000L, view().remainingMillis());
        advance(1_250);
        assertEquals("29:59", view().timeText());
    }

    @Test public void pauseResumeAndReadingTheViewDoNotResetElapsedTime()
    {
        add("Slayer", 10);
        action(START);
        SessionTimerView captured = view();
        advance(125_000);
        assertEquals(475_000, captured.remainingMillis());
        action(PAUSE);
        advance(60_000);
        assertEquals(475_000, view().remainingMillis());
        action(RESUME);
        advance(5_000);
        assertEquals(470_000, view().remainingMillis());
    }

    @Test public void expiryAlertsOnceAndNeverCompletesOrStartsAnotherTask()
    {
        String first = add("Slayer", 1);
        add("Farming", 5);
        action(START);
        advance(90_000);
        assertEquals("Slayer", service.tick(A));
        assertNull(service.tick(A));
        assertEquals(first, view().entryId);
        assertEquals(2, service.load(A).entries.size());
        assertEquals("00:00", view().timeText());
        assertEquals(SessionTimerView.Phase.TIME_UP, view().phase());
        action(ADD_FIVE);
        assertEquals(300_000, view().remainingMillis());
        assertTrue(view().isRunning());
        advance(300_000);
        assertEquals("Slayer", service.tick(A));
        assertNull(service.tick(A));
    }

    @Test public void untimedStepsWaitForFinishAndLastFinishClearsTheOverlayState()
    {
        add("Bank prep", 0);
        add("More prep", 0);
        action(START);
        advance(9_000_000);
        assertNull(service.tick(A));
        assertEquals(SessionTimerView.Phase.UNTIMED, view().phase());
        action(FINISH);
        assertEquals(SessionTimerView.Phase.UNTIMED, view().phase());
        action(FINISH);
        assertFalse(view().hasTask());
        assertNull(service.load(A).timer);
    }

    @Test public void finishingAFutureStepLeavesTheCurrentCountdownAlone()
    {
        String first = add("Slayer", 10);
        String future = add("Farming", 5);
        action(START);
        advance(70_000);
        String runId = view().runId;
        service.finish(A, future);
        assertEquals(first, view().entryId);
        assertEquals(runId, view().runId);
        assertEquals(530_000, view().remainingMillis());
    }

    @Test public void undoRestoresRemainingTimePausedAndInvalidatesOldControls()
    {
        String first = add("Slayer", 10);
        add("Farming", 5);
        action(START);
        advance(150_000);
        SessionTimerView original = view();
        action(FINISH);
        SessionTimerView next = view();
        assertEquals(300_000, next.remainingMillis());
        service.undo(A);
        assertEquals(first, view().entryId);
        assertEquals(450_000, view().remainingMillis());
        assertEquals(SessionTimerView.Phase.PAUSED, view().phase());
        advance(50_000);
        assertEquals(450_000, view().remainingMillis());
        try { service.timerAction(A, original.entryId, original.runId, FINISH); fail(); }
        catch (IllegalStateException expected) { }
        try { service.timerAction(A, next.entryId, next.runId, FINISH); fail(); }
        catch (IllegalStateException expected) { }
        assertEquals(2, service.load(A).entries.size());
    }

    @Test public void logoutSavesPausedToTheOriginalProfileEvenAfterTheActiveKeyChanges()
    {
        add("Slayer", 10);
        action(START);
        advance(125_000);
        active.set(B);
        service.disconnect();
        assertFalse(saved.containsKey(B));
        advance(8 * 60 * 60_000L);
        active.set(A);
        service.connect(A);
        assertEquals(475_000, view().remainingMillis());
        assertEquals(SessionTimerView.Phase.PAUSED, view().phase());
    }

    @Test public void hoppingResumesARunningTimerButNotAManuallyPausedOne()
    {
        add("Slayer", 10);
        action(START);
        advance(20_000);
        service.suspendForConnection();
        advance(10_000);
        service.connect(A);
        assertTrue(view().isRunning());
        assertEquals(580_000, view().remainingMillis());
        action(PAUSE);
        service.suspendForConnection();
        advance(10_000);
        service.connect(A);
        assertEquals(SessionTimerView.Phase.PAUSED, view().phase());
        assertEquals(580_000, view().remainingMillis());
    }

    @Test public void reachingTheLoginScreenDuringAReconnectCancelsAutomaticResume()
    {
        add("Slayer", 10);
        action(START);
        advance(30_000);
        service.suspendForConnection();
        service.disconnect();
        advance(60_000);
        service.connect(A);
        assertEquals(SessionTimerView.Phase.PAUSED, view().phase());
        assertEquals(570_000, view().remainingMillis());
    }

    @Test public void abruptRestartUsesTheCheckpointWithoutConsumingOfflineTime()
    {
        add("Slayer", 10);
        action(START);
        advance(17_000);
        service.tick(A);
        advance(10 * 60 * 60_000L);
        SessionPlanService restarted = new SessionPlanService(config, new Gson(), now::get);
        restarted.connect(A);
        assertEquals(583_000, restarted.timerView(A).remainingMillis());
        assertEquals(SessionTimerView.Phase.PAUSED, restarted.timerView(A).phase());
    }

    @Test public void ordinaryEditsAndReorderingUpcomingTasksPreserveElapsedTime()
    {
        String first = add("Slayer", 10);
        add("Farming", 5);
        String third = add("Crafting", 15);
        action(START);
        advance(30_000);
        service.edit(A, first, "New reminder", 10);
        service.move(A, third, -1);
        assertEquals(570_000, view().remainingMillis());
        assertEquals("New reminder", view().note);
        assertEquals("Crafting", view().nextTitle);
        try { service.move(A, third, -1); fail(); }
        catch (IllegalArgumentException expected) { }
        assertEquals(first, view().entryId);
    }

    @Test public void editingTimeKeepsElapsedTimeAndSwitchingFromUntimedStartsFresh()
    {
        String first = add("Slayer", 10);
        action(START);
        advance(120_000);
        service.edit(A, first, "Next", 15);
        assertEquals(780_000, view().remainingMillis());
        action(PAUSE);
        action(ADD_FIVE);
        assertEquals(1_080_000, view().remainingMillis());
        assertEquals(SessionTimerView.Phase.PAUSED, view().phase());
        service.edit(A, first, "Next", 0);
        action(RESUME);
        advance(9_000_000);
        service.edit(A, first, "Next", 5);
        assertEquals(300_000, view().remainingMillis());
        assertEquals(SessionTimerView.Phase.RUNNING, view().phase());
    }

    @Test public void repeatedReadsAndSubCheckpointTicksDoNotWriteConfiguration()
    {
        add("Slayer", 10);
        action(START);
        clearInvocations(config);
        for (int i = 0; i < 10; i++) { advance(1_000); service.tick(A); view().label(); service.load(A); }
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString(), anyString());
        assertEquals(590_000, view().remainingMillis());
    }

    @Test public void anExternalTimerUpdateIsLoadedPausedInsteadOfResumingSilently()
    {
        add("Slayer", 10);
        action(START);
        SessionPlan remote = new Gson().fromJson(saved.get(A), SessionPlan.class);
        remote.timer.remainingMillis = 200_000;
        remote.timer.revision = "another-client";
        saved.put(A, new Gson().toJson(remote));
        service.tick(A);
        assertEquals(200_000, view().remainingMillis());
        assertEquals(SessionTimerView.Phase.PAUSED, view().phase());
    }

    @Test public void preTimerQueuesAndTheirUndoHistoryStillLoad()
    {
        saved.put(A, "{\"version\":1,\"entries\":[{\"id\":\"session:next\",\"title\":\"Next\",\"minutes\":5}],"
            + "\"lastRemoved\":{\"id\":\"session:before\",\"title\":\"Before\"},\"lastRemovedIndex\":0}");
        service.connect(A);
        action(START);
        service.undo(A);
        assertEquals("Before", view().title);
        assertEquals(SessionTimerView.Phase.PAUSED, view().phase());
        assertEquals(2, service.load(A).entries.size());
    }

    @Test public void stopKeepsTheQueueAndStartUsesTheSavedBudgetAgain()
    {
        add("Long task", 120);
        action(START);
        advance(65_000);
        assertEquals("1:58:55", view().timeText());
        action(STOP);
        assertFalse(view().isStarted());
        assertEquals(1, service.load(A).entries.size());
        action(START);
        assertEquals("2:00:00", view().timeText());
    }

    @Test public void savingAProductionBatchUpdatesOneGoalAndKeepsItsRunningClock()
    {
        com.ironassistant.production.ProductionPlan batch = com.ironassistant.production.ProductionPlanner.calculate(null, null,
            com.ironassistant.production.ProductionRecipe.find("prayer"), 20, false, true);
        service.saveProduction(A, batch);
        String id = view().entryId;
        service.edit(A, id, "Custom reminder", 10);
        action(START);
        advance(30_000);
        service.saveProduction(A, com.ironassistant.production.ProductionPlanner.calculate(null, null,
            com.ironassistant.production.ProductionRecipe.find("prayer"), 30, true, false));
        SessionPlan loaded = service.load(A);
        assertEquals(1, loaded.entries.size());
        assertEquals(30, loaded.entries.get(0).productionBatches);
        assertTrue(loaded.entries.get(0).productionIncludeGroup);
        assertFalse(loaded.entries.get(0).productionRespectBudgets);
        assertEquals(570_000, view().remainingMillis());
        SessionPlanService restarted = new SessionPlanService(config, new Gson(), now::get);
        restarted.connect(A);
        assertEquals("prayer", restarted.load(A).entries.get(0).productionRecipeId);
        action(FINISH);
        service.undo(A);
        assertEquals(30, service.load(A).entries.get(0).productionBatches);
    }

    @Test public void productionGoalWritesCannotFollowAnAccountSwitch()
    {
        active.set(B);
        try
        {
            service.saveProduction(A, com.ironassistant.production.ProductionPlanner.calculate(null, null,
                com.ironassistant.production.ProductionRecipe.find("prayer"), 20, false, true));
            fail();
        }
        catch (IllegalStateException expected) { }
        assertTrue(saved.isEmpty());
    }
}
