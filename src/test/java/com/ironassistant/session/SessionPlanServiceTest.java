package com.ironassistant.session;

import com.google.gson.Gson;
import com.ironassistant.tasks.TaskCategory;
import com.ironassistant.tasks.TaskMethod;
import com.ironassistant.tasks.TaskRecommendation;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import net.runelite.client.config.ConfigManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class SessionPlanServiceTest
{
    private static final String A = "rsprofile.a";
    private static final String B = "rsprofile.b";
    private final AtomicReference<String> active = new AtomicReference<>(A);
    private final Map<String, String> saved = new HashMap<>();
    private final ConfigManager config = mock(ConfigManager.class);
    private final SessionPlanService service;

    public SessionPlanServiceTest()
    {
        when(config.getRSProfileKey()).thenAnswer(i -> active.get());
        when(config.getConfiguration(eq("ironassistant"), anyString(), eq("sessionPlanV1")))
            .thenAnswer(i -> saved.get(i.getArgument(1)));
        doAnswer(i -> { saved.put(i.getArgument(1), i.getArgument(3)); return null; })
            .when(config).setConfiguration(eq("ironassistant"), anyString(), eq("sessionPlanV1"), anyString());
        service = new SessionPlanService(config, new Gson());
    }

    private TaskRecommendation task(String id, int level)
    {
        return TaskRecommendation.builder(id, "Train Ranged", TaskCategory.SKILLING).progress(level, 70)
            .method(TaskMethod.builder("crabs", "Low attention").build())
            .method(TaskMethod.builder("slayer", "Slayer overlap").build()).build();
    }

    private TaskRecommendation combatTask()
    {
        return TaskRecommendation.builder("slayer_trip", "Slayer trip", TaskCategory.SKILLING)
            .method(TaskMethod.builder("cave", "Cave").build())
            .loadout(new com.ironassistant.tasks.CombatLoadout("magic", "Magic", "Magic", java.util.Collections.emptyList(), "", ""))
            .build();
    }

    @Test public void combatTripSurvivesRestartAndUndoWithoutResettingTimerOrNote()
    {
        TaskRecommendation task = combatTask();
        service.add(A, task, task.getDefaultMethod(), "magic");
        service.edit(A, task.getId(), "Bring runes", 25);
        service.connect(A); service.timerAction(A, task.getId(), null, SessionTimerView.Action.START);
        service.add(A, task, task.getDefaultMethod(), "magic");
        assertTrue(service.timerView(A).isRunning());
        SessionPlan.Entry entry = new SessionPlanService(config, new Gson()).load(A).entries.get(0);
        assertEquals("magic", entry.combatLoadoutId); assertEquals("cave", entry.methodId);
        assertEquals("Bring runes", entry.note); assertEquals(25, entry.minutes);
        service.finish(A, task.getId()); service.undo(A);
        assertEquals("magic", service.load(A).entries.get(0).combatLoadoutId);
    }

    @Test public void invalidCombatStyleAndAccountSwitchCannotMutateSavedTrip()
    {
        TaskRecommendation task = combatTask(); service.add(A, task, null, "magic");
        String before = saved.get(A);
        try { service.add(A, task, null, "ranged"); fail(); } catch (IllegalArgumentException expected) { }
        assertEquals(before, saved.get(A)); active.set(B);
        try { service.add(A, task, null, "magic"); fail(); } catch (IllegalStateException expected) { }
        assertEquals(before, saved.get(A));
    }

    @Test public void roadmapBookmarksPreservePersonalNotesTimeAndRunningClock()
    {
        service.saveRoadmap(A, "skill:Crafting:40", "Train Crafting to 40", "Shared prerequisite");
        String id = service.load(A).entries.get(0).id;
        service.edit(A, id, "Blow glass at the bank", 20);
        service.connect(A);
        service.timerAction(A, id, null, SessionTimerView.Action.START);
        service.saveRoadmap(A, "skill:Crafting:40", "Updated title", "Updated guidance");
        SessionPlan plan = service.load(A);
        assertEquals(1, plan.entries.size()); assertTrue(plan.entries.get(0).isRoadmap());
        assertEquals("Blow glass at the bank", plan.entries.get(0).note);
        assertEquals(20, plan.entries.get(0).minutes); assertEquals(id, plan.timer.entryId);
        assertTrue(service.timerView(A).isRunning());
        service.finish(A, id); service.undo(A);
        assertEquals("skill:Crafting:40", service.load(A).entries.get(0).roadmapKey);
    }

    @Test public void diaryBookmarkSurvivesRestartAndPreservesNoteBudgetAndTimer()
    {
        service.saveRoadmap(A, "diary:ARDOUGNE_MEDIUM", "Ardougne Medium Diary", "Check diary requirements");
        String id = service.load(A).entries.get(0).id;
        service.edit(A, id, "Bring my supplies", 25);
        service.connect(A);
        service.timerAction(A, id, null, SessionTimerView.Action.START);
        service.saveRoadmap(A, "diary:ARDOUGNE_MEDIUM", "Updated title", "Updated note");
        SessionPlan plan = new SessionPlanService(config, new Gson()).load(A);
        assertEquals(1, plan.entries.size()); assertTrue(plan.entries.get(0).isDiary());
        assertEquals("Bring my supplies", plan.entries.get(0).note); assertEquals(25, plan.entries.get(0).minutes);
        assertEquals(id, plan.timer.entryId); assertTrue(service.timerView(A).isRunning());
        service.finish(A, id); service.undo(A);
        assertTrue(service.load(A).entries.get(0).isDiary());
    }

    @Test public void diaryBookmarkRejectsStaleAccountsAndInvalidKeys()
    {
        service.saveRoadmap(A, "diary:ARDOUGNE_EASY", "Ardougne Easy Diary", "");
        String before = saved.get(A); active.set(B);
        try { service.saveRoadmap(A, "diary:MORYTANIA_HARD", "Morytania Hard Diary", ""); fail(); }
        catch (IllegalStateException expected) { }
        assertEquals(before, saved.get(A));
        active.set(A);
        try { service.saveRoadmap(A, "diary:../../file", "Invalid", ""); fail(); }
        catch (IllegalArgumentException expected) { }
        assertEquals(before, saved.get(A));
    }

    @Test public void roadmapSavesRespectQueueLimitAndProfiles()
    {
        for (int i = 0; i < SessionPlanService.MAX_ENTRIES; i++) service.addCustom(A, "Existing " + i);
        String before = saved.get(A);
        try { service.saveRoadmap(A, "quest:NEW_QUEST", "Quest", "Note"); fail(); }
        catch (IllegalArgumentException expected) { }
        assertEquals(before, saved.get(A));
        active.set(B);
        try { service.saveRoadmap(A, "quest:NEW_QUEST", "Quest", "Note"); fail(); }
        catch (IllegalStateException expected) { }
        assertEquals(before, saved.get(A));
    }

    @Test public void restartKeepsOrderMethodNoteTimeAndOriginalProgress()
    {
        TaskRecommendation task = task("ranged_70", 63);
        service.add(A, task, task.getMethods().get(1));
        service.edit(A, task.getId(), "Restock bolts, then return to the assignment.", 45);
        service.addCustom(A, "Bank crafting supplies");
        TaskRecommendation updated = task("ranged_70", 65);
        service.add(A, updated, updated.getDefaultMethod());
        SessionPlan reloaded = new SessionPlanService(config, new Gson()).load(A);
        assertEquals(2, reloaded.entries.size());
        SessionPlan.Entry first = reloaded.entries.get(0);
        assertEquals("ranged_70", first.id);
        assertEquals("crabs", first.methodId);
        assertEquals(63, first.queuedCurrent);
        assertEquals("Restock bolts, then return to the assignment.", first.note);
        assertEquals(45, reloaded.plannedMinutes());
        assertTrue(reloaded.entries.get(1).isCustom());
    }

    @Test public void finishAndUndoRestoreTheStepAtItsPosition()
    {
        for (int i = 0; i < 3; i++) service.add(A, task("goal" + i, 63), null);
        service.edit(A, "goal1", "Check bank first", 20);
        service.move(A, "goal2", -1);
        service.finish(A, "goal2");
        SessionPlan plan = service.load(A);
        assertEquals("goal1", plan.entries.get(1).id);
        assertEquals("goal2", plan.lastRemoved.id);
        new SessionPlanService(config, new Gson()).undo(A);
        assertEquals("goal2", service.load(A).entries.get(1).id);
        assertEquals("Check bank first", service.load(A).entries.get(2).note);
        assertNull(service.load(A).lastRemoved);
    }

    @Test public void profileSwitchRejectsDelayedEditsAndKeepsIndependentQueues()
    {
        service.add(A, task("ranged_70", 63), null);
        String before = saved.get(A);
        active.set(B);
        service.addCustom(B, "Other account goal");
        try { service.edit(A, "ranged_70", "Stale edit", 10); fail(); }
        catch (IllegalStateException expected) { }
        assertEquals(before, saved.get(A));
        assertEquals("Other account goal", service.load(B).entries.get(0).title);
        active.set(A);
        assertEquals("ranged_70", service.load(A).entries.get(0).id);
    }

    @Test public void switchDuringReadDoesNotSaveToEitherProfile()
    {
        when(config.getConfiguration(eq("ironassistant"), eq(A), eq("sessionPlanV1")))
            .thenAnswer(i -> { active.set(B); return null; });
        try { service.addCustom(A, "Race"); fail(); }
        catch (IllegalStateException expected) { }
        assertTrue(saved.isEmpty());
    }

    @Test public void destinationIsExplicitEvenIfProfileChangesInsideTheWrite()
    {
        doAnswer(i ->
        {
            active.set(B);
            saved.put(i.getArgument(1), i.getArgument(3));
            return null;
        }).when(config).setConfiguration(eq("ironassistant"), eq(A), eq("sessionPlanV1"), anyString());
        service.addCustom(A, "Original account");
        assertEquals("Original account", service.load(A).entries.get(0).title);
        assertTrue(service.load(B).entries.isEmpty());
    }

    @Test public void unreadablePlansAreKeptVerbatim()
    {
        for (String broken : new String[]{"{", "{}", "{\"version\":99,\"entries\":[]}",
            "{\"version\":1,\"entries\":null}", "{\"version\":1,\"entries\":[null]}",
            "{\"version\":1,\"entries\":[{\"id\":\"x\",\"title\":\"X\",\"minutes\":-1}]}"})
        {
            saved.put(A, broken);
            try { service.addCustom(A, "Do not overwrite"); fail(broken); }
            catch (RuntimeException expected) { }
            assertEquals(broken, saved.get(A));
        }
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString(), anyString());
    }

    @Test public void fullQueueCanUpdateExistingGoalButDoesNotDropAnotherGoal()
    {
        for (int i = 0; i < 8; i++) service.add(A, task("goal" + i, 63), null);
        TaskRecommendation existing = task("goal0", 64);
        service.add(A, existing, existing.getDefaultMethod());
        assertEquals(8, service.load(A).entries.size());
        try { service.addCustom(A, "Overflow"); fail(); }
        catch (IllegalArgumentException expected) { }
        assertEquals(8, service.load(A).entries.size());
        assertEquals("crabs", service.load(A).entries.get(0).methodId);
    }

    @Test public void invalidEditsDoNotReplaceTheSavedReminder()
    {
        service.add(A, task("goal", 63), null);
        service.edit(A, "goal", "Keep me", 30);
        for (int minutes : new int[]{-1, 481})
        {
            try { service.edit(A, "goal", "Bad time", minutes); fail(); }
            catch (IllegalArgumentException expected) { }
        }
        try { service.edit(A, "goal", "x".repeat(241), 20); fail(); }
        catch (IllegalArgumentException expected) { }
        assertEquals("Keep me", service.load(A).entries.get(0).note);
        assertEquals(30, service.load(A).entries.get(0).minutes);
    }
}
