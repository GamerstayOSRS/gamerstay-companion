package com.ironassistant;

import com.google.gson.Gson;
import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.questitems.QuestItemPlan;
import com.ironassistant.questitems.QuestItemService;
import com.ironassistant.routines.FarmingIntegrationService;
import com.ironassistant.routines.FarmingLocationPreferenceService;
import com.ironassistant.routines.RoutineTimerService;
import com.ironassistant.routines.RoutineTimerState;
import com.ironassistant.session.SessionPlanService;
import com.ironassistant.session.SessionTimerView;
import com.ironassistant.slayer.SlayerTaskService;
import com.ironassistant.supplies.SupplyPlanService;
import com.ironassistant.tasks.RecommendationService;
import com.ironassistant.tasks.TaskCategory;
import com.ironassistant.tasks.TaskRecommendation;
import com.ironassistant.tasks.TaskStateService;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.InventoryID;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.Notifier;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class PlanningAccountLifecycleTest
{
    private final IronAssistantPlugin plugin = new IronAssistantPlugin();
    private final Client client = mock(Client.class);
    private final ConfigManager config = mock(ConfigManager.class);
    private final SnapshotService snapshots = mock(SnapshotService.class);
    private final IronAssistantPanel panel = mock(IronAssistantPanel.class);
    private final List<Runnable> background = new ArrayList<>();
    private final List<Runnable> clientCalls = new ArrayList<>();
    private final AccountSnapshot snapshot = new AccountSnapshot();
    private final TaskRecommendation task = TaskRecommendation.builder("goal", "Original goal", TaskCategory.PVM).build();

    @Before public void setup() throws Exception
    {
        Player player = mock(Player.class);
        when(player.getName()).thenReturn("Account A");
        when(client.getLocalPlayer()).thenReturn(player);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(config.getRSProfileKey()).thenReturn("rsprofile.a");
        ClientThread thread = mock(ClientThread.class);
        doAnswer(i -> { clientCalls.add(i.getArgument(0)); return null; }).when(thread).invokeLater(any(Runnable.class));
        ScheduledExecutorService executor = mock(ScheduledExecutorService.class);
        doAnswer(i -> { background.add(i.getArgument(0)); return null; }).when(executor).execute(any(Runnable.class));
        RoutineTimerService timers = mock(RoutineTimerService.class);
        when(timers.getState()).thenReturn(new RoutineTimerState());
        when(snapshots.sanitizePlaceholders(any())).thenAnswer(i -> i.getArgument(0));
        put("client", client);
        put("clientThread", thread);
        put("profileConfig", config);
        put("config", mock(IronAssistantConfig.class));
        put("snapshotService", snapshots);
        put("recommendationService", mock(RecommendationService.class));
        put("slayerTaskService", mock(SlayerTaskService.class));
        put("farmingIntegrationService", mock(FarmingIntegrationService.class));
        put("farmingLocationPreferenceService", mock(FarmingLocationPreferenceService.class));
        put("taskStateService", mock(TaskStateService.class));
        put("routineTimerService", timers);
        put("sessionPlanService", new SessionPlanService(config, new Gson()));
        put("progressJournalService", new com.ironassistant.progress.ProgressJournalService(config, new Gson()));
        put("supplyPlanService", new SupplyPlanService(config, new Gson()));
        put("executor", executor);
        put("panel", panel);
        snapshot.account.username = "Account A";
        restoreIdentity();
    }

    @Test public void serverDropsReachOnlyTheLoggedInAssignment() throws Exception
    {
        var active = new com.ironassistant.slayer.SlayerHunt(config, new Gson());
        active.connect("rsprofile.a");
        put("hunt", active);
        var manager = mock(net.runelite.client.game.ItemManager.class);
        var coins = mock(net.runelite.api.ItemComposition.class);
        when(coins.getName()).thenReturn("Coins");
        when(coins.getPlaceholderTemplateId()).thenReturn(-1);
        when(manager.canonicalize(995)).thenReturn(995);
        when(manager.getItemComposition(995)).thenReturn(coins);
        put("profitPrices", new com.ironassistant.profit.ProfitPrices(manager));

        var status = new com.ironassistant.slayer.SlayerStatus();
        status.taskName = "Ankou";
        status.initialAmount = 10;
        for (int left : new int[] {10, 9})
        {
            status.amount = left;
            when(client.getVarpValue(net.runelite.api.gameval.VarPlayerID.SLAYER_COUNT)).thenReturn(left);
            active.tick(client, status, Collections.emptyMap(), false, com.ironassistant.profit.ProfitBasis.SHOP);
        }
        var events = new net.runelite.client.eventbus.EventBus();
        events.register(plugin);
        var npc = mock(net.runelite.api.NPCComposition.class);
        when(npc.getName()).thenReturn("Ankou");
        var drop = new net.runelite.client.events.ServerNpcLoot(npc,
            List.of(new net.runelite.client.game.ItemStack(995, 420)));
        events.post(drop);
        assertEquals(420, plugin.getHunt().loot.value.intValueExact());
        when(config.getRSProfileKey()).thenReturn("rsprofile.b");
        events.post(drop);
        assertNull(plugin.getHunt());
        assertEquals(420, active.view().loot.value.intValueExact());
    }

    @Test public void brineRatDropsThroughRuneLiteLootManager() throws Exception
    {
        // Actual LootManager and event bus: one kill without a server report, one with both.
        var events = new net.runelite.client.eventbus.EventBus();
        var dying = mock(net.runelite.client.game.NpcUtil.class);
        var loot = com.google.inject.Guice.createInjector(binder -> {
            binder.bind(Client.class).toInstance(client);
            binder.bind(net.runelite.client.eventbus.EventBus.class).toInstance(events);
            binder.bind(net.runelite.client.game.NpcUtil.class).toInstance(dying);
        }).getInstance(net.runelite.client.game.LootManager.class);
        events.register(plugin);
        var manager = mock(net.runelite.client.game.ItemManager.class);
        var coins = mock(net.runelite.api.ItemComposition.class);
        when(coins.getName()).thenReturn("Coins");
        when(coins.getPlaceholderTemplateId()).thenReturn(-1);
        when(manager.canonicalize(995)).thenReturn(995);
        when(manager.getItemComposition(995)).thenReturn(coins);
        var prices = new com.ironassistant.profit.ProfitPrices(manager);
        put("profitPrices", prices);
        put("profitService", new com.ironassistant.profit.ProfitService(config, new Gson()));
        put("profitCollector", new com.ironassistant.profit.ProfitCollector(client, prices));
        put("hunt", new com.ironassistant.slayer.SlayerHunt(config, new Gson()));
        put("slayerTaskService", new SlayerTaskService(config, new RecommendationService(), manager));
        when(config.getRSProfileConfiguration("slayer", "taskName")).thenReturn("Brine rats");
        when(config.getRSProfileConfiguration("slayer", "amount")).thenReturn("30");
        when(config.getRSProfileConfiguration("slayer", "initialAmount")).thenReturn("50");
        int counter = net.runelite.api.gameval.VarPlayerID.SLAYER_COUNT;
        when(client.getVarpValue(counter)).thenReturn(30);
        call("tickProfit", new Class<?>[0]);
        assertEquals("Brine rats", plugin.getHunt().run.name);

        var npc = mock(net.runelite.api.NPC.class);
        var def = mock(net.runelite.api.NPCComposition.class);
        when(def.getName()).thenReturn("Brine rat");
        when(def.getId()).thenReturn(4501);
        when(client.getNpcDefinition(4501)).thenReturn(def);
        when(npc.getId()).thenReturn(4501);
        when(npc.getName()).thenReturn("Brine rat");
        when(dying.isDying(npc)).thenReturn(true);
        var point = new net.runelite.api.coords.WorldPoint(2690, 10120, 0);
        when(npc.getWorldArea()).thenReturn(point.toWorldArea());
        var world = mock(net.runelite.api.WorldView.class);
        when(client.findWorldViewFromWorldPoint(point)).thenReturn(world);
        when(world.getBaseX()).thenReturn(point.getX()-24);
        when(world.getBaseY()).thenReturn(point.getY()-32);
        when(world.getSizeX()).thenReturn(104);
        when(world.getSizeY()).thenReturn(104);
        var tile = mock(net.runelite.api.Tile.class);
        var local = net.runelite.api.coords.LocalPoint.fromScene(24, 32, world);
        when(tile.getLocalLocation()).thenReturn(local);
        var item = mock(net.runelite.api.TileItem.class);
        when(item.getId()).thenReturn(995);
        when(item.getQuantity()).thenReturn(42);
        for (int kill = 1; kill <= 2; kill++)
        {
            events.post(new net.runelite.api.events.ItemSpawned(tile, item));
            events.post(new net.runelite.api.events.NpcDespawned(npc));
            if (kill == 2)
            {
                var evt = new net.runelite.api.events.ScriptPreFired(net.runelite.api.ScriptID.LOOTTRACKER_ADD_LOOT);
                var script = mock(net.runelite.api.ScriptEvent.class);
                when(script.getArguments()).thenReturn(new Object[]{0, 4501, 1, 995, 42});
                evt.setScriptEvent(script);
                events.post(evt);
            }
            when(client.getVarpValue(counter)).thenReturn(30-kill);
            loot.onGameTick(new net.runelite.api.events.GameTick());
            call("tickProfit", new Class<?>[0]);
            when(config.getRSProfileConfiguration("slayer", "amount")).thenReturn(Integer.toString(30-kill));
            for (int i=0; i<7; i++) call("tickProfit", new Class<?>[0]);
            assertEquals(kill, plugin.getHunt().run.credits);
            assertEquals(42*kill, plugin.getHunt().loot.value.intValueExact());
        }
    }

    @Test public void weaponHighlightsOnlyFollowUsableItemsForTheSelectedStyle() throws Exception
    {
        when(((IronAssistantConfig) get("config")).highlightTaskItems()).thenReturn(true);
        put("gearUpgradeService", new com.ironassistant.gear.GearUpgradeService());
        put("currentSnapshot", snapshot);
        snapshot.skills.put("ranged", new AccountSnapshot.SkillSnapshot(74, 82, 0));
        snapshot.inventory.add(new com.ironassistant.model.ItemStackSnapshot(0, 9185, "Rune crossbow", 1));
        snapshot.inventory.add(new com.ironassistant.model.ItemStackSnapshot(1, 12926, "Toxic blowpipe", 1));
        plugin.toggleGearUpgradeHighlights(com.ironassistant.gear.GearStyle.RANGED);
        assertTrue(plugin.shouldHighlightItem("Rune crossbow"));
        assertFalse(plugin.shouldHighlightItem("Rune crossbow (u)"));
        assertFalse(plugin.shouldHighlightItem("Toxic blowpipe"));
        plugin.updateGearHighlightStyle(com.ironassistant.gear.GearStyle.MAGIC);
        assertFalse(plugin.shouldHighlightItem("Rune crossbow"));
        assertFalse(plugin.isGearUpgradeHighlightActive());
        plugin.toggleGearUpgradeHighlights(com.ironassistant.gear.GearStyle.RANGED);
        assertTrue(plugin.isGearUpgradeHighlightActive());
        plugin.clearGuidance();
        assertFalse(plugin.isGearUpgradeHighlightActive());
        assertFalse(plugin.shouldHighlightItem("Rune crossbow"));
    }

    @Test public void slayerRouteAndItemHighlightsAreIndependent() throws Exception
    {
        IronAssistantConfig settings = (IronAssistantConfig) get("config");
        when(settings.highlightTaskItems()).thenReturn(true);
        when(settings.showSceneDestination()).thenReturn(true);
        put("recommendationService", new RecommendationService());
        net.runelite.api.coords.WorldPoint point = new net.runelite.api.coords.WorldPoint(3020, 9800, 0);
        TaskRecommendation assignment = TaskRecommendation.builder("slayer", "Dragons", TaskCategory.PVM)
            .destination(point, "Dungeon").items("anti-dragon shield").build();
        plugin.guideToTask(assignment, null);
        assertEquals(point, plugin.getActiveDestination());
        assertFalse(plugin.shouldHighlightItem("Anti-dragon shield"));
        assertNull(plugin.getActiveTaskId());
        plugin.toggleFocusTask(assignment, null);
        plugin.guideToTask(assignment, null);
        assertTrue(plugin.shouldHighlightItem("Anti-dragon shield"));
        plugin.toggleFocusTask(assignment, null);
        assertEquals(point, plugin.getActiveDestination());
        plugin.guideToTask(assignment, null);
        assertFalse(plugin.shouldHighlightItem("Anti-dragon shield"));
        logout();
        clientCalls.get(0).run();
        assertNull(plugin.getActiveDestination());
        assertNull(get("activeWorldMapPoint"));
    }

    @org.junit.Rule public org.junit.rules.TemporaryFolder temporary = new org.junit.rules.TemporaryFolder();

    @Test public void importCannotOverwriteOrdersOrCrossAProfileChange() throws Exception
    {
        net.runelite.client.util.Filepath root = net.runelite.client.util.Filepath.Unchecked.getRooted(temporary.getRoot().toPath());
        ProfileFiles data = new ProfileFiles(() -> root, new Gson());
        TaskStateService tasks = new TaskStateService(data);
        FarmingLocationPreferenceService patches = new FarmingLocationPreferenceService(data);
        put("files", data);
        put("taskStateService", tasks);
        put("farmingLocationPreferenceService", patches);
        net.runelite.client.util.Filepath input = root.joinSegment("task_order.json");
        input.write("{\"taskIds\":[\"slayer\",\"barrows\"]}");
        plugin.importPreferenceFile(input, "rsprofile.a", 0);
        background.remove(0).run();
        SwingUtilities.invokeAndWait(() -> {});
        assertEquals(List.of("slayer", "barrows"), tasks.loadTaskOrder("rsprofile.a"));
        input.write("{\"taskIds\":[\"new\"]}");
        plugin.importPreferenceFile(input, "rsprofile.a", 0);
        background.remove(0).run();
        assertEquals(List.of("slayer", "barrows"), tasks.loadTaskOrder("rsprofile.a"));

        net.runelite.client.util.Filepath locations = root.joinSegment("farming_locations.json");
        locations.write("{\"excludedPatchKeys\":[\"tree|varrock\"]}");
        plugin.importPreferenceFile(locations, "rsprofile.a", 0);
        when(config.getRSProfileKey()).thenReturn("rsprofile.b");
        background.remove(0).run();
        assertTrue(patches.loadExcluded("rsprofile.a").isEmpty());
        assertTrue(patches.loadExcluded("rsprofile.b").isEmpty());
    }

    @Test public void delayedQuestItemScanCannotReturnAfterAccountReset() throws Exception
    {
        QuestItemService service = mock(QuestItemService.class);
        put("questItemService", service);
        plugin.refreshQuestItems();
        Runnable pending = clientCalls.get(0);
        logout(); restoreIdentity(); pending.run();
        verify(service, never()).analyze(any(), anyBoolean());
    }

    @Test public void olderQueuedQuestItemPanelUpdateCannotReplaceANewerPlan() throws Exception
    {
        QuestItemPlan old = QuestItemPlan.empty("Old");
        QuestItemPlan current = QuestItemPlan.empty("Current");
        SwingUtilities.invokeAndWait(() -> {
            try {
                put("questItemPlan", old); call("updatePanelQuestItems", new Class<?>[0]);
                put("questItemPlan", current); call("updatePanelQuestItems", new Class<?>[0]);
            } catch (Exception ex) { throw new AssertionError(ex); }
        });
        SwingUtilities.invokeAndWait(() -> {});
        verify(panel, never()).setQuestItemPlan(old);
        verify(panel).setQuestItemPlan(current);
    }

    @Test public void queuedDiaryReadCannotSurviveLogoutAndRelogin() throws Exception
    {
        put("diaryReader", new com.ironassistant.diary.DiaryReader(client, new com.ironassistant.diary.DiaryCatalog()));
        plugin.requestDiaries(); plugin.requestDiaries();
        assertEquals(1, clientCalls.size()); Runnable stale = clientCalls.remove(0);
        logout(); restoreIdentity(); stale.run();
        verify(client, never()).getVarbitValue(4499); assertNull(plugin.getDiaryPlan().profile);
    }

    @Test public void diaryReadChangedDuringCaptureCannotPublish() throws Exception
    {
        put("diaryReader", new com.ironassistant.diary.DiaryReader(client, new com.ironassistant.diary.DiaryCatalog()));
        when(client.getVarbitValue(4499)).thenAnswer(i ->
        {
            when(config.getRSProfileKey()).thenReturn("rsprofile.b"); return 1;
        });
        plugin.requestDiaries(); clientCalls.remove(0).run();
        assertNull(plugin.getDiaryPlan().profile);
        verify(panel, never()).refreshDiaries();
    }

    @Test public void diarySessionActionRejectsStaleViewsAndDifferentAccounts() throws Exception
    {
        com.ironassistant.diary.DiaryCatalog catalog = new com.ironassistant.diary.DiaryCatalog();
        Map<String, Boolean> claimed = new HashMap<>();
        catalog.tiers().forEach(t -> claimed.put(t.id, false));
        com.ironassistant.diary.DiaryPlan old = com.ironassistant.diary.DiaryPlanner.build("rsprofile.a", snapshot, catalog.tiers(), claimed);
        put("diaryPlan", new com.ironassistant.diary.DiaryPlan());
        try { plugin.saveDiarySession(old, "ARDOUGNE_EASY"); fail(); } catch (IllegalStateException expected) { }
        put("diaryPlan", old); when(config.getRSProfileKey()).thenReturn("rsprofile.b");
        try { plugin.saveDiarySession(old, "ARDOUGNE_EASY"); fail(); } catch (IllegalStateException expected) { }
        verify(config, never()).setConfiguration(eq("ironassistant"), anyString(), eq("sessionPlanV1"), anyString());
    }

    @Test public void questItemContainerBurstsAreCoalescedAndLogoutClearsPendingWork() throws Exception
    {
        QuestItemService service = mock(QuestItemService.class);
        when(service.analyze(any(), anyBoolean())).thenReturn(QuestItemPlan.empty("Updated"));
        put("questItemService", service);
        for (int i = 0; i < 20; i++) put("questItemsDirty", true);
        call("flushQuestItemRefresh", new Class<?>[0]);
        verify(service, times(1)).analyze(snapshot, false);
        put("questItemsDirty", true);
        for (int i = 0; i < 4; i++) call("flushQuestItemRefresh", new Class<?>[0]);
        verify(service, times(1)).analyze(snapshot, false);
        call("flushQuestItemRefresh", new Class<?>[0]);
        verify(service, times(2)).analyze(snapshot, false);
        put("questItemsDirty", true); logout(); restoreIdentity();
        for (int i = 0; i < 8; i++) call("flushQuestItemRefresh", new Class<?>[0]);
        verify(service, times(2)).analyze(snapshot, false);
    }

    @Test public void questSharedStockChoiceBelongsToTheRenderedProfile() throws Exception
    {
        assertFalse(plugin.isQuestGroupStorageIncluded());
        plugin.setQuestGroupStorageIncluded("rsprofile.a", true);
        verify(config).setConfiguration("ironassistant", "rsprofile.a", "questItemsIncludeGroup", true);
        when(config.getConfiguration("ironassistant", "rsprofile.a", "questItemsIncludeGroup")).thenReturn("true");
        assertTrue(plugin.isQuestGroupStorageIncluded());
        when(config.getRSProfileKey()).thenReturn("rsprofile.b");
        assertFalse(plugin.isQuestGroupStorageIncluded());
        try { plugin.setQuestGroupStorageIncluded("rsprofile.a", false); fail("Stale account write accepted"); }
        catch (IllegalStateException expected) { }
        verify(config, never()).setConfiguration("ironassistant", "rsprofile.a", "questItemsIncludeGroup", false);
    }

    @Test public void exactQuestHighlightIdsDoNotFallBackToAmbiguousNames() throws Exception
    {
        com.ironassistant.questitems.QuestItemAdvice item = new com.ironassistant.questitems.QuestItemAdvice(
            com.ironassistant.questitems.QuestItemAdviceType.KEEP, "Letter", 1, 1,
            Collections.singletonList(4615), Collections.singletonList("The Golem"), "Keep", "Test", null);
        QuestItemPlan plan = new QuestItemPlan(true, "Test", Collections.emptyList(), Collections.singletonList(item),
            Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), 1);
        put("questItemPlan", plan);
        when(((IronAssistantConfig)get("config")).highlightTaskItems()).thenReturn(true);
        plugin.toggleQuestNeededHighlights();
        var manager = mock(net.runelite.client.game.ItemManager.class);
        put("itemManager", manager);
        assertEquals(IronAssistantPlugin.ItemMarker.NEEDED, plugin.itemMarker(4615));
        assertEquals(IronAssistantPlugin.ItemMarker.NONE, plugin.itemMarker(12345));
        verifyNoInteractions(manager);
    }

    @Test public void bankOverlaySkipsIdleLookupsAndRespectsQuestPriorityAndClearFocus() throws Exception
    {
        var settings = (IronAssistantConfig)get("config");
        when(settings.highlightTaskItems()).thenReturn(true);
        var manager = mock(net.runelite.client.game.ItemManager.class);
        put("itemManager", manager);
        for (int id = 1; id <= 1000; id++)
        {
            assertEquals(IronAssistantPlugin.ItemMarker.NONE, plugin.itemMarker(id));
            assertFalse(plugin.shouldMarkBankJunk(id));
        }
        verifyNoInteractions(manager);
        var keep = new com.ironassistant.questitems.QuestItemAdvice(
            com.ironassistant.questitems.QuestItemAdviceType.KEEP, "Letter", 1, 1,
            List.of(4615), List.of("The Golem"), "Keep", "Test", null);
        var junk = new com.ironassistant.questitems.QuestItemAdvice(
            com.ironassistant.questitems.QuestItemAdviceType.NO_KNOWN_USE, "Old key", 1, 1,
            List.of(), List.of(), "Review", "Test", null);
        put("questItemPlan", new QuestItemPlan(true, "Test", List.of(), List.of(keep), List.of(),
            List.of(), List.of(), List.of(junk), List.of(), List.of(), 1));
        plugin.toggleQuestNeededHighlights();
        plugin.toggleBankJunkHighlights();
        plugin.toggleFocusTask(TaskRecommendation.builder("letter", "Letters", TaskCategory.PVM).items("letter").build(), null);
        assertEquals(IronAssistantPlugin.ItemMarker.NEEDED, plugin.itemMarker(4615));
        verifyNoInteractions(manager);
        var item = mock(net.runelite.api.ItemComposition.class);
        when(manager.getItemComposition(1234)).thenReturn(item);
        when(item.getMembersName()).thenReturn(" Old KEY ");
        assertTrue(plugin.shouldMarkBankJunk(1234));
        when(item.getMembersName()).thenReturn("Old key ring");
        assertFalse(plugin.shouldMarkBankJunk(1234));
        when(item.getMembersName()).thenReturn("Letter");
        assertEquals(IronAssistantPlugin.ItemMarker.FOCUS, plugin.itemMarker(1234));
        clearInvocations(manager);
        when(settings.highlightTaskItems()).thenReturn(false);
        assertFalse(plugin.shouldMarkBankJunk(1234));
        assertEquals(IronAssistantPlugin.ItemMarker.NONE, plugin.itemMarker(4615));
        plugin.clearGuidance();
        when(settings.highlightTaskItems()).thenReturn(true);
        assertEquals(IronAssistantPlugin.ItemMarker.NONE, plugin.itemMarker(1234));
        assertFalse(plugin.shouldMarkBankJunk(1234));
        verifyNoInteractions(manager);
    }

    @Test public void selectedLoadoutOverridesGenericGearAndKeepsKeyRingAccess() throws Exception
    {
        when(((IronAssistantConfig)get("config")).highlightTaskItems()).thenReturn(true);
        var assignment = TaskRecommendation.builder("dragons", "Dragons", TaskCategory.PVM).items("Scimitar").build();
        var route = com.ironassistant.tasks.TaskMethod.builder("taverley", "Taverley")
            .items("steel key ring", "Anti-dragon shield").build();
        var gear = new com.ironassistant.tasks.GearSuggestion("Weapon", "Rune   crossbow", "", true, false);
        var loadout = new com.ironassistant.tasks.CombatLoadout("ranged", "Ranged", "Ranged", List.of(gear));
        plugin.toggleFocusTask(assignment, route, loadout);
        assertTrue(plugin.shouldHighlightItem("Rune crossbow"));
        assertFalse(plugin.shouldHighlightItem("Dragon scimitar"));
        assertTrue(plugin.shouldHighlightItem("Anti-dragon shield"));
        var manager = mock(net.runelite.client.game.ItemManager.class);
        put("itemManager", manager);
        var keyRing = mock(net.runelite.api.ItemComposition.class);
        when(manager.getItemComposition(SlayerTaskService.STEEL_KEY_RING_ITEM_ID)).thenReturn(keyRing);
        assertEquals(IronAssistantPlugin.ItemMarker.FOCUS, plugin.itemMarker(SlayerTaskService.STEEL_KEY_RING_ITEM_ID));
        plugin.toggleFocusTask(assignment, route, null);
        assertTrue(plugin.shouldHighlightItem("Dragon scimitar"));
        assertFalse(plugin.shouldHighlightItem("Rune crossbow"));
    }

    @Test public void logoutClearsAccountDataAndRejectsStalePlannerActions() throws Exception
    {
        plugin.toggleFocusTask(task, null);
        put("bankCache", new ContainerSnapshot("bank", Instant.now().toString()));
        logout();
        SwingUtilities.invokeAndWait(() -> { });
        assertNull(plugin.getPlanningProfile());
        assertNull(plugin.getSupplySnapshot());
        assertNull(plugin.getActiveTaskId());
        assertNull(get("bankCache"));
        assertTrue(plugin.getSessionTasks().isEmpty());
        assertTrue(plugin.getSessionPlan().entries.isEmpty());
        verify(panel).clearAccount();
        try { plugin.saveSessionTask("rsprofile.a", task, null); fail(); }
        catch (IllegalStateException expected) { }
        try { plugin.setSupplyBudget("rsprofile.a", "goal", "Goal", "Shark", 10); fail(); }
        catch (IllegalStateException expected) { }
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString(), anyString());
    }

    @Test public void queuedOldSnapshotCannotRepopulateThePanelAfterLogout() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            try { call("showSnapshot", new Class<?>[]{AccountSnapshot.class}, snapshot); logout(); }
            catch (Exception ex) { throw new RuntimeException(ex); }
        });
        SwingUtilities.invokeAndWait(() -> { });
        verify(panel, never()).setSnapshot(anyString(), anyInt(), anyInt(), anyList(), anySet(), any(), any());
    }

    @Test public void callbackFromAnEarlierLoginIsIgnoredEvenAfterReturningToTheSameAccount() throws Exception
    {
        put("cacheUsername", null);
        call("onLoggedIn", new Class<?>[0]);
        Runnable earlierLoad = background.get(0);
        logout();
        restoreIdentity();
        ContainerSnapshot latest = new ContainerSnapshot("bank", Instant.now().toString());
        put("bankCache", latest);
        int queued = clientCalls.size();
        earlierLoad.run();
        assertEquals(queued, clientCalls.size());
        assertSame(latest, get("bankCache"));
    }

    @Test public void liveBankScanWinsOverDiskCacheThatFinishesLater() throws Exception
    {
        ContainerSnapshot old = new ContainerSnapshot("bank", "2020-01-01T00:00:00Z");
        when(snapshots.loadContainerCache(anyString(), anyString())).thenReturn(old);
        put("cacheUsername", null);
        call("onLoggedIn", new Class<?>[0]);
        restoreIdentity();
        ContainerSnapshot live = new ContainerSnapshot("bank", Instant.now().toString());
        put("bankCache", live);
        background.get(0).run();
        // Process the load-completion callback, leaving unrelated route cleanup queued.
        clientCalls.get(clientCalls.size() - 1).run();
        assertSame(live, get("bankCache"));
        assertSame(live, snapshot.bank);
    }

    private AccountSnapshot character(String name, int farming, int slayer, int ranged, int magic)
    {
        AccountSnapshot a = new AccountSnapshot();
        a.account.username = name;
        a.skills.put("farming", new AccountSnapshot.SkillSnapshot(farming, farming, 0));
        a.skills.put("slayer", new AccountSnapshot.SkillSnapshot(slayer, slayer, 0));
        a.skills.put("ranged", new AccountSnapshot.SkillSnapshot(ranged, ranged, 0));
        a.skills.put("magic", new AccountSnapshot.SkillSnapshot(magic, magic, 0));
        return a;
    }

    private void drainLogin() throws Exception
    {
        while (!background.isEmpty()) background.remove(0).run();
        while (!clientCalls.isEmpty()) clientCalls.remove(0).run();
        SwingUtilities.invokeAndWait(() -> {});
    }

    private void loginAs(String profile, AccountSnapshot local) throws Exception
    {
        logout();
        assertTrue(plugin.getSessionTasks().isEmpty());
        when(client.getLocalPlayer().getName()).thenReturn(local.account.username);
        when(config.getRSProfileKey()).thenReturn(profile);
        when(snapshots.captureLocal()).thenReturn(local);
        call("onLoggedIn", new Class<?>[0]);
        drainLogin();
        assertEquals(profile, plugin.getPlanningProfile());
        List<TaskRecommendation> visible = plugin.getSessionTasks();
        verify(panel, atLeastOnce()).setSnapshot(eq(local.account.username), anyInt(), anyInt(),
            eq(visible), anySet(), isNull(), isNull());
    }

    private Map<String,String> goals()
    {
        Map<String,String> result = new java.util.LinkedHashMap<>();
        for (TaskRecommendation goal : plugin.getSessionTasks()) result.put(goal.getId(), goal.getSummary());
        return result;
    }

    @Test public void realPlannerTracksThreeAccountsAndRestoresOnlyTheirOwnGoalsAndSupplies() throws Exception
    {
        QuestItemService quests = mock(QuestItemService.class);
        when(quests.analyze(any(), anyBoolean())).thenReturn(QuestItemPlan.empty("Test"));
        put("questItemService", quests);
        put("recommendationService", new RecommendationService());
        net.runelite.client.util.Filepath root = net.runelite.client.util.Filepath.Unchecked.getRooted(temporary.getRoot().toPath());
        ProfileFiles data = new ProfileFiles(() -> root, new Gson());
        TaskStateService saved = new TaskStateService(data);
        put("taskStateService", saved);
        saved.saveCompletedToday("rsprofile.a", java.util.Set.of("slayer_58"));
        saved.saveTaskOrder("rsprofile.a", List.of("slayer_58","farming_45"));
        SnapshotService disk = new SnapshotService(client, mock(net.runelite.client.game.ItemManager.class), data);
        when(snapshots.loadContainerCache(anyString(), anyString())).thenAnswer(i ->
            disk.loadContainerCache(i.getArgument(0), i.getArgument(1)));
        ContainerSnapshot bank = new ContainerSnapshot("bank", Instant.now().toString());
        bank.items.add(new com.ironassistant.model.ItemStackSnapshot(0, 5313, "Willow seed", 17));
        disk.saveContainerCache("rsprofile.a", "bank_cache.json", bank);

        loginAs("rsprofile.a", character("Account A", 31, 40, 42, 30));
        Map<String,String> original = goals();
        assertTrue(original.get("farming_45").contains("17 willow"));
        assertTrue(original.containsKey("slayer_58"));
        assertFalse(original.containsKey("pvm_gauntlet"));
        assertEquals(java.util.Set.of("slayer_58"), get("completedTaskIds"));

        AccountSnapshot mid = character("Account B", 32, 57, 72, 72);
        loginAs("rsprofile.b", mid);
        assertTrue(goals().get("farming_45").contains("0 willow"));
        assertFalse(goals().containsKey("pvm_moons"));
        assertTrue(goals().containsKey("slayer_58"));
        assertEquals(Collections.emptySet(), get("completedTaskIds"));
        assertEquals(Collections.emptyList(), get("taskDisplayOrder"));
        when(client.getRealSkillLevel(net.runelite.api.Skill.SLAYER)).thenReturn(58);
        when(client.getBoostedSkillLevel(net.runelite.api.Skill.SLAYER)).thenReturn(58);
        plugin.onStatChanged(new net.runelite.api.events.StatChanged(net.runelite.api.Skill.SLAYER, 225000, 58, 58));
        call("flushTaskRefresh", new Class<?>[0]);
        assertFalse(goals().containsKey("slayer_58"));

        assertTrue(goals().containsKey("progress_slayer_65"));
        AccountSnapshot.QuestSnapshot completed = new AccountSnapshot.QuestSnapshot();
        completed.finished.add("Perilous Moons");
        when(snapshots.captureQuests()).thenReturn(completed);
        call("refreshQuestProgress", new Class<?>[0]);
        call("flushTaskRefresh", new Class<?>[0]);
        assertTrue(goals().containsKey("pvm_moons"));

        AccountSnapshot high = character("Account C", 88, 91, 87, 94);
        high.quests.finished.add("Song of the Elves");
        loginAs("rsprofile.c", high);
        assertTrue(goals().containsKey("pvm_gauntlet"));
        assertFalse(goals().containsKey("pvm_moons"));
        assertFalse(goals().containsKey("farming_45"));
        assertFalse(goals().containsKey("slayer_58"));

        loginAs("rsprofile.a", character("Account A", 31, 40, 42, 30));
        assertEquals(original, goals());
        assertEquals(java.util.Set.of("slayer_58"), get("completedTaskIds"));
        assertEquals(List.of("slayer_58","farming_45"), get("taskDisplayOrder"));
    }

    @Test public void profileArrivingBeforePlayerAndUnavailableBankCannotStrandTheNewLogin() throws Exception
    {
        QuestItemService quests = mock(QuestItemService.class);
        when(quests.analyze(any(), anyBoolean())).thenReturn(QuestItemPlan.empty("Test"));
        put("questItemService", quests);
        AccountSnapshot second = character("Account B", 42, 80, 90, 61);
        ContainerSnapshot unavailable = new ContainerSnapshot("bank", Instant.now().toString());
        when(snapshots.loadContainerCache("rsprofile.b", "bank_cache.json")).thenReturn(unavailable);
        when(snapshots.sanitizePlaceholders(unavailable)).thenThrow(new IllegalStateException("Missing item"));
        when(snapshots.captureLocal()).thenReturn(second);
        when(config.getRSProfileKey()).thenReturn("rsprofile.b");
        call("ensureAccountLoaded", new Class<?>[0]);
        assertNull(plugin.getPlanningProfile());
        when(client.getLocalPlayer().getName()).thenReturn("Account B");
        call("ensureAccountLoaded", new Class<?>[0]);
        drainLogin();
        verify(snapshots, times(1)).captureLocal();
        assertEquals("rsprofile.b", plugin.getPlanningProfile());
        assertSame(second, plugin.getSupplySnapshot());
        assertNull(second.bank);
        verify(panel, never()).setSnapshot(eq("Account A"), anyInt(), anyInt(), anyList(), anySet(), any(), any());
    }

    @Test public void firstReadFailureAndWrongCharacterAreRetriedWithoutManualRefresh() throws Exception
    {
        QuestItemService quests = mock(QuestItemService.class);
        when(quests.analyze(any(), anyBoolean())).thenReturn(QuestItemPlan.empty("Test"));
        put("questItemService", quests);
        when(snapshots.captureLocal()).thenThrow(new IllegalStateException("Client not ready"))
            .thenReturn(character("Someone else", 45, 80, 50, 50), snapshot);
        logout();
        call("onLoggedIn", new Class<?>[0]);
        drainLogin();
        for (int attempt = 0; attempt < 2; attempt++)
        {
            assertNull(plugin.getPlanningProfile());
            for (int i = 0; i < 10; i++) call("ensureAccountLoaded", new Class<?>[0]);
            drainLogin();
        }
        assertEquals("rsprofile.a", plugin.getPlanningProfile());
        assertSame(snapshot, plugin.getSupplySnapshot());
        verify(panel, never()).setSnapshot(eq("Someone else"), anyInt(), anyInt(), anyList(), anySet(), any(), any());
        for (int i = 0; i < 15; i++) call("ensureAccountLoaded", new Class<?>[0]);
        drainLogin();
        verify(snapshots, times(3)).captureLocal();
    }

    @Test public void loginCapturesTheAccountWithoutAManualRefresh() throws Exception
    {
        QuestItemService quests = mock(QuestItemService.class);
        when(quests.analyze(any(), anyBoolean())).thenReturn(QuestItemPlan.empty("Test"));
        put("questItemService", quests);
        when(snapshots.captureLocal()).thenReturn(snapshot);
        put("cacheUsername", null);
        put("currentSnapshot", null);
        call("onLoggedIn", new Class<?>[0]);
        // A manual refresh must not expose an editable plan until old preferences load.
        plugin.requestRefresh();
        for (int i = 0; i < clientCalls.size(); i++) clientCalls.get(i).run();
        clientCalls.clear();
        verify(snapshots, never()).captureLocal();
        background.get(0).run();
        for (int i = 0; i < clientCalls.size(); i++) clientCalls.get(i).run();
        assertSame(snapshot, plugin.getSupplySnapshot());
        assertEquals("rsprofile.a", plugin.getPlanningProfile());
        verify(snapshots).captureLocal();
    }

    @Test public void accountResetWithoutIronAssistantFocusLeavesOtherPluginRoutesAlone() throws Exception
    {
        IronAssistantConfig settings = mock(IronAssistantConfig.class);
        when(settings.useShortestPath()).thenReturn(true);
        EventBus bus = mock(EventBus.class);
        put("config", settings);
        put("eventBus", bus);
        logout();
        for (Runnable call : clientCalls) call.run();
        verify(bus, never()).post(any());
    }

    @Test public void finishingUntimedPrepStartsTheNextCountdownAndExpiryNotifiesOnce() throws Exception
    {
        AtomicLong clock = new AtomicLong();
        SessionPlanService service = timers(clock);
        service.addCustom("rsprofile.a", "Bank supplies");
        String prep = service.load("rsprofile.a").entries.get(0).id;
        service.addCustom("rsprofile.a", "Train Ranged");
        String next = service.load("rsprofile.a").entries.get(1).id;
        service.edit("rsprofile.a", next, "Use the saved loadout", 1);
        plugin.finishSessionStep("rsprofile.a", prep);
        assertEquals(next, plugin.getSessionTimerView().entryId);
        assertEquals("01:00", plugin.getSessionTimerView().timeText());
        assertTrue(plugin.shouldShowSessionTimerOverlay());

        clock.addAndGet(61_000_000_000L);
        call("updateSessionTimer", new Class<?>[]{boolean.class}, false);
        call("updateSessionTimer", new Class<?>[]{boolean.class}, false);
        assertEquals(SessionTimerView.Phase.TIME_UP, plugin.getSessionTimerView().phase());
        assertEquals(next, service.load("rsprofile.a").entries.get(0).id);
        verify((Notifier) get("notifier"), times(1)).notify("Gamerstay Assistant: time budget reached for Train Ranged.");
    }

    @Test public void worldHopResumesTheClockButLogoutRequiresManualResume() throws Exception
    {
        AtomicLong clock = new AtomicLong();
        SessionPlanService service = timers(clock);
        startTimer(service);
        clock.addAndGet(20_000_000_000L);
        gameState(GameState.HOPPING);
        assertFalse(plugin.shouldShowSessionTimerOverlay());
        clock.addAndGet(30_000_000_000L);
        gameState(GameState.LOGGED_IN);
        assertTrue(plugin.getSessionTimerView().isRunning());
        assertEquals(580_000L, plugin.getSessionTimerView().remainingMillis());
        clock.addAndGet(10_000_000_000L);
        gameState(GameState.LOGIN_SCREEN);
        assertFalse(plugin.getSessionTimerView().hasTask());
        clock.addAndGet(300_000_000_000L);
        restoreIdentity();
        gameState(GameState.LOGGED_IN);
        assertEquals(SessionTimerView.Phase.PAUSED, plugin.getSessionTimerView().phase());
        assertEquals(570_000L, plugin.getSessionTimerView().remainingMillis());
    }

    @Test public void queuedTimerControlsCannotFinishATaskAfterReturningToTheSameAccount() throws Exception
    {
        SessionPlanService service = timers(new AtomicLong());
        startTimer(service);
        SessionTimerView shown = plugin.getSessionTimerView();
        clientCalls.clear();
        plugin.sessionTimerAction(shown, SessionTimerView.Action.FINISH);
        Runnable staleFinish = clientCalls.get(0);
        gameState(GameState.LOGIN_SCREEN);
        restoreIdentity();
        gameState(GameState.LOGGED_IN);
        staleFinish.run();
        assertEquals(shown.entryId, service.load("rsprofile.a").entries.get(0).id);
        assertEquals(SessionTimerView.Phase.PAUSED, plugin.getSessionTimerView().phase());
    }

    private SessionPlanService timers(AtomicLong clock) throws Exception
    {
        Map<String, String> saved = new HashMap<>();
        when(config.getConfiguration(eq("ironassistant"), anyString(), eq("sessionPlanV1")))
            .thenAnswer(i -> saved.get(i.getArgument(1)));
        doAnswer(i -> { saved.put(i.getArgument(1), i.getArgument(3)); return null; })
            .when(config).setConfiguration(eq("ironassistant"), anyString(), eq("sessionPlanV1"), anyString());
        SessionPlanService service = new SessionPlanService(config, new Gson(), clock::get);
        put("sessionPlanService", service);
        put("notifier", mock(Notifier.class));
        IronAssistantConfig settings = mock(IronAssistantConfig.class);
        when(settings.sessionTimeAlert()).thenReturn(true);
        when(settings.showSessionTimerOverlay()).thenReturn(true);
        put("config", settings);
        service.connect("rsprofile.a");
        return service;
    }

    private void startTimer(SessionPlanService service) throws Exception
    {
        service.addCustom("rsprofile.a", "Train Ranged");
        String id = service.load("rsprofile.a").entries.get(0).id;
        service.edit("rsprofile.a", id, "", 10);
        service.timerAction("rsprofile.a", id, null, SessionTimerView.Action.START);
        call("updateSessionTimer", new Class<?>[]{boolean.class}, false);
    }

    private void gameState(GameState state)
    {
        when(client.getGameState()).thenReturn(state);
        GameStateChanged event = new GameStateChanged();
        event.setGameState(state);
        plugin.onGameStateChanged(event);
    }

    private void restoreIdentity() throws Exception
    {
        put("cacheUsername", "Account A");
        put("cacheProfileKey", "rsprofile.a");
        put("currentSnapshot", snapshot);
        put("recommendations", Collections.singletonList(task));
    }

    @Test public void inventoryAndBankChangesProduceOneRecommendationRefreshUsingBothNewContainers() throws Exception
    {
        ContainerSnapshot carried = new ContainerSnapshot("carried", Instant.now().toString());
        carried.items.add(new com.ironassistant.model.ItemStackSnapshot(0, 1, "Snape grass", 10));
        ContainerSnapshot bank = new ContainerSnapshot("bank", Instant.now().toString());
        when(snapshots.captureContainer(eq("carried"), any())).thenReturn(carried);
        when(snapshots.captureContainer(eq("bank"), any())).thenReturn(bank);
        ItemContainer container = mock(ItemContainer.class);
        plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.INVENTORY.getId(), container));
        plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.BANK.getId(), container));
        plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.INVENTORY.getId(), container));
        RecommendationService recommendations = (RecommendationService) get("recommendationService");
        verify(recommendations, never()).recommend(any());
        call("flushTaskRefresh", new Class<?>[0]);
        call("flushTaskRefresh", new Class<?>[0]);
        verify(recommendations, times(1)).recommend(snapshot);
        assertSame(carried.items, snapshot.inventory);
        assertSame(bank, snapshot.bank);
    }

    @Test public void onlyTheNewestQueuedPlanRenders() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            try
            {
                call("showSnapshot", new Class<?>[]{AccountSnapshot.class}, snapshot);
                call("showSnapshot", new Class<?>[]{AccountSnapshot.class}, snapshot);
            }
            catch (Exception ex) { throw new RuntimeException(ex); }
        });
        SwingUtilities.invokeAndWait(() -> {});
        verify(panel, times(1)).setSnapshot(anyString(), anyInt(), anyInt(), anyList(), anySet(), any(), any());
    }

    @Test public void productionHighlightsMatchIngredientsExactlyAndClearAcrossAccounts() throws Exception
    {
        IronAssistantConfig settings = mock(IronAssistantConfig.class);
        when(settings.highlightTaskItems()).thenReturn(true);
        put("config", settings);
        plugin.toggleProductionHighlights("rsprofile.a", "prayer");
        assertTrue(plugin.shouldHighlightItem("Ranarr weed"));
        assertTrue(plugin.shouldHighlightItem("Grimy ranarr weed"));
        assertTrue(plugin.shouldHighlightItem("Ranarr potion (unf)"));
        assertFalse(plugin.shouldHighlightItem("Ranarr seed"));
        assertFalse(plugin.shouldHighlightItem("Prayer potion(4)"));
        logout();
        assertFalse(plugin.shouldHighlightItem("Ranarr weed"));
        restoreIdentity();
        assertFalse(plugin.shouldHighlightItem("Ranarr weed"));
        try { plugin.saveProductionTask("rsprofile.b", "prayer", 20, false, true); fail(); }
        catch (IllegalStateException expected) { }
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString(), anyString());
    }

    private com.ironassistant.progress.ProgressJournalService journal() throws Exception
    {
        Map<String, String> saved = new HashMap<>();
        when(config.getConfiguration(eq("ironassistant"), anyString(), eq("progressJournalV1")))
            .thenAnswer(i -> saved.get(i.getArgument(1)));
        doAnswer(i -> { saved.put(i.getArgument(1), i.getArgument(3)); return null; })
            .when(config).setConfiguration(eq("ironassistant"), anyString(), eq("progressJournalV1"), anyString());
        com.ironassistant.progress.ProgressJournalService service = new com.ironassistant.progress.ProgressJournalService(config, new Gson());
        put("progressJournalService", service);
        snapshot.skills.put("crafting", new AccountSnapshot.SkillSnapshot(20, 20, 4470));
        call("recordProgress", new Class<?>[0]);
        return service;
    }

    @Test public void ordinaryXpChangesReachJournalWithoutRebuildingTheTaskList() throws Exception
    {
        journal();
        when(client.getRealSkillLevel(net.runelite.api.Skill.CRAFTING)).thenReturn(20);
        plugin.onStatChanged(new net.runelite.api.events.StatChanged(net.runelite.api.Skill.CRAFTING, 4500, 20, 20));
        call("flushProgressUpdates", new Class<?>[0]);
        call("flushTaskRefresh", new Class<?>[0]);
        assertEquals(30, plugin.getProgressJournal().current.totalXp());
        verify((RecommendationService) get("recommendationService"), never()).recommend(any());
    }

    @Test public void questEventBurstsRefreshAffectedSystemsOnceAndRespectThePollInterval() throws Exception
    {
        String quest = net.runelite.api.Quest.DRUIDIC_RITUAL.getName();
        snapshot.quests.notStarted.add(quest);
        journal();
        AccountSnapshot.QuestSnapshot updated = new AccountSnapshot.QuestSnapshot();
        updated.finished.add(quest);
        when(snapshots.captureQuests()).thenReturn(updated);
        QuestItemService questItems = mock(QuestItemService.class);
        when(questItems.analyze(any(), anyBoolean())).thenReturn(QuestItemPlan.empty("Updated"));
        put("questItemService", questItems);
        for (int i = 0; i < 20; i++) plugin.onVarbitChanged(new net.runelite.api.events.VarbitChanged());
        call("flushProgressUpdates", new Class<?>[0]);
        call("flushTaskRefresh", new Class<?>[0]);
        assertSame(updated, snapshot.quests);
        assertEquals(1, plugin.getProgressJournal().current.quests.size());
        verify(questItems, times(1)).analyze(snapshot, false);
        verify((RecommendationService) get("recommendationService"), times(1)).recommend(snapshot);
        for (int i = 0; i < 49; i++)
        {
            plugin.onVarbitChanged(new net.runelite.api.events.VarbitChanged());
            call("flushProgressUpdates", new Class<?>[0]);
        }
        verify(snapshots, times(1)).captureQuests();
        call("flushProgressUpdates", new Class<?>[0]);
        verify(snapshots, times(2)).captureQuests();
        verify(questItems, times(1)).analyze(snapshot, false);
    }

    @Test public void hopsKeepOneJournalVisitAndLogoutFlushesTheFinalXpEvent() throws Exception
    {
        com.ironassistant.progress.ProgressJournalService service = journal();
        gameState(GameState.HOPPING);
        gameState(GameState.LOGGED_IN);
        assertEquals(0, plugin.getProgressJournal().history.size());
        when(client.getRealSkillLevel(net.runelite.api.Skill.CRAFTING)).thenReturn(20);
        plugin.onStatChanged(new net.runelite.api.events.StatChanged(net.runelite.api.Skill.CRAFTING, 4600, 20, 20));
        gameState(GameState.LOGIN_SCREEN); // no game tick between the XP event and logout
        assertNull(plugin.getProgressJournal().current);
        restoreIdentity();
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        service.observe("rsprofile.a", snapshot);
        assertEquals(1, plugin.getProgressJournal().history.size());
        assertEquals(130, plugin.getProgressJournal().history.get(0).totalXp());
    }

    @Test public void aQueuedCheckpointCannotApplyAfterLoggingBackIntoTheSameCharacter() throws Exception
    {
        com.ironassistant.progress.ProgressJournalService service = journal();
        clientCalls.clear();
        plugin.changeProgressCheckpoint("rsprofile.a", false);
        Runnable stale = clientCalls.get(0);
        gameState(GameState.LOGIN_SCREEN);
        restoreIdentity();
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        service.observe("rsprofile.a", snapshot);
        stale.run();
        assertFalse(plugin.getProgressJournal().canUndo);
    }

    @Test public void theQuestRewardScreenBypassesTheBackgroundDelay() throws Exception
    {
        journal();
        put("questPollTicks", 40);
        when(snapshots.captureQuests()).thenReturn(snapshot.quests);
        net.runelite.api.events.WidgetLoaded widget = new net.runelite.api.events.WidgetLoaded();
        widget.setGroupId(net.runelite.api.gameval.InterfaceID.QUESTSCROLL);
        plugin.onWidgetLoaded(widget);
        call("flushProgressUpdates", new Class<?>[0]);
        verify(snapshots, times(1)).captureQuests();
    }

    @Test public void aNewCheckpointIncludesQuestStateAtTheTimeOfTheClick() throws Exception
    {
        String quest = net.runelite.api.Quest.DRUIDIC_RITUAL.getName();
        snapshot.quests.notStarted.add(quest);
        journal();
        AccountSnapshot.QuestSnapshot quests = new AccountSnapshot.QuestSnapshot();
        quests.finished.add(quest);
        when(snapshots.captureQuests()).thenReturn(quests);
        QuestItemService questItems = mock(QuestItemService.class);
        when(questItems.analyze(any(), anyBoolean())).thenReturn(QuestItemPlan.empty("Updated"));
        put("questItemService", questItems);
        clientCalls.clear();
        plugin.changeProgressCheckpoint("rsprofile.a", false);
        clientCalls.get(0).run();
        assertEquals(1, plugin.getProgressJournal().current.quests.size());
        assertEquals(0, plugin.getProgressJournal().checkpoint.quests.size());
        assertTrue(plugin.getProgressJournal().canUndo);
    }

    @Test public void delayedRoadmapReadsCannotReappearAfterAnAccountReset() throws Exception
    {
        com.ironassistant.roadmap.QuestRoadmapReader reader = new com.ironassistant.roadmap.QuestRoadmapReader(client);
        put("roadmapReader", reader); put("roadmapStore", new com.ironassistant.roadmap.RoadmapStore(config, new Gson()));
        plugin.requestRoadmap(true);
        Runnable stale = clientCalls.get(0);
        logout(); restoreIdentity(); stale.run();
        assertNull(plugin.getRoadmap().profile);
        verify(snapshots, never()).captureQuests();
    }

    @Test public void refreshedRoadmapRejectsButtonsFromThePreviousView() throws Exception
    {
        com.ironassistant.roadmap.QuestRoadmapReader reader = new com.ironassistant.roadmap.QuestRoadmapReader(client);
        put("roadmapReader", reader); put("roadmapStore", new com.ironassistant.roadmap.RoadmapStore(config, new Gson()));
        plugin.requestRoadmap(true); clientCalls.get(0).run();
        com.ironassistant.roadmap.Roadmap.Plan first = plugin.getRoadmap();
        plugin.requestRoadmap(true); clientCalls.get(1).run();
        assertNotSame(first, plugin.getRoadmap());
        try { plugin.changeRoadmapGoal(first, "TARGET", false); fail(); }
        catch (IllegalStateException expected) { }
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString(), anyString());
    }

    @Test public void xpWithoutLevelOrAssignmentChangeDoesNotRebuildRecommendations() throws Exception
    {
        net.runelite.api.Skill skill = net.runelite.api.Skill.SLAYER;
        snapshot.skills.put("slayer", new AccountSnapshot.SkillSnapshot(65, 65, 450000));
        when(client.getRealSkillLevel(skill)).thenReturn(65);
        when(client.getBoostedSkillLevel(skill)).thenReturn(65);
        plugin.onStatChanged(new net.runelite.api.events.StatChanged(skill, 450125, 65, 65));
        call("flushTaskRefresh", new Class<?>[0]);
        assertEquals(450125, snapshot.skills.get("slayer").experience);
        verify((RecommendationService) get("recommendationService"), never()).recommend(snapshot);
    }

    @Test public void magicDrainRefreshesCombatAdviceWithoutRecordingAFalseLevelGain() throws Exception
    {
        snapshot.skills.put("magic", new AccountSnapshot.SkillSnapshot(80, 80, 2000000));
        when(client.getRealSkillLevel(net.runelite.api.Skill.MAGIC)).thenReturn(80);
        when(client.getBoostedSkillLevel(net.runelite.api.Skill.MAGIC)).thenReturn(60);
        plugin.onStatChanged(new net.runelite.api.events.StatChanged(net.runelite.api.Skill.MAGIC, 2000000, 80, 60));
        call("flushTaskRefresh", new Class<?>[0]);
        verify((RecommendationService) get("recommendationService"), times(1)).recommend(snapshot);
        assertEquals(80, snapshot.skills.get("magic").level); assertEquals(60, snapshot.skills.get("magic").boostedLevel);
    }

    @Test public void bankBurstsWriteOnlyTheLastScanToTheOriginalProfile() throws Exception
    {
        ItemContainer container = mock(ItemContainer.class);
        ContainerSnapshot first = new ContainerSnapshot("bank", "one");
        ContainerSnapshot last = new ContainerSnapshot("bank", "two");
        when(snapshots.captureContainer(eq("bank"), any())).thenReturn(first, last);
        plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.BANK.getId(), container));
        plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.BANK.getId(), container));
        assertSame(last, snapshot.bank);
        when(config.getRSProfileKey()).thenReturn("rsprofile.b");
        assertEquals(1, background.size());
        background.get(0).run();
        verify(snapshots).saveContainerCache("rsprofile.a", "bank_cache.json", last);
        verify(snapshots, times(1)).saveContainerCache(anyString(), anyString(), any());
    }

    @Test public void birdhouseAlertsHonorMuteAndIgnoreDuplicatesAndStaleTimers() throws Exception
    {
        Notifier notifications = mock(Notifier.class);
        put("notifier", notifications);
        RoutineTimerState state = new RoutineTimerState();
        RoutineTimerService timers = (RoutineTimerService) get("routineTimerService");
        when(timers.getState()).thenReturn(state);
        IronAssistantConfig settings = (IronAssistantConfig) get("config");
        when(settings.birdhouseReadyAlert()).thenReturn(true);
        long now = System.currentTimeMillis();
        state.birdhouseReadyAtMillis = now - 3000;
        call("scheduleBirdhouseNotification", new Class<?>[]{boolean.class}, true);
        call("scheduleBirdhouseNotification", new Class<?>[]{boolean.class}, true);
        verify(notifications).notify(contains("Fossil Island"));
        when(settings.birdhouseReadyAlert()).thenReturn(false);
        state.birdhouseReadyAtMillis = now - 1000;
        call("scheduleBirdhouseNotification", new Class<?>[]{boolean.class}, true);
        plugin.testBirdhouseAlert();
        when(settings.birdhouseReadyAlert()).thenReturn(true);
        call("scheduleBirdhouseNotification", new Class<?>[]{boolean.class}, true);
        state.birdhouseReadyAtMillis = now + 300000;
        call("scheduleBirdhouseNotification", new Class<?>[]{boolean.class}, true);
        long generation = ((AtomicLong) get("accountGeneration")).get();
        logout();
        restoreIdentity();
        call("fireBirdhouseReadyAlert", new Class<?>[]{long.class, long.class}, state.birdhouseReadyAtMillis, generation);
        verify(notifications, times(1)).notify(anyString());
    }

    private void logout()
    {
        GameStateChanged event = new GameStateChanged();
        event.setGameState(GameState.LOGIN_SCREEN);
        plugin.onGameStateChanged(event);
    }

    private void put(String name, Object value) throws Exception
    {
        Field field = IronAssistantPlugin.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(plugin, value);
    }

    private Object get(String name) throws Exception
    {
        Field field = IronAssistantPlugin.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(plugin);
    }

    private void call(String name, Class<?>[] types, Object... args) throws Exception
    {
        Method method = IronAssistantPlugin.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        method.invoke(plugin, args);
    }
}
