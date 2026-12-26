package com.ironassistant.supplies;

import com.google.gson.Gson;
import net.runelite.client.config.ConfigManager;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class SupplyPlanServiceTest
{
    @Test public void budgetsPersistPerProfileAndRemovalReleasesThem()
    {
        Map<String, String> storage = new HashMap<>();
        AtomicReference<String> profile = new AtomicReference<>("a");
        ConfigManager config = mock(ConfigManager.class);
        when(config.getRSProfileKey()).thenAnswer(i -> profile.get());
        when(config.getConfiguration(anyString(), anyString(), anyString())).thenAnswer(i -> storage.get(i.getArgument(1)));
        doAnswer(i -> { storage.put(i.getArgument(1), i.getArgument(3)); return null; })
            .when(config).setConfiguration(anyString(), anyString(), anyString(), anyString());
        SupplyPlanService service = new SupplyPlanService(config, new Gson());
        service.put(profile.get(), "slayer", "Slayer", "Prayer potion(4)", 8);
        service.put(profile.get(), "slayer", "Slayer", "Prayer potion", 12);
        assertEquals(1, service.load(profile.get()).goals.size());
        assertEquals(Long.valueOf(12), service.load(profile.get()).goals.get(0).items.get("prayer potion"));
        profile.set("b");
        assertTrue(service.load(profile.get()).goals.isEmpty());
        service.put(profile.get(), "boss", "Boss", "Shark", 10);
        profile.set("a");
        assertEquals("Slayer", service.load(profile.get()).goals.get(0).title);
        service.remove(profile.get(), "slayer", "prayer potion");
        assertTrue(service.load(profile.get()).goals.isEmpty());
        profile.set("b");
        assertEquals("Boss", service.load(profile.get()).goals.get(0).title);
    }
    @Test public void corruptOrNewerSavedDataIsNeverSilentlyOverwritten()
    {
        ConfigManager config = mock(ConfigManager.class);
        when(config.getRSProfileKey()).thenReturn("a");
        when(config.getConfiguration(anyString(), anyString(), anyString())).thenReturn("{\"version\":99}");
        SupplyPlanService service = new SupplyPlanService(config, new Gson());
        try { service.put("a", "slayer", "Slayer", "Shark", 5); fail("Expected unsupported data"); }
        catch (IllegalStateException expected) { }
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString(), anyString());
    }

    @Test public void accountChangeDuringReadCannotMoveABudgetToTheNextAccount()
    {
        ConfigManager config = mock(ConfigManager.class);
        AtomicReference<String> active = new AtomicReference<>("a");
        when(config.getRSProfileKey()).thenAnswer(i -> active.get());
        when(config.getConfiguration(anyString(), eq("a"), anyString()))
            .thenAnswer(i -> { active.set("b"); return null; });
        SupplyPlanService service = new SupplyPlanService(config, new Gson());
        try { service.put("a", "goal", "Goal", "Shark", 5); fail(); }
        catch (IllegalStateException expected) { }
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString(), anyString());
    }

    @Test public void incompleteSavedBudgetIsNotReplacedWithABlankOne()
    {
        ConfigManager config = mock(ConfigManager.class);
        when(config.getRSProfileKey()).thenReturn("a");
        SupplyPlanService service = new SupplyPlanService(config, new Gson());
        for (String value : new String[]{"{}", "{\"version\":1,\"goals\":[null]}", "{\"version\":1,\"goals\":null}"})
        {
            when(config.getConfiguration(anyString(), anyString(), anyString())).thenReturn(value);
            try { service.put("a", "goal", "Goal", "Shark", 5); fail(); }
            catch (IllegalStateException expected) { }
        }
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString(), anyString());
    }
}
