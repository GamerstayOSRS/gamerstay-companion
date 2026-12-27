package com.ironassistant;

import com.google.gson.Gson;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.name.Names;
import com.ironassistant.diary.DiaryCatalog;
import com.ironassistant.questitems.QuestItemCatalog;
import com.ironassistant.routines.FarmingIntegrationService;
import java.nio.file.Path;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.WorldType;
import net.runelite.client.Notifier;
import net.runelite.client.RuneLite;
import net.runelite.client.audio.AudioPlayer;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.util.GameEventManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.game.ItemManager;
import net.runelite.client.hiscore.HiscoreClient;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.timetracking.Tab;
import net.runelite.client.plugins.timetracking.TimeTrackingConfig;
import net.runelite.client.plugins.timetracking.TimeTrackingPlugin;
import net.runelite.client.task.Scheduler;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import net.runelite.client.util.AsyncBufferedImage;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Runs RuneLite's real plugin loader and our real service graph and sidebar. */
public class PluginStartupTest
{
    private final ConfigManager config = mock(ConfigManager.class);
    private final ClientToolbar toolbar = mock(ClientToolbar.class);
    private final Client client = mock(Client.class);
    private final ItemManager items = mock(ItemManager.class);
    private final ClientThread clientThread = mock(ClientThread.class);
    private Injector previousInjector;
    private PluginManager manager;

    @Before public void setup()
    {
        previousInjector = RuneLite.getInjector();
        when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);
        when(client.getWorldType()).thenReturn(EnumSet.noneOf(WorldType.class));
        when(config.getConfig(IronAssistantConfig.class)).thenReturn(new IronAssistantConfig() {});
        when(config.getConfig(TimeTrackingConfig.class)).thenReturn(new TimeTrackingConfig()
        {
            @Override public void setActiveTab(Tab tab) { }
        });
        when(items.getImage(anyInt())).thenAnswer(i ->
            new AsyncBufferedImage(clientThread, 1, 1, BufferedImage.TYPE_INT_ARGB));
        Injector root = Guice.createInjector(new AbstractModule()
        {
            @Override protected void configure()
            {
                bindConstant().annotatedWith(Names.named("developerMode")).to(true);
                bindConstant().annotatedWith(Names.named("safeMode")).to(false);
                bind(Client.class).toProvider(() -> client);
                bind(ClientThread.class).toProvider(() -> clientThread);
                bind(ConfigManager.class).toProvider(() -> config);
                bind(ClientToolbar.class).toProvider(() -> toolbar);
                bind(ItemManager.class).toProvider(() -> items);
                fake(net.runelite.client.game.NpcUtil.class);
                bind(Gson.class).toInstance(new Gson());
                bind(EventBus.class).toInstance(new EventBus());
                fake(Scheduler.class);
                fake(GameEventManager.class);
                fake(AudioPlayer.class);
                fake(HiscoreClient.class);
                fake(Notifier.class);
                fake(ScheduledExecutorService.class);
                fake(OverlayManager.class);
                fake(WorldMapPointManager.class);
            }

            private <T> void fake(Class<T> type)
            {
                T value = mock(type);
                // Providers prevent Guice from injecting private fields of core mocks.
                bind(type).toProvider(() -> value);
            }
        });
        RuneLite.setInjector(root);
        manager = root.getInstance(PluginManager.class);
    }

    @After public void cleanup() throws Exception
    {
        try
        {
            SwingUtilities.invokeAndWait(() ->
            {
                for (Plugin plugin : manager.getPlugins())
                {
                    if (manager.isPluginActive(plugin))
                    {
                        try { manager.stopPlugin(plugin); }
                        catch (Exception ex) { throw new AssertionError(ex); }
                    }
                }
            });
        }
        finally { RuneLite.setInjector(previousInjector); }
    }

    @Test public void sidebarAndPlanningCataloguesLoadFromTheSameArtifact() throws Exception
    {
        String artifact = System.getProperty("gamerstay.candidate");
        if (artifact != null)
        {
            Path jar = Path.of(artifact).toRealPath();
            for (Class<?> type : List.of(IronAssistantPlugin.class, SlayerSetup.class, QuestItemCatalog.class, DiaryCatalog.class))
            {
                assertEquals(jar, Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toRealPath());
                String name = (type == IronAssistantPlugin.class || type == SlayerSetup.class) ? "gamerstay-icon.png" : "catalog.json";
                java.net.URL resource = type.getResource(name);
                assertNotNull(name, resource);
                assertEquals("jar", resource.getProtocol());
                java.net.JarURLConnection source = (java.net.JarURLConnection) resource.openConnection();
                assertEquals(jar, Path.of(source.getJarFileURL().toURI()).toRealPath());
            }
        }
        IronAssistantPlugin plugin = loadAndStart();
        assertSidebarRegistered();
        Injector injector = plugin.getInjector();
        assertEquals(207, injector.getInstance(QuestItemCatalog.class).entries().size());
        assertEquals(48, injector.getInstance(DiaryCatalog.class).tiers().size());
    }

    @Test public void registersSidebarWithNoTimeTrackingPlugin() throws Exception
    {
        IronAssistantPlugin plugin = loadAndStart();
        assertFalse(plugin.getInjector().getInstance(FarmingIntegrationService.class).isTimeTrackingActive());
        assertSidebarRegistered();
    }

    @Test public void registersSidebarWhenTimeTrackingIsLoadedButDisabled() throws Exception
    {
        manager.getPlugins().add(new TimeTrackingPlugin());
        loadAndStart();
        assertSidebarRegistered();
    }

    @Test public void disablingAndEnablingRestoresTheSidebar() throws Exception
    {
        IronAssistantPlugin plugin = loadAndStart();
        SwingUtilities.invokeAndWait(() ->
        {
            try
            {
                assertTrue(manager.stopPlugin(plugin));
                assertTrue(manager.startPlugin(plugin));
            }
            catch (Exception ex) { throw new AssertionError(ex); }
        });
        verify(toolbar, times(2)).addNavigation(any(NavigationButton.class));
        verify(toolbar).removeNavigation(any(NavigationButton.class));
    }

    private IronAssistantPlugin loadAndStart() throws Exception
    {
        List<Plugin> loaded = manager.loadPlugins(Collections.singletonList(IronAssistantPlugin.class), null);
        assertEquals("RuneLite must instantiate Gamerstay Companion", 1, loaded.size());
        Plugin plugin = loaded.get(0);
        SwingUtilities.invokeAndWait(() ->
        {
            try { assertTrue(manager.startPlugin(plugin)); }
            catch (Exception ex) { throw new AssertionError(ex); }
        });
        assertTrue(manager.isPluginActive(plugin));
        return (IronAssistantPlugin) plugin;
    }

    private void assertSidebarRegistered()
    {
        ArgumentCaptor<NavigationButton> button = ArgumentCaptor.forClass(NavigationButton.class);
        verify(toolbar).addNavigation(button.capture());
        assertEquals("Gamerstay Companion", button.getValue().getTooltip());
        assertNotNull(button.getValue().getPanel());
        assertEquals(24, button.getValue().getIcon().getWidth());
        assertEquals(24, button.getValue().getIcon().getHeight());
    }
}
