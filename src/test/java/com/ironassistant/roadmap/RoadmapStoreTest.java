package com.ironassistant.roadmap;

import com.google.gson.Gson;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.runelite.client.config.ConfigManager;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class RoadmapStoreTest
{
    private final ConfigManager config = mock(ConfigManager.class);
    private final Map<String, String> saved = new HashMap<>();
    private RoadmapStore store;
    @Before public void setup()
    {
        when(config.getRSProfileKey()).thenReturn("a");
        when(config.getConfiguration(eq("ironassistant"), anyString(), eq("unlockRoadmapV1"))).thenAnswer(i -> saved.get(i.getArgument(1)));
        doAnswer(i -> { saved.put(i.getArgument(1), i.getArgument(3)); return null; }).when(config)
            .setConfiguration(eq("ironassistant"), anyString(), eq("unlockRoadmapV1"), anyString());
        store = new RoadmapStore(config, new Gson());
    }
    @Test public void goalsPersistPerProfileAndRemovingOneKeepsTheOthers()
    {
        store.change("a", Collections.emptyList(), "GOAL_A", true);
        store.change("a", Arrays.asList("GOAL_A"), "GOAL_B", true);
        assertEquals(Arrays.asList("GOAL_A", "GOAL_B"), new RoadmapStore(config, new Gson()).load("a"));
        store.change("a", store.load("a"), "GOAL_A", false);
        assertEquals(Arrays.asList("GOAL_B"), store.load("a")); assertTrue(store.load("b").isEmpty());
    }
    @Test public void staleEditsCannotOverwriteAnotherClientOrAccount()
    {
        store.change("a", Collections.emptyList(), "FIRST", true);
        try { store.change("a", Collections.emptyList(), "SECOND", true); fail(); } catch (IllegalStateException expected) { }
        when(config.getRSProfileKey()).thenReturn("b");
        try { store.change("a", store.load("a"), "SECOND", true); fail(); } catch (IllegalStateException expected) { }
        assertEquals(Arrays.asList("FIRST"), store.load("a"));
    }
    @Test public void corruptedOrNewerDataIsNotReplaced()
    {
        for (String json : Arrays.asList("{", "{}", "{\"version\":null,\"targets\":[]}", "{\"version\":1.5,\"targets\":[]}", "{\"version\":2,\"targets\":[]}", "{\"version\":1,\"targets\":[null]}"))
        {
            saved.put("a", json);
            try { store.change("a", Collections.emptyList(), "FIRST", true); fail(); } catch (IllegalStateException expected) { }
            assertEquals(json, saved.get("a"));
        }
    }
    @Test public void theThreeGoalLimitAndUnknownSavedIdsArePreserved()
    {
        for (String goal : Arrays.asList("A", "B", "FUTURE_QUEST")) store.change("a", store.load("a"), goal, true);
        try { store.change("a", store.load("a"), "D", true); fail(); } catch (IllegalArgumentException expected) { }
        assertEquals(3, store.load("a").size()); assertTrue(store.load("a").contains("FUTURE_QUEST"));
    }
}
