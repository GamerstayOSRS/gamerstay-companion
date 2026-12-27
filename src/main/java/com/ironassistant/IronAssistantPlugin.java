package com.ironassistant;

import com.google.inject.Provides;
import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.progress.ProgressJournal;
import com.ironassistant.diary.DiaryPlan;
import com.ironassistant.diary.DiaryReader;
import com.ironassistant.roadmap.Roadmap;
import com.ironassistant.roadmap.RoadmapStore;
import com.ironassistant.roadmap.QuestRoadmapReader;
import com.ironassistant.progress.ProgressJournalService;
import com.ironassistant.gear.GearStyle;
import com.ironassistant.gear.GearUpgrade;
import com.ironassistant.gear.GearUpgradePlan;
import com.ironassistant.gear.GearUpgradeService;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.overlay.IronAssistantBankJunkOverlay;
import com.ironassistant.overlay.IronAssistantFarmingRunOverlay;
import com.ironassistant.overlay.IronAssistantItemOverlay;
import com.ironassistant.overlay.IronAssistantLocationOverlay;
import com.ironassistant.questitems.QuestItemAdvice;
import com.ironassistant.questitems.QuestItemPlan;
import com.ironassistant.questitems.QuestItemService;
import com.ironassistant.routines.FarmingAccessProfile;
import com.ironassistant.routines.FarmingIntegrationService;
import com.ironassistant.routines.FarmingLocationPreferenceService;
import com.ironassistant.routines.FarmingPlantingRecommendationService;
import com.ironassistant.routines.FarmingProtectionPayment;
import com.ironassistant.routines.FarmingProtectionPlan;
import com.ironassistant.routines.FarmingPlantingAssignment;
import com.ironassistant.routines.FarmingPlantingBudget;
import com.ironassistant.routines.FarmingPlantingOption;
import com.ironassistant.routines.PlantingRecommendation;
import com.ironassistant.routines.FarmingTimerSummary;
import com.ironassistant.routines.FarmingPatchSnapshot;
import com.ironassistant.routines.FarmingRunState;
import com.ironassistant.routines.LazyFarming;
import com.ironassistant.routines.FarmPacking;
import com.ironassistant.routines.FarmTrip;
import com.ironassistant.routines.FarmStep;
import com.ironassistant.routines.FarmingRunPreset;
import com.ironassistant.routines.FarmingRunPrep;
import com.ironassistant.routines.FarmingRunPrepItem;
import com.ironassistant.routines.RoutineTimerService;
import com.ironassistant.routines.RoutineTimerState;
import com.ironassistant.routines.TreeTimerOption;
import com.ironassistant.slayer.SlayerTaskService;
import com.ironassistant.slayer.SlayerHunt;
import com.ironassistant.overlay.SlayerHuntOverlay;
import com.ironassistant.supplies.SupplyPlan;
import com.ironassistant.supplies.SupplyPlanService;
import com.ironassistant.tasks.RecommendationService;
import com.ironassistant.tasks.CombatLoadout;
import com.ironassistant.tasks.TaskMethod;
import com.ironassistant.tasks.TaskRecommendation;
import com.ironassistant.tasks.TaskStateService;
import com.ironassistant.session.SessionPlan;
import com.ironassistant.session.SessionPlanService;
import com.ironassistant.session.SessionTimerView;
import com.ironassistant.production.ProductionPlan;
import com.ironassistant.production.ProductionPlanner;
import com.ironassistant.production.ProductionRecipe;
import com.ironassistant.supplies.SupplyLedger;
import com.ironassistant.overlay.IronAssistantSessionOverlay;
import net.runelite.client.Notifier;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.InventoryID;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.Varbits;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import com.ironassistant.profit.*;
import com.ironassistant.overlay.GamerstayProfitOverlay;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.NpcLootReceived;
import net.runelite.client.events.ServerNpcLoot;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.hiscore.HiscoreClient;
import net.runelite.client.hiscore.HiscoreEndpoint;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.timetracking.Tab;
import com.ironassistant.routines.stored.StoredFarmingPanel;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import net.runelite.client.util.LinkBrowser;

@Slf4j
@PluginDescriptor(
    name = "Gamerstay Companion",
    internalName = "gamerstay-companion",
    description = "Plan your next goal, check banked supplies and follow farming runs, Slayer tasks and quest requirements.",
    tags = {"gamerstay", "ironman", "group ironman", "planner", "tasks", "farming", "slayer", "quest", "diary", "gear", "bank", "profit"}
)
public class IronAssistantPlugin extends Plugin
{
    private static final String BANK_CACHE_FILE = "bank_cache.json";
    private static final String GROUP_CACHE_FILE = "group_storage_cache.json";
    private static final String SHORTEST_PATH_NAMESPACE = "shortestpath";
    private static final String SHORTEST_PATH_PATH = "path";
    private static final String SHORTEST_PATH_CLEAR = "clear";
    private static final String NER_NAMESPACE = "notenoughrunes";
    private static final String NER_SEARCH_ITEM = "searchItemName";
    private static final int FARMING_PATCH_CONFIRM_RADIUS = 8;
    private static final long FARMING_ROUTE_POLL_INTERVAL_MILLIS = 900L;
    private static final int FARMING_TELEPORT_REPATH_DISTANCE = 24;
    private static final long FARMING_TELEPORT_REPATH_COOLDOWN_MILLIS = 1200L;
    // Verified central-area point just inside the Farming Guild; used for Jane/contract hand-offs, not as a fake patch target.
    private static final WorldPoint FARMING_GUILD_CONTRACT_AREA = new WorldPoint(1247, 3726, 0);

    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private ClientToolbar clientToolbar;
    @Inject private HiscoreClient hiscoreClient;
    @Inject private SnapshotService snapshotService;
    @Inject private ProfileFiles files;
    private final java.util.Map<String, Runnable> queuedStorage = new java.util.LinkedHashMap<>();
    private boolean storageBusy;
    private volatile java.time.LocalDate completedDate = java.time.LocalDate.now();
    @Inject private RecommendationService recommendationService;
    @Inject private TaskStateService taskStateService;
    @Inject private RoutineTimerService routineTimerService;
    @Inject private FarmingIntegrationService farmingIntegrationService;
    @Inject private FarmingLocationPreferenceService farmingLocationPreferenceService;
    @Inject private FarmingPlantingRecommendationService farmingPlantingRecommendationService;
    @Inject private SlayerTaskService slayerTaskService;
    @Inject private SupplyPlanService supplyPlanService;
    @Inject private SessionPlanService sessionPlanService;
    @Inject private ProgressJournalService progressJournalService;
    @Inject private DiaryReader diaryReader;
    private volatile DiaryPlan diaryPlan = new DiaryPlan();
    private final AtomicLong diaryGeneration = new AtomicLong();
    private volatile long diaryPending;
    @Inject private RoadmapStore roadmapStore;
    @Inject private QuestRoadmapReader roadmapReader;
    @Inject private Notifier notifier;
    @Inject private QuestItemService questItemService;
    @Inject private GearUpgradeService gearUpgradeService;
    @Inject private IronAssistantConfig config;
    @Inject private ConfigManager profileConfig;
    @Inject private ScheduledExecutorService executor;
    @Inject private EventBus eventBus;
    @Inject private OverlayManager overlayManager;
    @Inject private WorldMapPointManager worldMapPointManager;
    @Inject private ItemManager itemManager;
    // Registers both NPC drop sources even without the Loot Tracker panel.
    @Inject private net.runelite.client.game.LootManager lootManager;
    @Inject private ProfitService profitService;
    @Inject private ProfitCollector profitCollector;
    @Inject private ProfitPrices profitPrices;
    @Inject private SlayerHunt hunt;
    private SlayerHuntOverlay huntOverlay;
    private GamerstayProfitOverlay profitOverlay;
    private String profitBoundProfile;
    @Inject private PluginManager pluginManager;

    private IronAssistantItemOverlay itemOverlay;
    private IronAssistantBankJunkOverlay bankJunkOverlay;
    private IronAssistantLocationOverlay locationOverlay;
    private IronAssistantFarmingRunOverlay farmingRunOverlay;
    private IronAssistantSessionOverlay sessionOverlay;
    private volatile SessionTimerView sessionTimerView = SessionTimerView.EMPTY;

    private volatile String cacheProfileKey;

    private final AtomicLong refreshGeneration = new AtomicLong();
    private final AtomicLong accountGeneration = new AtomicLong();
    private final AtomicLong taskRenderGeneration = new AtomicLong();
    private boolean taskPlanDirty;
    private boolean questItemsDirty;
    private int questItemRefreshTicks;
    private boolean progressDirty;
    private volatile Roadmap.Plan roadmap = new Roadmap.Plan();
    private volatile boolean roadmapDirty = true;
    private final AtomicLong roadmapGeneration = new AtomicLong();
    private volatile long roadmapPending;
    private boolean questsDirty;
    private int questPollTicks;
    private volatile String productionHighlightProfile;
    private volatile String productionHighlightRecipe;
    private volatile Set<String> productionHighlightNames = Collections.emptySet();

    private NavigationButton navButton;
    private IronAssistantPanel panel;
    private volatile AccountSnapshot currentSnapshot;
    private volatile ContainerSnapshot bankCache;
    private volatile ContainerSnapshot groupStorageCache;
    private volatile String cacheUsername;
    private volatile boolean loadingPreferences;
    private int snapshotRetryTicks;
    private volatile List<TaskRecommendation> recommendations = Collections.emptyList();
    private volatile Set<String> completedTaskIds = Collections.emptySet();
    private volatile List<String> taskDisplayOrder = Collections.emptyList();
    private volatile Set<String> excludedFarmingPatchKeys = Collections.emptySet();
    // A map request must never implicitly select a gear loadout.
    private volatile WorldPoint taskDestination;
    private volatile TaskRecommendation activeTask;
    private volatile TaskMethod activeMethod;
    private volatile String activeSlayerLoadoutId;
    private volatile List<String> activeSlayerLoadoutMatchers = Collections.emptyList();
    private volatile WorldPoint activeFarmingDestination;
    private volatile FarmingRunState activeFarmingRun;
    private volatile FarmStep farmStep;
    private volatile WorldPoint lastPlayerWorldPoint;
    // Only a bank actually visited this login, never a shared or guessed coordinate.
    private volatile WorldPoint lastFarmBank;
    private volatile FarmTrip bankTrip;
    private volatile boolean farmingRouteCheckQueued;
    private final java.util.concurrent.atomic.AtomicBoolean farmRefreshPending=new java.util.concurrent.atomic.AtomicBoolean();
    private volatile long lastFarmingRoutePollAtMillis;
    private volatile long lastFarmingTeleportRepathAtMillis;
    private volatile String activeFarmingPatchConfirmationStatus = "";
    private volatile String activeFarmingCompostStatus = "";
    private volatile PlantingRecommendation activeFarmingPlantingRecommendation;
    private volatile List<FarmingPlantingAssignment> activeFarmingPlantingAssignments = Collections.emptyList();
    private volatile List<String> farmingPrepMatchers = Collections.emptyList();
    private volatile boolean farmingPrepFocusActive;
    private volatile QuestItemPlan questItemPlan = QuestItemPlan.empty("Press Refresh quest items after logging in.");
    private volatile boolean questNeededHighlightActive;
    private volatile Set<Integer> questNeededHighlightIds = Collections.emptySet();
    private volatile List<String> questNeededHighlightNames = Collections.emptyList();
    private volatile boolean bankJunkHighlightActive;
    private volatile Set<Integer> bankJunkHighlightIds = Collections.emptySet();
    private volatile List<String> bankJunkHighlightNames = Collections.emptyList();
    private volatile boolean gearUpgradeHighlightActive;
    private volatile GearStyle gearUpgradeHighlightStyle = GearStyle.MELEE;
    private volatile List<GearUpgrade> highlightedGear = Collections.emptyList();
    private volatile FarmingAccessProfile farmingAccessProfile;
    private WorldMapPoint activeWorldMapPoint;
    private ScheduledFuture<?> birdhouseNotificationTask;
    private long scheduledBirdhouseReadyAt;
    private volatile long lastBirdhouseAlert;

    @Provides
    @javax.inject.Singleton
    ProfileFiles provideProfileFiles(com.google.gson.Gson gson)
    {
        return new ProfileFiles(this::getPluginDirectory, gson);
    }

