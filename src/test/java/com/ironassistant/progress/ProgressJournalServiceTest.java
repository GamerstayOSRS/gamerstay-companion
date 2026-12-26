package com.ironassistant.progress;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.ironassistant.model.AccountSnapshot;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import net.runelite.api.Quest;
import net.runelite.client.config.ConfigManager;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class ProgressJournalServiceTest
{
    private final ConfigManager config = mock(ConfigManager.class);
    private final Gson gson = new Gson();
    private final Map<String, String> saved = new HashMap<>();
    private final AtomicLong clock = new AtomicLong(1_700_000_000_000L);
    private final AtomicLong nanos = new AtomicLong();
    private ProgressJournalService service;
    private AccountSnapshot snapshot;

    @Before public void setup()
    {
        when(config.getRSProfileKey()).thenReturn("a");
        when(config.getConfiguration(eq("ironassistant"), anyString(), eq("progressJournalV1")))
            .thenAnswer(i -> saved.get(i.getArgument(1)));
        doAnswer(i -> { saved.put(i.getArgument(1), i.getArgument(3)); return null; }).when(config)
            .setConfiguration(eq("ironassistant"), anyString(), eq("progressJournalV1"), anyString());
        service = newService();
        snapshot = new AccountSnapshot();
        snapshot.skills.put("crafting", new AccountSnapshot.SkillSnapshot(10, 12, 1154));
        snapshot.quests.finished.add(Quest.COOKS_ASSISTANT.getName());
        snapshot.quests.notStarted.add(Quest.DRUIDIC_RITUAL.getName());
    }

    private ProgressJournalService newService() { return new ProgressJournalService(config, gson, clock::get, nanos::get); }
    private void gain(int xp, int level)
    {
        clock.addAndGet(1000L);
        snapshot.skills.get("crafting").experience = xp;
        snapshot.skills.get("crafting").level = level;
        service.observe("a", snapshot);
    }

    @Test public void initialTotalsAreNotGainsAndLevelsUseBaseLevel()
    {
        service.observe("a", snapshot);
        assertEquals(0, service.view("a").current.totalXp());
        gain(2000, 13);
        assertEquals(846, service.view("a").current.totalXp());
        assertEquals(3, service.view("a").current.levels());
        snapshot.skills.put("fishing", new AccountSnapshot.SkillSnapshot(90, 90, 5_000_000));
        service.observe("a", snapshot);
        assertEquals(846, service.view("a").current.totalXp());
    }

    @Test public void onlyPreviouslyObservedUnfinishedQuestsBecomeCompletions()
    {
        service.observe("a", snapshot);
        snapshot.quests.notStarted.clear();
        snapshot.quests.finished.add(Quest.DRUIDIC_RITUAL.getName());
        snapshot.quests.finished.add(Quest.WATERFALL_QUEST.getName()); // unknown at the baseline
        service.observe("a", snapshot);
        assertEquals(java.util.Collections.singletonList(Quest.DRUIDIC_RITUAL.getId()), service.view("a").current.quests);
    }

    @Test public void checkpointSpansVisitsAndUndoSurvivesRestart()
    {
        service.observe("a", snapshot);
        gain(2000, 13);
        service.setCheckpoint("a");
        gain(2500, 14);
        assertEquals(500, service.view("a").checkpoint.totalXp());
        service.disconnect();
        service = newService();
        service.observe("a", snapshot);
        assertEquals(0, service.view("a").current.totalXp());
        assertEquals(500, service.view("a").checkpoint.totalXp());
        service.undoCheckpoint("a");
        assertEquals(1346, service.view("a").checkpoint.totalXp());
        assertFalse(service.view("a").canUndo);
    }

    @Test public void normalLogoutSavesTheLatestGainToOriginalProfile()
    {
        service.observe("a", snapshot);
        gain(2000, 13);
        when(config.getRSProfileKey()).thenReturn("b");
        service.disconnect();
        assertNull(saved.get("b"));
        ProgressJournal persisted = gson.fromJson(saved.get("a"), ProgressJournal.class);
        assertNull(persisted.active);
        assertEquals(846, persisted.history.get(0).totalXp());
        assertFalse(persisted.history.get(0).recovered);
    }

    @Test public void unexpectedExitRecoversOnlyTheLastSavedObservation()
    {
        service.observe("a", snapshot);
        nanos.set(60_000_000_000L);
        gain(2000, 13);
        gain(2200, 14); // not checkpointed yet
        service = newService();
        service.observe("a", snapshot);
        ProgressJournal.View view = service.view("a");
        assertTrue(view.history.get(0).recovered);
        assertEquals(846, view.history.get(0).totalXp());
        assertEquals(0, view.current.totalXp());
        assertEquals(1046, view.checkpoint.totalXp());
        assertNotNull(gson.fromJson(saved.get("a"), ProgressJournal.class).active);
    }

    @Test public void historyIsBoundedAndViewsAreDetached()
    {
        for (int i = 0; i < 8; i++)
        {
            service.observe("a", snapshot);
            gain(2000 + i * 100, 13);
            service.disconnect();
        }
        service.observe("a", snapshot);
        ProgressJournal.View view = service.view("a");
        assertEquals(5, view.history.size());
        view.history.get(0).skills.clear();
        view.history.clear();
        view.checkpoint.skills.clear();
        assertEquals(5, service.view("a").history.size());
        assertEquals(100, service.view("a").history.get(0).totalXp());
        assertEquals(1546, service.view("a").checkpoint.totalXp());
    }

    @Test public void xpAndQuestRegressionsDoNotCreateFakeGains()
    {
        service.observe("a", snapshot);
        gain(100, 2);
        assertEquals(0, service.view("a").current.totalXp());
        gain(2000, 13);
        snapshot.quests.finished.clear();
        gain(2500, 14);
        assertEquals(846, service.view("a").current.totalXp());
        snapshot.quests.finished.add(Quest.COOKS_ASSISTANT.getName());
        gain(2600, 14);
        assertEquals(1446, service.view("a").current.totalXp());
    }

    @Test public void eventsAreBatchedAndIdleTickFlushesPendingProgress()
    {
        service.observe("a", snapshot);
        for (int i = 0; i < 30; i++) gain(2000 + i, 13);
        verify(config, times(1)).setConfiguration(eq("ironassistant"), eq("a"), eq("progressJournalV1"), anyString());
        nanos.set(60_000_000_000L);
        service.tick();
        verify(config, times(2)).setConfiguration(eq("ironassistant"), eq("a"), eq("progressJournalV1"), anyString());
        service.tick();
        verify(config, times(2)).setConfiguration(eq("ironassistant"), eq("a"), eq("progressJournalV1"), anyString());
    }

    @Test public void accountSwitchHidesOldProgressAndRejectsStaleCheckpoint()
    {
        service.observe("a", snapshot);
        when(config.getRSProfileKey()).thenReturn("b");
        assertNull(service.view("b").current);
        try { service.setCheckpoint("a"); fail(); } catch (IllegalStateException expected) { }
        service.observe("a", snapshot);
        service.observe("b", snapshot);
        assertNull(service.view("a").current);
        assertEquals(0, service.view("b").current.totalXp());
        assertNotNull(saved.get("a"));
        assertNotNull(saved.get("b"));
    }

    @Test public void malformedAndNewerVersionsArePreserved()
    {
        for (String invalid : new String[]{"{", "{}", "null", "{\"version\":2,\"history\":[]}", "{\"version\":1,\"history\":[null]}"})
        {
            saved.put("a", invalid);
            service = newService();
            service.observe("a", snapshot);
            assertFalse(service.view("a").canSetCheckpoint);
            assertTrue(service.view("a").message.contains("saved data was kept"));
            service.disconnect();
            assertEquals(invalid, saved.get("a"));
        }
    }

    @Test public void externalConfigChangesPauseRatherThanOverwriteAnotherClient()
    {
        service.observe("a", snapshot);
        saved.put("a", "external update");
        gain(2000, 13);
        nanos.set(60_000_000_000L);
        service.tick();
        assertTrue(service.view("a").message.contains("another client"));
        service.disconnect();
        assertEquals("external update", saved.get("a"));
    }

    @Test public void savingFailuresAreVisibleAndDoNotKeepWritingEveryTick()
    {
        doThrow(new IllegalStateException("disk")).when(config)
            .setConfiguration(eq("ironassistant"), eq("a"), eq("progressJournalV1"), anyString());
        service.observe("a", snapshot);
        assertTrue(service.view("a").message.contains("could not be saved"));
        nanos.set(120_000_000_000L);
        service.tick();
        service.observe("a", snapshot);
        verify(config, times(1)).setConfiguration(eq("ironassistant"), eq("a"), eq("progressJournalV1"), anyString());
    }

    @Test public void emptyAndInvalidSkillScansDoNotStartAVisit()
    {
        service.observe("a", new AccountSnapshot());
        snapshot.skills.get("crafting").level = 0;
        service.observe("a", snapshot);
        assertNull(service.view("a").current);
        assertTrue(saved.isEmpty());
    }

    @Test public void wallClockRollbackCannotReverseVisitTimes()
    {
        service.observe("a", snapshot);
        clock.set(1L);
        gain(2000, 13);
        ProgressJournal.Summary summary = service.view("a").current;
        assertTrue(summary.observedAt >= summary.startedAt);
    }
}