    @Provides
    IronAssistantConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(IronAssistantConfig.class);
    }

    @Override
    protected void startUp()
    {
        itemOverlay = new IronAssistantItemOverlay(this, itemManager);
        bankJunkOverlay = new IronAssistantBankJunkOverlay(this, itemManager);
        locationOverlay = new IronAssistantLocationOverlay(client, this);
        farmingRunOverlay = new IronAssistantFarmingRunOverlay(this);
        sessionOverlay = new IronAssistantSessionOverlay(this);
        profitOverlay = new GamerstayProfitOverlay(this);
        overlayManager.add(itemOverlay);
        overlayManager.add(bankJunkOverlay);
        overlayManager.add(locationOverlay);
        overlayManager.add(farmingRunOverlay);
        overlayManager.add(sessionOverlay);
        overlayManager.add(profitOverlay);
        huntOverlay = new SlayerHuntOverlay(this);
        overlayManager.add(huntOverlay);

        farmingIntegrationService.load();

        panel = new IronAssistantPanel(this);
        navButton = NavigationButton.builder()
            .tooltip("Gamerstay Companion")
            .icon(createIcon())
            .priority(6)
            .panel(panel)
            .build();
        clientToolbar.addNavigation(navButton);

        if (client.getGameState() == GameState.LOGGED_IN)
        {
            onLoggedIn();
        }
        else resetAccountContext();

        log.info("Gamerstay Companion started; sidebar registered.");
    }

    @Override
    protected void shutDown()
    {
        disconnectProfit();
        if (huntOverlay != null) { overlayManager.remove(huntOverlay); huntOverlay = null; }
        if (profitOverlay != null) { overlayManager.remove(profitOverlay); profitOverlay = null; }
        closeProgressJournal();
        resetRoadmap();
        disconnectSessionTimer();
        refreshGeneration.incrementAndGet();
        accountGeneration.incrementAndGet();
        resetDiaries();
        cancelBirdhouseNotification();
        clearGuidanceInternal(true);
        if (itemOverlay != null)
        {
            overlayManager.remove(itemOverlay);
            itemOverlay = null;
        }
        if (bankJunkOverlay != null)
        {
            overlayManager.remove(bankJunkOverlay);
            bankJunkOverlay = null;
        }
        if (locationOverlay != null)
        {
            overlayManager.remove(locationOverlay);
            locationOverlay = null;
        }
        if (farmingRunOverlay != null)
        {
            overlayManager.remove(farmingRunOverlay);
            farmingRunOverlay = null;
        }
        if (sessionOverlay != null)
        {
            overlayManager.remove(sessionOverlay);
            sessionOverlay = null;
        }
        if (navButton != null)
        {
            clientToolbar.removeNavigation(navButton);
        }
        if (panel != null)
        {
            panel.shutdown();
        }
        panel = null;
        navButton = null;
        currentSnapshot = null;
        lastFarmBank = null;
        cacheUsername = null;
        cacheProfileKey = null;
        loadingPreferences = false;
        farmingIntegrationService.resetContract();
        farmingAccessProfile = null;
        activeTask = null;
        activeMethod = null;
        activeFarmingDestination = null;
        farmStep = null;
        activeFarmingRun = null;
        bankTrip=null;
        activeFarmingPlantingRecommendation = null;
        activeFarmingPlantingAssignments = Collections.emptyList();
        activeFarmingPatchConfirmationStatus = "";
        activeFarmingCompostStatus = "";
        farmingPrepMatchers = Collections.emptyList();
        farmingPrepFocusActive = false;
        questItemPlan = QuestItemPlan.empty("Press Refresh quest items after logging in.");
        questNeededHighlightActive = false;
        questNeededHighlightIds = Collections.emptySet();
        questNeededHighlightNames = Collections.emptyList();
        bankJunkHighlightActive = false;
        bankJunkHighlightIds = Collections.emptySet();
        bankJunkHighlightNames = Collections.emptyList();
        lastPlayerWorldPoint = null;
        farmingRouteCheckQueued = false;
        lastFarmingRoutePollAtMillis = 0L;
        lastFarmingTeleportRepathAtMillis = 0L;
        recommendations = Collections.emptyList();
        questItemsDirty = false;
        questItemRefreshTicks = 0;
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() == GameState.LOGGED_IN)
        {
            onLoggedIn();
            connectSessionTimer();
            updateSessionTimer(true);
        }
        else if (event.getGameState() == GameState.HOPPING || event.getGameState() == GameState.CONNECTION_LOST)
        {
            if (profitService != null) profitService.suspend(true);
            if (hunt != null) hunt.suspend();
            try { sessionPlanService.suspendForConnection(); publishSessionTimer(); }
            catch (RuntimeException ex) { log.debug("Could not pause session timer during connection change", ex); }
        }
        else if (event.getGameState() == GameState.LOGIN_SCREEN)
        {
            resetAccountContext();
            setPanelStatus("Log in to load your saved session and account plan.");
        }
    }

    @Subscribe
    public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
    {
        resetAccountContext();
        clientThread.invokeLater(() ->
        {
            if (client.getGameState() == GameState.LOGGED_IN) onLoggedIn();
        });
        updatePanelFarming();
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        if (client.getGameState() == GameState.LOGGED_IN) ensureAccountLoaded();
        if (client.getGameState() == GameState.LOGGED_IN) { updateSessionTimer(false); tickProfit(); }
        if (client.getGameState() == GameState.LOGGED_IN && currentSnapshot != null && getPlanningProfile() != null)
        {
            int spellbook = client.getVarbitValue(net.runelite.api.Varbits.SPELLBOOK);
            if (!java.util.Objects.equals(currentSnapshot.spellbook, spellbook))
            { currentSnapshot.spellbook = spellbook; taskPlanDirty = true; roadmapDirty = true; }
        }
        checkTaskDate();
        flushProgressUpdates();
        flushTaskRefresh();
        flushQuestItemRefresh();
        WorldPoint previousPlayerWorldPoint = lastPlayerWorldPoint;
        if (client.getLocalPlayer() != null)
        {
            lastPlayerWorldPoint = client.getLocalPlayer().getWorldLocation();
        }
        else
        {
            lastPlayerWorldPoint = null;
        }

        // Smart Farming must not depend on a Time Tracking config event to
        // notice that a tree/sapling was planted. Poll our saved-patch view at
        // a low rate while a route is active. Serialize route transitions on Swing.
        queueActiveFarmingRouteCheck();

        // Shortest Path can legitimately consume a teleport leg and clear its
        // visual path at the arrival tile even though the farming patch is still
        // a short walk away. A large player relocation during an audited stop is
        // treated as a transport finishing: resend the SAME patch destination
        // once so Shortest Path draws the remaining walk to the physical patch.
        maybeContinueFarmingPathAfterTeleport(previousPlayerWorldPoint, lastPlayerWorldPoint);

        // RuneLite starts/stops plugins on Swing's EDT. Contract varbits are
        // client state, so observe them here on the game client thread instead
        // of during startUp()/sidebar refresh. This also keeps a completed
        // contract visible as "Return to Jane" after RuneLite clears its
        // active contract object.
        try
        {
            if (farmingIntegrationService.observeContractVarbits(
                client.getVarbitValue(VarbitID.FARMGUILD_CONTRACT_COMPLETE),
                client.getVarbitValue(VarbitID.FARMGUILD_CONTRACT_TYPE)))
            {
                updatePanelFarming();
            }
        }
        catch (RuntimeException ex)
        {
            log.debug("Unable to observe Farming Contract varbits", ex);
        }
    }

    private void queueActiveFarmingRouteCheck()
    {
        if (activeFarmingRun == null || farmingRouteCheckQueued)
        {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastFarmingRoutePollAtMillis < FARMING_ROUTE_POLL_INTERVAL_MILLIS)
        {
            return;
        }

        lastFarmingRoutePollAtMillis = now;
        farmingRouteCheckQueued = true;
        SwingUtilities.invokeLater(() ->
        {
            try
            {
                checkActiveFarmingRoute();
            }
            finally
            {
                farmingRouteCheckQueued = false;
            }
        });
    }

    private void maybeContinueFarmingPathAfterTeleport(WorldPoint previous, WorldPoint current)
    {
        FarmingRunState run = activeFarmingRun;
        FarmingPatchSnapshot stop = run == null ? null : run.getCurrentStop();
        if (previous == null || current == null || stop == null || run.isBanking() || stop.getDestination() == null
            || !farmingIntegrationService.isExactPatchTarget(stop)
            || isNearFarmingPatch(current, stop.getDestination()))
        {
            return;
        }

        boolean largeRelocation = previous.getPlane() != current.getPlane()
            || previous.distanceTo2D(current) >= FARMING_TELEPORT_REPATH_DISTANCE;
        if (!largeRelocation)
        {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastFarmingTeleportRepathAtMillis < FARMING_TELEPORT_REPATH_COOLDOWN_MILLIS)
        {
            return;
        }
        lastFarmingTeleportRepathAtMillis = now;

        final String expectedTitle = stop.getTitle();
        final Tab expectedTab = stop.getTab();
        SwingUtilities.invokeLater(() ->
        {
            FarmingRunState latest = activeFarmingRun;
            FarmingPatchSnapshot latestStop = latest == null ? null : latest.getCurrentStop();
            if (latestStop == null || latest.isBanking() || latestStop.getDestination() == null
                || latestStop.getTab() != expectedTab
                || !java.util.Objects.equals(latestStop.getTitle(), expectedTitle)
                || isNearFarmingPatch(lastPlayerWorldPoint, latestStop.getDestination()))
            {
                return;
            }

            activeFarmingPatchConfirmationStatus = "Continue to the patch";
            routeToActiveFarmingStop("Teleport/transport complete — continuing to the patch");
            updatePanelFarming();
        });
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (event == null || event.getGroup() == null)
        {
            return;
        }

        if ("timetracking".equals(event.getGroup()))
        {
            String key = event.getKey();
            if (key != null && key.toLowerCase(Locale.ROOT).contains("birdhouse")
                && cacheProfileKey != null && cacheProfileKey.equals(profileConfig.getRSProfileKey())
                && (event.getProfile()==null || cacheProfileKey.equals(event.getProfile())))
            {
                if (routineTimerService.onTimeTrackingChanged(key, event.getNewValue()))
                {
                    scheduleBirdhouseNotification(true);
                    updatePanelTimers();
                }
            }

            SwingUtilities.invokeLater(this::checkActiveFarmingRoute);
            updatePanelFarming();
            return;
        }

        if ("slayer".equals(event.getGroup())) taskPlanDirty = true;
    }

    @Subscribe
    public void onStatChanged(StatChanged event)
    {
        AccountSnapshot latest = currentSnapshot;
        if (event != null && getPlanningProfile() != null && latest != null)
        {
            String key = event.getSkill().getName().toLowerCase(Locale.ROOT).replace(' ', '_');
            AccountSnapshot.SkillSnapshot skill = latest.skills.get(key);
            if (skill != null)
            {
                int previousLevel = skill.level;
                int previousBoosted = skill.boostedLevel;
                skill.level = client.getRealSkillLevel(event.getSkill());
                skill.boostedLevel = client.getBoostedSkillLevel(event.getSkill());
                if (skill.experience != event.getXp() || skill.level != previousLevel) { progressDirty = true; roadmapDirty = true; }
                skill.experience = event.getXp();
                if (event.getSkill() == Skill.MAGIC && Math.min(previousLevel, previousBoosted) != Math.min(skill.level, skill.boostedLevel))
                    taskPlanDirty = true;
                if (skill.level != previousLevel)
                {
                    latest.account.totalLevel += skill.level - previousLevel;
                    if (event.getSkill()==Skill.FARMING)
                    {
                        farmingAccessProfile=captureFarmingAccessProfile();
                        updatePanelFarming();
                    }
                    taskPlanDirty = true;
                }
            }
        }
        // Assignment progress comes from the Slayer config change. A Slayer XP
        // drop alone may be partial credit or unrelated to the current task.
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        int id = event.getContainerId();
        if (profitCollector != null) profitCollector.containerChanged(id);
        if (id != InventoryID.BANK.getId() && id != InventoryID.GROUP_STORAGE.getId()
            && id != InventoryID.INVENTORY.getId() && id != InventoryID.EQUIPMENT.getId())
        {
            return;
        }

        String username = getCurrentUsername();
        String profile = cacheProfileKey;
        if (username == null || !username.equalsIgnoreCase(cacheUsername)
            || profile == null || !profile.equals(profileConfig.getRSProfileKey()))
        {
            return;
        }

        questItemsDirty = currentSnapshot != null;

        if (id == InventoryID.INVENTORY.getId() || id == InventoryID.EQUIPMENT.getId())
        {
            ContainerSnapshot captured = snapshotService.captureContainer("carried", event.getItemContainer());
            AccountSnapshot snapshot = currentSnapshot;
            if (snapshot != null && snapshot.account != null && username.equalsIgnoreCase(snapshot.account.username))
            {
                if (id == InventoryID.INVENTORY.getId()) snapshot.inventory = captured.items;
                else snapshot.equipment = captured.items;
                taskPlanDirty = true;
            }
            refreshActiveFarmingPlantingRecommendation();
            updatePanelFarming();
            return;
        }

        if (id == InventoryID.BANK.getId())
        {
            ContainerSnapshot captured = snapshotService.captureContainer("bank", event.getItemContainer());
            bankCache = captured;
            applyCacheToCurrentSnapshot();
            queueStorage(profile + "/" + BANK_CACHE_FILE, () -> persistContainerQuietly(profile, BANK_CACHE_FILE, captured));
            refreshActiveFarmingPlantingRecommendation();
            updatePanelFarming();
            setPanelStatus("Bank data updated.");
        }
        else
        {
            ContainerSnapshot captured = snapshotService.captureContainer("group_storage", event.getItemContainer());
            groupStorageCache = captured;
            applyCacheToCurrentSnapshot();
            queueStorage(profile + "/" + GROUP_CACHE_FILE, () -> persistContainerQuietly(profile, GROUP_CACHE_FILE, captured));
            refreshActiveFarmingPlantingRecommendation();
            updatePanelFarming();
            setPanelStatus("Group Storage data updated.");
        }
    }

    void importPreferences(java.awt.Component parent)
    {
        String profile = getPlanningProfile();
        long generation = accountGeneration.get();
        if (profile == null)
        {
            setPanelStatus("Log in before importing preferences.");
            return;
        }
        List<net.runelite.client.util.Filepath> selected = new net.runelite.client.util.Filepath.Chooser()
            .setIsOpen().setAcceptsFiles().setDialogTitle("Import preferences for " + cacheUsername)
            .addExtensionFilter("Gamerstay preferences", "json").showDialog(parent);
        if (selected == null || selected.size() != 1) return;
        importPreferenceFile(selected.get(0), profile, generation);
    }

    void importPreferenceFile(net.runelite.client.util.Filepath file, String profile, long generation)
    {
        if (generation != accountGeneration.get() || !profile.equals(getPlanningProfile())) return;
        queueStorage(profile + "/import/" + file.getFileName(), () ->
        {
            try
            {
                List<String> values = ProfileFiles.legacyList(file);
                boolean order = file.getFileName().equals("task_order.json");
                if (generation != accountGeneration.get() || !profile.equals(getPlanningProfile())) return;
                if (files.hasPreferences(profile, file.getFileName()) ||
                    (order ? !taskDisplayOrder.isEmpty() : !excludedFarmingPatchKeys.isEmpty()))
                {
                    setPanelStatus("This character already has those preferences. Nothing changed.");
                    return;
                }
                if (order) taskStateService.saveTaskOrder(profile, values);
                else farmingLocationPreferenceService.saveExcluded(profile, new LinkedHashSet<>(values));
                SwingUtilities.invokeLater(() ->
                {
                    if (generation != accountGeneration.get() || !profile.equals(getPlanningProfile())) return;
                    if (order && taskDisplayOrder.isEmpty()) taskDisplayOrder = List.copyOf(values);
                    else if (!order && excludedFarmingPatchKeys.isEmpty()) excludedFarmingPatchKeys = Set.copyOf(values);
                    if (!order && activeFarmingRun != null) stopFarmingRoute("Locations changed.");
                    updatePanelTasks();
                    updatePanelFarming();
                    setPanelStatus(order ? "Task order imported." : "Farming locations imported.");
                });
            }
            catch (IOException | RuntimeException ex)
            {
                if (generation == accountGeneration.get())
                    setPanelStatus("Could not import. Choose task_order.json or farming_locations.json from v0.26.");
            }
        });
    }

    void requestRefresh()
    {
        final long generation = refreshGeneration.incrementAndGet();
        setPanelStatus("Reading your account...");

        clientThread.invokeLater(() ->
        {
            if (generation != refreshGeneration.get())
            {
                return;
            }

            if (currentSnapshot == null) snapshotRetryTicks = 10;
            if (loadingPreferences || cacheUsername == null || cacheProfileKey == null
                || !cacheProfileKey.equals(profileConfig.getRSProfileKey())
                || !cacheUsername.equalsIgnoreCase(getCurrentUsername()))
            {
                setPanelStatus("Your account is still loading. Try Refresh account after login.");
                return;
            }

            checkTaskDate();
            final AccountSnapshot snapshot;
            try
            {
                snapshot = snapshotService.captureLocal();
            }
            catch (RuntimeException ex)
            {
                setPanelStatus(ex.getMessage());
                return;
            }

            if (snapshot == null || snapshot.account == null || !cacheUsername.equalsIgnoreCase(snapshot.account.username)
                || !cacheProfileKey.equals(profileConfig.getRSProfileKey()) || generation != refreshGeneration.get()) return;
            snapshotRetryTicks = 0;
            snapshot.bank = bankCache;
            snapshot.groupStorage = groupStorageCache;
            currentSnapshot = snapshot;
            roadmapDirty = true;
            questsDirty = false;
            questPollTicks = 50;
            showSnapshot(snapshot);
            refreshQuestItemsInternal(snapshot);

            if (!config.lookupOfficialHiscores())
            {
                snapshot.hiscoreStatus = "Hiscore lookup disabled in plugin settings";
                setPanelStatus("Plan refreshed. Session ready.");
                return;
            }

            setPanelStatus("Plan ready. Updating boss and activity scores...");
            hiscoreClient.lookupAsync(snapshot.account.username, HiscoreEndpoint.NORMAL)
                .whenComplete((result, error) -> clientThread.invokeLater(() ->
                {
                    if (generation != refreshGeneration.get() || snapshot != currentSnapshot || getPlanningProfile() == null)
                    {
                        return;
                    }

                    if (error != null)
                    {
                        snapshot.hiscoreStatus = "Hiscore lookup failed: " + error.getClass().getSimpleName();
                        log.debug("Hiscore lookup failed", error);
                    }
                    else
                    {
                        snapshotService.applyHiscores(snapshot, result);
                    }
                    finishRefresh(generation, snapshot);
                }));
        });
    }

    void toggleFocusTask(TaskRecommendation task, TaskMethod method)
    {
        toggleFocusTask(task, method, null);
    }

    void toggleFocusTask(TaskRecommendation task, TaskMethod method, CombatLoadout loadout)
    {
        if (task == null)
        {
            clearGuidance();
            return;
        }

        boolean sameTask = activeTask != null && activeTask.getId().equals(task.getId());
        boolean sameMethod = (activeMethod == null && method == null)
            || (activeMethod != null && method != null && activeMethod.getId().equals(method.getId()));
        String loadoutId = loadout == null ? null : loadout.getId();
        boolean sameLoadout = (activeSlayerLoadoutId == null && loadoutId == null)
            || (activeSlayerLoadoutId != null && activeSlayerLoadoutId.equals(loadoutId));

        if (sameTask && sameMethod && sameLoadout)
        {
            activeTask = null;
            activeMethod = null;
            activeSlayerLoadoutId = null;
            activeSlayerLoadoutMatchers = Collections.emptyList();
            updatePanelTasks();
            setPanelStatus("Item highlights cleared: " + task.getTitle());
            return;
        }

        if (activeFarmingRun != null)
        {
            clearGuidanceInternal(true);
        }
        farmStep = null;
        activeFarmingRun = null;
        bankTrip=null;
        activeFarmingPlantingRecommendation = null;
        activeFarmingPlantingAssignments = Collections.emptyList();
        activeFarmingPatchConfirmationStatus = "";
        activeFarmingCompostStatus = "";
        activeFarmingDestination = null;
        activeTask = task;
        activeMethod = method;
        activeSlayerLoadoutId = loadoutId;
        activeSlayerLoadoutMatchers = loadout == null ? Collections.emptyList() : loadout.getGear().stream()
            .map(com.ironassistant.tasks.GearSuggestion::getItem)
            .collect(java.util.stream.Collectors.toList());
        updatePanelTasks();

        boolean hasMethodItems = method != null && !method.getItemMatchers().isEmpty();
        if (task.getItemMatchers().isEmpty() && !hasMethodItems && activeSlayerLoadoutMatchers.isEmpty())
        {
            setPanelStatus("No item highlights are available yet for: " + task.getTitle());
        }
        else
        {
            String methodName = method == null ? "" : " / " + method.getTitle();
            String loadoutName = loadout == null ? "" : " / " + loadout.getLabel();
            setPanelStatus("Highlighted items for: " + task.getTitle() + loadoutName + methodName + ". Press the highlight button again to clear them.");
        }
    }

    void guideToTask(TaskRecommendation task, TaskMethod method)
    {
        if (task == null)
        {
            setPanelStatus("No task selected.");
            return;
        }

        final WorldPoint destination = method != null && method.getDestination() != null
            ? method.getDestination() : task.getDestination();
        final String destinationLabel = method != null && method.getDestinationLabel() != null
            ? method.getDestinationLabel() : task.getDestinationLabel();

        if (destination == null)
        {
            setPanelStatus("This method does not have a verified route point yet. Choose another method in Details if one is available.");
            return;
        }

        farmStep = null;
        activeFarmingRun = null;
        bankTrip=null;
        activeFarmingPlantingRecommendation = null;
        activeFarmingPlantingAssignments = Collections.emptyList();
        activeFarmingPatchConfirmationStatus = "";
        activeFarmingCompostStatus = "";
        activeFarmingDestination = null;
        taskDestination = destination;
        final long generation = accountGeneration.get();
        updatePanelTasks();
        setPanelStatus("Requesting route to " + (destinationLabel == null ? task.getTitle() : destinationLabel) + "...");

        // World-map state and inter-plugin messages are handed off on RuneLite's
        // client thread. V0.2 posted from Swing's EDT, which could make Guide
        // appear to do nothing on some client/plugin combinations.
        clientThread.invokeLater(() ->
        {
            if (generation != accountGeneration.get() || taskDestination != destination) return;
            updateWorldMapMarker(destination, destinationLabel, task.getTitle());

            if (!config.useShortestPath())
            {
                setPanelStatus("Destination marked. Shortest Path is turned off in Gamerstay Companion settings.");
                return;
            }

            boolean shortestPathActive = isShortestPathActive();
            try
            {
                Map<String, Object> data = new HashMap<>();
                data.put("target", destination);
                eventBus.post(new PluginMessage(SHORTEST_PATH_NAMESPACE, SHORTEST_PATH_PATH, data));

                if (shortestPathActive)
                {
                    setPanelStatus("Route sent to Shortest Path: " + (destinationLabel == null ? task.getTitle() : destinationLabel) + ".");
                }
                else
                {
                    setPanelStatus("Destination marked, but RuneLite does not report Shortest Path as active. Enable the Shortest Path plugin, then press Guide again.");
                }
            }
            catch (RuntimeException ex)
            {
                log.debug("Shortest Path hand-off failed", ex);
                setPanelStatus("Destination marked, but Gamerstay Companion could not send it to Shortest Path. The map marker still works.");
            }
        });
    }

    void openWiki(TaskRecommendation task, TaskMethod method)
    {
        if (task == null)
        {
            return;
        }
        String url = method != null && method.getWikiUrl() != null ? method.getWikiUrl() : task.getWikiUrl();
        if (url == null || url.isEmpty())
        {
            setPanelStatus("No Wiki page is set for this task yet.");
            return;
        }
        LinkBrowser.browse(url);
        setPanelStatus("Opened the OSRS Wiki page for " + (method == null ? task.getTitle() : method.getTitle()) + ".");
    }

    void openWikiUrl(String url, String label)
    {
        if (url == null || url.isEmpty())
        {
            return;
        }
        LinkBrowser.browse(url);
        setPanelStatus("Opened the OSRS Wiki" + (label == null ? "." : " for " + label + "."));
    }

    void syncBirdhouseTimer()
    {
        boolean found = routineTimerService.syncBirdhousesFromRuneLite();
        updatePanelTimers();
        scheduleBirdhouseNotification(false);
        setPanelStatus(found
            ? "Birdhouse timer synced from RuneLite Time Tracking."
            : "No birdhouse planting time was found yet. Make sure RuneLite Time Tracking is enabled and replace a birdhouse once.");
    }

    void startHerbTimer()
    {
        routineTimerService.startHerbTimer();
        updatePanelTimers();
        setPanelStatus("Herb run timer started for 80 minutes.");
    }

    void clearHerbTimer()
    {
        routineTimerService.clearHerbTimer();
        updatePanelTimers();
        setPanelStatus("Herb run timer cleared.");
    }

    void startTreeTimer(TreeTimerOption option)
    {
        if (option == null)
        {
            return;
        }
        routineTimerService.startTreeTimer(option);
        updatePanelTimers();
        setPanelStatus(option.getLabel() + " timer started.");
    }

    void clearTreeTimer()
    {
        routineTimerService.clearTreeTimer();
        updatePanelTimers();
        setPanelStatus("Tree timer cleared.");
    }

    void testBirdhouseAlert()
    {
        if (!config.birdhouseReadyAlert())
        {
            setPanelStatus("Birdhouse ready alert is off in Gamerstay settings.");
            return;
        }
        notifier.notify("Gamerstay Companion: test birdhouse reminder.");
        setPanelStatus("Test sent to RuneLite notifications.");
    }

    void clearGuidance()
    {
        clearGuidance(true);
    }

    private void clearGuidance(boolean tellShortestPath)
    {
        productionHighlightNames = Collections.emptySet();
        productionHighlightProfile = null;
        productionHighlightRecipe = null;
        clearGuidanceInternal(tellShortestPath);
        activeTask = null;
        activeMethod = null;
        activeFarmingDestination = null;
        farmStep = null;
        activeFarmingRun = null;
        bankTrip=null;
        activeFarmingPlantingRecommendation = null;
        activeFarmingPlantingAssignments = Collections.emptyList();
        activeFarmingPatchConfirmationStatus = "";
        activeFarmingCompostStatus = "";
        farmingPrepMatchers = Collections.emptyList();
        farmingPrepFocusActive = false;
        questNeededHighlightActive = false;
        questNeededHighlightIds = Collections.emptySet();
        questNeededHighlightNames = Collections.emptyList();
        bankJunkHighlightActive = false;
        bankJunkHighlightIds = Collections.emptySet();
        bankJunkHighlightNames = Collections.emptyList();
        updatePanelTasks();
        updatePanelQuestItems();
        updatePanelFarming();
        setPanelStatus("Route guidance and item highlights cleared.");
    }

    private void clearGuidanceInternal(boolean tellShortestPath)
    {
        taskDestination = null;
        activeSlayerLoadoutId = null;
        activeSlayerLoadoutMatchers = Collections.emptyList();
        WorldMapPoint point = activeWorldMapPoint;
        activeWorldMapPoint = null;
        boolean shouldTell = tellShortestPath && config != null && config.useShortestPath();

        clientThread.invokeLater(() ->
        {
            if (point != null)
            {
                worldMapPointManager.remove(point);
            }
            if (shouldTell)
            {
                try
                {
                    eventBus.post(new PluginMessage(SHORTEST_PATH_NAMESPACE, SHORTEST_PATH_CLEAR));
                }
                catch (RuntimeException ex)
                {
                    log.debug("Shortest Path clear failed", ex);
                }
            }
        });
    }

    private boolean isShortestPathActive()
    {
        return isPluginActiveByName("Shortest Path");
    }

    private boolean isPluginActiveByName(String name)
    {
        for (Plugin candidate : pluginManager.getPlugins())
        {
            if (candidate != null && name != null && name.equalsIgnoreCase(candidate.getName()))
            {
                return pluginManager.isPluginActive(candidate);
            }
        }
        return false;
    }

    private void checkTaskDate()
    {
        java.time.LocalDate today = java.time.LocalDate.now();
        if (!completedDate.equals(today))
        {
            completedDate = today;
            completedTaskIds = Collections.emptySet();
            updatePanelTasks();
        }
    }

    void toggleTaskDone(TaskRecommendation task)
    {
        if (task == null)
        {
            return;
        }
        String profile = getPlanningProfile();
        if (profile == null)
        {
            setPanelStatus("Log in before changing today's task state.");
            return;
        }

        checkTaskDate();
        Set<String> next = new LinkedHashSet<>(completedTaskIds);
        boolean nowDone;
        if (next.contains(task.getId()))
        {
            next.remove(task.getId());
            nowDone = false;
        }
        else
        {
            next.add(task.getId());
            nowDone = true;
        }
        completedTaskIds = Collections.unmodifiableSet(next);
        updatePanelTasks();
        setPanelStatus((nowDone ? "Done today: " : "Reopened: ") + task.getTitle());
        queueStorage(profile + "/daily", () ->
        {
            try
            {
                taskStateService.saveCompletedToday(profile, next);
            }
            catch (IOException ex)
            {
                log.debug("Unable to save daily task state", ex);
            }
        });
    }

    boolean isTaskDone(String taskId)
    {
        return taskId != null && completedTaskIds.contains(taskId);
    }

    List<String> getTaskDisplayOrder()
    {
        return taskDisplayOrder;
    }

    void saveTaskDisplayOrder(List<String> orderedTaskIds)
    {
        String profile = getPlanningProfile();
        if (profile == null)
        {
            setPanelStatus("Log in before saving task-card order.");
            return;
        }

        LinkedHashSet<String> unique = new LinkedHashSet<>();
        if (orderedTaskIds != null)
        {
            for (String id : orderedTaskIds)
            {
                if (id != null && !id.trim().isEmpty())
                {
                    unique.add(id.trim());
                }
            }
        }
        List<String> next = new ArrayList<>(unique);
        taskDisplayOrder = Collections.unmodifiableList(next);
        queueStorage(profile + "/order", () ->
        {
            try
            {
                taskStateService.saveTaskOrder(profile, next);
            }
            catch (IOException ex)
            {
                log.debug("Unable to save task-card order", ex);
            }
        });
    }

    String getActiveTaskId()
    {
        TaskRecommendation task = activeTask;
        return task == null ? null : task.getId();
    }

    String getActiveSlayerLoadoutId()
    {
        return activeSlayerLoadoutId;
    }

    String getActiveMethodId()
    {
        TaskMethod method = activeMethod;
        return method == null ? null : method.getId();
    }

    public WorldPoint getActiveDestination()
    {
        if (!config.showSceneDestination())
        {
            return null;
        }
        WorldPoint farming = activeFarmingDestination;
        return farming != null ? farming : taskDestination;
    }

    public FarmingRunState getActiveFarmingRunState()
    {
        return activeFarmingRun;
    }

    boolean isFarmingRunOverlayEnabled() { return config.showFarmingRunOverlay(); }

    void setFarmingRunOverlayEnabled(boolean enabled)
    {
        profileConfig.setConfiguration("ironassistant", "showFarmingRunOverlay", enabled);
    }

    public boolean shouldShowFarmingRunOverlay()
    {
        return config.showFarmingRunOverlay() && activeFarmingRun != null;
    }

    public boolean isFarmingRouteAutoAdvanceEnabled()
    {
        return config.autoAdvanceFarmingRoute();
    }

    boolean isFarmingRouteActive(Tab tab)
    {
        FarmingRunState run = activeFarmingRun;
        return run != null && run.containsTab(tab);
    }

    public boolean shouldHighlightItem(String itemName)
    {
        return shouldHighlightItem(-1, itemName);
    }

    public boolean shouldHighlightItem(int itemId, String itemName)
    {
        if (!config.highlightTaskItems())
        {
            return false;
        }
        if (productionHighlightProfile != null && productionHighlightProfile.equals(getPlanningProfile())
            && productionHighlightNames.contains(SupplyLedger.key(itemName))) return true;
        FarmStep step=getActiveFarmStep();
        if (step!=null && step.atPatch && step.highlights(itemName)) return true;
        FarmTrip trip=getFarmBankTrip();
        if (trip!=null && trip.pack.highlights.contains(FarmPacking.normalize(itemName))) return true;
        if (farmingPrepFocusActive && farmingPrepMatchers.contains(FarmPacking.normalize(itemName)))
        {
            return true;
        }
        if (gearUpgradeHighlightActive)
        {
            for (GearUpgrade item : highlightedGear)
            {
                if (item.matchesOwnedItem(itemId, itemName)) return true;
            }
        }
        if (!activeSlayerLoadoutMatchers.isEmpty())
        {
            return matchesAnyItemMatcher(activeSlayerLoadoutMatchers, itemName)
                || (activeMethod != null && matchesSlayerItemMatcher(activeMethod.getItemMatchers(), itemId, itemName));
        }
        return recommendationService.matchesItem(activeTask, activeMethod, itemName)
            || (activeMethod != null && matchesSlayerItemMatcher(activeMethod.getItemMatchers(), itemId, itemName));
    }

    private static boolean matchesSlayerItemMatcher(List<String> matchers, int itemId, String itemName)
    {
        if (itemId == SlayerTaskService.STEEL_KEY_RING_ITEM_ID && matchesAnyItemMatcher(matchers, "steel key ring"))
        {
            return true;
        }
        return matchesAnyItemMatcher(matchers, itemName);
    }

    GearUpgradePlan getGearUpgradePlan(GearStyle style)
    {
        return gearUpgradeService.analyze(currentSnapshot, style);
    }

    boolean isGearUpgradeHighlightActive()
    {
        return gearUpgradeHighlightActive;
    }

    void toggleGearUpgradeHighlights(GearStyle style)
    {
        GearStyle chosen = style == null ? GearStyle.MELEE : style;
        if (gearUpgradeHighlightActive && chosen == gearUpgradeHighlightStyle)
        {
            gearUpgradeHighlightActive = false;
            highlightedGear = Collections.emptyList();
            updatePanelGearOnly();
            setPanelStatus("Gear upgrade highlights cleared.");
            return;
        }

        gearUpgradeHighlightStyle = chosen;
        GearUpgradePlan plan = gearUpgradeService.analyze(currentSnapshot, chosen);
        List<GearUpgrade> upgrades = plan.getEquipNow();
        if (upgrades.isEmpty())
        {
            gearUpgradeHighlightActive = false;
            highlightedGear = Collections.emptyList();
            updatePanelGearOnly();
            setPanelStatus("No clear owned " + chosen.getLabel().toLowerCase(Locale.ROOT) + " upgrades to highlight right now.");
            return;
        }
        highlightedGear = upgrades;
        gearUpgradeHighlightActive = true;
        updatePanelGearOnly();
        setPanelStatus("Highlighted " + upgrades.size() + " owned " + chosen.getLabel().toLowerCase(Locale.ROOT) + " upgrade" + (upgrades.size() == 1 ? "" : "s") + ".");
    }

    void updateGearHighlightStyle(GearStyle style)
    {
        if (!gearUpgradeHighlightActive)
        {
            return;
        }
        GearStyle chosen = style == null ? GearStyle.MELEE : style;
        gearUpgradeHighlightStyle = chosen;
        rebuildGearUpgradeHighlightsIfActive();
        updatePanelGearOnly();
    }

    private void rebuildGearUpgradeHighlightsIfActive()
    {
        if (!gearUpgradeHighlightActive)
        {
            return;
        }
        GearUpgradePlan plan = gearUpgradeService.analyze(currentSnapshot, gearUpgradeHighlightStyle);
        highlightedGear = plan.getEquipNow();
        gearUpgradeHighlightActive = !highlightedGear.isEmpty();
    }

    private void updatePanelGearOnly()
    {
        SwingUtilities.invokeLater(() ->
        {
            if (panel != null)
            {
                panel.refreshGearPlan();
            }
        });
    }

    void refreshQuestItems()
    {
        AccountSnapshot snapshot = currentSnapshot;
        if (snapshot == null)
        {
            setPanelStatus("Press Refresh account first so Quest Items can read your quest state.");
            return;
        }
        long generation = accountGeneration.get();
        String profile = getPlanningProfile();
        if (profile == null) return;
        setPanelStatus("Scanning future quest items...");
        clientThread.invokeLater(() ->
        {
            if (generation != accountGeneration.get() || snapshot != currentSnapshot
                || !profile.equals(getPlanningProfile())) return;
            refreshQuestItemsInternal(snapshot);
            setPanelStatus("Quest-item scan updated from your account and bundled catalogue.");
        });
    }

    private void refreshQuestItemsInternal(AccountSnapshot snapshot)
    {
        if (snapshot == null)
        {
            return;
        }
        QuestItemPlan plan = questItemService.analyze(snapshot, isQuestGroupStorageIncluded());
        questItemsDirty = false;
        questItemRefreshTicks = 5;
        questItemPlan = plan;
        if (questNeededHighlightActive && plan.getKeep().isEmpty())
        {
            questNeededHighlightActive = false;
            questNeededHighlightIds = Collections.emptySet();
            questNeededHighlightNames = Collections.emptyList();
        }
        else if (questNeededHighlightActive)
        {
            rebuildQuestNeededMatchers();
        }
        if (bankJunkHighlightActive && plan.getNoKnownUse().isEmpty())
        {
            bankJunkHighlightActive = false;
            bankJunkHighlightIds = Collections.emptySet();
            bankJunkHighlightNames = Collections.emptyList();
        }
        else if (bankJunkHighlightActive)
        {
            rebuildBankJunkMatchers();
        }
        updatePanelQuestItems();
    }

    void toggleQuestNeededHighlights()
    {
        QuestItemPlan plan = questItemPlan;
        if (questNeededHighlightActive)
        {
            questNeededHighlightActive = false;
            questNeededHighlightIds = Collections.emptySet();
            questNeededHighlightNames = Collections.emptyList();
            updatePanelQuestItems();
            setPanelStatus("Needed-item markers cleared. Quest-junk markers were left unchanged.");
            return;
        }

        if (plan == null || plan.getKeep().isEmpty())
        {
            questNeededHighlightActive = false;
            questNeededHighlightIds = Collections.emptySet();
            questNeededHighlightNames = Collections.emptyList();
            updatePanelQuestItems();
            setPanelStatus("No owned quest-needed items are available to mark. Missing items stay listed under Missing soon because there is no bank item to highlight yet.");
            return;
        }

        questNeededHighlightActive = true;
        rebuildQuestNeededMatchers();
        updatePanelQuestItems();
        setPanelStatus("Marking owned items that unfinished quests still need. Green check = keep for a future quest.");
    }

    private void rebuildQuestNeededMatchers()
    {
        QuestItemPlan plan = questItemPlan;
        Set<Integer> ids = new LinkedHashSet<>();
        List<String> names = new ArrayList<>();
        if (plan != null)
        {
            for (QuestItemAdvice item : plan.getKeep())
            {
                ids.addAll(item.getItemIds());
                if (item.getItemIds().isEmpty() && item.getItemName() != null && !item.getItemName().trim().isEmpty())
                {
                    names.add(item.getItemName());
                }
            }
        }
        questNeededHighlightIds = Collections.unmodifiableSet(ids);
        questNeededHighlightNames = Collections.unmodifiableList(names);
    }

    public boolean shouldMarkQuestNeeded(int itemId, String itemName)
    {
        if (!questNeededHighlightActive || !config.highlightTaskItems())
        {
            return false;
        }
        if (itemId > 0 && questNeededHighlightIds.contains(itemId))
        {
            return true;
        }
        return exactQuestItemName(questNeededHighlightNames, itemName);
    }

    boolean isQuestNeededHighlightActive()
    {
        return questNeededHighlightActive;
    }

    void clearQuestItemHighlights()
    {
        questNeededHighlightActive = false;
        questNeededHighlightIds = Collections.emptySet();
        questNeededHighlightNames = Collections.emptyList();
        bankJunkHighlightActive = false;
        bankJunkHighlightIds = Collections.emptySet();
        bankJunkHighlightNames = Collections.emptyList();
        updatePanelQuestItems();
    }

    void toggleBankJunkHighlights()
    {
        QuestItemPlan plan = questItemPlan;
        if (plan == null || plan.getNoKnownUse().isEmpty())
        {
            bankJunkHighlightActive = false;
            bankJunkHighlightIds = Collections.emptySet();
            bankJunkHighlightNames = Collections.emptyList();
            updatePanelQuestItems();
            setPanelStatus("No audited bank junk is currently known for this account.");
            return;
        }

        bankJunkHighlightActive = !bankJunkHighlightActive;
        if (bankJunkHighlightActive)
        {
            rebuildBankJunkMatchers();
            setPanelStatus("Marking audited no-known-use quest leftovers in the bank. Red X = review for cleanup; Gamerstay Companion never removes items.");
        }
        else
        {
            bankJunkHighlightIds = Collections.emptySet();
            bankJunkHighlightNames = Collections.emptyList();
            setPanelStatus("Quest-junk markers cleared. Needed-item markers were left unchanged.");
        }
        updatePanelQuestItems();
    }

    boolean isBankJunkHighlightActive()
    {
        return bankJunkHighlightActive;
    }

    private void rebuildBankJunkMatchers()
    {
        QuestItemPlan plan = questItemPlan;
        Set<Integer> ids = new LinkedHashSet<>();
        List<String> names = new ArrayList<>();
        if (plan != null)
        {
            for (QuestItemAdvice item : plan.getNoKnownUse())
            {
                ids.addAll(item.getItemIds());
                if (item.getItemIds().isEmpty() && item.getItemName() != null && !item.getItemName().trim().isEmpty())
                {
                    names.add(item.getItemName());
                }
            }
        }
        bankJunkHighlightIds = Collections.unmodifiableSet(ids);
        bankJunkHighlightNames = Collections.unmodifiableList(names);
    }

    public boolean shouldMarkBankJunk(int itemId, String itemName)
    {
        if (!bankJunkHighlightActive || !config.highlightTaskItems())
        {
            return false;
        }
        if (itemId > 0 && bankJunkHighlightIds.contains(itemId))
        {
            return true;
        }
        return exactQuestItemName(bankJunkHighlightNames, itemName);
    }

    private static boolean exactQuestItemName(List<String> names, String itemName)
    {
        if (itemName == null) return false;
        for (String name : names) if (itemName.trim().equalsIgnoreCase(name.trim())) return true;
        return false;
    }

    boolean isQuestGroupStorageIncluded()
    {
        String profile = getPlanningProfile();
        return profile != null && Boolean.parseBoolean(profileConfig.getConfiguration("ironassistant", profile, "questItemsIncludeGroup"));
    }

    void setQuestGroupStorageIncluded(String profile, boolean include)
    {
        requirePlanningProfile(profile);
        profileConfig.setConfiguration("ironassistant", profile, "questItemsIncludeGroup", include);
        refreshQuestItems();
    }

    private void flushQuestItemRefresh()
    {
        if (questItemRefreshTicks > 0) questItemRefreshTicks--;
        if (!questItemsDirty || questItemRefreshTicks > 0 || client.getGameState() != GameState.LOGGED_IN
            || getPlanningProfile() == null) return;
        refreshQuestItemsInternal(currentSnapshot);
    }

    private void updatePanelQuestItems()
    {
        long generation = accountGeneration.get();
        QuestItemPlan plan = questItemPlan;
        SwingUtilities.invokeLater(() ->
        {
            if (panel != null && generation == accountGeneration.get() && plan == questItemPlan)
            {
                panel.setQuestItemPlan(plan);
            }
        });
    }

    boolean isFarmingPatchIncluded(FarmingPatchSnapshot patch)
    {
        String key = FarmingLocationPreferenceService.key(patch);
        return key.isEmpty() || !excludedFarmingPatchKeys.contains(key);
    }

    void setFarmingPatchIncluded(FarmingPatchSnapshot patch, boolean included)
    {
        if (patch == null)
        {
            return;
        }
        String profile = getPlanningProfile();
        if (profile == null)
        {
            setPanelStatus("Log in before saving Farming location choices.");
            return;
        }
        String key = FarmingLocationPreferenceService.key(patch);
        if (key.isEmpty())
        {
            return;
        }
        Set<String> next = new LinkedHashSet<>(excludedFarmingPatchKeys);
        if (included) next.remove(key);
        else next.add(key);
        excludedFarmingPatchKeys = Collections.unmodifiableSet(next);

        if (activeFarmingRun != null)
        {
            stopFarmingRoute("Farming locations changed. Restart Guide run to use the new route.");
        }
        else
        {
            updatePanelFarming();
            setPanelStatus((included ? "Included " : "Excluded ") + patch.getTitle() + " in Smart Farming runs.");
        }

        queueStorage(profile + "/patches", () ->
        {
            try
            {
                farmingLocationPreferenceService.saveExcluded(profile, next);
            }
            catch (IOException ex)
            {
                log.debug("Unable to save Farming location choices", ex);
            }
        });
    }

    private List<FarmingPatchSnapshot> includedFarmingPatches(List<FarmingPatchSnapshot> patches)
    {
        if (patches == null || patches.isEmpty())
        {
            return Collections.emptyList();
        }
        List<FarmingPatchSnapshot> included = new ArrayList<>();
        for (FarmingPatchSnapshot patch : patches)
        {
            if (isFarmingPatchIncluded(patch)) included.add(patch);
        }
        return included;
    }

    FarmingRunPrep getFarmingRunPrep(Tab tab, List<FarmingPatchSnapshot> patches)
    {
        return getFarmingRunPrep(tab, patches, false);
    }

    FarmingRunPrep getFarmingRunPrep(Tab tab, List<FarmingPatchSnapshot> patches, boolean includeEmpty)
    {
        return getFarmingRunPrep(tab, patches, includeEmpty, true);
    }

    private FarmingRunPrep getFarmingRunPrep(Tab tab, List<FarmingPatchSnapshot> patches, boolean includeEmpty,
                                              boolean fallbackToFullCircuitWhenEmpty)
    {
        List<FarmingPatchSnapshot> rawSource = patches == null ? farmingIntegrationService.getPatchSnapshots(tab) : patches;
        List<FarmingPatchSnapshot> source = includedFarmingPatches(rawSource);
        List<FarmingPatchSnapshot> unlockedMappedPatches = new ArrayList<>();
        List<FarmingPatchSnapshot> actionablePatches = new ArrayList<>();
        for (FarmingPatchSnapshot patch : source)
        {
            if (patch == null || patch.getDestination() == null || getFarmingAccessBlockReason(patch) != null)
            {
                continue;
            }
            unlockedMappedPatches.add(patch);
            if (patch.isActionable(includeEmpty))
            {
                actionablePatches.add(patch);
            }
        }

        // Plan supplies for the route the Guide button would start right now. If
        // nothing currently needs attention, fall back to the full unlocked
        // circuit so prep remains useful while every patch is growing.
        List<FarmingPatchSnapshot> planningPatches = actionablePatches.isEmpty() && fallbackToFullCircuitWhenEmpty
            ? unlockedMappedPatches : actionablePatches;
        List<FarmingPatchSnapshot> plantings = new ArrayList<>();
        boolean planningAhead = actionablePatches.isEmpty() && fallbackToFullCircuitWhenEmpty;
        for (FarmingPatchSnapshot patch : planningPatches)
            if (FarmingPlantingBudget.plansPlanting(patch, planningAhead)) plantings.add(patch);
        FarmingPatchSnapshot representative = plantings.isEmpty() ? null : plantings.get(0);

        List<FarmingRunPrepItem> items = new ArrayList<>();
        FarmingContractReservation contract = findFarmingContractReservation(rawSource);
        boolean contractInPlan = contract != null && containsPatch(plantings, contract.patch);
        if (!planningPatches.isEmpty())
        {
            addBasicFarmingPrepItems(items, tab, plantings.size(), representative, contract, contractInPlan);
            addFarmingContractPrep(items, contract, contractInPlan);
            addTravelPrepItems(items, planningPatches);
        }
        return new FarmingRunPrep(tab, unlockedMappedPatches.size(), actionablePatches.size(), planningPatches.size(),
            items, farmingIntegrationService.getContractSummary());
    }

    FarmingRunPrep getFarmingRunPrep(FarmingRunPreset preset, List<FarmingPatchSnapshot> patches)
    {
        return getFarmingRunPrep(preset, patches, false);
    }

    FarmingRunPrep getFarmingRunPrep(FarmingRunPreset preset, List<FarmingPatchSnapshot> patches, boolean includeEmpty)
    {
        if (preset == null || preset.getTabs().isEmpty())
        {
            return new FarmingRunPrep(null, 0, 0, 0, Collections.emptyList(), farmingIntegrationService.getContractSummary());
        }
        if (!preset.isCombined())
        {
            Tab tab = preset.getTabs().get(0);
            return withProtection(getFarmingRunPrep(tab, patches, includeEmpty), getFarmingProtectionPlan(preset, patches, includeEmpty));
        }

        List<FarmingPatchSnapshot> rawAll = patches == null ? getFarmingPatchSnapshots(preset) : patches;
        List<FarmingPatchSnapshot> all = includedFarmingPatches(rawAll);
        int globalActionable = 0;
        for (FarmingPatchSnapshot patch : all)
        {
            if (patch != null && patch.getDestination() != null && getFarmingAccessBlockReason(patch) == null
                && patch.isActionable(includeEmpty))
            {
                globalActionable++;
            }
        }

        int unlockedMapped = 0;
        int actionable = 0;
        int planning = 0;
        Map<String, FarmingRunPrepItem> merged = new LinkedHashMap<>();

        for (Tab tab : preset.getTabs())
        {
            List<FarmingPatchSnapshot> tabPatches = new ArrayList<>();
            for (FarmingPatchSnapshot patch : rawAll)
            {
                if (patch != null && patch.getTab() == tab)
                {
                    tabPatches.add(patch);
                }
            }
            FarmingRunPrep part = getFarmingRunPrep(tab, tabPatches, includeEmpty, globalActionable == 0);
            unlockedMapped += part.getUnlockedMappedPatches();
            actionable += part.getActionablePatches();
            planning += part.getPlanningPatches();
            for (FarmingRunPrepItem item : part.getItems())
            {
                mergePrepItem(merged, item);
            }
        }
        return withProtection(new FarmingRunPrep(null, unlockedMapped, actionable, planning, new ArrayList<>(merged.values()),
            farmingIntegrationService.getContractSummary()), getFarmingProtectionPlan(preset, rawAll, includeEmpty));
    }

    private FarmingRunPrep withProtection(FarmingRunPrep prep, FarmingProtectionPlan protection)
    {
        List<FarmingRunPrepItem> items = new ArrayList<>(prep.getItems());
        for (FarmingProtectionPlan.TreeGroup tree : protection.trees)
            if (tree.special && !tree.plantingItem.isEmpty())
                items.add(new FarmingRunPrepItem(tree.plantingItem, tree.plantingItem, tree.trees,
                    countOwnedExact(tree.plantingItem), true, "Covers " + tree.trees + " special tree patches"));
        for (FarmingProtectionPlan.Total total : protection.totals)
            items.add(new FarmingRunPrepItem(total.ingredient.label, total.ingredient.itemName, total.needed,
                total.owned, false, "Optional protection payment; see Planting & protection for the tree breakdown"));
        return new FarmingRunPrep(prep.getTab(), prep.getUnlockedMappedPatches(), prep.getActionablePatches(),
            prep.getPlanningPatches(), items, prep.getContractSummary(), protection);
    }

    FarmingProtectionPlan getFarmingProtectionPlan(FarmingRunPreset preset, List<FarmingPatchSnapshot> patches, boolean includeEmpty)
    {
        FarmingRunState active = activeFarmingRun;
        if (active != null && active.matchesPreset(preset))
        {
            int start = Math.min(active.getCurrentIndex(), active.getStops().size());
            List<FarmingPlantingAssignment> assignments = activeFarmingPlantingAssignments;
            return FarmingProtectionPlan.build(active.getStops().subList(start, active.getStops().size()),
                assignments.subList(Math.min(start, assignments.size()), assignments.size()), false, true, this::countOwnedExact);
        }
        List<FarmingPatchSnapshot> eligible = new ArrayList<>(), actionable = new ArrayList<>();
        if (preset != null) for (FarmingPatchSnapshot patch : patches == null ? getFarmingPatchSnapshots(preset) : patches)
        {
            if (patch == null || !isFarmingPatchIncluded(patch) || patch.getDestination() == null || getFarmingAccessBlockReason(patch) != null) continue;
            eligible.add(patch);
            if (patch.isActionable(includeEmpty)) actionable.add(patch);
        }
        boolean ahead = actionable.isEmpty();
        List<FarmingPatchSnapshot> planned = ahead ? eligible : actionable;
        return FarmingProtectionPlan.build(planned, buildFarmingPlantingAssignments(preset, planned, ahead),
            ahead, false, this::countOwnedExact);
    }

    private static void mergePrepItem(Map<String, FarmingRunPrepItem> merged, FarmingRunPrepItem item)
    {
        if (item == null) return;
        String key = (item.getName() + "|" + item.getMatcher()).toLowerCase(Locale.ROOT);
        FarmingRunPrepItem prior = merged.get(key);
        if (prior == null)
        {
            merged.put(key, item);
            return;
        }

        String lower = item.getName().toLowerCase(Locale.ROOT);
        boolean plantingAllocation = item.getNote() != null && item.getNote().startsWith("Covers ");
        boolean additive = lower.equals("compost")
            || lower.startsWith("more seeds needed")
            || lower.startsWith("more saplings needed")
            || lower.startsWith("save for contract:")
            || plantingAllocation;
        int needed = additive ? prior.getNeeded() + item.getNeeded() : Math.max(prior.getNeeded(), item.getNeeded());
        int available = Math.max(prior.getAvailable(), item.getAvailable());
        boolean required = prior.isRequired() || item.isRequired();
        String note = prior.getNote();
        if (!item.getNote().isEmpty() && !item.getNote().equals(note))
        {
            note = note.isEmpty() ? item.getNote() : note + "; " + item.getNote();
        }
        merged.put(key, new FarmingRunPrepItem(prior.getName(), prior.getMatcher(), needed, available, required, note));
    }

    private static boolean containsPatch(List<FarmingPatchSnapshot> patches, FarmingPatchSnapshot target)
    {
        if (patches == null || target == null) return false;
        for (FarmingPatchSnapshot patch : patches)
        {
            if (patch != null && patch.getTab() == target.getTab()
                && patch.getTitle() != null && target.getTitle() != null
                && patch.getTitle().equalsIgnoreCase(target.getTitle()))
            {
                return true;
            }
        }
        return false;
    }

    private FarmingContractReservation findFarmingContractReservation(List<FarmingPatchSnapshot> patches)
    {
        String contractName = farmingIntegrationService.getContractName();
        Tab contractTab = farmingIntegrationService.getContractTab();
        if (contractName.isEmpty() || farmingIntegrationService.isContractComplete() || patches == null)
        {
            return null;
        }

        FarmingContractReservation best = null;
        int bestScore = Integer.MIN_VALUE;
        for (FarmingPatchSnapshot patch : patches)
        {
            if (patch == null || patch.getTitle() == null
                || !patch.getTitle().toLowerCase(Locale.ROOT).contains("farming guild")
                || getFarmingAccessBlockReason(patch) != null
                || (contractTab != null && patch.getTab() != contractTab))
            {
                continue;
            }
            PlantingRecommendation rec = getPlantingRecommendation(patch);
            if (rec == null || rec.getReason() == null || !rec.getReason().startsWith("Farming Contract:")
                || rec.getPreferredSeedName() == null || rec.getPreferredSeedName().isEmpty())
            {
                continue;
            }

            // Prefer the patch already containing the contract crop. Otherwise
            // prefer an empty patch, then any remaining Guild patch of the right
            // type. This matters for the two Farming Guild allotments.
            int score = 0;
            String crop = normalizeItemName(patch.getCrop());
            String target = normalizeItemName(contractName).replace(" tree", "").replace(" weed", "");
            if (!crop.isEmpty() && (crop.contains(target) || target.contains(crop.replace(" tree", "").replace(" weed", ""))))
            {
                score += 100;
            }
            if (patch.getState() == FarmingPatchSnapshot.State.EMPTY) score += 50;
            if (patch.getState() == FarmingPatchSnapshot.State.GROWING) score += 20;
            if (farmingIntegrationService.isExactPatchTarget(patch)) score += 5;
            if (best == null || score > bestScore)
            {
                best = new FarmingContractReservation(patch, rec);
                bestScore = score;
            }
        }
        return best;
    }

    private void addFarmingContractPrep(List<FarmingRunPrepItem> items, FarmingContractReservation contract, boolean contractInPlan)
    {
        if (contract == null)
        {
            return;
        }
        PlantingRecommendation rec = contract.recommendation;
        if (contract.patch.getTab() == Tab.TREE || contract.patch.getTab() == Tab.FRUIT_TREE)
        {
            String sapling = saplingNameForSeed(rec.getPreferredSeedName());
            items.add(new FarmingRunPrepItem("Save for contract: " + sapling, sapling, 1, countOwnedExact(sapling), contractInPlan,
                "Keep this for the Farming Guild contract patch"));
            return;
        }
        items.add(new FarmingRunPrepItem("Save for contract: " + rec.getPreferredSeedName(), rec.getPreferredSeedName(),
            rec.getSeedsPerPatch(), countOwnedExact(rec.getPreferredSeedName()), contractInPlan,
            "Save this for the Farming Guild contract patch; Gamerstay Companion will not assign it to an earlier stop"));
    }

    private void addBasicFarmingPrepItems(List<FarmingRunPrepItem> items, Tab tab, int patchCount,
                                          FarmingPatchSnapshot representative, FarmingContractReservation contract,
                                          boolean contractInPlan)
    {
        if (tab == Tab.HERB)
        {
            items.add(prepItem("Magic secateurs", "magic secateurs", 1, false, "Optional; improves herb yield"));
            items.add(prepItem("Spade", "spade", 1, true, "Needed to clear dead plants and old crops"));
            items.add(prepItem("Seed dibber", "seed dibber", 1, true, "Needed to plant herb seeds"));
            addCompostPrep(items, patchCount);
            addSeedPrep(items, tab, representative, patchCount, false, contract, contractInPlan);
            return;
        }

        if (tab == Tab.ALLOTMENT || tab == Tab.FLOWER || tab == Tab.HOPS || tab == Tab.GRAPE || tab == Tab.BUSH)
        {
            items.add(prepItem("Spade", "spade", 1, true, "Needed to clear or replant patches"));
            items.add(prepItem("Seed dibber", "seed dibber", 1, true, "Needed to plant seeds"));
            addCompostPrep(items, patchCount);
            addSeedPrep(items, tab, representative, patchCount, false, contract, contractInPlan);
            return;
        }

        if (tab == Tab.TREE || tab == Tab.FRUIT_TREE)
        {
            items.add(prepItem("Spade", "spade", 1, true, "Needed to plant saplings"));
            addCompostPrep(items, patchCount);
            addSeedPrep(items, tab, representative, patchCount, true, contract, contractInPlan);
            return;
        }

        items.add(prepItem("Spade", "spade", 1, false, "Useful for many Special patches; exact tools vary by crop"));
    }

    private void addCompostPrep(List<FarmingRunPrepItem> items, int patchCount)
    {
        if (patchCount <= 0) return;
        int bottomless = countOwnedExact("Bottomless compost bucket");
        if (bottomless > 0)
        {
            items.add(new FarmingRunPrepItem("Compost", "compost", patchCount, patchCount, true,
                "Bottomless compost bucket found; check its compost type and charges before the run"));
            return;
        }
        int compostBuckets = countOwnedExact("Ultracompost") + countOwnedExact("Supercompost") + countOwnedExact("Compost");
        items.add(new FarmingRunPrepItem("Compost", "compost", patchCount, compostBuckets, true,
            "Bring one compost treatment per patch; the route warns if RuneLite does not see compost"));
    }

    private void addSeedPrep(List<FarmingRunPrepItem> items, Tab tab, FarmingPatchSnapshot representative,
                             int patchCount, boolean saplings, FarmingContractReservation contract,
                             boolean contractInPlan)
    {
        AccountSnapshot snapshot = currentSnapshot;
        int farmingLevel = farmingAccessProfile == null ? snapshotSkillLevel(snapshot, "farming") : farmingAccessProfile.getFarmingLevel();
        List<com.ironassistant.model.ItemStackSnapshot> inventory = snapshot == null || snapshot.inventory == null
            ? Collections.emptyList() : snapshot.inventory;
        List<FarmingPlantingOption> options = farmingPlantingRecommendationService.getUnlockedOptions(
            tab, representative, farmingLevel, bankCache, groupStorageCache, inventory);

        int generalPatches = Math.max(0, patchCount - (contractInPlan ? 1 : 0));
        if (generalPatches == 0)
        {
            return;
        }

        int remaining = generalPatches;
        String reservedSeed = contract == null ? "" : contract.recommendation.getPreferredSeedName();
        int reservedSeedQty = contract == null ? 0 : contract.recommendation.getSeedsPerPatch();
        String reservedSapling = contract == null ? "" : saplingNameForSeed(reservedSeed);

        for (FarmingPlantingOption option : options)
        {
            if (remaining <= 0)
            {
                break;
            }

            if (!saplings)
            {
                int available = countOwnedExact(option.getSeedName());
                if (option.getSeedName().equalsIgnoreCase(reservedSeed))
                {
                    available = Math.max(0, available - reservedSeedQty);
                }
                int capacity = available / option.getSeedsPerPatch();
                int usePatches = Math.min(remaining, capacity);
                if (usePatches <= 0)
                {
                    continue;
                }
                int usedSeeds = usePatches * option.getSeedsPerPatch();
                String reserveNote = option.getSeedName().equalsIgnoreCase(reservedSeed)
                    ? " after saving enough for your Farming Contract" : "";
                String patchGroup = contractInPlan ? "other patches" : "planned patches";
                items.add(new FarmingRunPrepItem(option.getSeedName(), option.getSeedName(), usedSeeds, available, true,
                    "Covers " + usePatches + " of " + generalPatches + " " + patchGroup + reserveNote));
                remaining -= usePatches;
            }
            else
            {
                String sapling = saplingNameForSeed(option.getSeedName());
                int available = countOwnedExact(sapling);
                if (sapling.equalsIgnoreCase(reservedSapling))
                {
                    available = Math.max(0, available - 1);
                }
                int usePatches = Math.min(remaining, available);
                if (usePatches <= 0)
                {
                    continue;
                }
                String patchGroup = contractInPlan ? "other tree patches" : "planned tree patches";
                items.add(new FarmingRunPrepItem(sapling, sapling, usePatches, available, true,
                    "Covers " + usePatches + " of " + generalPatches + " " + patchGroup));
                remaining -= usePatches;
            }
        }

        if (remaining > 0)
        {
            PlantingRecommendation preferred = representative == null ? getPlantingRecommendation(tab) : getPlantingRecommendation(representative);
            String preferredName = preferred == null ? "" : preferred.getPreferredSeedName();
            String matcher = saplings ? saplingNameForSeed(preferredName) : preferredName;
            items.add(new FarmingRunPrepItem(saplings ? "More saplings needed" : "More seeds needed", matcher, remaining, 0, true,
                saplings ? "Gamerstay Companion already uses your next-best available saplings first"
                    : "Gamerstay Companion already uses your next-best available seeds first"));
        }

        if (saplings)
        {
            for (FarmingPlantingOption option : options)
            {
                String sapling = saplingNameForSeed(option.getSeedName());
                if (countOwnedExact(sapling) == 0 && countOwnedExact(option.getSeedName()) > 0)
                {
                    items.add(new FarmingRunPrepItem(option.getSeedName(), option.getSeedName(), 0,
                        countOwnedExact(option.getSeedName()), false,
                        "You have the raw seed; turn it into " + sapling + " before the tree run"));
                }
            }
        }
    }

    private void addTravelPrepItems(List<FarmingRunPrepItem> items, List<FarmingPatchSnapshot> patches)
    {
        addTravelPrepItems(items,patches,null);
    }

    private void addTravelPrepItems(List<FarmingRunPrepItem> items,List<FarmingPatchSnapshot> patches,FarmPacking.Stock stock)
    {
        if (patches == null) return;
        boolean troll = false, weiss = false, morytania = false, guild = false;
        for (FarmingPatchSnapshot patch : patches)
        {
            if (patch == null || patch.getTitle() == null || getFarmingAccessBlockReason(patch) != null) continue;
            String title = patch.getTitle().toLowerCase(Locale.ROOT);
            troll |= title.contains("troll stronghold");
            weiss |= title.contains("weiss");
            morytania |= title.contains("morytania");
            guild |= title.contains("farming guild");
        }
        if (troll) items.add(travelItem(stock,"Stony basalt", "stony basalt", 1, false,
            "Optional shortcut to Troll Stronghold"));
        if (weiss) items.add(travelItem(stock,"Icy basalt", "icy basalt", 1, false,
            "Optional shortcut to Weiss"));
        if (morytania) items.add(travelItem(stock,"Ectophial", "ectophial", 1, false,
            "Optional shortcut for the Morytania farming area"));
        if (guild) items.add(travelItem(stock,"Skills necklace", "skills necklace", 1, false,
            "Optional shortcut to the Farming Guild if charged"));
    }


    private FarmingRunPrepItem travelItem(FarmPacking.Stock stock,String name,String key,int n,boolean required,String note)
    {
        return stock==null ? prepItem(name,key,n,required,note) : stock.item(name,key,n,required,note);
    }

    private static final class FarmingContractReservation
    {
        private final FarmingPatchSnapshot patch;
        private final PlantingRecommendation recommendation;

        private FarmingContractReservation(FarmingPatchSnapshot patch, PlantingRecommendation recommendation)
        {
            this.patch = patch;
            this.recommendation = recommendation;
        }
    }

    private FarmingRunPrepItem prepItem(String name, String matcher, int needed, boolean required, String note)
    {
        return new FarmingRunPrepItem(name, matcher, needed, countOwnedContains(matcher), required, note);
    }

    private int countOwnedContains(String matcher)
    {
        String needle = normalizeItemName(matcher);
        int total = 0;
        AccountSnapshot snapshot = currentSnapshot;
        if (snapshot != null)
        {
            total += countItemListContains(snapshot.inventory, needle);
        }
        total += countContainerContains(bankCache, needle);
        total += countContainerContains(groupStorageCache, needle);
        return total;
    }

    private int countOwnedExact(String name)
    {
        String target = normalizeItemName(name);
        long total = 0;
        AccountSnapshot snapshot = currentSnapshot;
        if (snapshot != null)
        {
            total += countItemListExact(snapshot.inventory, target);
        }
        total += countContainerExact(bankCache, target);
        total += countContainerExact(groupStorageCache, target);
        return (int)Math.min(Integer.MAX_VALUE, total);
    }

    private static int countContainerContains(ContainerSnapshot container, String needle)
    {
        return container == null ? 0 : countItemListContains(container.items, needle);
    }

    private static int countContainerExact(ContainerSnapshot container, String target)
    {
        return container == null ? 0 : countItemListExact(container.items, target);
    }

    private static int countItemListContains(List<com.ironassistant.model.ItemStackSnapshot> items, String needle)
    {
        if (items == null || needle.isEmpty()) return 0;
        int total = 0;
        for (com.ironassistant.model.ItemStackSnapshot item : items)
        {
            if (item != null && normalizeItemName(item.name).contains(needle)) total += Math.max(0, item.quantity);
        }
        return total;
    }

    private static int countItemListExact(List<com.ironassistant.model.ItemStackSnapshot> items, String target)
    {
        if (items == null || target.isEmpty()) return 0;
        long total = 0;
        for (com.ironassistant.model.ItemStackSnapshot item : items)
        {
            if (item != null && normalizeItemName(item.name).equals(target)) total += Math.max(0, item.quantity);
        }
        return (int)Math.min(Integer.MAX_VALUE, total);
    }

    private static String normalizeItemName(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private static boolean matchesAnyItemMatcher(List<String> matchers, String itemName)
    {
        String item = normalizeItemName(itemName);
        if (item.isEmpty() || matchers == null) return false;
        for (String matcher : matchers)
        {
            String m = normalizeItemName(matcher);
            if (!m.isEmpty() && item.contains(m)) return true;
        }
        return false;
    }

    private static String saplingNameForSeed(String seed)
    {
        if (seed == null || seed.isEmpty()) return "Sapling";
        if ("Acorn".equalsIgnoreCase(seed)) return "Oak sapling";
        String out = seed;
        if (out.toLowerCase(Locale.ROOT).endsWith(" tree seed"))
        {
            return out.substring(0, out.length() - " tree seed".length()) + " sapling";
        }
        if (out.toLowerCase(Locale.ROOT).endsWith(" seed"))
        {
            return out.substring(0, out.length() - " seed".length()) + " sapling";
        }
        return out + " sapling";
    }

    boolean isFarmingPrepFocusActive()
    {
        return farmingPrepFocusActive;
    }

    void syncFarmingPrepFocus(FarmingRunPrep prep, FarmPacking pack)
    {
        if (!farmingPrepFocusActive) return;
        farmingPrepMatchers = pack==null || prep==null || prep.getActionablePatches()==0
            ? Collections.emptyList() : pack.highlights;
    }

    FarmPacking farmPacking(FarmingRunPrep prep)
    {
        AccountSnapshot a=getSupplySnapshot();
        return a==null || prep==null ? null : new FarmPacking(prep,a);
    }

    void toggleFarmingPrepFocus(FarmingRunPrep prep)
    {
        if (farmingPrepFocusActive)
        {
            farmingPrepFocusActive = false;
            farmingPrepMatchers = Collections.emptyList();
            updatePanelFarming();
            setPanelStatus("Farming prep highlights cleared.");
            return;
        }
        if (prep == null || prep.getItems().isEmpty())
        {
            setPanelStatus("No prep items are available for this Farming run yet.");
            return;
        }
        farmingPrepFocusActive = true;
        syncFarmingPrepFocus(prep, farmPacking(prep));
        updatePanelFarming();
        setPanelStatus("Packing mode · missing essentials highlighted.");
    }

    private void finishRefresh(long generation, AccountSnapshot snapshot)
    {
        if (generation != refreshGeneration.get())
        {
            return;
        }
        currentSnapshot = snapshot;
        showSnapshot(snapshot);
        setPanelStatus("Plan refreshed. Session ready.");
    }

    private void resetAccountContext()
    {
        disconnectProfit();
        closeProgressJournal();
        resetRoadmap();
        progressDirty = false;
        questsDirty = false;
        questItemsDirty = false;
        questItemRefreshTicks = 0;
        questPollTicks = 0;
        taskPlanDirty = false;
        disconnectSessionTimer();
        long generation = accountGeneration.incrementAndGet();
        resetDiaries();
        snapshotRetryTicks = 0;
        refreshGeneration.incrementAndGet();
        currentSnapshot = null;
        lastFarmBank = null;
        cacheUsername = null;
        cacheProfileKey = null;
        loadingPreferences = false;
        bankCache = null;
        groupStorageCache = null;
        recommendations = Collections.emptyList();
        completedTaskIds = Collections.emptySet();
        taskDisplayOrder = Collections.emptyList();
        excludedFarmingPatchKeys = Collections.emptySet();
        farmingAccessProfile = null;
        gearUpgradeHighlightActive = false;
        highlightedGear = Collections.emptyList();
        farmingIntegrationService.resetContract();
        cancelBirdhouseNotification();
        lastBirdhouseAlert = 0L;
        questItemPlan = QuestItemPlan.empty("Log in to scan this account's quest items.");
        // Account loading must not clear a route from another plugin when Gamerstay Companion has no focus.
        clearGuidance(taskDestination != null || activeFarmingDestination != null || activeWorldMapPoint != null);
        SwingUtilities.invokeLater(() ->
        {
            if (panel != null && generation == accountGeneration.get() && currentSnapshot == null) panel.clearAccount();
        });
    }

    // Account state can arrive a few ticks after LOGGED_IN. A failed first read
    // otherwise leaves every profile-bound tool (including Profit) offline.
    private void ensureAccountLoaded()
    {
        String profile = profileConfig.getRSProfileKey();
        String username = getCurrentUsername();
        if (profile == null || username == null || username.isBlank()) return;
        if (cacheUsername == null || !profile.equals(cacheProfileKey)
            || (currentSnapshot == null && !username.equalsIgnoreCase(cacheUsername)))
        {
            // Profile selection and the local player name can arrive on different ticks.
            // Restart the pending login rather than attaching its callbacks to a new name.
            onLoggedIn();
            return;
        }
        if (loadingPreferences || currentSnapshot != null) return;
        if (snapshotRetryTicks > 0 && --snapshotRetryTicks == 0) requestRefresh();
    }

    private void onLoggedIn()
    {
        String username = getCurrentUsername();
        String profileKey = profileConfig.getRSProfileKey();
        if (username == null || username.isBlank() || profileKey == null || (username.equalsIgnoreCase(cacheUsername)
            && java.util.Objects.equals(profileKey, cacheProfileKey)))
        {
            return;
        }

        resetAccountContext();
        final long generation = accountGeneration.get();
        loadingPreferences = true;
        cacheProfileKey = profileKey;
        cacheUsername = username;
        connectSessionTimer();
        farmingAccessProfile = captureFarmingAccessProfile();
        routineTimerService.load();
        updatePanelTimers();
        scheduleBirdhouseNotification(false);
        bankCache = null;
        groupStorageCache = null;
        activeTask = null;
        activeMethod = null;
        clearGuidanceInternal(false);
        questItemPlan = QuestItemPlan.empty("Press Refresh quest items to scan this account.");
        questNeededHighlightActive = false;
        questNeededHighlightIds = Collections.emptySet();
        questNeededHighlightNames = Collections.emptyList();
        bankJunkHighlightActive = false;
        bankJunkHighlightIds = Collections.emptySet();
        bankJunkHighlightNames = Collections.emptyList();
        updatePanelQuestItems();
        queueStorage("login/" + generation, () ->
        {
            ContainerSnapshot loadedBank = snapshotService.loadContainerCache(profileKey, BANK_CACHE_FILE);
            ContainerSnapshot loadedGroup = snapshotService.loadContainerCache(profileKey, GROUP_CACHE_FILE);
            Set<String> loadedDone = taskStateService.loadCompletedToday(profileKey);
            List<String> loadedTaskOrder = taskStateService.loadTaskOrder(profileKey);
            Set<String> loadedFarmingExclusions = farmingLocationPreferenceService.loadExcluded(profileKey);
            if (generation != accountGeneration.get() || !username.equalsIgnoreCase(cacheUsername) || !java.util.Objects.equals(profileKey, cacheProfileKey))
            {
                return;
            }

            clientThread.invokeLater(() ->
            {
                if (generation != accountGeneration.get() || !username.equalsIgnoreCase(cacheUsername) || !java.util.Objects.equals(profileKey, cacheProfileKey))
                {
                    return;
                }

                // A bank opened while disk reads were pending is newer than the saved scan.
                if (bankCache == null) bankCache = sanitizeLoginCache(loadedBank);
                if (groupStorageCache == null) groupStorageCache = sanitizeLoginCache(loadedGroup);
                completedDate = java.time.LocalDate.now();
                completedTaskIds = Collections.unmodifiableSet(new LinkedHashSet<>(loadedDone));
                taskDisplayOrder = Collections.unmodifiableList(new ArrayList<>(loadedTaskOrder));
                excludedFarmingPatchKeys = Collections.unmodifiableSet(new LinkedHashSet<>(loadedFarmingExclusions));
                loadingPreferences = false;
                if (currentSnapshot == null) requestRefresh();
                applyCacheToCurrentSnapshot();
                refreshActiveFarmingPlantingRecommendation();
                updatePanelFarming();
            });
        });
    }

    private ContainerSnapshot sanitizeLoginCache(ContainerSnapshot cached)
    {
        if (cached == null) return null;
        try { return snapshotService.sanitizePlaceholders(cached); }
        catch (RuntimeException ex)
        {
            // A missing item definition must not lock Plan and Profit out of this login.
            log.debug("Ignoring unavailable cached storage; reopen the bank to rescan", ex);
            return null;
        }
    }

    private void applyCacheToCurrentSnapshot()
    {
        AccountSnapshot snapshot = currentSnapshot;
        if (snapshot != null && snapshot.account != null && snapshot.account.username != null
            && snapshot.account.username.equalsIgnoreCase(cacheUsername))
        {
            snapshot.bank = bankCache;
            snapshot.groupStorage = groupStorageCache;
            taskPlanDirty = true;
        }
    }

    // Serialize file access without blocking the client. Bursts replace pending writes for the same file.
    private void queueStorage(String key, Runnable action)
    {
        synchronized (queuedStorage)
        {
            queuedStorage.put(key, action);
            if (storageBusy) return;
            storageBusy = true;
        }
        executor.execute(() ->
        {
            while (true)
            {
                Runnable pending;
                synchronized (queuedStorage)
                {
                    if (queuedStorage.isEmpty())
                    {
                        storageBusy = false;
                        return;
                    }
                    pending = queuedStorage.remove(queuedStorage.keySet().iterator().next());
                }
                try { pending.run(); }
                catch (RuntimeException ex) { log.debug("Gamerstay storage operation failed", ex); }
            }
        });
    }

    private void persistContainerQuietly(String profile, String filename, ContainerSnapshot snapshot)
    {
        try
        {
            snapshotService.saveContainerCache(profile, filename, snapshot);
        }
        catch (IOException ex)
        {
            log.debug("Unable to save {}", filename, ex);
        }
    }

    private String getCurrentUsername()
    {
        return client.getLocalPlayer() == null ? null : client.getLocalPlayer().getName();
    }

    private void showSnapshot(AccountSnapshot snapshot)
    {
        if (snapshot != currentSnapshot || getPlanningProfile() == null) return;
        recordProgress();
        taskPlanDirty = false;
        final long generation = accountGeneration.get();
        final long renderGeneration = taskRenderGeneration.incrementAndGet();
        List<TaskRecommendation> next = new ArrayList<>();
        TaskRecommendation currentSlayer = slayerTaskService.buildCurrentTask(snapshot);
        if (currentSlayer != null)
        {
            next.add(currentSlayer);
        }
        next.addAll(recommendationService.recommend(snapshot));
        recommendations = Collections.unmodifiableList(next);
        rebuildGearUpgradeHighlightsIfActive();
        SwingUtilities.invokeLater(() ->
        {
            if (panel != null && generation == accountGeneration.get() && snapshot == currentSnapshot
                && getPlanningProfile() != null && renderGeneration == taskRenderGeneration.get())
            {
                panel.setSnapshot(snapshot.account.username, snapshot.account.combatLevel, snapshot.account.totalLevel,
                    next, completedTaskIds, getActiveTaskId(), getActiveMethodId());
            }
        });
    }

    private void flushTaskRefresh()
    {
        if (!taskPlanDirty || client.getGameState() != GameState.LOGGED_IN) return;
        taskPlanDirty = false;
        AccountSnapshot snapshot = currentSnapshot;
        if (snapshot != null) showSnapshot(snapshot);
    }

    @Subscribe
    public void onVarbitChanged(VarbitChanged event)
    {
        // Many varbits arrive together. Background quest scans run at most once per 50 game ticks.
        if (cacheProfileKey != null) { questsDirty = true; roadmapDirty = true; }
    }

    @Subscribe
    public void onWidgetLoaded(WidgetLoaded event)
    {
        if (cacheProfileKey!=null && event.getGroupId()==InterfaceID.BANKMAIN && client.getLocalPlayer()!=null)
        {
            lastFarmBank=client.getTopLevelWorldView()!=null && !client.getTopLevelWorldView().isInstance()
                ? client.getLocalPlayer().getWorldLocation() : null;
            FarmingRunState run=activeFarmingRun;
            if (run!=null && run.isBanking()) SwingUtilities.invokeLater(() -> {
                if (activeFarmingRun!=run || activeFarmingDestination==null) return;
                activeFarmingDestination=null;
                clearGuidanceInternal(true);
            });
        }
        if (cacheProfileKey != null && event.getGroupId() == InterfaceID.QUESTSCROLL)
        {
            // As in RuneLite's Screenshot plugin, wait for the tick after the reward screen loads.
            questsDirty = true;
            questPollTicks = 0;
        }
    }

    private void refreshQuestProgress()
    {
        AccountSnapshot snapshot = currentSnapshot;
        if (snapshot == null) return;
        AccountSnapshot.QuestSnapshot quests = snapshotService.captureQuests();
        if (quests != null && (!quests.finished.equals(snapshot.quests.finished)
            || !quests.inProgress.equals(snapshot.quests.inProgress)
            || !quests.notStarted.equals(snapshot.quests.notStarted)))
        {
            snapshot.quests = quests;
            progressDirty = true;
            roadmapDirty = true;
            taskPlanDirty = true;
            refreshQuestItemsInternal(snapshot);
        }
    }

    private void flushProgressUpdates()
    {
        if (client.getGameState() != GameState.LOGGED_IN || getPlanningProfile() == null) return;
        if (questPollTicks > 0) questPollTicks--;
        if (questsDirty && questPollTicks == 0)
        {
            questsDirty = false;
            questPollTicks = 50;
            try { refreshQuestProgress(); }
            catch (RuntimeException ex) { log.debug("Could not refresh quest progress", ex); questsDirty = true; }
        }
        if (progressDirty) recordProgress();
        try { progressJournalService.tick(); }
        catch (RuntimeException ex) { log.debug("Could not save progress journal", ex); }
    }

    private void recordProgress()
    {
        if (client.getGameState() != GameState.LOGGED_IN || getPlanningProfile() == null) return;
        try
        {
            progressJournalService.observe(getPlanningProfile(), currentSnapshot);
            progressDirty = false;
        }
        catch (RuntimeException ex) { log.debug("Could not observe account progress", ex); }
    }

    private void closeProgressJournal()
    {
        // StatChanged may precede logout in the same tick. Capture that final in-memory change
        // without querying a client which may already be showing the login screen.
        try
        {
            if (progressDirty && getPlanningProfile() != null)
                progressJournalService.observe(getPlanningProfile(), currentSnapshot);
        }
        catch (RuntimeException ex) { log.debug("Could not capture final progress", ex); }
        finally
        {
            try { progressJournalService.disconnect(); }
            catch (RuntimeException ex) { log.debug("Could not close progress journal", ex); }
        }
    }

    ProgressJournal.View getProgressJournal()
    {
        return progressJournalService.view(getPlanningProfile());
    }

    void changeProgressCheckpoint(String expectedProfile, boolean undo)
    {
        requirePlanningProfile(expectedProfile);
        long generation = accountGeneration.get();
        clientThread.invokeLater(() ->
        {
            try
            {
                if (generation != accountGeneration.get()) return;
                requirePlanningProfile(expectedProfile);
                if (client.getGameState() != GameState.LOGGED_IN) throw new IllegalStateException("Log in before changing your checkpoint.");
                refreshQuestProgress();
                questPollTicks = 50;
                questsDirty = false;
                recordProgress();
                if (undo) progressJournalService.undoCheckpoint(expectedProfile);
                else progressJournalService.setCheckpoint(expectedProfile);
                ProgressJournal.View view = progressJournalService.view(expectedProfile);
                setPanelStatus(view.message.isEmpty() ? (undo ? "Previous progress checkpoint restored." : "Progress checkpoint saved.") : view.message);
                SwingUtilities.invokeLater(() -> { if (panel != null) panel.refreshProgressJournal(); });
            }
            catch (RuntimeException ex) { setPanelStatus(ex.getMessage()); }
        });
    }

    void selectSlayerTarget(String profile, TaskRecommendation task, String id)
    {
        requirePlanningProfile(profile);
        long generation = accountGeneration.get();
        clientThread.invokeLater(() ->
        {
            if (generation != accountGeneration.get()) return;
            try
            {
                requirePlanningProfile(profile);
                slayerTaskService.selectTarget(profile, task.getId(), task.getCombatTargetGroup(), id);
                taskPlanDirty = true;
                flushTaskRefresh();
            }
            catch (RuntimeException ex) { setPanelStatus(ex.getMessage()); }
        });
    }

    private void resetDiaries()
    {
        diaryGeneration.incrementAndGet(); diaryPending = 0; diaryPlan = new DiaryPlan();
    }

    DiaryPlan getDiaryPlan()
    {
        return java.util.Objects.equals(getPlanningProfile(), diaryPlan.profile) ? diaryPlan : new DiaryPlan();
    }

    synchronized void requestDiaries()
    {
        String profile = getPlanningProfile();
        if (profile == null || diaryPending != 0) return;
        long account = accountGeneration.get();
        long request = diaryGeneration.incrementAndGet(); diaryPending = request;
        clientThread.invokeLater(() ->
        {
            try
            {
                if (account != accountGeneration.get() || request != diaryGeneration.get()
                    || !profile.equals(getPlanningProfile()) || client.getGameState() != GameState.LOGGED_IN) return;
                DiaryPlan next;
                try { next = diaryReader.read(profile, currentSnapshot); }
                catch (RuntimeException ex)
                {
                    next = new DiaryPlan(); next.profile = profile; next.status = "Could not read diaries. Try Refresh diaries after logging in.";
                    log.debug("Could not read diary plan", ex);
                }
                if (account != accountGeneration.get() || request != diaryGeneration.get() || !profile.equals(getPlanningProfile())) return;
                if (!next.signature.equals(diaryPlan.signature) || !next.status.equals(diaryPlan.status)
                    || !java.util.Objects.equals(next.profile, diaryPlan.profile)) diaryPlan = next;
                SwingUtilities.invokeLater(() ->
                {
                    if (panel != null && account == accountGeneration.get() && profile.equals(getPlanningProfile())) panel.refreshDiaries();
                });
            }
            finally { if (diaryPending == request) diaryPending = 0; }
        });
    }

    void saveDiarySession(DiaryPlan expected, String id)
    {
        requirePlanningProfile(expected.profile);
        DiaryPlan.Row row = expected.find(id);
        if (expected != diaryPlan || row == null || Boolean.TRUE.equals(row.claimed))
            throw new IllegalStateException("Diary progress changed. Refresh diaries before saving.");
        sessionPlanService.saveRoadmap(expected.profile, "diary:" + id, row.tier.name,
            "Open Diaries to review current requirements, then check the remaining tasks in game.");
        publishSessionTimer();
        updatePanelTasks();
    }

    private void resetRoadmap()
    {
        roadmapGeneration.incrementAndGet();
        roadmapPending = 0;
        roadmapDirty = true;
        roadmap = new Roadmap.Plan();
    }

    boolean isRoadmapHideCompleted() { return config.roadmapHideCompleted(); }

    void setRoadmapHideCompleted(boolean hide)
    {
        profileConfig.setConfiguration("ironassistant", "roadmapHideCompleted", hide);
    }

    Roadmap.Plan getRoadmap()
    {
        return java.util.Objects.equals(getPlanningProfile(), roadmap.profile) ? roadmap : new Roadmap.Plan();
    }

    synchronized void requestRoadmap(boolean force)
    {
        String profile = getPlanningProfile();
        if (profile == null || roadmapPending != 0 || (!force && !roadmapDirty && profile.equals(roadmap.profile))) return;
        long generation = accountGeneration.get();
        long request = roadmapGeneration.incrementAndGet();
        roadmapPending = request;
        clientThread.invokeLater(() ->
        {
            try
            {
                if (generation != accountGeneration.get() || request != roadmapGeneration.get()
                    || !profile.equals(getPlanningProfile()) || client.getGameState() != GameState.LOGGED_IN) return;
                Roadmap.Plan next;
                try
                {
                    if (force) refreshQuestProgress();
                    List<String> targets = roadmapStore.load(profile);
                    next = roadmapReader.read(currentSnapshot, targets);
                    next.editable = true;
                }
                catch (RuntimeException ex)
                {
                    next = new Roadmap.Plan(); next.status = ex.getMessage() == null ? "Could not read roadmap data. Saved goals were kept." : ex.getMessage();
                }
                if (generation != accountGeneration.get() || request != roadmapGeneration.get()) return;
                next.profile = profile;
                roadmap = next;
                roadmapDirty = false;
                SwingUtilities.invokeLater(() -> { if (panel != null && generation == accountGeneration.get()) panel.refreshRoadmap(); });
            }
            finally { if (roadmapPending == request) roadmapPending = 0; }
        });
    }

    void changeRoadmapGoal(Roadmap.Plan expected, String id, boolean add)
    {
        requireRoadmap(expected);
        if (add && expected.choices.stream().noneMatch(choice -> choice.id.equals(id))) throw new IllegalArgumentException("Choose an available quest.");
        roadmapStore.change(expected.profile, expected.targets, id, add);
        roadmapGeneration.incrementAndGet();
        roadmapPending = 0;
        roadmapDirty = true;
        requestRoadmap(true);
    }

    private void requireRoadmap(Roadmap.Plan expected)
    {
        if (expected == null || expected != roadmap || !expected.editable) throw new IllegalStateException("Roadmap changed. Refresh before editing.");
        requirePlanningProfile(expected.profile);
    }

    void saveRoadmapStep(Roadmap.Plan expected, String id, boolean training)
    {
        requireRoadmap(expected);
        String key, title, note;
        if (training)
        {
            Roadmap.Training gap = expected.findTraining(id);
            if (gap == null) throw new IllegalArgumentException("This training goal changed. Refresh the roadmap.");
            key = "skill:" + gap.skill + ":" + gap.nextLevel;
            title = gap.title();
            note = "Next roadmap milestone. Needed by " + String.join(", ", gap.quests) + ". Recheck the roadmap before training.";
        }
        else
        {
            Roadmap.Step step = expected.findStep(id);
            if (step == null || !step.quest.known) throw new IllegalArgumentException("Quest data is not available. Refresh the roadmap.");
            key = "quest:" + step.quest.id;
            title = "Quest: " + step.quest.name;
            note = step.canWorkOn() ? "Checked quest/skill gates met. Review combat and item requirements in Quest Helper."
                : "Before starting: " + String.join("; ", step.blockers);
        }
        sessionPlanService.saveRoadmap(expected.profile, key, title, note);
        setPanelStatus("Roadmap step saved to Session. Set a time budget there when ready.");
        SwingUtilities.invokeLater(() -> { if (panel != null) panel.refreshSessionFromPlugin(); });
    }

    void saveProductionTask(String profile, String recipeId, int batches, boolean includeGroup, boolean respectBudgets)
    {
        requirePlanningProfile(profile);
        ProductionPlan plan = ProductionPlanner.calculate(getSupplySnapshot(), getSupplyPlan(), ProductionRecipe.find(recipeId),
            batches, includeGroup, respectBudgets);
        sessionPlanService.saveProduction(profile, plan);
        publishSessionTimer();
    }

    boolean isProductionHighlighted(String profile, String recipeId)
    {
        return profile != null && profile.equals(getPlanningProfile()) && profile.equals(productionHighlightProfile)
            && recipeId.equals(productionHighlightRecipe);
    }

    void toggleProductionHighlights(String profile, String recipeId)
    {
        requirePlanningProfile(profile);
        if (isProductionHighlighted(profile, recipeId))
        {
            productionHighlightNames = Collections.emptySet();
            productionHighlightProfile = null;
            productionHighlightRecipe = null;
            return;
        }
        ProductionRecipe recipe = ProductionRecipe.find(recipeId);
        Set<String> names = new LinkedHashSet<>();
        names.add(SupplyLedger.key(recipe.secondary));
        if (recipe.doses > 0)
        {
            names.add(SupplyLedger.key(recipe.herb));
            names.add(SupplyLedger.key(recipe.grimy));
            names.add(SupplyLedger.key(recipe.unfinished));
            names.add(SupplyLedger.key("Vial of water"));
        }
        if (recipe.tool != null) names.add(SupplyLedger.key(recipe.tool));
        productionHighlightRecipe = recipe.id;
        productionHighlightProfile = profile;
        productionHighlightNames = Collections.unmodifiableSet(names);
    }

    private void updatePanelTasks()
    {
        SwingUtilities.invokeLater(() ->
        {
            if (panel != null)
            {
                panel.setTasks(recommendations, completedTaskIds, getActiveTaskId(), getActiveMethodId());
            }
        });
    }

    List<FarmingTimerSummary> getFarmingSummaries()
    {
        farmingIntegrationService.refresh();
        return farmingIntegrationService.getSummaries();
    }

    boolean isTimeTrackingActive()
    {
        return farmingIntegrationService.isTimeTrackingActive();
    }

    String getPlanningProfile()
    {
        AccountSnapshot snapshot = currentSnapshot;
        String profile = cacheProfileKey;
        return snapshot != null && snapshot.account != null && cacheUsername != null && profile != null
            && profile.equals(profileConfig.getRSProfileKey()) && cacheUsername.equalsIgnoreCase(snapshot.account.username)
            ? profile : null;
    }

    void requirePlanningProfile(String expected)
    {
        if (expected == null || !expected.equals(getPlanningProfile()))
            throw new IllegalStateException("Account changed or is loading. Reopen your plan before editing.");
    }

    SessionPlan getSessionPlan() { return sessionPlanService.load(getPlanningProfile()); }
    List<TaskRecommendation> getSessionTasks()
    {
        return getPlanningProfile() == null ? Collections.emptyList() : recommendations;
    }

    void saveSessionTask(String profile, TaskRecommendation task, TaskMethod method)
    {
        saveSessionTask(profile, task, method, null);
    }

    void saveSessionTask(String profile, TaskRecommendation task, TaskMethod method, String loadoutId)
    {
        requirePlanningProfile(profile);
        if (!recommendations.contains(task)) throw new IllegalStateException("Task changed. Reopen its Details before saving.");
        sessionPlanService.add(profile, task, method, loadoutId);
        publishSessionTimer();
    }

    void addCustomSessionGoal(String profile, String title)
    {
        requirePlanningProfile(profile);
        sessionPlanService.addCustom(profile, title);
        publishSessionTimer();
    }

    void editSessionStep(String profile, String id, String note, int minutes)
    {
        requirePlanningProfile(profile);
        sessionPlanService.edit(profile, id, note, minutes);
        publishSessionTimer();
    }

    void moveSessionStep(String profile, String id, int direction)
    {
        requirePlanningProfile(profile);
        sessionPlanService.move(profile, id, direction);
        publishSessionTimer();
    }

    void finishSessionStep(String profile, String id)
    {
        requirePlanningProfile(profile);
        if (client.getGameState() != GameState.LOGGED_IN) throw new IllegalStateException("Wait until you are logged in to finish this step.");
        sessionPlanService.finish(profile, id);
        publishSessionTimer();
    }

    void undoSessionStep(String profile)
    {
        requirePlanningProfile(profile);
        sessionPlanService.undo(profile);
        publishSessionTimer();
    }

    public SessionTimerView getSessionTimerView()
    {
        SessionTimerView view = sessionTimerView;
        return view.profile != null && view.profile.equals(getPlanningProfile()) ? view : SessionTimerView.EMPTY;
    }

    public boolean shouldShowSessionTimerOverlay()
    {
        return config.showSessionTimerOverlay() && client.getGameState() == GameState.LOGGED_IN
            && getSessionTimerView().isStarted();
    }

    public void sessionTimerAction(SessionTimerView shown, SessionTimerView.Action action)
    {
        if (shown == null || !shown.hasTask()) return;
        long generation = accountGeneration.get();
        clientThread.invokeLater(() ->
        {
            if (generation != accountGeneration.get()) return;
            try
            {
                requirePlanningProfile(shown.profile);
                if (client.getGameState() != GameState.LOGGED_IN) throw new IllegalStateException("Wait until you are logged in to use session controls.");
                sessionPlanService.timerAction(shown.profile, shown.entryId, shown.runId, action);
                updateSessionTimer(true);
            }
            catch (RuntimeException ex) { setPanelStatus(ex.getMessage()); }
        });
    }

    private void connectSessionTimer()
    {
        if (cacheProfileKey == null) return;
        try { sessionPlanService.connect(cacheProfileKey); }
        catch (RuntimeException ex) { log.debug("Could not load saved session timer", ex); }
    }

    private void disconnectSessionTimer()
    {
        try { sessionPlanService.disconnect(); }
        catch (RuntimeException ex) { log.debug("Could not save paused session timer", ex); }
        sessionTimerView = SessionTimerView.EMPTY;
    }

    private void publishSessionTimer()
    {
        String profile = getPlanningProfile();
        sessionTimerView = profile == null ? SessionTimerView.EMPTY : sessionPlanService.timerView(profile);
    }

    private void updateSessionTimer(boolean refreshPanel)
    {
        String profile = getPlanningProfile();
        if (profile == null) { sessionTimerView = SessionTimerView.EMPTY; return; }
        try
        {
            String expiredTitle = sessionPlanService.tick(profile);
            publishSessionTimer();
            if (expiredTitle != null)
            {
                setPanelStatus("Session time reached: " + expiredTitle + ". Finish when ready or add 5 minutes.");
                if (config.sessionTimeAlert()) notifier.notify("Gamerstay Companion: time budget reached for " + expiredTitle + ".");
            }
            if (refreshPanel || expiredTitle != null)
            {
                long generation = accountGeneration.get();
                SwingUtilities.invokeLater(() ->
                {
                    if (panel != null && generation == accountGeneration.get()) panel.refreshSession();
                });
            }
        }
        catch (RuntimeException ex)
        {
            sessionTimerView = SessionTimerView.EMPTY;
            log.debug("Could not update session timer; saved data was kept", ex);
        }
    }

    public SlayerHunt.View getHunt()
    {
        SlayerHunt.View v = hunt == null ? null : hunt.view();
        return v != null && v.profile.equals(getPlanningProfile()) ? v : null;
    }

    // LootManager can associate a drop with a dying NPC even when there is no
    // in-game loot report. The hunt pairs the two sources before using this fallback.
    @Subscribe
    public void onNpcLootReceived(NpcLootReceived event)
    {
        if (hunt == null || client.getGameState() != GameState.LOGGED_IN) return;
        String profile = getPlanningProfile();
        if (profile != null) hunt.observeLoot(profile, event, profitPrices);
    }

    @Subscribe
    public void onServerNpcLoot(ServerNpcLoot event)
    {
        if (hunt == null || client.getGameState() != GameState.LOGGED_IN) return;
        String profile = getPlanningProfile();
        if (profile != null) hunt.observeLoot(profile, event, profitPrices);
    }

    void huntSettings(String profile, SlayerHunt.Focus focus, Boolean overlay, Boolean paused)
    {
        runProfileAction(profile, () -> hunt.settings(profile, focus, overlay, paused));
    }

    public ProfitView getProfitView()
    {
        if (profitService == null) return ProfitView.EMPTY;
        ProfitView view = profitService.view();
        return view.profile != null && view.profile.equals(getPlanningProfile()) ? view : ProfitView.EMPTY;
    }

    private void disconnectProfit()
    {
        if (hunt != null)
        {
            try { hunt.disconnect(); }
            catch (RuntimeException ex) { log.warn("Could not save Slayer history", ex); }
        }
        if (profitService != null) profitService.disconnect();
        if (profitCollector != null) profitCollector.reset();
        profitBoundProfile = null;
    }

    private void tickProfit()
    {
        if (profitService == null) return;
        String profile = getPlanningProfile();
        if (!java.util.Objects.equals(profile, profitBoundProfile))
        {
            profitService.connect(profile); profitCollector.reset(); profitBoundProfile = profile;
        }
        if (profile == null) { if (hunt != null) hunt.disconnect(); return; }
        Map<Integer, ProfitLedger.Holding> holdings = null;
        boolean transfer = false;
        try
        {
            transfer = profitCollector.transferring();
            holdings = profitCollector.capture();
            if (holdings == null) profitService.missingInventory();
            else profitService.tick(holdings, transfer, "Transfers ignored");
        }
        catch (RuntimeException ex)
        {
            profitService.missingInventory();
            log.debug("Profit observation skipped; retrying on next tick", ex);
        }

        // A missing inventory/equipment snapshot invalidates item deltas only.
        // Slayer progress and XP are independent of the price collector.
        if (hunt != null)
        {
            try
            {
                hunt.connect(profile);
                hunt.tick(client, slayerTaskService.readStatus(), holdings, transfer, profitService.view().basis);
            }
            catch (RuntimeException ex)
            {
                hunt.suspend();
                log.debug("Slayer observation paused", ex);
            }
        }
    }

    @Subscribe
    public void onMenuOptionClicked(MenuOptionClicked event)
    {
        if (profitCollector != null) profitCollector.menu(event.getMenuOption(), event.getMenuTarget(), event.getParam1());
    }

    void profitAction(String profile, String session, String action, String value)
    {
        runProfileAction(profile, () ->
        {
            if ("refreshPrices".equals(action))
            {
                if (!session.equals(profitService.view().sessionId)) throw new IllegalStateException("Profit session changed.");
                profitPrices.clear();
                Map<Integer,ProfitState.Quote> quotes = new HashMap<>();
                for (int id : profitService.itemIds())
                {
                    ProfitPrices.Resolved item = profitPrices.resolve(id);
                    if (item != null) quotes.put(id, item.quote);
                }
                profitService.refreshPrices(profile,session,quotes);
            }
            else profitService.action(profile,session,action,value);
        });
    }

    void profitPrice(String profile, String session, ProfitBasis basis, int item, String value)
    {
        runProfileAction(profile, () ->
        {
            if (profitService.view().basis != basis) throw new IllegalStateException("Pricing mode changed. Reopen the item's price editor.");
            profitService.price(profile,session,item,value);
        });
    }

    void profitAdjustment(String profile, String session, String note, String value)
    { runProfileAction(profile, () -> profitService.adjustment(profile,session,note,value)); }

    private void runProfileAction(String profile, Runnable action)
    {
        clientThread.invokeLater(() ->
        {
            try
            {
                requirePlanningProfile(profile);
                if (client.getGameState() != GameState.LOGGED_IN) throw new IllegalStateException("Log in before changing tracking settings.");
                action.run();
            }
            catch (RuntimeException ex) { setPanelStatus(ex.getMessage()); }
            SwingUtilities.invokeLater(() -> { if (panel != null) panel.refreshProfit(); });
        });
    }

    String getSupplyProfileId() { return getPlanningProfile(); }
    AccountSnapshot getSupplySnapshot() { return getPlanningProfile() == null ? null : currentSnapshot; }

    SupplyPlan getSupplyPlan()
    {
        return supplyPlanService.load(getPlanningProfile());
    }

    private boolean canEditSupplyPlan()
    {
        if (getPlanningProfile() != null) return true;
        setPanelStatus("Log in and refresh your account before editing supply plans.");
        return false;
    }

    void setSupplyBudget(String profile, String id, String title, String item, long quantity)
    {
        requirePlanningProfile(profile);
        supplyPlanService.put(profile, id, title, item, quantity);
    }

    void removeSupplyBudget(String profile, String id, String item)
    {
        requirePlanningProfile(profile);
        supplyPlanService.remove(profile, id, item);
    }

    void includeGroupSupplies(String profile, boolean include)
    {
        requirePlanningProfile(profile);
        supplyPlanService.includeGroup(profile, include);
    }

    boolean savePlantingBudget(FarmingRunPreset preset, boolean includeEmpty)
    {
        if (!canEditSupplyPlan() || preset == null) return false;
        String profile = getPlanningProfile();
        List<FarmingPatchSnapshot> route = farmingIntegrationService.buildOptimizedRoute(
            preset.getTabs(), includeEmpty, lastPlayerWorldPoint, farmingAccessProfile, excludedFarmingPatchKeys);
        Map<String, Long> items = FarmingPlantingBudget.quantities(route, buildFarmingPlantingAssignments(preset, route));
        if (items.isEmpty())
        {
            setPanelStatus("No planting quantities available. Refresh the run first.");
            return false;
        }
        requirePlanningProfile(profile);
        supplyPlanService.replaceGoal(profile, "farming:" + preset.getId(), preset.getLabel() + " planting", items);
        setPanelStatus("Saved this run's planting budget. Remove it from Supplies after the run.");
        return true;
    }

    String getFarmingContractSummary()
    {
        return farmingIntegrationService.getContractSummary();
    }

    boolean isFarmingContractKnown() { return farmingIntegrationService.isContractKnown(); }

    String getFarmingContractActionLabel()
    {
        if (!farmingIntegrationService.isContractKnown()) return "Checking...";
        // Check completion first because current RuneLite may clear the manager's
        // active contract object as soon as the completion varbit flips.
        if (farmingIntegrationService.isContractComplete())
        {
            return "Return to Jane";
        }
        if (!farmingIntegrationService.hasContract())
        {
            return "Get contract";
        }
        return "Guide contract";
    }

    String getFarmingContractDetail()
    {
        if (!farmingIntegrationService.isContractKnown()) return "Contract status refreshes on the next game tick.";
        if (farmingIntegrationService.isContractComplete())
        {
            String crop = farmingIntegrationService.getContractName();
            return "Next: Return to Guildmaster Jane and claim the seed pack"
                + (crop == null || crop.isEmpty() ? "." : " for " + crop + ".");
        }
        if (!farmingIntegrationService.hasContract())
        {
            return "Next: Talk to Guildmaster Jane in the Farming Guild to get a contract.";
        }

        String contractName = farmingIntegrationService.getContractName();
        Tab contractTab = farmingIntegrationService.getContractTab();
        FarmingContractReservation reservation = findFarmingContractReservation(getAllFarmingPatchSnapshots());
        String type = contractTab == null ? "contract patch" : getFarmingTabLabel(contractTab);
        if (reservation == null || reservation.patch == null || reservation.recommendation == null)
        {
            return "Crop: " + contractName + " • Target: Farming Guild " + type
                + "\nNext: Visit the Farming Guild so RuneLite can refresh the contract patch. Gamerstay Companion will not guess an unverified exact tile.";
        }

        FarmingPatchSnapshot patch = reservation.patch;
        PlantingRecommendation rec = reservation.recommendation;
        String item = plantingItemFor(patch.getTab(), rec.getPreferredSeedName());
        int needed = plantingQuantityFor(patch.getTab(), rec);
        int owned = countOwnedExact(item);
        String route = farmingIntegrationService.isExactPatchTarget(patch) ? "exact patch route" : "Guild-area route";
        String next;
        switch (patch.getState())
        {
            case EMPTY:
                next = owned >= needed
                    ? "Plant " + contractName + " here."
                    : "Get " + Math.max(1, needed - owned) + " more " + item + " before planting.";
                break;
            case DEAD:
                next = owned >= needed
                    ? "Clear the dead crop, then plant " + contractName + "."
                    : "Clear the dead crop and get the missing " + item + ".";
                break;
            case DISEASED:
                next = "Cure the crop, then let the contract crop finish growing.";
                break;
            case READY:
                next = "Finish/check the contract crop. When RuneLite marks the contract complete, return to Jane.";
                break;
            case GROWING:
                next = "Wait for " + contractName + " to finish growing.";
                break;
            case UNKNOWN:
                next = "Visit this Farming Guild patch so RuneLite can refresh its state.";
                break;
            default:
                next = "Check the contract patch and follow RuneLite's current patch state.";
                break;
        }
        return "Crop: " + contractName + " • Target: " + patch.getTitle() + " (" + type + ")"
            + "\nItem: " + item + " " + owned + "/" + needed + " • State: " + patch.getStateLabel() + " • " + route
            + "\nNext: " + next;
    }

    void guideFarmingContract()
    {
        if (!farmingIntegrationService.isContractKnown())
        {
            setPanelStatus("Log in to check your current contract.");
            return;
        }
        farmingIntegrationService.refresh();
        String contractName = farmingIntegrationService.getContractName();
        if (!farmingIntegrationService.hasContract())
        {
            guideToFarmingContractArea("No active Farming Contract. Routing to the Farming Guild contract area so you can ask Guildmaster Jane for one.");
            return;
        }
        if (farmingIntegrationService.isContractComplete())
        {
            guideToFarmingContractArea("Farming Contract complete: " + contractName + ". Return to Guildmaster Jane for the seed pack and your next contract.");
            return;
        }

        FarmingContractReservation reservation = findFarmingContractReservation(getAllFarmingPatchSnapshots());
        if (reservation != null && reservation.patch != null && reservation.patch.getDestination() != null
            && farmingIntegrationService.isExactPatchTarget(reservation.patch))
        {
            guideToFarmingPatch(reservation.patch);
            return;
        }

        guideToFarmingContractArea("Active Farming Contract: " + contractName
            + ". Gamerstay Companion could not safely identify an exact contract-patch route, so it is routing to the Farming Guild contract area instead of guessing.");
    }

    private List<FarmingPatchSnapshot> getAllFarmingPatchSnapshots()
    {
        List<FarmingPatchSnapshot> all = new ArrayList<>();
        for (Tab tab : farmingIntegrationService.getDisplayTabs())
        {
            all.addAll(farmingIntegrationService.getPatchSnapshots(tab));
        }
        return all;
    }

    Tab[] getFarmingTabs()
    {
        return farmingIntegrationService.getDisplayTabs();
    }


    LazyFarming.Focus farmFocus()
    {
        String profile=getPlanningProfile();
        if (profile!=null)
        {
            String saved=profileConfig.getConfiguration("ironassistant",profile,"farmFocus");
            for (LazyFarming.Focus f:LazyFarming.Focus.values()) if (f.name().equals(saved)) return f;
        }
        return LazyFarming.Focus.EFFORT;
    }

    void saveFarmFocus(String profile, LazyFarming.Focus focus)
    {
        requirePlanningProfile(profile);
        profileConfig.setConfiguration("ironassistant",profile,"farmFocus",focus.name());
    }

    LazyFarming.Plan lazyPlan(FarmingRunPreset preset, List<FarmingPatchSnapshot> patches, boolean empty)
    {
        String profile=getPlanningProfile();
        if (profile==null || farmingAccessProfile==null) return null;
        LazyFarming.Focus focus=farmFocus();
        FarmingContractReservation contract=findFarmingContractReservation(patches);
        FarmingPatchSnapshot guild=contract==null ? null : contract.patch;
        FarmingRunState active=activeFarmingRun;
        List<FarmingPatchSnapshot> stops;
        List<FarmingPlantingAssignment> assignments;
        if (active!=null && active.matchesPreset(preset))
        {
            int index=active.getCurrentIndex();
            List<FarmingPlantingAssignment> saved=activeFarmingPlantingAssignments;
            if (saved.size()!=active.getStops().size()) return null;
            stops=active.getStops().subList(index,active.getStops().size());
            assignments=saved.subList(index,saved.size());
        }
        else
        {
            Map<String,Integer> stock=farmStock();
            stops=preset.isTreesAndHerbs()
                ? LazyFarming.treesAndHerbs(preset,patches,guild,empty,lastPlayerWorldPoint,
                    p->isFarmingPatchIncluded(p) && getFarmingAccessBlockReason(p)==null)
                : LazyFarming.select(patches,focus,guild,empty,lastPlayerWorldPoint,
                p->isFarmingPatchIncluded(p) && getFarmingAccessBlockReason(p)==null, p->hasPlantingStock(p,stock));
            assignments=buildFarmingPlantingAssignments(stops,false,contract,stock);
        }
        return new LazyFarming.Plan(profile,focus,getFarmingContractSummary(),empty,stops,assignments,containsPatch(stops,guild));
    }

    private Map<String,Integer> farmStock()
    {
        Map<String,Integer> items=new HashMap<>();
        AccountSnapshot snapshot=currentSnapshot;
        ContainerSnapshot bank=bankCache, group=groupStorageCache;
        if (snapshot!=null) collectFarmStock(items,snapshot.inventory);
        if (bank!=null) collectFarmStock(items,bank.items);
        if (group!=null) collectFarmStock(items,group.items);
        return items;
    }

    private static void collectFarmStock(Map<String,Integer> totals, List<com.ironassistant.model.ItemStackSnapshot> items)
    {
        if (items==null) return;
        for (com.ironassistant.model.ItemStackSnapshot i:items)
            if (i!=null && i.quantity>0 && !i.noted)
                totals.merge(FarmPacking.normalize(i.name),i.quantity,(a,b)->(int)Math.min(Integer.MAX_VALUE,(long)a+b));
    }

    private boolean hasPlantingStock(FarmingPatchSnapshot patch,Map<String,Integer> stock)
    {
        for (FarmingPlantingOption option:farmingPlantingRecommendationService.getUnlockedOptions(
            patch.getTab(),patch,farmingAccessProfile.getFarmingLevel(),null,null,Collections.emptyList()))
        {
            String item=plantingItemFor(patch.getTab(),option.getSeedName());
            if (stock.getOrDefault(FarmPacking.normalize(item),0)>=option.getSeedsPerPatch()) return true;
        }
        return false;
    }

    FarmingRunPrep lazyPrep(LazyFarming.Plan plan)
    {
        AccountSnapshot snapshot=currentSnapshot;
        if (snapshot==null)
        {
            snapshot=new AccountSnapshot();
            snapshot.bank=bankCache;
            snapshot.groupStorage=groupStorageCache;
        }
        return reviewedPrep(plan,new FarmPacking.Stock(snapshot));
    }

    private FarmingRunPrep reviewedPrep(LazyFarming.Plan plan,FarmPacking.Stock stock)
    {
        List<FarmingRunPrepItem> items=new ArrayList<>();
        boolean dig=false, dibber=false, herbs=false, special=false, rake=false, prune=false;
        int compost=0, cures=0, unknown=0;
        for (int i=0;i<plan.stops.size();i++)
        {
            FarmingPatchSnapshot patch=plan.stops.get(i);
            FarmingPlantingAssignment assigned=plan.assignments.get(i);
            if (patch.getState()==FarmingPatchSnapshot.State.DISEASED)
            {
                if (patch.getTab()==Tab.TREE || patch.getTab()==Tab.FRUIT_TREE) prune=true;
                else cures++;
                continue;
            }
            rake|=patch.needsRake();
            if (!FarmingPlantingBudget.needsPlanting(patch)) continue;
            dig=true;
            dibber|=patch.getTab()!=Tab.TREE && patch.getTab()!=Tab.FRUIT_TREE && !assigned.getPlantingItem().endsWith("sapling");
            herbs|=patch.getTab()==Tab.HERB;
            special|=patch.getTab()==Tab.SPECIAL || patch.getTab()==Tab.GRAPE;
            if (patch.getTab()!=Tab.TREE && patch.getTab()!=Tab.FRUIT_TREE && patch.getTab()!=Tab.SPECIAL) compost++;
            if (assigned.getPlantingItem().isEmpty() || assigned.getQuantity()==0) unknown++;
        }
        if (dig) items.add(stock.item("Spade","spade",1,true,"Clear or replant"));
        if (dibber) items.add(stock.item("Seed dibber","seed dibber",1,true,"Plant seeds"));
        if (rake) items.add(stock.item("Rake","rake",1,true,"Remove weeds"));
        if (prune) items.add(stock.item("Secateurs","secateurs",1,true,"Regular or magic secateurs"));
        else if (herbs) items.add(stock.item("Magic secateurs","magic secateurs",1,false,"Optional yield boost"));
        if (cures>0) items.add(stock.item("Plant cure","plant cure",cures,true,"Or use an alternative cure"));
        if (compost>0) items.add(new FarmingRunPrepItem("Compost","compost",compost,
            stock.owned("compost")+stock.owned("supercompost")+stock.owned("ultracompost"),true,
            "One treatment per patch or a charged bottomless bucket"));
        if (special || unknown>0)
            items.add(new FarmingRunPrepItem("More planting supplies","",Math.max(1,unknown),0,true,"Check specialty tools"));
        FarmingPlantingBudget.quantities(plan.stops,plan.assignments).forEach((name,n)->
            items.add(new FarmingRunPrepItem(name,name,n.intValue(),stock.owned(name),true,"Covers selected planting stops")));
        addTravelPrepItems(items,plan.stops,stock);
        FarmingProtectionPlan protection=FarmingProtectionPlan.build(plan.stops,plan.assignments,false,
            activeFarmingRun!=null && (LazyFarming.ID.equals(activeFarmingRun.getRunId()) || activeFarmingRun.isMixed()),
            stock::payment);
        for (FarmingProtectionPlan.Total t:protection.totals)
            items.add(new FarmingRunPrepItem(t.ingredient.label,t.ingredient.itemName,t.needed,t.owned,false,"Optional protection payment"));
        int n=plan.stops.size();
        return new FarmingRunPrep(null,n,n,n,items,plan.contract,protection);
    }

    void beginLazyRun(FarmingRunPreset preset, LazyFarming.Plan plan)
    {
        beginReviewedRun(preset,plan,false);
    }

    void beginReviewedRun(FarmingRunPreset preset, LazyFarming.Plan plan, boolean payments)
    {
        if (plan==null || plan.stops.isEmpty() || preset==null ||
            !(LazyFarming.ID.equals(preset.getId()) || preset.isTreesAndHerbs())) return;
        if (!plan.profile.equals(getPlanningProfile()) || farmingAccessProfile==null ||
            plan.focus!=farmFocus() || !plan.contract.equals(getFarmingContractSummary()))
        {
            setPanelStatus("Account or contract changed. Check the new run.");
            updatePanelFarming();
            return;
        }
        List<FarmingPatchSnapshot> latest=getFarmingPatchSnapshots(preset);
        for (FarmingPatchSnapshot stop:plan.stops)
        {
            if (!isFarmingPatchIncluded(stop) || getFarmingAccessBlockReason(stop)!=null ||
                latest.stream().noneMatch(p->p.getTab()==stop.getTab() && p.getTitle().equals(stop.getTitle())
                    && p.getState()==stop.getState() && p.isHealthChecked()==stop.isHealthChecked()
                    && java.util.Objects.equals(p.getCrop(),stop.getCrop())))
            {
                setPanelStatus("Patch changed. Review the refreshed run.");
                updatePanelFarming();
                return;
            }
        }
        FarmTrip trip=preset.isTreesAndHerbs() ? farmTrip(plan,payments) : null;
        if (preset.isTreesAndHerbs() && !canDepart(trip)) return;
        launchFarm(preset,plan.includeEmpty,plan.stops,plan.assignments,trip==null ? plan.stops.size() : trip.count,payments);
    }

    boolean saveLazyBudget(LazyFarming.Plan plan)
    {
        return saveReviewedBudget(plan,"farming:lazy","Lazy Farming planting");
    }

    boolean saveReviewedBudget(LazyFarming.Plan plan,String id,String label)
    {
        if (plan==null || !canEditSupplyPlan()) return false;
        requirePlanningProfile(plan.profile);
        Map<String,Long> quantities=FarmingPlantingBudget.quantities(plan.stops,plan.assignments);
        if (quantities.isEmpty()) { setPanelStatus("No planting items for these stops."); return false; }
        supplyPlanService.replaceGoal(plan.profile,id,label,quantities);
        return true;
    }

    FarmingRunPreset[] getFarmingRunPresets()
    {
        List<FarmingRunPreset> presets = new ArrayList<>();
        presets.add(FarmingRunPreset.of(LazyFarming.ID, "Lazy Farming", farmingIntegrationService.getDisplayTabs()));
        presets.add(FarmingRunPreset.treesAndHerbs(false));
        presets.add(FarmingRunPreset.of("combined:all-ready", "Everything ready",
            Tab.HERB, Tab.ALLOTMENT, Tab.FLOWER, Tab.HOPS, Tab.BUSH, Tab.TREE, Tab.FRUIT_TREE, Tab.SPECIAL, Tab.GRAPE));
        presets.add(FarmingRunPreset.of("combined:afh", "Herbs + allotments + flowers", Tab.ALLOTMENT, Tab.FLOWER, Tab.HERB));
        presets.add(FarmingRunPreset.of("combined:trees", "Trees + fruit trees", Tab.TREE, Tab.FRUIT_TREE));
        presets.add(FarmingRunPreset.of("combined:hops-bush", "Hops + bushes", Tab.HOPS, Tab.BUSH));
        for (Tab tab : farmingIntegrationService.getDisplayTabs())
        {
            presets.add(FarmingRunPreset.single(tab, FarmingIntegrationService.label(tab)));
        }
        return presets.toArray(new FarmingRunPreset[0]);
    }

    List<FarmingPatchSnapshot> getFarmingPatchSnapshots(FarmingRunPreset preset)
    {
        if (preset == null) return Collections.emptyList();
        List<FarmingPatchSnapshot> out = new ArrayList<>();
        for (Tab tab : preset.getTabs())
        {
            out.addAll(farmingIntegrationService.getPatchSnapshots(tab));
        }
        return Collections.unmodifiableList(out);
    }

    String getFarmingTabLabel(Tab tab)
    {
        return FarmingIntegrationService.label(tab);
    }

    StoredFarmingPanel createFarmingDetailPanel(Tab tab)
    {
        return farmingIntegrationService.createDetailPanel(tab);
    }

    void updateFarmingDetailPanel(StoredFarmingPanel farmingPanel)
    {
        farmingIntegrationService.updateDetailPanel(farmingPanel);
    }

    void refreshFarmingHub()
    {
        farmingIntegrationService.refresh();
        SwingUtilities.invokeLater(this::checkActiveFarmingRoute);
        updatePanelFarming();
        setPanelStatus(farmingIntegrationService.isTimeTrackingActive()
            ? "Farming patches updated from RuneLite Time Tracking."
            : "Showing the last Farming data Gamerstay Companion saved. Enable RuneLite Time Tracking for live updates.");
    }

    private void updatePanelFarming()
    {
        // Inventory + bank + multiple tracking keys can all change in the same tick.
        if (!farmRefreshPending.compareAndSet(false,true)) return;
        SwingUtilities.invokeLater(() ->
        {
            farmRefreshPending.set(false);
            FarmingRunState active=activeFarmingRun;
            if (active!=null && active.isBanking()) bankTrip=remainingTrip(active);
            if (panel != null)
            {
                panel.farmingChanged();
            }
        });
    }

    List<FarmingPatchSnapshot> getFarmingPatchSnapshots(Tab tab)
    {
        return farmingIntegrationService.getPatchSnapshots(tab);
    }

    PlantingRecommendation getPlantingRecommendation(Tab tab)
    {
        return getPlantingRecommendation(tab, null);
    }

    public PlantingRecommendation getPlantingRecommendation(FarmingPatchSnapshot patch)
    {
        return getPlantingRecommendation(patch == null ? null : patch.getTab(), patch);
    }

    public PlantingRecommendation getActiveFarmingPlantingRecommendation()
    {
        return activeFarmingPlantingRecommendation;
    }

    private void refreshActiveFarmingPlantingRecommendation()
    {
        FarmingRunState run = activeFarmingRun;
        activeFarmingPlantingRecommendation = run == null || run.getCurrentStop() == null
            ? null : getPlantingRecommendation(run.getCurrentStop());
    }

    public String getFarmingProtectionPayment(String cropName)
    {
        return FarmingProtectionPayment.forCrop(cropName);
    }

    public String getActiveFarmingProtectionPayment()
    {
        FarmingRunState run = activeFarmingRun;
        if (run == null || run.getCurrentStop() == null || !FarmingPlantingBudget.needsPlanting(run.getCurrentStop())) return "";
        FarmingPlantingAssignment assignment = getActiveFarmingPlantingAssignment();
        if (assignment != null && assignment.getCropName() != null && !assignment.getCropName().isEmpty())
        {
            String payment = getFarmingProtectionPayment(assignment.getCropName());
            if (!payment.isEmpty()) return payment;
        }
        PlantingRecommendation recommendation = activeFarmingPlantingRecommendation;
        if (recommendation != null)
        {
            String crop = recommendation.hasOwnedChoiceAvailable()
                ? recommendation.getCropName() : recommendation.getPreferredCropName();
            return getFarmingProtectionPayment(crop);
        }
        return "";
    }

    public FarmingPlantingAssignment getActiveFarmingPlantingAssignment()
    {
        FarmingRunState run = activeFarmingRun;
        List<FarmingPlantingAssignment> assignments = activeFarmingPlantingAssignments;
        if (run == null || assignments == null || run.getCurrentIndex() < 0
            || run.getCurrentIndex() >= assignments.size())
        {
            return null;
        }
        return assignments.get(run.getCurrentIndex());
    }

    private List<FarmingPlantingAssignment> buildFarmingPlantingAssignments(FarmingRunPreset preset,
                                                                              List<FarmingPatchSnapshot> route)
    {
        return buildFarmingPlantingAssignments(preset, route, false);
    }

    private List<FarmingPlantingAssignment> buildFarmingPlantingAssignments(FarmingRunPreset preset,
        List<FarmingPatchSnapshot> route, boolean planningAhead)
    {
        return buildFarmingPlantingAssignments(route,planningAhead,
            findFarmingContractReservation(getFarmingPatchSnapshots(preset)),farmStock());
    }

    private List<FarmingPlantingAssignment> buildFarmingPlantingAssignments(List<FarmingPatchSnapshot> route,
        boolean planningAhead, FarmingContractReservation contract, Map<String,Integer> stock)
    {
        if (route == null || route.isEmpty()) return Collections.emptyList();
        int farmingLevel = farmingAccessProfile == null
            ? snapshotSkillLevel(currentSnapshot, "farming") : farmingAccessProfile.getFarmingLevel();
        String reservedItem = "";
        int reservedQuantity = 0;
        if (contract != null)
        {
            reservedItem = plantingItemFor(contract.patch.getTab(), contract.recommendation.getPreferredSeedName());
            reservedQuantity = plantingQuantityFor(contract.patch.getTab(), contract.recommendation);
        }

        Map<String, Integer> remaining = new HashMap<>();
        List<FarmingPlantingAssignment> out = new ArrayList<>();
        for (FarmingPatchSnapshot patch : route)
        {
            if (patch == null)
            {
                out.add(new FarmingPlantingAssignment(null, "", "", "", 0, false, false));
                continue;
            }

            if (!FarmingPlantingBudget.plansPlanting(patch, planningAhead))
            {
                out.add(new FarmingPlantingAssignment(patch.getTab(), patch.getTitle(), "", "", 0, false, false));
                continue;
            }
            if (contract != null && containsPatch(Collections.singletonList(patch), contract.patch))
            {
                int owned = stock.getOrDefault(FarmPacking.normalize(reservedItem),0);
                out.add(new FarmingPlantingAssignment(patch.getTab(), patch.getTitle(), reservedItem,
                    contract.recommendation.getPreferredCropName(), reservedQuantity,
                    owned >= reservedQuantity, true));
                continue;
            }

            List<FarmingPlantingOption> options = farmingPlantingRecommendationService.getUnlockedOptions(
                patch.getTab(), patch, farmingLevel, null, null, Collections.emptyList());
            FarmingPlantingAssignment chosen = null;
            for (FarmingPlantingOption option : options)
            {
                String item = plantingItemFor(patch.getTab(), option.getSeedName());
                int quantity = patch.getTab() == Tab.TREE || patch.getTab() == Tab.FRUIT_TREE
                    ? 1 : option.getSeedsPerPatch();
                int available = plantingStockRemaining(remaining, item, reservedItem, reservedQuantity,stock);
                if (available < quantity)
                {
                    continue;
                }
                remaining.put(normalizeItemName(item), available - quantity);
                chosen = new FarmingPlantingAssignment(patch.getTab(), patch.getTitle(), item,
                    option.getCropName(), quantity, true, false);
                break;
            }

            if (chosen == null)
            {
                PlantingRecommendation preferred = getPlantingRecommendation(patch);
                String preferredSeed = preferred == null ? "" : preferred.getPreferredSeedName();
                String item = plantingItemFor(patch.getTab(), preferredSeed);
                int quantity = preferred == null ? 1 : plantingQuantityFor(patch.getTab(), preferred);
                chosen = new FarmingPlantingAssignment(patch.getTab(), patch.getTitle(), item,
                    preferred == null ? "" : preferred.getPreferredCropName(), quantity, false, false);
            }
            out.add(chosen);
        }
        return Collections.unmodifiableList(out);
    }

    private int plantingStockRemaining(Map<String, Integer> remaining, String item,
                                       String reservedItem, int reservedQuantity, Map<String,Integer> stock)
    {
        String key = normalizeItemName(item);
        Integer cached = remaining.get(key);
        if (cached != null)
        {
            return cached;
        }
        int available = stock.getOrDefault(key,0);
        if (!key.isEmpty() && key.equals(normalizeItemName(reservedItem)))
        {
            available = Math.max(0, available - reservedQuantity);
        }
        remaining.put(key, available);
        return available;
    }

    private static String plantingItemFor(Tab tab, String seedName)
    {
        if (tab == Tab.TREE || tab == Tab.FRUIT_TREE || tab == Tab.SPECIAL && FarmingProtectionPayment.lookup(seedName) != null)
        {
            return "Crystal acorn".equalsIgnoreCase(seedName) ? "Crystal sapling" : saplingNameForSeed(seedName);
        }
        return seedName == null ? "" : seedName;
    }

    private static int plantingQuantityFor(Tab tab, PlantingRecommendation recommendation)
    {
        if (recommendation == null) return 1;
        if (tab == Tab.TREE || tab == Tab.FRUIT_TREE) return 1;
        return Math.max(1, recommendation.getSeedsPerPatch());
    }

    private PlantingRecommendation getPlantingRecommendation(Tab tab, FarmingPatchSnapshot patch)
    {
        AccountSnapshot snapshot = currentSnapshot;
        FarmingAccessProfile access = farmingAccessProfile;
        int farmingLevel = access == null ? snapshotSkillLevel(snapshot, "farming") : access.getFarmingLevel();
        int herbloreLevel = snapshotSkillLevel(snapshot, "herblore");
        List<com.ironassistant.model.ItemStackSnapshot> inventory = snapshot == null || snapshot.inventory == null
            ? Collections.emptyList() : snapshot.inventory;
        return farmingPlantingRecommendationService.recommend(
            tab, patch, farmingLevel, herbloreLevel, bankCache, groupStorageCache, inventory,
            farmingIntegrationService.isContractComplete() ? "" : farmingIntegrationService.getContractName());
    }

    private static int snapshotSkillLevel(AccountSnapshot snapshot, String key)
    {
        if (snapshot == null || snapshot.skills == null || key == null)
        {
            return 1;
        }
        AccountSnapshot.SkillSnapshot skill = snapshot.skills.get(key);
        return skill == null ? 1 : Math.max(1, skill.level);
    }

    void openNerLookup(String itemName)
    {
        if (itemName == null || itemName.trim().isEmpty())
        {
            setPanelStatus("There is no suggested item to open in NER yet.");
            return;
        }

        if (!isPluginActiveByName("Not Enough Runes"))
        {
            setPanelStatus("Install and enable Not Enough Runes (NER) to view sources and recipes for " + itemName + ".");
            return;
        }

        clientThread.invokeLater(() ->
        {
            try
            {
                Map<String, Object> data = new HashMap<>();
                data.put("itemName", itemName);
                eventBus.post(new PluginMessage(NER_NAMESPACE, NER_SEARCH_ITEM, data));
                setPanelStatus("Opened " + itemName + " in NER.");
            }
            catch (RuntimeException ex)
            {
                log.debug("NER lookup hand-off failed", ex);
                setPanelStatus("NER is active, but Gamerstay Companion could not open " + itemName + ".");
            }
        });
    }

    void toggleFarmingRoute(Tab tab, boolean includeEmpty)
    {
        if (tab == null)
        {
            setPanelStatus("Choose a Farming run category first.");
            return;
        }
        toggleFarmingRoute(FarmingRunPreset.single(tab, FarmingIntegrationService.label(tab)), includeEmpty);
    }

    void toggleFarmingRoute(FarmingRunPreset preset, boolean includeEmpty)
    {
        if (preset == null || preset.getTabs().isEmpty())
        {
            setPanelStatus("Choose a Farming run first.");
            return;
        }

        FarmingRunState current = activeFarmingRun;
        if (current != null && current.matchesPreset(preset))
        {
            stopFarmingRoute("Smart Farming route stopped.");
            return;
        }

        if (LazyFarming.ID.equals(preset.getId())) return;
        long generation=accountGeneration.get();
        setPanelStatus("Building " + preset.getLabel() + " from your current location...");
        clientThread.invokeLater(() ->
        {
            if (generation!=accountGeneration.get()) return;
            WorldPoint player = client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldLocation();
            FarmingAccessProfile access = captureFarmingAccessProfile();
            farmingAccessProfile = access;
            SwingUtilities.invokeLater(() -> {
                if (generation==accountGeneration.get()) startFarmingRoute(preset, includeEmpty, player, access);
            });
        });
    }

    private void startFarmingRoute(FarmingRunPreset preset, boolean includeEmpty, WorldPoint player, FarmingAccessProfile access)
    {
        List<FarmingPatchSnapshot> route = farmingIntegrationService.buildOptimizedRoute(
            preset.getTabs(), includeEmpty, player, access, excludedFarmingPatchKeys);
        if (route.isEmpty())
        {
            List<FarmingPatchSnapshot> all = getFarmingPatchSnapshots(preset);
            int actionable = 0, unlockedActionable = 0, locked = 0, unmapped = 0, empty = 0, excluded = 0;
            for (FarmingPatchSnapshot patch : all)
            {
                if (patch.getState() == FarmingPatchSnapshot.State.EMPTY) empty++;
                if (!patch.isActionable(includeEmpty)) continue;
                actionable++;
                if (!isFarmingPatchIncluded(patch)) { excluded++; continue; }
                String blocked = farmingIntegrationService.getAccessBlockReason(patch, access);
                if (blocked != null) { locked++; continue; }
                unlockedActionable++;
                if (patch.getDestination() == null) unmapped++;
            }

            if (actionable > 0 && excluded == actionable)
                setPanelStatus("Every patch that needs attention in " + preset.getLabel() + " is excluded in Smart Run location settings.");
            else if (actionable == 0 && !includeEmpty && empty > 0)
                setPanelStatus("No patches need attention in " + preset.getLabel() + ". Turn on Include unplanted patches if you want to fill empty patches too.");
            else if (unlockedActionable == 0 && locked > 0)
                setPanelStatus("Every patch that needs attention in " + preset.getLabel() + " is currently locked for this account.");
            else if (unlockedActionable > 0 && unmapped == unlockedActionable)
                setPanelStatus(unlockedActionable + " patch" + (unlockedActionable == 1 ? " needs" : "es need") + " attention, but exact route points have not been added yet.");
            else
                setPanelStatus("No patches with verified routes currently need attention in " + preset.getLabel() + ".");
            updatePanelFarming();
            return;
        }

        launchFarm(preset,includeEmpty,route,buildFarmingPlantingAssignments(preset,route),route.size(),false);
    }

    private void launchFarm(FarmingRunPreset preset, boolean includeEmpty,
        List<FarmingPatchSnapshot> route, List<FarmingPlantingAssignment> assignments, int count, boolean payments)
    {
        bankTrip=null;
        farmStep=null;
        farmingPrepFocusActive=false;
        farmingPrepMatchers=Collections.emptyList();
        clearGuidanceInternal(true);
        activeTask = null;
        activeMethod = null;
        activeFarmingRun = new FarmingRunState(preset, includeEmpty, route, 0, System.currentTimeMillis()).depart(count,payments);
        farmingRouteCheckQueued = false;
        lastFarmingRoutePollAtMillis = 0L;
        lastFarmingTeleportRepathAtMillis = 0L;
        activeFarmingPlantingAssignments = assignments;
        activeFarmingPatchConfirmationStatus = farmingIntegrationService.isExactPatchTarget(route.get(0)) ? "Go to the patch" : "";
        activeFarmingCompostStatus = "";
        refreshActiveFarmingPlantingRecommendation();
        routeToActiveFarmingStop("Farming run started");
        checkActiveFarmingRoute();
        updatePanelFarming();
        updatePanelTasks();
    }

    private FarmingAccessProfile captureFarmingAccessProfile()
    {
        Set<String> finished = new LinkedHashSet<>();
        Set<String> started = new LinkedHashSet<>();
        for (Quest quest : Quest.values())
        {
            try
            {
                QuestState state = quest.getState(client);
                if (state == QuestState.FINISHED)
                {
                    finished.add(quest.getName());
                    started.add(quest.getName());
                }
                else if (state == QuestState.IN_PROGRESS)
                {
                    started.add(quest.getName());
                }
            }
            catch (RuntimeException ex)
            {
                log.debug("Unable to read quest state for Farming access: {}", quest.getName(), ex);
            }
        }

        boolean morytaniaElite = false;
        try
        {
            morytaniaElite = client.getVarbitValue(Varbits.DIARY_MORYTANIA_ELITE) > 0;
        }
        catch (RuntimeException ex)
        {
            log.debug("Unable to read Morytania Elite Diary state", ex);
        }

        return new FarmingAccessProfile(
            client.getRealSkillLevel(Skill.FARMING),
            skillLevelByName("Sailing"),
            client.getRealSkillLevel(Skill.CONSTRUCTION),
            morytaniaElite,
            finished,
            started);
    }

    private int skillLevelByName(String name)
    {
        if (name == null)
        {
            return 1;
        }
        for (Skill skill : Skill.values())
        {
            if (name.equalsIgnoreCase(skill.getName()))
            {
                return client.getRealSkillLevel(skill);
            }
        }
        return 1;
    }

    String getFarmingAccessBlockReason(FarmingPatchSnapshot patch)
    {
        FarmingAccessProfile access = farmingAccessProfile;
        return access == null ? null : farmingIntegrationService.getAccessBlockReason(patch, access);
    }

    void guideNextFarmingPatch(Tab tab, boolean includeEmpty)
    {
        // Kept as a compatibility alias for older panel builds. V0.6.2 keeps
        // Guide into a complete route rather than a single nearest stop.
        toggleFarmingRoute(tab, includeEmpty);
    }

    FarmTrip farmTrip(LazyFarming.Plan plan,boolean payments)
    {
        AccountSnapshot account=getSupplySnapshot();
        if (plan==null || account==null) return null;
        FarmPacking.Stock stock=new FarmPacking.Stock(account);
        return FarmTrip.plan(plan.stops,stock,payments,n->reviewedPrep(plan.first(n),stock));
    }

    private boolean canDepart(FarmTrip trip)
    {
        if (trip!=null && trip.freeUp==0) return true;
        setPanelStatus(trip==null ? "Refresh your account first." : trip.spaceHint());
        updatePanelFarming();
        return false;
    }

    private FarmTrip remainingTrip(FarmingRunState run)
    {
        List<FarmingPlantingAssignment> saved=activeFarmingPlantingAssignments;
        String profile=getPlanningProfile();
        if (profile==null || saved.size()!=run.getStops().size() || activeFarmingRun!=run) return null;
        int i=run.getCurrentIndex();
        LazyFarming.Plan remaining=new LazyFarming.Plan(profile,LazyFarming.Focus.BALANCED,
            getFarmingContractSummary(),run.isIncludeEmpty(),run.getStops().subList(i,run.getStops().size()),
            saved.subList(i,saved.size()),false);
        return farmTrip(remaining,run.reservesPayments());
    }

    public FarmTrip getFarmBankTrip()
    {
        FarmingRunState run=activeFarmingRun;
        return run!=null && run.isBanking() ? bankTrip : null;
    }

    void bankNow()
    {
        FarmingRunState run=activeFarmingRun;
        if (run!=null && run.isMixed() && !run.isBanking()) visitFarmBank(run.atBank());
    }

    private void visitFarmBank(FarmingRunState run)
    {
        activeFarmingRun=run;
        farmStep=null;
        activeFarmingPatchConfirmationStatus="";
        activeFarmingCompostStatus="";
        activeFarmingPlantingRecommendation=null;
        clearGuidanceInternal(true);
        bankTrip=remainingTrip(run);
        WorldPoint bank=lastFarmBank;
        activeFarmingDestination=bank;
        if (bank!=null) clientThread.invokeLater(() ->
        {
            if (activeFarmingRun!=run || activeFarmingDestination!=bank) return;
            updateWorldMapMarker(bank,"Last bank","Farm supplies");
            if (config.useShortestPath())
            {
                try
                {
                    Map<String,Object> data=new HashMap<>();
                    data.put("target",bank);
                    eventBus.post(new PluginMessage(SHORTEST_PATH_NAMESPACE,SHORTEST_PATH_PATH,data));
                }
                catch (RuntimeException ex) { log.debug("Farm bank route unavailable",ex); }
            }
        });
        setPanelStatus(bank==null ? "Use any bank, then resume your run." : "Last bank marked. Any bank works.");
        updatePanelFarming();
    }

    void resumeFarm(boolean leaveEarly)
    {
        FarmingRunState run=activeFarmingRun;
        if (run==null || !run.isBanking()) return;
        FarmTrip next=remainingTrip(run);
        if (!canDepart(next) || run!=activeFarmingRun) return;
        if (!leaveEarly && next.pack.required>next.pack.complete)
        {
            setPanelStatus("Pack the remaining essentials or choose Leave early.");
            updatePanelFarming();
            return;
        }
        activeFarmingRun=run.depart(next.count,run.reservesPayments());
        bankTrip=null;
        clearGuidanceInternal(true);
        refreshActiveFarmingPlantingRecommendation();
        routeToActiveFarmingStop("Restocked");
        checkActiveFarmingRoute();
        updatePanelFarming();
    }

    void skipFarmingRouteStop()
    {
        FarmingRunState run = activeFarmingRun;
        if (run == null)
        {
            setPanelStatus("No Farming route is active.");
            return;
        }

        FarmStep step=getActiveFarmStep();
        advanceFarm(run,step==null || !step.done);
    }

    public FarmStep getActiveFarmStep()
    {
        FarmingRunState run=activeFarmingRun;
        FarmStep step=farmStep;
        return step!=null && run!=null && step.stop==run.getCurrentStop() ? step : null;
    }

    String getFarmingStep()
    {
        FarmStep step=getActiveFarmStep();
        if (step==null) return "";
        FarmingPlantingAssignment assignment=getActiveFarmingPlantingAssignment();
        String item=assignment==null || assignment.getQuantity()==0 || step.planted || step.prompt.startsWith("Plant ")
            ? "" : "\n"+assignment.getQuantity()+" × "+assignment.getPlantingItem();
        return step.prompt+item;
    }

    void checkActiveFarmingRoute()
    {
        FarmingRunState run=activeFarmingRun;
        if (run==null || run.isBanking() || run.getCurrentStop()==null) return;
        FarmingPatchSnapshot planned=run.getCurrentStop();
        FarmingPatchSnapshot live=findLivePatch(planned.getTab(),planned.getTitle());
        boolean exact=farmingIntegrationService.isExactPatchTarget(planned);
        boolean near=isNearFarmingPatch(lastPlayerWorldPoint,planned.getDestination());
        AccountSnapshot a=currentSnapshot;
        boolean full=a!=null && a.inventory!=null && a.inventory.size()>=28;
        FarmStep step=FarmStep.observe(planned,live,getActiveFarmingPlantingAssignment(),exact,near,
            isConfirmedPlantedCrop(live),full);
        if (activeFarmingRun!=run) return;
        FarmStep before=farmStep;
        farmStep=step;
        activeFarmingPatchConfirmationStatus=step.prompt;
        activeFarmingCompostStatus=step.atPatch && live!=null && live.hasCompostDetected() &&
            (live.getState()==FarmingPatchSnapshot.State.EMPTY || step.planted) ? "✓ "+live.getCompostLabel() : "";
        if (step.done && config.autoAdvanceFarmingRoute()) advanceFarm(run,false);
        else if (before==null || before.stop!=planned || !before.prompt.equals(step.prompt)) updatePanelFarming();
    }

    private void advanceFarm(FarmingRunState run, boolean skip)
    {
        if (activeFarmingRun!=run || run.isBanking()) return;
        FarmingRunState next=skip ? run.skip() : run.withCurrentIndex(run.getCurrentIndex()+1);
        farmStep=null;
        if (next.getCurrentStop()==null)
        {
            finishFarmingRoute("Farm · "+next.getCompleted()+" done · "+next.getSkipped()+" skipped");
            return;
        }
        if (next.isBanking())
        {
            visitFarmBank(next);
            return;
        }
        activeFarmingRun=next;
        activeFarmingPatchConfirmationStatus="Go to the patch";
        activeFarmingCompostStatus="";
        refreshActiveFarmingPlantingRecommendation();
        routeToActiveFarmingStop(skip ? "Skipped previous stop" : "Stop confirmed");
        updatePanelFarming();
    }

    private static boolean isConfirmedPlantedCrop(FarmingPatchSnapshot patch)
    {
        if (patch == null)
        {
            return false;
        }

        // Never confirm a stop on arrival alone or from an unknown, empty or filling patch.
        FarmingPatchSnapshot.State state = patch.getState();
        if (state != FarmingPatchSnapshot.State.GROWING)
        {
            return false;
        }

        String crop = patch.getCrop() == null ? "" : patch.getCrop().trim().toLowerCase(java.util.Locale.ROOT);
        return !crop.isEmpty() && !crop.equals("weeds") && !crop.equals("weed")
            && !crop.equals("unknown crop") && !crop.startsWith("unknown");
    }

    private static boolean isNearFarmingPatch(WorldPoint player, WorldPoint patch)
    {
        if (player == null || patch == null || player.getPlane() != patch.getPlane())
        {
            return false;
        }
        return player.distanceTo2D(patch) <= FARMING_PATCH_CONFIRM_RADIUS;
    }

    public String getActiveFarmingPatchConfirmationStatus()
    {
        FarmingRunState run = activeFarmingRun;
        if (run == null || run.getCurrentStop() == null
            || !farmingIntegrationService.isExactPatchTarget(run.getCurrentStop()))
        {
            return "";
        }
        if (activeFarmingPatchConfirmationStatus == null || activeFarmingPatchConfirmationStatus.isEmpty())
        {
            return isNearFarmingPatch(lastPlayerWorldPoint, run.getCurrentStop().getDestination())
                ? "At patch — plant the patch" : "Go to the patch";
        }
        return activeFarmingPatchConfirmationStatus;
    }

    public String getActiveFarmingCompostStatus()
    {
        FarmingRunState run = activeFarmingRun;
        return run != null && run.getCurrentStop() != null
            && farmingIntegrationService.isExactPatchTarget(run.getCurrentStop())
            ? activeFarmingCompostStatus : "";
    }

    private FarmingPatchSnapshot findLivePatch(Tab tab, String title)
    {
        if (title == null)
        {
            return null;
        }
        for (FarmingPatchSnapshot patch : farmingIntegrationService.getPatchSnapshots(tab))
        {
            if (title.equalsIgnoreCase(patch.getTitle()))
            {
                return patch;
            }
        }
        return null;
    }

    private void routeToActiveFarmingStop(String reason)
    {
        FarmingRunState run = activeFarmingRun;
        FarmingPatchSnapshot patch = run == null ? null : run.getCurrentStop();
        if (patch == null || patch.getDestination() == null)
        {
            finishFarmingRoute("No more Farming stops with verified routes remain.");
            return;
        }

        if (run.isBanking()) return;
        activeFarmingDestination = patch.getDestination();
        final WorldPoint destination = patch.getDestination();
        final String label = patch.getTitle() + " farming patch";
        final int number = run.getCurrentIndex() + 1;
        final int total = run.getStops().size();

        clientThread.invokeLater(() ->
        {
            if (activeFarmingRun!=run) return;
            updateWorldMapMarker(destination, label, "Smart Farming");
            if (!config.useShortestPath())
            {
                setPanelStatus(reason + ": stop " + number + "/" + total + " is " + label + ". Shortest Path is turned off in Gamerstay Companion settings.");
                return;
            }

            boolean shortestPathActive = isShortestPathActive();
            try
            {
                Map<String, Object> data = new HashMap<>();
                data.put("target", destination);
                eventBus.post(new PluginMessage(SHORTEST_PATH_NAMESPACE, SHORTEST_PATH_PATH, data));
                setPanelStatus(shortestPathActive
                    ? "Stop " + number + "/" + total + ": routing to " + label + ". Gamerstay Companion waits until you handle this patch before moving on."
                    : "Patch marked on the map, but Shortest Path is not active.");
            }
            catch (RuntimeException ex)
            {
                log.debug("Smart Farming Shortest Path hand-off failed", ex);
                setPanelStatus("Patch marked on the map, but Gamerstay Companion could not send it to Shortest Path.");
            }
        });
    }

    private void guideToFarmingContractArea(String message)
    {
        clearGuidanceInternal(true);
        farmStep = null;
        activeFarmingRun = null;
        bankTrip=null;
        activeFarmingPlantingRecommendation = null;
        activeFarmingPlantingAssignments = Collections.emptyList();
        activeFarmingPatchConfirmationStatus = "";
        activeFarmingCompostStatus = "";
        activeTask = null;
        activeMethod = null;
        activeFarmingDestination = FARMING_GUILD_CONTRACT_AREA;
        final String label = "Farming Guild contract area";

        clientThread.invokeLater(() ->
        {
            updateWorldMapMarker(FARMING_GUILD_CONTRACT_AREA, label, "Farming Contract");
            if (!config.useShortestPath())
            {
                setPanelStatus(message + " The destination is marked on the map; Shortest Path is turned off in Gamerstay Companion settings.");
                return;
            }
            try
            {
                Map<String, Object> data = new HashMap<>();
                data.put("target", FARMING_GUILD_CONTRACT_AREA);
                eventBus.post(new PluginMessage(SHORTEST_PATH_NAMESPACE, SHORTEST_PATH_PATH, data));
                setPanelStatus(isShortestPathActive()
                    ? message
                    : message + " The destination is marked, but Shortest Path is not active.");
            }
            catch (RuntimeException ex)
            {
                log.debug("Farming Contract Shortest Path hand-off failed", ex);
                setPanelStatus(message + " The destination is marked, but Gamerstay Companion could not send it to Shortest Path.");
            }
        });
    }

    void guideToFarmingPatch(FarmingPatchSnapshot patch)
    {
        if (patch == null || patch.getDestination() == null)
        {
            setPanelStatus("This Farming patch does not have a verified route point yet.");
            return;
        }

        clearGuidanceInternal(true);
        farmStep = null;
        activeFarmingRun = null;
        bankTrip=null;
        activeFarmingPlantingRecommendation = null;
        activeFarmingPlantingAssignments = Collections.emptyList();
        activeFarmingPatchConfirmationStatus = "";
        activeFarmingCompostStatus = "";
        activeTask = null;
        activeMethod = null;
        activeFarmingDestination = patch.getDestination();
        final WorldPoint destination = patch.getDestination();
        final String label = patch.getTitle() + " farming patch";

        clientThread.invokeLater(() ->
        {
            if (activeFarmingRun!=null || !destination.equals(activeFarmingDestination)) return;
            updateWorldMapMarker(destination, label, "Smart Farming");
            if (!config.useShortestPath())
            {
                setPanelStatus("Patch marked on the map: " + label + ". Shortest Path is turned off in Gamerstay Companion settings.");
                return;
            }
            try
            {
                Map<String, Object> data = new HashMap<>();
                data.put("target", destination);
                eventBus.post(new PluginMessage(SHORTEST_PATH_NAMESPACE, SHORTEST_PATH_PATH, data));
                setPanelStatus(isShortestPathActive()
                    ? "Route sent to Shortest Path: " + label + "."
                    : "Patch marked on the map, but Shortest Path is not active.");
            }
            catch (RuntimeException ex)
            {
                log.debug("Smart Farming Shortest Path hand-off failed", ex);
                setPanelStatus("Patch marked on the map, but Gamerstay Companion could not send it to Shortest Path.");
            }
        });
    }

    private void stopFarmingRoute(String message)
    {
        farmStep = null;
        activeFarmingRun = null;
        bankTrip=null;
        activeFarmingPlantingRecommendation = null;
        activeFarmingPlantingAssignments = Collections.emptyList();
        activeFarmingPatchConfirmationStatus = "";
        activeFarmingCompostStatus = "";
        activeFarmingDestination = null;
        clearGuidanceInternal(true);
        updatePanelFarming();
        setPanelStatus(message);
    }

    private void finishFarmingRoute(String message)
    {
        farmStep = null;
        activeFarmingRun = null;
        bankTrip=null;
        activeFarmingPlantingRecommendation = null;
        activeFarmingPlantingAssignments = Collections.emptyList();
        activeFarmingPatchConfirmationStatus = "";
        activeFarmingCompostStatus = "";
        activeFarmingDestination = null;
        clearGuidanceInternal(true);
        updatePanelFarming();
        setPanelStatus(message);
    }

    private void updateWorldMapMarker(WorldPoint destination, String destinationLabel, String taskTitle)
    {
        if (activeWorldMapPoint != null)
        {
            worldMapPointManager.remove(activeWorldMapPoint);
            activeWorldMapPoint = null;
        }
        if (!config.showWorldMapMarker() || destination == null)
        {
            return;
        }

        WorldMapPoint point = new WorldMapPoint(destination, createMapMarker());
        point.setTooltip("Gamerstay Companion: " + taskTitle);
        point.setName(destinationLabel == null ? taskTitle : destinationLabel);
        point.setSnapToEdge(true);
        point.setJumpOnClick(true);
        activeWorldMapPoint = point;
        worldMapPointManager.add(point);
    }

    private void updatePanelTimers()
    {
        long generation = accountGeneration.get();
        RoutineTimerState state = routineTimerService.getState();
        SwingUtilities.invokeLater(() ->
        {
            if (panel != null && generation == accountGeneration.get())
            {
                panel.setRoutineState(state);
            }
        });
    }

    private synchronized void cancelBirdhouseNotification()
    {
        if (birdhouseNotificationTask != null)
        {
            birdhouseNotificationTask.cancel(false);
            birdhouseNotificationTask = null;
        }
        scheduledBirdhouseReadyAt = 0L;
    }

    private synchronized void scheduleBirdhouseNotification(boolean announceWhenReady)
    {
        long readyAt = routineTimerService.getState().birdhouseReadyAtMillis;
        if (readyAt <= 0)
        {
            cancelBirdhouseNotification();
            return;
        }

        long now = System.currentTimeMillis();
        long generation = accountGeneration.get();
        long alertAt = readyAt;
        if (alertAt <= now)
        {
            cancelBirdhouseNotification();
            if (announceWhenReady && now - readyAt < 60_000L)
            {
                scheduledBirdhouseReadyAt = readyAt;
                fireBirdhouseReadyAlert(readyAt, generation);
            }
            else lastBirdhouseAlert = Math.max(lastBirdhouseAlert, readyAt);
            return;
        }

        if (birdhouseNotificationTask != null && !birdhouseNotificationTask.isDone()
            && scheduledBirdhouseReadyAt == readyAt)
        {
            return;
        }

        cancelBirdhouseNotification();
        scheduledBirdhouseReadyAt = readyAt;
        long delay = Math.max(1L, alertAt - now);
        birdhouseNotificationTask = executor.schedule(() -> fireBirdhouseReadyAlert(readyAt, generation), delay, TimeUnit.MILLISECONDS);
    }

    private synchronized void fireBirdhouseReadyAlert(long readyAt, long generation)
    {
        if (generation != accountGeneration.get() || readyAt != scheduledBirdhouseReadyAt ||
            cacheProfileKey == null || !cacheProfileKey.equals(profileConfig.getRSProfileKey())) return;
        birdhouseNotificationTask = null;
        scheduledBirdhouseReadyAt = 0L;
        if (readyAt <= lastBirdhouseAlert || routineTimerService.getState().birdhouseReadyAtMillis != readyAt) return;
        lastBirdhouseAlert = readyAt;
        updatePanelTimers();
        if (config.birdhouseReadyAlert())
        {
            notifier.notify("Gamerstay Companion: birdhouses ready on Fossil Island.");
            setPanelStatus("Birdhouses ready. Time for a Fossil Island run.");
        }
    }

    private void setPanelStatus(String message)
    {
        long generation = accountGeneration.get();
        SwingUtilities.invokeLater(() ->
        {
            if (panel != null && generation == accountGeneration.get())
            {
                panel.setStatus(message);
            }
        });
    }

    private static BufferedImage createIcon()
    {
        return net.runelite.client.util.ImageUtil.resizeImage(
            net.runelite.client.util.ImageUtil.loadImageResource(IronAssistantPlugin.class, "gamerstay-icon.png"), 24, 24);
    }

    private static BufferedImage createMapMarker()
    {
        BufferedImage image = new BufferedImage(18, 18, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try
        {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(34, 37, 42, 220));
            g.fillOval(1, 1, 16, 16);
            g.setColor(new Color(68, 214, 120));
            g.fillOval(4, 4, 10, 10);
            g.setColor(Color.WHITE);
            g.drawOval(4, 4, 10, 10);
        }
        finally
        {
            g.dispose();
        }
        return image;
    }
}
