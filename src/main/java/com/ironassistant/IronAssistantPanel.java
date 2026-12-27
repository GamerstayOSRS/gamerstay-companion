package com.ironassistant;

import com.ironassistant.questitems.QuestItemAdvice;
import com.ironassistant.questitems.QuestItemAdviceType;
import com.ironassistant.questitems.QuestItemPlan;
import com.ironassistant.gear.GearStyle;
import com.ironassistant.gear.GearUpgrade;
import com.ironassistant.gear.GearUpgradePlan;
import com.ironassistant.routines.FarmingTimerSummary;
import com.ironassistant.routines.FarmingPatchSnapshot;
import com.ironassistant.routines.FarmingRunState;
import com.ironassistant.routines.FarmPacking;
import com.ironassistant.routines.FarmTrip;
import com.ironassistant.routines.LazyFarming;
import com.ironassistant.routines.FarmingPlantingAssignment;
import com.ironassistant.routines.FarmingRunPreset;
import com.ironassistant.routines.FarmingRunPrep;
import com.ironassistant.routines.FarmingProtectionPlan;
import com.ironassistant.routines.FarmingRunPrepItem;
import com.ironassistant.routines.PlantingRecommendation;
import com.ironassistant.routines.RoutineTimerState;
import com.ironassistant.routines.TreeTimerOption;
import com.ironassistant.tasks.GearSuggestion;
import com.ironassistant.session.SessionPlan;
import com.ironassistant.session.SessionStepStatus;
import com.ironassistant.tasks.TaskCategory;
import com.ironassistant.tasks.TaskMethod;
import com.ironassistant.tasks.TaskPriority;
import com.ironassistant.tasks.TaskRecommendation;
import com.ironassistant.tasks.TodayTaskSelector;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.plugins.timetracking.Tab;
import com.ironassistant.routines.stored.StoredFarmingPanel;

public class IronAssistantPanel extends PluginPanel
{
    private static final Color CARD = CompanionTheme.CARD;
    private static final Color CARD_ACTIVE = CompanionTheme.ACTIVE;
    private static final Color GREEN = CompanionTheme.MINT;
    private static final Color GOLD = CompanionTheme.GOLD;
    private static final Color MUTED = CompanionTheme.MUTED;
    private static final Color SECTION = CompanionTheme.SECTION;

    private final IronAssistantPlugin plugin;
    private SupplyPlannerPanel supplyPlanner;
    private ProductionPlannerPanel productionPlanner;
    private BankedTrainingPanel bankedTraining;
    private boolean productionReturnToTraining;
    private long lastTrainingRefreshAt;
    private boolean productionReturnToSession;
    private SessionPlannerPanel sessionPlanner;
    private SessionTimerControls homeSessionTimer;
    private final JButton sessionButton = CompanionTheme.button("Session");
    private String displayedProfile;
    private boolean detailReturnToSession;
    private boolean detailReturnToSlayer;
    private boolean suppliesReturnToSession;
    private final JTabbedPane tabs = new JTabbedPane();
    private final JLabel status = new JLabel("Log in to load your plan.", SwingConstants.LEFT);
    private final JLabel accountLabel = new JLabel("Offline");
    private final JPanel taskList = new ViewportWidthPanel()
    {
        @Override protected void paintChildren(java.awt.Graphics g)
        {
            super.paintChildren(g);
            if (insertionY >= 0)
            {
                g.setColor(GREEN);
                g.fillRect(1, insertionY, Math.max(0, getWidth() - 2), 3);
            }
        }
    };
    private final JComboBox<TaskCategory> category = new JComboBox<>(TaskCategory.values());

    private final JTextArea questItemSource = CompanionTheme.passiveText("Press Refresh quest items to scan future requirements.");
    private final JPanel questItemList = new ViewportWidthPanel();
    private final JButton questItemRefreshButton = CompanionTheme.button("Refresh quest items");
    private final JButton questKeepHighlightButton = CompanionTheme.button("Mark needed items");
    private final JButton questJunkHighlightButton = CompanionTheme.button("Mark quest junk");
    private final JButton questClearHighlightButton = CompanionTheme.button("Clear marks");
    private final JButton questGuideWikiButton = CompanionTheme.button("Guide wiki");
    private final JTextField questItemSearch = new JTextField();
    private final JCheckBox questItemGroupStorage = new JCheckBox("Include saved Group Storage");
    private final Map<String, Integer> questItemLimits = new HashMap<>();
    private RefreshScrollPane questItemScroll;
    private String questItemProfile;
    private QuestItemPlan currentQuestItemPlan = QuestItemPlan.empty("Press Refresh quest items to scan future requirements.");

    private final JComboBox<GearStyle> gearStyleChoice = new JComboBox<>(GearStyle.values());
    private final JTextArea gearStatus = CompanionTheme.passiveText("Press Refresh account to analyze your combat gear.");
    private final JPanel gearUpgradeList = new RunColumn();
    private GearUpgradePlan displayedGear;
    private final JButton gearRefreshButton = CompanionTheme.button("Refresh account");
    private final JButton gearHighlightButton = CompanionTheme.button("Highlight owned gear");

    private final JLabel birdhouseTimerLabel = new JLabel("Not set");
    private final JLabel herbTimerLabel = new JLabel("Not set");
    private final JLabel treeTimerLabel = new JLabel("Not set");
    private final JComboBox<TreeTimerOption> treeTimerChoice = new JComboBox<>(TreeTimerOption.values());

    private final JTextArea farmingSourceLabel = CompanionTheme.passiveText("Farming data: checking RuneLite...");
    private final JTextArea farmingContractLabel = CompanionTheme.passiveText("Farming contract: checking...");
    private final JTextArea farmingContractDetailLabel = CompanionTheme.passiveText("Contract plan: checking...");
    private final JButton farmingContractGuideButton = CompanionTheme.button("Guide contract");
    private final JPanel farmingSummaryList = new ViewportWidthPanel();
    private final JComboBox<String> farmingCategoryChoice = new JComboBox<>();
    private final JPanel farmingDetailHolder = new JPanel(new BorderLayout());
    private final JComboBox<String> smartFarmingCategoryChoice = new JComboBox<>();
    private final JCheckBox smartIncludeEmpty = new JCheckBox("Include unplanted patches");
    private final JPanel smartFarmingList = new RunColumn();
    private final JPanel smartLocationList = new RunColumn();
    private RefreshScrollPane runsScroll;
    private final JTextArea smartNextAction = CompanionTheme.passiveText("");
    private final JTextArea smartRunNotes = CompanionTheme.passiveText("");
    private int ideaPage;
    private Set<String> todayTaskIds = Collections.emptySet();
    private final JTextArea smartFarmingStatus = CompanionTheme.passiveText("Choose a run type to see what needs attention.");
    private final JTextArea smartPlantingRecommendation = CompanionTheme.passiveText("Planting suggestion: press Refresh account to use your latest items.");
    private final JButton smartGuideButton = CompanionTheme.button("Guide run");
    private final JButton smartSkipButton = CompanionTheme.button("Skip stop");
    private final JButton smartNerButton = CompanionTheme.button("Open in NER");
    private final JTextArea smartPrepSummary = CompanionTheme.passiveText("Checking run supplies...");
    private final JTextArea smartPrepMissingSummary = CompanionTheme.passiveText("Checking what you still need...");
    private final JPanel smartProtectionList = new RunColumn();
    private final JCheckBox smartOverlayToggle = new JCheckBox("Show run overlay");
    private String smartProtectionSignature = "";
    private final JPanel smartPrepList = new RunColumn();
    private final JButton smartPrepFocusButton = CompanionTheme.button("Highlight prep items");
    private PlantingRecommendation currentSmartPlantingRecommendation;
    private FarmingRunPrep currentFarmingRunPrep;
    private final JComboBox<LazyFarming.Focus> farmFocus = new JComboBox<>(LazyFarming.Focus.values());
    private boolean updatingFocus;
    private LazyFarming.Plan lazyPlan;
    private FarmPacking livePack;
    private FarmTrip trip;
    private final JCheckBox fruitTrees=new JCheckBox("Include fruit trees");
    private final JCheckBox allowPayments=new JCheckBox("Room for noted payments",true);
    private final JTextArea tripHint=CompanionTheme.passiveText("");
    private final JProgressBar packedBar = new JProgressBar();
    private final RunColumn packNow = new RunColumn();
    private String packNowKey = "";
    private final JTextArea packNote = CompanionTheme.passiveText("");
    private final CardLayout secondaryAction=new CardLayout();
    private final JPanel actionSlot=new JPanel(secondaryAction);
    private final JButton bankMode = CompanionTheme.button("Prepare run");
    private Tab[] farmingTabs = new Tab[0];
    private FarmingRunPreset[] farmingRunPresets = new FarmingRunPreset[0];
    private StoredFarmingPanel activeFarmingPanel;
    private long lastFarmingUiRefreshAt;
    private String smartFarmingRowsSignature = "";
    private String smartLocationRowsSignature = "";
    private String smartPrepRowsSignature = "";
    private String farmingSummarySignature = "";
    private List<FarmingTimerSummary> currentFarmingSummaries = Collections.emptyList();

    private final Timer routineTicker;
    private ProgressJournalPanel progressJournal;
    private ProfitPanel profitPanel;
    private SlayerPanel slayerPanel;
    private RoadmapPanel roadmapPanel;
    private DiaryPlannerPanel diaryPlanner;
    private long lastDiaryRefreshAt;
    private final CardLayout questCards = new CardLayout();
    private final JPanel questPages = new JPanel(questCards);
    private long lastRoadmapRefreshAt;
    private long lastJournalRefreshAt;
    private RoutineTimerState routineState = new RoutineTimerState();

    private final CardLayout planCards = new CardLayout();
    private final JPanel planCenter = new JPanel(planCards);
    private final ViewportWidthPanel detailBody = new ViewportWidthPanel();
    private final JPanel feed = new JPanel(new BorderLayout(0, 8));
    private boolean feedDirty;

    private List<TaskRecommendation> tasks = Collections.emptyList();
    private Set<String> completed = Collections.emptySet();
    private String activeTaskId;
    private String activeMethodId;
    private String detailTaskId;
    private SlayerSetup slayerSetup;
    private String detailMethodId;
    private String renderedDetailId;
    private final RefreshScrollPane detailScroll = new RefreshScrollPane(detailBody);
    private RefreshScrollPane taskScroll;
    private String detailLoadoutId;
    private final Map<String, Boolean> collapsedTaskCards = new HashMap<>();
    private final Map<String, Boolean> collapsedRunCards = new HashMap<>();
    private final Map<String, Boolean> collapsedSections = new HashMap<>();
    private String taskDragTaskId;
    private int taskDragPressY;
    private boolean taskDragMoved;
    private boolean renderAfterDrag;
    private int insertionY = -1;

    public IronAssistantPanel(IronAssistantPlugin plugin)
    {
        // Each page owns its viewport. A second scroll pane around the whole plugin
        // sizes itself to the tallest hidden card and jumps when combat updates it.
        super(false);
        this.plugin = plugin;
        setLayout(new BorderLayout(0, 6));
        setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        setBackground(CompanionTheme.BASE);

        tabs.addTab("Plan", buildPlanPanel());
        tabs.addTab("Runs", buildRunsPanel());
        tabs.addTab("Quest", buildQuestPanel());
        tabs.addTab("Gear", buildGearPanel());
        tabs.addTab("Data", buildSnapshotPanel());
        tabs.addChangeListener(e ->
        {
            switch (tabs.getSelectedIndex())
            {
                case 0:
                    if (feed.isVisible() && feedDirty) renderTasks();
                    break;
                case 1: refreshFarmingHub(); break;
                case 2:
                    if (roadmapPanel.isVisible()) { refreshRoadmap(); plugin.requestRoadmap(true); }
                    else if (questItemScroll.getParent().isVisible()) renderQuestItemPlan();
                    break;
                case 3: renderGearPlan(); break;
                case 4: refreshProgressJournal(); break;
            }
        });
        add(CompanionTheme.navigation(tabs, accountLabel), BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);

        CompanionTheme.inputs(this);
        routineTicker = new Timer(1000, e ->
        {
            refreshRoutineLabels();
            if (homeSessionTimer != null && homeSessionTimer.isShowing()) homeSessionTimer.refresh();
            if (slayerPanel.isShowing()) slayerPanel.refresh();
            if (profitPanel != null && profitPanel.isShowing()) profitPanel.refresh();
            if (sessionPlanner != null && sessionPlanner.isShowing()) sessionPlanner.refreshTimer();
            long now = System.currentTimeMillis();
            if (bankedTraining != null && bankedTraining.isShowing() && now - lastTrainingRefreshAt >= 5000L)
            { bankedTraining.refresh(); lastTrainingRefreshAt = now; }
            if (tabs.getSelectedIndex() == 2 && roadmapPanel.isVisible() && now - lastRoadmapRefreshAt >= 15000L)
            {
                plugin.requestRoadmap(false);
                lastRoadmapRefreshAt = now;
            }
            if (tabs.getSelectedIndex() == 2 && diaryPlanner != null && diaryPlanner.isVisible() && now - lastDiaryRefreshAt >= 5000L)
            {
                plugin.requestDiaries(); lastDiaryRefreshAt = now;
            }
            if (tabs.getSelectedIndex() == 4 && now - lastJournalRefreshAt >= 3000L)
            {
                refreshProgressJournal();
                lastJournalRefreshAt = now;
            }
            if (now - lastFarmingUiRefreshAt >= 5000L)
            {
                plugin.checkActiveFarmingRoute();
                farmingChanged();
            }
        });
        routineTicker.start();
        refreshFarmingHub();

        status.setForeground(CompanionTheme.MUTED);
        status.setFont(CompanionTheme.BODY);
        status.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        add(status, BorderLayout.SOUTH);
    }

    private JPanel buildPlanPanel()
    {
        JPanel root = new JPanel(new BorderLayout(0, 7));
        root.setBackground(CompanionTheme.BASE);

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBackground(CompanionTheme.BASE);

        JPanel controls = new JPanel(new GridLayout(0, 1, 0, 5));
        controls.setBackground(CompanionTheme.BASE);
        controls.setAlignmentX(Component.LEFT_ALIGNMENT);
        category.setSelectedItem(TaskCategory.TODAY);
        category.addActionListener(e ->
        {
            showTaskList();
            renderTasks();
        });
        category.setToolTipText("Filter recommendations");

        JPanel planners = new JPanel(new GridLayout(1,3,4,0));
        planners.setOpaque(false);
        sessionButton.setFont(CompanionTheme.BODY);
        sessionButton.addActionListener(e -> openSession());
        planners.add(sessionButton);
        JButton slayer = CompanionTheme.button("Slayer");
        slayer.setForeground(CompanionTheme.MINT);
        slayer.addActionListener(e -> openSlayer());
        planners.add(slayer);
        JButton tools = CompanionTheme.menuButton("More ▾", "Supplies, profit and plan actions", menu ->
        {
            CompanionTheme.action(menu,"Supplies",() -> openSupplyPlans(null,null));
            CompanionTheme.action(menu,"Profit tracker",this::openProfit);
            menu.addSeparator();
            CompanionTheme.action(menu,"Refresh account",plugin::requestRefresh);
            CompanionTheme.action(menu,"Clear focus",plugin::clearGuidance);
        });
        planners.add(tools);
        controls.setLayout(new BorderLayout(0, 5));
        controls.add(planners, BorderLayout.NORTH);
        controls.add(category);
        header.add(controls);

        taskList.setLayout(new BoxLayout(taskList, BoxLayout.Y_AXIS));
        taskList.setBackground(CompanionTheme.BASE);
        taskList.add(emptyMessage("Press Refresh account to build recommendations from your account."));

        RefreshScrollPane listScroll = new RefreshScrollPane(taskList);
        taskScroll = listScroll;
        listScroll.setBorder(BorderFactory.createEmptyBorder());
        listScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        listScroll.getVerticalScrollBar().setUnitIncrement(14);

        detailBody.setLayout(new BorderLayout());
        detailScroll.getViewport().setScrollMode(javax.swing.JViewport.SIMPLE_SCROLL_MODE);
        detailBody.setBackground(CompanionTheme.BASE);
        planCenter.setBackground(CompanionTheme.BASE);
        feed.setOpaque(false);
        feed.add(header, BorderLayout.NORTH);
        feed.add(listScroll);
        planCenter.add(feed, "list");
        slayerPanel = new SlayerPanel(plugin, this::showTaskList, this::findCurrentSlayerTask, task -> openDetails(task, true));
        planCenter.add(slayerPanel, "slayer");
        planCenter.add(detailScroll, "detail");
        supplyPlanner = new SupplyPlannerPanel(plugin, () ->
        {
            if (suppliesReturnToSession) openSession();
            else showTaskList();
        }, () -> openProduction(null), this::openBankedTraining);
        planCenter.add(supplyPlanner, "supplies");
        productionPlanner = new ProductionPlannerPanel(plugin, () ->
        {
            if (productionReturnToTraining) openBankedTraining();
            else if (productionReturnToSession) openSession();
            else { supplyPlanner.refresh(); planCards.show(planCenter, "supplies"); }
        }, this::refreshSession);
        planCenter.add(productionPlanner, "production");
        bankedTraining = new BankedTrainingPanel(plugin, () -> openSupplyPlans(null, null), batch ->
        {
            plugin.requirePlanningProfile(batch.profile);
            productionReturnToSession = false;
            productionReturnToTraining = true;
            productionPlanner.openTrainingBatch(batch.step.recipe.id, batch.step.batches,
                batch.forecast.includeGroup, batch.forecast.respectBudgets);
            planCards.show(planCenter, "production");
        });
        planCenter.add(bankedTraining, "training");
        sessionPlanner = new SessionPlannerPanel(plugin, this::showTaskList, this::refreshSession,
            this::openSessionStep, (id, title) ->
            {
                openSupplyPlans(id, title);
                suppliesReturnToSession = id != null;
            });
        planCenter.add(sessionPlanner, "session");
        profitPanel = new ProfitPanel(plugin, this::showTaskList);
        planCenter.add(profitPanel,"profit");
        planCards.show(planCenter, "list");


        root.add(planCenter, BorderLayout.CENTER);
        return root;
    }

    private void openSlayer()
    {
        detailTaskId = null;
        planCards.show(planCenter, "slayer");
        slayerPanel.refresh();
    }

    void openProfit()
    {
        // Detail refreshes must not navigate away from the tracker when a goal disappears.
        detailTaskId = null;
        detailMethodId = null;
        planCards.show(planCenter, "profit");
        refreshProfit();
    }

    public void refreshProfit() { if (profitPanel != null) profitPanel.refresh(); }

    private JPanel buildRunsPanel()
    {
        farmingTabs = plugin.getFarmingTabs();
        farmingRunPresets = plugin.getFarmingRunPresets();
        JPanel farm = runColumn();
        farm.add(buildSmartFarmingRunCard());
        farm.add(Box.createVerticalStrut(8));
        farm.add(buildContractCard());
        JPanel timers = runColumn();
        timers.add(buildBirdhouseRunCard());
        JPanel tracker = runColumn();
        tracker.add(buildAutomaticFarmingCard());
        JComboBox<String> page = new JComboBox<>(new String[]{"Farm run", "Birdhouses", "All patches"});
        page.setToolTipText("Keep the current run separate from timers and the full patch tracker.");
        runsScroll = new RefreshScrollPane(farm);
        CardLayout layout = new CardLayout();
        JPanel pages = new JPanel(layout);
        pages.add(runsScroll, "0");
        pages.add(new RefreshScrollPane(timers), "1");
        pages.add(new RefreshScrollPane(tracker), "2");
        page.addActionListener(e -> layout.show(pages, Integer.toString(page.getSelectedIndex())));
        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.setBackground(CompanionTheme.BASE);
        root.add(page, BorderLayout.NORTH);
        root.add(pages, BorderLayout.CENTER);
        return root;
    }

    private JPanel runColumn()
    {
        return new RunColumn();
    }

    private JPanel buildSmartFarmingRunCard()
    {
        JPanel card = routineCard("Farm run", "");
        smartFarmingCategoryChoice.removeAllItems();
        for (FarmingRunPreset preset : farmingRunPresets) smartFarmingCategoryChoice.addItem(preset.getLabel());
        smartFarmingCategoryChoice.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        smartFarmingCategoryChoice.setAlignmentX(Component.LEFT_ALIGNMENT);
        smartFarmingCategoryChoice.addActionListener(e -> {
            if (plugin.isFarmingPrepFocusActive()) plugin.toggleFarmingPrepFocus(currentFarmingRunPrep);
            lazyPlan=null;
            refreshSmartFarmingRun();
        });
        card.add(smartFarmingCategoryChoice);
        farmFocus.setToolTipText("Remember this character's preferred circuit");
        farmFocus.addActionListener(e -> {
            if (updatingFocus || lazyPlan==null) return;
            try { plugin.saveFarmFocus(lazyPlan.profile,(LazyFarming.Focus)farmFocus.getSelectedItem()); }
            catch (IllegalStateException ex) { setStatus(ex.getMessage()); }
            lazyPlan=null;
            refreshSmartFarmingRun();
        });
        card.add(farmFocus);
        for (JCheckBox option:new JCheckBox[]{fruitTrees,allowPayments})
        {
            option.setOpaque(false);
            option.setForeground(MUTED);
            option.setFont(CompanionTheme.BODY);
            option.setAlignmentX(Component.LEFT_ALIGNMENT);
            option.addActionListener(e->{
                if (option==fruitTrees) lazyPlan=null;
                refreshSmartFarmingRun();
            });
            card.add(option);
        }
        allowPayments.setToolTipText("Allow one slot per noted protection item. Payments remain optional.");
        card.add(Box.createVerticalStrut(5));
        styleWrappedDynamicText(smartFarmingStatus, MUTED);
        card.add(smartFarmingStatus);
        styleWrappedDynamicText(smartNextAction, GREEN);
        smartNextAction.setFont(CompanionTheme.TITLE);
        card.add(Box.createVerticalStrut(5));
        card.add(smartNextAction);
        card.add(Box.createVerticalStrut(6));

        JPanel actions = new JPanel(new BorderLayout(4, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);
        smartGuideButton.setFont(CompanionTheme.BODY);
        smartGuideButton.addActionListener(e ->
        {
            FarmingRunPreset preset = selectedSmartFarmingPreset();
            if (preset==null) return;
            FarmingRunState active=plugin.getActiveFarmingRunState();
            if (active!=null && active.matchesPreset(preset) && active.isBanking())
                plugin.resumeFarm(false);
            else if (preset.isTreesAndHerbs() && (active==null || !active.matchesPreset(preset)))
                plugin.beginReviewedRun(preset,lazyPlan,allowPayments.isSelected());
            else if (LazyFarming.ID.equals(preset.getId()) && (active==null || !active.matchesPreset(preset)))
                plugin.beginLazyRun(preset,lazyPlan);
            else plugin.toggleFarmingRoute(preset, smartIncludeEmpty.isSelected());
            refreshSmartFarmingRun();
        });
        actions.add(smartGuideButton);
        smartSkipButton.setFont(CompanionTheme.BODY);
        smartSkipButton.setToolTipText("Move to the next stop without changing the patch's recorded state.");
        smartSkipButton.addActionListener(e -> {
            FarmingRunState active=plugin.getActiveFarmingRunState();
            if (active!=null && active.isBanking()) plugin.toggleFarmingRoute(selectedSmartFarmingPreset(),active.isIncludeEmpty());
            else plugin.skipFarmingRouteStop();
            refreshSmartFarmingRun();
        });
        actionSlot.setOpaque(false);
        actionSlot.add(smartSkipButton,"skip");
        actions.add(actionSlot, BorderLayout.EAST);
        bankMode.setForeground(GOLD);
        bankMode.addActionListener(e -> { plugin.toggleFarmingPrepFocus(currentFarmingRunPrep); refreshSmartFarmingRun(); });
        actionSlot.add(bankMode,"pack");
        JButton farmMenu = CompanionTheme.menuButton("•••", "Farm run options", menu ->
        {
            FarmingRunState active=plugin.getActiveFarmingRunState();
            if (active!=null && active.isMixed() && active.matchesPreset(selectedSmartFarmingPreset()))
            {
                if (active.isBanking()) CompanionTheme.action(menu,"Leave early",()->plugin.resumeFarm(true));
                else CompanionTheme.action(menu,"Bank now",plugin::bankNow);
            }
            CompanionTheme.action(menu,"Refresh patches",() -> { plugin.refreshFarmingHub(); refreshSmartFarmingRun(); });
            CompanionTheme.action(menu,"Farming Wiki",() -> plugin.openWikiUrl("https://oldschool.runescape.wiki/w/Farming","Farming runs"));
        });
        farmMenu.setPreferredSize(new Dimension(30,28));
        JPanel runActions = new JPanel(new BorderLayout(4,0));
        runActions.setOpaque(false);
        runActions.add(actions);
        runActions.add(farmMenu,BorderLayout.EAST);
        card.add(runActions);
        card.add(Box.createVerticalStrut(10));
        packedBar.setPreferredSize(new Dimension(0,5));
        packedBar.setForeground(GREEN);
        packedBar.setBackground(CompanionTheme.BASE);
        packedBar.setBorderPainted(false);
        card.add(packedBar);
        styleWrappedDynamicText(smartPrepSummary, MUTED);
        styleWrappedDynamicText(smartPrepMissingSummary, GOLD);
        card.add(smartPrepSummary);
        styleWrappedDynamicText(tripHint, MUTED);
        card.add(tripHint);
        card.add(smartPrepMissingSummary);
        styleWrappedDynamicText(packNote,GOLD);
        card.add(packNote);
        card.add(packNow);
        card.add(Box.createVerticalStrut(4));
        smartPrepFocusButton.setFont(CompanionTheme.BODY);
        smartPrepFocusButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        smartPrepFocusButton.setMinimumSize(new Dimension(0, 24));
        smartPrepFocusButton.setPreferredSize(new Dimension(0, 24));
        smartPrepFocusButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        smartPrepFocusButton.setToolTipText("Show and highlight only the remaining essentials.");
        smartPrepFocusButton.addActionListener(e -> { plugin.toggleFarmingPrepFocus(currentFarmingRunPrep); refreshSmartFarmingRun(); });
        card.add(smartPrepFocusButton);

        JPanel packing = runColumn();
        packing.add(wrappedText("Packed includes equipment. Bank and Group use the last scan.", MUTED, CompanionTheme.BODY));
        smartPrepList.setOpaque(false);
        smartPrepList.setAlignmentX(Component.LEFT_ALIGNMENT);
        packing.add(smartPrepList);
        JButton save = CompanionTheme.button("Plan planting supplies");
        save.setFont(CompanionTheme.BODY);
        save.setAlignmentX(Component.LEFT_ALIGNMENT);
        save.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        save.setToolTipText("Save the route's seed/sapling quantities. Tools and protection payments are separate.");
        save.addActionListener(e ->
        {
            FarmingRunPreset selected=selectedSmartFarmingPreset();
            if (selected==null) return;
            try
            {
                boolean saved=LazyFarming.ID.equals(selected.getId()) ? plugin.saveLazyBudget(lazyPlan)
                    : selected.isTreesAndHerbs() ? plugin.saveReviewedBudget(lazyPlan,
                        "farming:"+selected.getId(),selected.getLabel()+" planting")
                    : plugin.savePlantingBudget(selected,smartIncludeEmpty.isSelected());
                if (saved) openSupplyPlans(null,null);
            }
            catch (RuntimeException ex) { setStatus("Could not save planting budget. Existing plans were kept."); }
        });
        packing.add(save);
        collapsedSections.putIfAbsent("smart-run-prep-details", true);
        card.add(collapsibleSection("smart-run-prep-details", "Packing list", packing));

        JPanel planting = runColumn();
        planting.add(smartProtectionList);
        planting.add(wrappedText("Planting suggestion", Color.WHITE, CompanionTheme.TITLE));
        styleWrappedDynamicText(smartPlantingRecommendation, CompanionTheme.MUTED);
        planting.add(smartPlantingRecommendation);
        smartNerButton.setFont(CompanionTheme.BODY);
        smartNerButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        smartNerButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        smartNerButton.addActionListener(e ->
        {
            if (currentSmartPlantingRecommendation != null) plugin.openNerLookup(currentSmartPlantingRecommendation.getNerLookupName());
        });
        planting.add(smartNerButton);
        collapsedSections.putIfAbsent("smart-planting", true);
        card.add(collapsibleSection("smart-planting", "Planting & protection", planting));

        smartOverlayToggle.setOpaque(false);
        smartOverlayToggle.setForeground(MUTED);
        smartOverlayToggle.setFont(CompanionTheme.BODY);
        smartOverlayToggle.setSelected(plugin.isFarmingRunOverlayEnabled());
        smartOverlayToggle.setToolTipText("Show a movable guide on screen while Guide run is active.");
        smartOverlayToggle.addActionListener(e -> plugin.setFarmingRunOverlayEnabled(smartOverlayToggle.isSelected()));
        card.add(smartOverlayToggle);

        JPanel options = runColumn();
        smartIncludeEmpty.setOpaque(false);
        smartIncludeEmpty.setForeground(MUTED);
        smartIncludeEmpty.setFont(CompanionTheme.BODY);
        smartIncludeEmpty.setAlignmentX(Component.LEFT_ALIGNMENT);
        smartIncludeEmpty.addActionListener(e -> refreshSmartFarmingRun());
        options.add(smartIncludeEmpty);
        options.add(wrappedText("Choose the patches you want to visit. Choices are saved per account.", MUTED, CompanionTheme.BODY));
        smartLocationList.setOpaque(false);
        smartLocationList.setAlignmentX(Component.LEFT_ALIGNMENT);
        options.add(smartLocationList);
        styleWrappedDynamicText(smartRunNotes, MUTED);
        options.add(smartRunNotes);
        collapsedSections.putIfAbsent("smart-run-locations", true);
        card.add(collapsibleSection("smart-run-locations", "Locations", options));
        smartFarmingList.setOpaque(false);
        smartFarmingList.setAlignmentX(Component.LEFT_ALIGNMENT);
        collapsedSections.putIfAbsent("smart-run-route-preview", true);
        card.add(collapsibleSection("smart-run-route-preview", "Stops in run", smartFarmingList));
        if (smartFarmingCategoryChoice.getItemCount() > 0) { smartFarmingCategoryChoice.setSelectedIndex(0); refreshSmartFarmingRun(); }
        return card;
    }

    private FarmingRunPreset selectedSmartFarmingPreset()
    {
        int index = smartFarmingCategoryChoice.getSelectedIndex();
        if (index<0 || index>=farmingRunPresets.length) return null;
        FarmingRunPreset preset=farmingRunPresets[index];
        return preset.isTreesAndHerbs() ? FarmingRunPreset.treesAndHerbs(fruitTrees.isSelected()) : preset;
    }

    private void refreshSmartFarmingRun()
    {
        if (runsScroll == null) refreshSmartFarmingContents();
        else runsScroll.refresh(this::refreshSmartFarmingContents, true);
    }

    private void refreshSmartFarmingContents()
    {
        FarmingRunPreset preset = selectedSmartFarmingPreset();
        boolean mixed=preset!=null && preset.isTreesAndHerbs();
        boolean lazy=mixed || preset!=null && LazyFarming.ID.equals(preset.getId());
        if (preset == null)
        {
            smartGuideButton.setEnabled(false); smartSkipButton.setEnabled(false);
            setTextIfChanged(smartNextAction, "Refresh your account to load farming circuits.");
            return;
        }

        List<FarmingPatchSnapshot> patches = plugin.getFarmingPatchSnapshots(preset);
        refreshSmartFarmingLocations(preset, patches);
        boolean includeEmpty = smartIncludeEmpty.isSelected();
        FarmingRunState run=plugin.getActiveFarmingRunState();
        boolean routeActive=run!=null && run.matchesPreset(preset);
        boolean banking=routeActive && run.isBanking();
        farmFocus.setVisible(lazy && !mixed && !routeActive);
        fruitTrees.setVisible(mixed && !routeActive);
        allowPayments.setVisible(mixed && !routeActive);
        if (lazy)
        {
            LazyFarming.Plan next=plugin.lazyPlan(preset,patches,includeEmpty);
            // During packing retain the reviewed stops and assignments while stock moves.
            if (!plugin.isFarmingPrepFocusActive() || routeActive || lazyPlan==null ||
                !lazyPlan.canKeep(next,patches,p->plugin.isFarmingPatchIncluded(p) && plugin.getFarmingAccessBlockReason(p)==null))
                lazyPlan=next;
            updatingFocus=true;
            if (lazyPlan!=null && !farmFocus.isPopupVisible()) farmFocus.setSelectedItem(lazyPlan.focus);
            updatingFocus=false;
            farmFocus.setEnabled(lazyPlan!=null && !routeActive);
            patches=lazyPlan==null ? Collections.emptyList() : lazyPlan.stops;
        }
        else lazyPlan=null;
        trip=!mixed ? null : banking ? plugin.getFarmBankTrip()
            : routeActive ? null : plugin.farmTrip(lazyPlan,allowPayments.isSelected());
        int tripLength=trip!=null ? trip.count : routeActive ? run.getTripEnd()-run.getCurrentIndex() : 0;
        actionSlot.setVisible(routeActive || lazy);
        secondaryAction.show(actionSlot,lazy && !routeActive ? "pack" : "skip");
        smartPrepFocusButton.setVisible(!lazy && !routeActive);
        int actionable = 0;
        int routable = 0;
        int locked = 0;
        int excludedLocations = 0;
        int growing = 0;
        int unknown = 0;
        List<FarmingPatchSnapshot> visiblePatches = new ArrayList<>();
        StringBuilder rowsSignature = new StringBuilder(preset.getId()).append('|').append(includeEmpty);

        if (mixed) rowsSignature.append('|').append(tripLength);
        for (FarmingPatchSnapshot patch : patches)
        {
            if (patch.getState() == FarmingPatchSnapshot.State.GROWING) growing++;
            if (patch.getState() == FarmingPatchSnapshot.State.UNKNOWN) unknown++;
            if (!lazy && !patch.isActionable(includeEmpty))
            {
                continue;
            }

            actionable++;
            visiblePatches.add(patch);
            boolean locationIncluded = plugin.isFarmingPatchIncluded(patch);
            String accessBlock = plugin.getFarmingAccessBlockReason(patch);
            if (!locationIncluded)
            {
                excludedLocations++;
            }
            else if (accessBlock != null)
            {
                locked++;
            }
            else if (patch.getDestination() != null)
            {
                routable++;
            }

            PlantingRecommendation rec = lazy ? null : plugin.getPlantingRecommendation(patch);
            rowsSignature.append('|').append(patch.getTab()).append(':').append(patch.getTitle())
                .append(':').append(patch.getState()).append(':').append(patch.getCrop())
                .append(':').append(accessBlock).append(':').append(patch.getDestination())
                .append(':').append(locationIncluded);
            if (rec != null)
            {
                rowsSignature.append(':').append(rec.getPreferredSeedName()).append(':').append(rec.getSeedName())
                    .append(':').append(rec.getTotalAvailable()).append(':').append(rec.hasOwnedChoiceAvailable());
            }
        }

        String nextRowsSignature = rowsSignature.toString();
        if (!nextRowsSignature.equals(smartFarmingRowsSignature))
        {
            smartFarmingRowsSignature = nextRowsSignature;
            smartFarmingList.removeAll();

            List<FarmingPatchSnapshot> routePreview = new ArrayList<>();
            int trackerOnly = 0;
            for (FarmingPatchSnapshot patch : visiblePatches)
            {
                String accessBlock = plugin.getFarmingAccessBlockReason(patch);
                if (!plugin.isFarmingPatchIncluded(patch) || accessBlock != null)
                {
                    continue;
                }
                if (patch.getDestination() == null)
                {
                    trackerOnly++;
                    continue;
                }
                routePreview.add(patch);
            }

            final int previewLimit = mixed ? routePreview.size() : 4;
            int shown = Math.min(previewLimit, routePreview.size());
            for (int i = 0; i < shown; i++)
            {
                if (mixed && i>0 && i==tripLength)
                {
                    smartFarmingList.add(wrappedText("BANK · repack before continuing",GOLD,CompanionTheme.LABEL));
                    smartFarmingList.add(Box.createVerticalStrut(5));
                }
                FarmingPatchSnapshot patch = routePreview.get(i);
                String typeSuffix = preset.isCombined() ? " • " + plugin.getFarmingTabLabel(patch.getTab()) : "";
                String line = patch.getTitle() + typeSuffix + " — " + compactFarmingAction(patch);
                smartFarmingList.add(wrappedText(line, farmingPatchColor(patch), CompanionTheme.BODY));
                smartFarmingList.add(Box.createVerticalStrut(2));
            }

            if (routePreview.size() > shown)
            {
                smartFarmingList.add(wrappedText("+" + (routePreview.size() - shown)
                    + " more route stop" + (routePreview.size() - shown == 1 ? "" : "s"),
                    MUTED, CompanionTheme.BODY));
            }
            if (trackerOnly > 0)
            {
                smartFarmingList.add(Box.createVerticalStrut(3));
                smartFarmingList.add(wrappedText(trackerOnly + " tracker-only location"
                    + (trackerOnly == 1 ? "" : "s") + " not included in Guide route",
                    MUTED, CompanionTheme.BODY));
            }
            if (routePreview.isEmpty())
            {
                smartFarmingList.add(emptyMessage(actionable == 0
                    ? "No patches need a routed visit right now."
                    : "No currently actionable patches have a verified route."));
            }
            smartFarmingList.revalidate();
            smartFarmingList.repaint();
        }

        LazyFarming.Plan portion=mixed && routeActive && !banking && lazyPlan!=null
            ? lazyPlan.first(tripLength) : lazyPlan;
        currentFarmingRunPrep = trip!=null ? trip.prep : lazy ? (portion==null ? null : plugin.lazyPrep(portion))
            : plugin.getFarmingRunPrep(preset, patches, includeEmpty);
        livePack=trip!=null ? trip.pack : plugin.farmPacking(currentFarmingRunPrep);
        plugin.syncFarmingPrepFocus(currentFarmingRunPrep, livePack);
        updateFarmingRunPrep(currentFarmingRunPrep,banking);
        tripHint.setVisible(trip!=null);
        if (trip!=null)
        {
            if (livePack.ready() && trip.freeUp==0) setTextIfChanged(smartPrepSummary,"Trip packed · ready to "+(banking ? "resume" : "depart"));
            else if (livePack.complete<livePack.required && !livePack.unknown)
                setTextIfChanged(smartPrepSummary,livePack.complete+" / "+livePack.required+" essentials packed");
            setTextIfChanged(tripHint,trip.spaceHint());
            tripHint.setForeground(trip.freeUp>0 ? GOLD : MUTED);
        }

        boolean packed=livePack!=null && livePack.ready();
        if (routeActive && !banking)
        {
            packNote.setVisible(false);
            packedBar.setVisible(true);
            packedBar.setMaximum(run.getStops().size());
            packedBar.setValue(run.getCurrentIndex());
            int index=run.getCurrentIndex()+1;
            String next=index<run.getStops().size() ? "Next: "+run.getStops().get(index).getTitle() : "Final stop";
            if (run.bankNext()) next="Next: bank, then "+run.getStops().get(index).getTitle();
            setTextIfChanged(smartPrepSummary,next+(run.getSkipped()>0 ? " · "+run.getSkipped()+" skipped" : ""));
            smartPrepSummary.setForeground(MUTED);
            smartPrepMissingSummary.setVisible(false);
        }
        smartGuideButton.setToolTipText("Start even if not packed, or stop this route. All actions are manual.");
        smartGuideButton.setText(banking ? "Resume" : routeActive ? "Stop route" : lazy ? packed ? "Depart" : "Start run" : "Guide run");
        boolean readyToGo=(!routeActive || banking) && packed && (trip==null || trip.freeUp==0);
        smartGuideButton.setBackground(readyToGo ? CompanionTheme.ACTIVE : CompanionTheme.CONTROL);
        smartGuideButton.setForeground(readyToGo ? GREEN : Color.WHITE);
        bankMode.setEnabled(plugin.isFarmingPrepFocusActive() || (lazyPlan!=null && routable>0));
        bankMode.setText(plugin.isFarmingPrepFocusActive() ? "End prep" : "Prepare run");
        smartSkipButton.setEnabled(routeActive);
        com.ironassistant.routines.FarmStep step=plugin.getActiveFarmStep();
        smartSkipButton.setToolTipText(banking ? "End this run" : "Advance without changing the patch record.");
        smartSkipButton.setText(banking ? "Stop run" : routeActive && step!=null && step.done ? "Next stop" : "Skip stop");
        smartGuideButton.setEnabled(routeActive || routable > 0);
        smartIncludeEmpty.setEnabled(!routeActive);

        FarmingPatchSnapshot recommendationPatch = routeActive ? run.getCurrentStop() : null;
        if (recommendationPatch == null)
        {
            for (FarmingPatchSnapshot patch : patches)
            {
                if (patch.isActionable(includeEmpty) && plugin.isFarmingPatchIncluded(patch)
                    && plugin.getFarmingAccessBlockReason(patch) == null && patch.getDestination() != null)
                {
                    recommendationPatch = patch;
                    break;
                }
            }
        }
        Tab fallbackTab = preset.getTabs().isEmpty() ? null : preset.getTabs().get(0);
        currentSmartPlantingRecommendation = recommendationPatch == null
            ? plugin.getPlantingRecommendation(fallbackTab) : plugin.getPlantingRecommendation(recommendationPatch);
        updatePlantingRecommendationText(currentSmartPlantingRecommendation);
        if (lazyPlan!=null)
        {
            StringBuilder lines=new StringBuilder();
            if (mixed) lines.append(routeActive ? "Remaining · " : "Whole route · ").append(cropCounts(lazyPlan)).append("\n");
            for (FarmingPlantingAssignment a:lazyPlan.assignments)
                if (a.getQuantity()>0 && !a.getPlantingItem().isEmpty())
                    lines.append(a.getPatchTitle()).append(": ").append(a.getQuantity()).append(" × ")
                        .append(a.getPlantingItem()).append(a.isContractReserved() ? " · contract" : "").append("\n");
            setTextIfChanged(smartPlantingRecommendation,lines.length()==0 ? "No planting scheduled." : lines.toString().trim());
        }
        smartNerButton.setVisible(lazyPlan==null);

        if (banking)
        {
            setTextIfChanged(smartFarmingStatus,"Bank · trip "+run.getTripNumber()+" · "+run.getRemainingCount()+" left");
            setTextIfChanged(smartNextAction,trip==null ? "Checking supplies…" :
                readyToGo ? "Next: "+run.getCurrentStop().getTitle() :
                "Restock for "+trip.count+" stop"+(trip.count==1 ? "" : "s")+"\nNext: "+run.getCurrentStop().getTitle());
            smartNextAction.setForeground(readyToGo ? GREEN : GOLD);
            smartGuideButton.setEnabled(trip!=null && trip.freeUp==0 && livePack.complete==livePack.required);
            smartGuideButton.setToolTipText("Resume with supplies or use ••• → Leave early.");
        }
        else if (routeActive && run.getCurrentStop() != null)
        {
            FarmingPatchSnapshot next = run.getCurrentStop();
            setTextIfChanged(smartFarmingStatus, "Stop " + (run.getCurrentIndex() + 1) + " of " + run.getStops().size()
                + " · " + next.getTitle() + (mixed ? " · "+plugin.getFarmingTabLabel(next.getTab()) : ""));
            String action = actionText(next);
            if (next.getState() != FarmingPatchSnapshot.State.DISEASED && currentSmartPlantingRecommendation != null
                && currentSmartPlantingRecommendation.hasOwnedChoiceAvailable())
                action += "\nSuggested: " + currentSmartPlantingRecommendation.getSeedName();
            String guide=plugin.getFarmingStep();
            setTextIfChanged(smartNextAction, guide!=null && !guide.isEmpty() ? guide : action.substring(0, 1).toUpperCase(Locale.ROOT) + action.substring(1));
            smartNextAction.setForeground(GREEN);
        }
        else if (lazy)
        {
            boolean available=lazyPlan!=null && !lazyPlan.stops.isEmpty();
            setTextIfChanged(smartFarmingStatus, lazyPlan==null ? "Waiting for account data" :
                available ? lazyPlan.summary() : "No eligible stops");
            String reason=lazyPlan==null ? "Refresh your plan." : available ? lazyPlan.reason()
                : !mixed && lazyPlan.focus==LazyFarming.Focus.CONTRACT ? plugin.getFarmingContractSummary() : "Nothing to visit now.";
            if (mixed && available && trip!=null)
                reason=trip.freeUp>0 ? "Make room for the first stop" : trip.split
                    ? "Pack for "+trip.count+(trip.count==1 ? " stop" : " stops")+", then bank" : "One trip · "+cropCounts(lazyPlan);
            if (run!=null) reason="Starting replaces "+run.getRunLabel()+".";
            else if (!available && lazyPlan!=null && (mixed || lazyPlan.focus!=LazyFarming.Focus.CONTRACT))
            {
                String eta=nextReadyForPreset(preset);
                if (!eta.isBlank()) reason=eta;
            }
            else if (lazyPlan!=null && !plugin.isTimeTrackingActive()) reason="Saved data · enable Time Tracking";
            setTextIfChanged(smartNextAction,reason);
            smartNextAction.setForeground(available ? GREEN : MUTED);
            smartGuideButton.setEnabled(available && (!mixed || trip!=null && trip.freeUp==0));
        }
        else
        {
            setTextIfChanged(smartFarmingStatus, routable + " stop" + (routable == 1 ? "" : "s") + " ready" + (growing > 0 ? " · " + growing + " growing" : "")
                + (unknown > 0 ? " · " + unknown + " unknown" : ""));
            String nextReady = nextReadyForPreset(preset);
            String instruction = routable > 0 ? "Check supplies, then Guide run."
                : unknown > 0 ? "Visit unknown patches to update their state."
                : actionable > 0 ? "Check Locations for excluded, locked or unmapped patches."
                : "Nothing to visit now." + (nextReady.isEmpty() ? "" : "\n" + nextReady);
            if (run != null) instruction = run.getRunLabel() + " is active. Starting this circuit replaces it.\n" + instruction;
            setTextIfChanged(smartNextAction, instruction);
            smartNextAction.setForeground(routable > 0 ? GREEN : MUTED);
        }
        int trackerOnly = Math.max(0, actionable - routable - excludedLocations - locked);
        setTextIfChanged(smartRunNotes, excludedLocations + " excluded · " + locked + " locked · " + trackerOnly + " tracker-only."
            + (unknown > 0 ? " Unknown patches are not assumed ready." : ""));
    }

    private static String cropCounts(LazyFarming.Plan plan)
    {
        int herbs=0, fruit=0;
        for (FarmingPatchSnapshot p:plan.stops)
        {
            if (p.getTab()==Tab.HERB) herbs++;
            if (p.getTab()==Tab.FRUIT_TREE) fruit++;
        }
        int trees=plan.stops.size()-herbs-fruit;
        List<String> counts=new ArrayList<>();
        if (trees>0) counts.add(trees+(trees==1 ? " tree" : " trees"));
        if (herbs>0) counts.add(herbs+(herbs==1 ? " herb" : " herbs"));
        if (fruit>0) counts.add(fruit+" fruit");
        return String.join(" · ",counts);
    }

    private String nextReadyForPreset(FarmingRunPreset preset)
    {
        if (preset == null) return "";
        long now = System.currentTimeMillis();
        long earliest = Long.MAX_VALUE;
        String label = "";
        for (FarmingTimerSummary summary : currentFarmingSummaries)
        {
            if (summary == null || summary.getState() != FarmingTimerSummary.State.GROWING
                || summary.getReadyAtMillis() <= now)
            {
                continue;
            }
            boolean selected = false;
            for (Tab tab : preset.getTabs())
            {
                if (plugin.getFarmingTabLabel(tab).equals(summary.getLabel()))
                {
                    selected = true;
                    break;
                }
            }
            if (selected && summary.getReadyAtMillis() < earliest)
            {
                earliest = summary.getReadyAtMillis();
                label = summary.getLabel();
            }
        }
        if (earliest == Long.MAX_VALUE) return "";
        long minutes = Math.max(1L, (earliest - now + 59999L) / 60000L);
        if (minutes >= 1440L)
        {
            return "Next ready: " + label + " in " + (minutes / 1440L) + "d " + ((minutes % 1440L) / 60L) + "h";
        }
        if (minutes >= 60L)
        {
            return "Next ready: " + label + " in " + (minutes / 60L) + "h " + (minutes % 60L) + "m";
        }
        return "Next ready: " + label + " in " + minutes + "m";
    }

    private void refreshSmartFarmingLocations(FarmingRunPreset preset, List<FarmingPatchSnapshot> patches)
    {
        StringBuilder signature = new StringBuilder(preset == null ? "" : preset.getId());
        if (patches != null)
        {
            for (FarmingPatchSnapshot patch : patches)
            {
                signature.append('|').append(com.ironassistant.routines.FarmingLocationPreferenceService.key(patch))
                    .append(':').append(plugin.isFarmingPatchIncluded(patch))
                    .append(':').append(plugin.getFarmingAccessBlockReason(patch))
                    .append(':').append(patch.getDestination());
            }
        }

        String nextSignature = signature.toString();
        if (nextSignature.equals(smartLocationRowsSignature))
        {
            return;
        }
        smartLocationRowsSignature = nextSignature;
        smartLocationList.removeAll();

        if (patches == null || patches.isEmpty())
        {
            smartLocationList.add(emptyMessage("No Farming locations are available for this run yet."));
        }
        else
        {
            for (FarmingPatchSnapshot patch : patches)
            {
                boolean included = plugin.isFarmingPatchIncluded(patch);
                String accessBlock = plugin.getFarmingAccessBlockReason(patch);
                String typeSuffix = preset != null && preset.isCombined()
                    ? " • " + plugin.getFarmingTabLabel(patch.getTab()) : "";

                JCheckBox includeLocation = new JCheckBox("", included);
                includeLocation.setOpaque(false);
                includeLocation.setForeground(included ? CompanionTheme.MUTED : GOLD);
                includeLocation.setFont(CompanionTheme.BODY);
                includeLocation.setAlignmentX(Component.LEFT_ALIGNMENT);
                includeLocation.setToolTipText("Saved per account. Unchecked locations are skipped by Smart Run routing and Run Prep.");
                includeLocation.addActionListener(e ->
                {
                    plugin.setFarmingPatchIncluded(patch, includeLocation.isSelected());
                    SwingUtilities.invokeLater(() -> refreshSmartFarmingRun());
                });
                includeLocation.getAccessibleContext().setAccessibleName(patch.getTitle() + typeSuffix);
                JPanel row = new JPanel(new BorderLayout(2, 0));
                row.setOpaque(false);
                JTextArea label = wrappedText(patch.getTitle() + typeSuffix,
                    included ? CompanionTheme.MUTED : GOLD, CompanionTheme.BODY);
                label.addMouseListener(new MouseAdapter()
                {
                    @Override public void mouseClicked(MouseEvent e) { includeLocation.doClick(0); }
                });
                row.add(includeLocation, BorderLayout.WEST);
                row.add(label, BorderLayout.CENTER);
                smartLocationList.add(row);

                String note;
                if (accessBlock != null)
                {
                    note = "Locked: " + accessBlock;
                }
                else if (patch.getDestination() == null)
                {
                    note = "Tracker only • exact route not verified yet";
                }
                else
                {
                    note = "";
                }
                if (!note.isEmpty()) smartLocationList.add(wrappedText(note, MUTED, CompanionTheme.BODY));
                smartLocationList.add(Box.createVerticalStrut(3));
            }
        }

        smartLocationList.revalidate();
        smartLocationList.repaint();
    }

    private void renderPacking(JPanel list,boolean remainingOnly)
    {
        list.removeAll();
        if (livePack==null) return;
        boolean optional=false;
        for (int i=0;i<2;i++) for (FarmPacking.Line item:livePack.lines)
        {
            if (item.required!=(i==0) || remainingOnly && (!item.required || item.held && !item.check)) continue;
            if (!item.required && !optional)
            {
                optional=true;
                list.add(wrappedText("OPTIONAL",GOLD,CompanionTheme.LABEL));
                list.add(Box.createVerticalStrut(5));
            }
            list.add(wrappedText(item.name+(item.payment && trip!=null && trip.paymentSlots>0 && !item.held
                ? " (noted)" : ""),Color.WHITE,CompanionTheme.LABEL));
            JTextArea status=wrappedText(item.label(),item.check || !item.held ? GOLD : GREEN,CompanionTheme.BODY);
            status.setToolTipText("Bank: "+item.bank+" · Group: "+item.group+" (last scan)");
            list.add(status);
            list.add(Box.createVerticalStrut(6));
        }
        list.revalidate();
        list.repaint();
    }

    private void updateFarmingRunPrep(FarmingRunPrep prep,boolean banking)
    {
        FarmingRunPreset circuit=selectedSmartFarmingPreset();
        boolean mixed=circuit!=null && circuit.isTreesAndHerbs();
        updateFarmingProtection(prep == null ? null : prep.getProtectionPlan(),mixed);
        boolean packing=livePack!=null && prep!=null && prep.getActionablePatches()>0;
        boolean preparing=packing && (banking || plugin.isFarmingPrepFocusActive());
        packedBar.setVisible(packing && livePack.required>0);
        packNote.setVisible(packing && livePack.optionalShort>0);
        packNow.setVisible(preparing);
        if (packing)
        {
            packedBar.setMaximum(Math.max(1,livePack.required));
            packedBar.setValue(livePack.complete);
            setTextIfChanged(packNote,livePack.protectionNote());
            if (preparing && !packNowKey.equals(livePack.signature))
            {
                packNowKey=livePack.signature;
                renderPacking(packNow,true);
            }
        }
        smartOverlayToggle.setSelected(plugin.isFarmingRunOverlayEnabled());
        if (prep == null || prep.getUnlockedMappedPatches() == 0)
        {
            FarmingRunPreset selected=selectedSmartFarmingPreset();
            setTextIfChanged(smartPrepSummary, selected!=null && LazyFarming.ID.equals(selected.getId()) ? "" : "No unlocked patches in this run have verified route points yet.");
            smartPrepSummary.setForeground(MUTED);
            setTextIfChanged(smartPrepMissingSummary, "");
            smartPrepMissingSummary.setVisible(false);
            smartPrepFocusButton.setEnabled(false);
            if (!smartPrepRowsSignature.isEmpty())
            {
                smartPrepRowsSignature = "";
                smartPrepList.removeAll();
                smartPrepList.revalidate();
                smartPrepList.repaint();
            }
            return;
        }

        boolean usingFullCircuitFallback = prep.getActionablePatches() == 0
            && prep.getPlanningPatches() == prep.getUnlockedMappedPatches();
        String prepSummary = usingFullCircuitFallback
            ? "Planning ahead · no stops ready"
            : prep.getPlanningPatches() + " stop" + (prep.getPlanningPatches() == 1 ? "" : "s") + " planned now";
        setTextIfChanged(smartPrepSummary, packing ? livePack.summary() : prepSummary);
        smartPrepSummary.setForeground(MUTED);

        String missingSummary = buildFarmingPrepMissingSummary(prep);
        setTextIfChanged(smartPrepMissingSummary, missingSummary);
        smartPrepMissingSummary.setVisible(!packing);
        smartPrepMissingSummary.setForeground(prep.isReady() ? GREEN : GOLD);
        if (packing)
        {
            smartPrepSummary.setForeground(livePack.ready() ? GREEN : MUTED);
            String packingKey=livePack.signature+"|"+(trip!=null && trip.paymentSlots>0);
            if (!packingKey.equals(smartPrepRowsSignature))
            {
                smartPrepRowsSignature=packingKey;
                renderPacking(smartPrepList,false);
            }
            smartPrepFocusButton.setEnabled(!prep.getItems().isEmpty());
            smartPrepFocusButton.setText(preparing ? "End prep" : "Prepare run");
            return;
        }

        StringBuilder signature = new StringBuilder();
        signature.append(prep.getContractSummary()).append('|');
        for (FarmingRunPrepItem item : prep.getItems())
        {
            signature.append(item.getName()).append(':').append(item.getNeeded()).append(':')
                .append(item.getAvailable()).append(':').append(item.isRequired()).append(':')
                .append(item.getNote()).append('|');
        }
        String nextSignature = signature.toString();
        if (!nextSignature.equals(smartPrepRowsSignature))
        {
            smartPrepRowsSignature = nextSignature;
            smartPrepList.removeAll();
            List<FarmingRunPrepItem> essentials = new ArrayList<>();
            List<FarmingRunPrepItem> planting = new ArrayList<>();
            List<FarmingRunPrepItem> travel = new ArrayList<>();
            for (FarmingRunPrepItem item : prep.getItems())
            {
                if (item.getNote().startsWith("Optional protection payment")) continue;
                if (isTravelPrepItem(item))
                {
                    travel.add(item);
                }
                else if (isPlantingPrepItem(item))
                {
                    planting.add(item);
                }
                else
                {
                    essentials.add(item);
                }
            }
            addFarmingPrepGroup(smartPrepList, "Tools & compost", essentials);
            addFarmingPrepGroup(smartPrepList, "Planting stock", planting);
            addFarmingPrepGroup(smartPrepList, "Travel shortcuts", travel);
            smartPrepList.revalidate();
            smartPrepList.repaint();
        }

        smartPrepFocusButton.setEnabled(!prep.getItems().isEmpty());
        smartPrepFocusButton.setText(plugin.isFarmingPrepFocusActive() ? "Clear prep highlights" : "Highlight prep items");
    }

    private String buildFarmingPrepMissingSummary(FarmingRunPrep prep)
    {
        if (prep == null)
        {
            return "";
        }

        int seedPatchShortage = 0;
        int saplingPatchShortage = 0;
        int plantingPatchShortage = 0;
        List<String> missing = new ArrayList<>();

        for (FarmingRunPrepItem item : prep.getItems())
        {
            if (item == null || !item.isRequired() || item.isReady())
            {
                continue;
            }

            String name = item.getName() == null ? "" : item.getName();
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.startsWith("more seeds needed"))
            {
                seedPatchShortage += item.getNeeded();
                continue;
            }
            if (lower.startsWith("more saplings needed"))
            {
                saplingPatchShortage += item.getNeeded();
                continue;
            }
            if (lower.startsWith("more planting supplies"))
            {
                plantingPatchShortage += item.getNeeded();
                continue;
            }

            int shortage = item.getNeeded() > 0
                ? Math.max(1, item.getNeeded() - item.getAvailable()) : 1;
            String label = name;
            if (lower.startsWith("save for contract:"))
            {
                label = name.substring("Save for contract:".length()).trim() + " (contract)";
            }
            missing.add(label + (item.getNeeded() > 0 ? " ×" + shortage : ""));
        }

        if (seedPatchShortage > 0)
        {
            missing.add("Seeds for " + seedPatchShortage + " patch" + (seedPatchShortage == 1 ? "" : "es"));
        }
        if (saplingPatchShortage > 0)
        {
            missing.add("Saplings for " + saplingPatchShortage + " patch" + (saplingPatchShortage == 1 ? "" : "es"));
        }
        if (plantingPatchShortage > 0)
        {
            missing.add("Planting stock for " + plantingPatchShortage + " patch" + (plantingPatchShortage == 1 ? "" : "es"));
        }

        if (missing.isEmpty())
        {
            return "Supplies detected in scanned items. Pack them before leaving.";
        }

        int visible = Math.min(3, missing.size());
        StringBuilder out = new StringBuilder("Still needed:");
        for (int i = 0; i < visible; i++)
        {
            out.append("\n• ").append(missing.get(i));
        }
        if (missing.size() > visible)
        {
            out.append("\n+").append(missing.size() - visible).append(" more in Packing list");
        }
        return out.toString();
    }

    private static boolean isTravelPrepItem(FarmingRunPrepItem item)
    {
        if (item == null) return false;
        String note = item.getNote() == null ? "" : item.getNote().toLowerCase(Locale.ROOT);
        String name = item.getName() == null ? "" : item.getName().toLowerCase(Locale.ROOT);
        return note.startsWith("optional shortcut")
            || name.equals("stony basalt") || name.equals("icy basalt")
            || name.equals("ectophial") || name.equals("skills necklace");
    }

    private static boolean isPlantingPrepItem(FarmingRunPrepItem item)
    {
        if (item == null) return false;
        String name = item.getName() == null ? "" : item.getName().toLowerCase(Locale.ROOT);
        String note = item.getNote() == null ? "" : item.getNote().toLowerCase(Locale.ROOT);
        return name.startsWith("more seeds") || name.startsWith("more saplings")
            || name.startsWith("more planting supplies") || name.startsWith("save for contract:")
            || note.startsWith("covers ") || note.contains("turn it into") || note.contains("raw seed");
    }

    private void addFarmingPrepGroup(JPanel parent, String heading, List<FarmingRunPrepItem> items)
    {
        if (parent == null || items == null || items.isEmpty())
        {
            return;
        }

        JLabel group = new JLabel(heading);
        group.setForeground(Color.WHITE);
        group.setFont(CompanionTheme.TITLE);
        group.setAlignmentX(Component.LEFT_ALIGNMENT);
        parent.add(group);
        parent.add(Box.createVerticalStrut(2));

        int seedPatchShortage = 0;
        int saplingPatchShortage = 0;
        int plantingPatchShortage = 0;
        for (FarmingRunPrepItem item : items)
        {
            String lower = item.getName() == null ? "" : item.getName().toLowerCase(Locale.ROOT);
            if (lower.startsWith("more seeds needed"))
            {
                seedPatchShortage += item.getNeeded();
                continue;
            }
            if (lower.startsWith("more saplings needed"))
            {
                saplingPatchShortage += item.getNeeded();
                continue;
            }
            if (lower.startsWith("more planting supplies"))
            {
                plantingPatchShortage += item.getNeeded();
                continue;
            }

            addSupplyRow(parent, item.getName(), item.getNeeded(), item.getAvailable(), item.isRequired(), item.getNote());
        }

        if (seedPatchShortage > 0)
        {
            parent.add(wrappedText("⚠ More seeds needed • " + seedPatchShortage + " patch"
                + (seedPatchShortage == 1 ? "" : "es") + " still uncovered", GOLD, CompanionTheme.BODY));
            parent.add(Box.createVerticalStrut(2));
        }
        if (saplingPatchShortage > 0)
        {
            parent.add(wrappedText("⚠ More saplings needed • " + saplingPatchShortage + " patch"
                + (saplingPatchShortage == 1 ? "" : "es") + " still uncovered", GOLD, CompanionTheme.BODY));
            parent.add(Box.createVerticalStrut(2));
        }
        if (plantingPatchShortage > 0)
        {
            parent.add(wrappedText("⚠ More planting stock needed • " + plantingPatchShortage + " patch"
                + (plantingPatchShortage == 1 ? "" : "es") + " still uncovered", GOLD, CompanionTheme.BODY));
            parent.add(Box.createVerticalStrut(2));
        }
        parent.add(Box.createVerticalStrut(4));
    }

    private void addSupplyRow(JPanel parent, String name, int needed, int owned, boolean required, String note)
    {
        Color color = needed > owned && required ? GOLD : CompanionTheme.MUTED;
        JTextArea title = wrappedText(name, color, CompanionTheme.TITLE);
        title.setToolTipText(note);
        parent.add(title);
        String quantities = (needed > 0 ? "Pack " + needed + "  ·  " : "") + "Owned " + owned;
        if (needed > owned) quantities += "  ·  Short " + (needed - owned);
        if (!required) quantities += "  ·  Optional";
        parent.add(wrappedText(quantities, needed > owned ? GOLD : GREEN, CompanionTheme.BODY));
        // Keep warnings that change what to pack visible; routine tool explanations are tooltips.
        if (note.contains("Bottomless") || note.contains("contract") || note.contains("Contract") || note.contains("raw seed"))
            parent.add(wrappedText(note, MUTED, CompanionTheme.BODY));
        parent.add(Box.createVerticalStrut(7));
    }

    private void updateFarmingProtection(FarmingProtectionPlan plan,boolean mixed)
    {
        StringBuilder signature = new StringBuilder().append(mixed);
        if (plan != null)
        {
            signature.append(plan.planningAhead).append(':').append(plan.active);
            for (FarmingProtectionPlan.TreeGroup tree : plan.trees)
                signature.append('|').append(tree.payment.crop).append(':').append(tree.trees).append(':').append(tree.missingSaplings);
            for (FarmingProtectionPlan.Total total : plan.totals)
                signature.append('|').append(total.ingredient.itemName).append(':').append(total.needed).append(':').append(total.owned);
        }
        String next = signature.toString();
        if (next.equals(smartProtectionSignature) && smartProtectionList.getComponentCount() > 0) return;
        smartProtectionSignature = next;
        smartProtectionList.removeAll();
        if (plan == null || plan.trees.isEmpty())
        {
            smartProtectionList.add(wrappedText("No tree protection payments in the current planting plan.", MUTED, CompanionTheme.BODY));
        }
        else
        {
            smartProtectionList.add(wrappedText(mixed ? "Protection · this trip" : plan.active ? "Protection · remaining stops" : plan.planningAhead
                ? "Protection · next full circuit" : "Protection · this run", Color.WHITE, CompanionTheme.TITLE));
            smartProtectionList.add(wrappedText("Optional farmer payments for new plantings. Skip payment for trees you keep.", MUTED, CompanionTheme.BODY));
            smartProtectionList.add(Box.createVerticalStrut(6));
            for (FarmingProtectionPlan.TreeGroup tree : plan.trees)
            {
                smartProtectionList.add(wrappedText(tree.payment.crop + " × " + tree.trees, Color.WHITE, CompanionTheme.TITLE));
                String amounts = tree.payment.isFree() ? tree.payment.describe(1)
                    : "Each: " + tree.payment.describe(1) + "\nTotal: " + tree.payment.describe(tree.trees);
                smartProtectionList.add(wrappedText(amounts, CompanionTheme.MUTED, CompanionTheme.BODY));
                if (tree.missingSaplings > 0) smartProtectionList.add(wrappedText("Planned amount · still need " + tree.missingSaplings + (tree.missingSaplings == 1 ? " sapling" : " saplings"), GOLD, CompanionTheme.BODY));
                smartProtectionList.add(Box.createVerticalStrut(7));
            }
            if (!plan.totals.isEmpty())
            {
                smartProtectionList.add(wrappedText("Total protection to pack", Color.WHITE, CompanionTheme.TITLE));
                smartProtectionList.add(wrappedText("Owned includes scanned storage.", MUTED, CompanionTheme.BODY));
                for (FarmingProtectionPlan.Total total : plan.totals)
                    addSupplyRow(smartProtectionList, total.ingredient.label, total.needed, total.owned, false, "");
                if (plan.totals.stream().anyMatch(t -> t.ingredient.basket))
                    smartProtectionList.add(wrappedText("Each full basket holds 5 fruit. Loose fruit and partial baskets do not count.", MUTED, CompanionTheme.BODY));
            }
        }
        smartProtectionList.add(Box.createVerticalStrut(8));
        smartProtectionList.revalidate();
        smartProtectionList.repaint();
    }

    private void updatePlantingRecommendationText(PlantingRecommendation recommendation)
    {
        if (recommendation == null || recommendation.getPreferredSeedName() == null
            || recommendation.getPreferredSeedName().isEmpty())
        {
            String reason = recommendation == null ? "No recommendation is available yet." : recommendation.getReason();
            setTextIfChanged(smartPlantingRecommendation, "Planting suggestion unavailable. " + reason);
            smartPlantingRecommendation.setForeground(MUTED);
            smartNerButton.setEnabled(false);
            return;
        }

        String plantingLine;
        String stockLine;
        if (recommendation.hasOwnedChoiceAvailable())
        {
            String need = recommendation.getSeedsPerPatch() == 1
                ? "1 patch" : recommendation.getSeedsPerPatch() + " seeds/patch";
            plantingLine = "Grow: " + recommendation.getCropName();
            stockLine = recommendation.getSeedName() + " • " + recommendation.getAvailabilityLabel() + " • " + need;
        }
        else
        {
            plantingLine = "Target: " + recommendation.getPreferredCropName();
            stockLine = "Need: " + recommendation.getPreferredSeedName() + " • none detected";
        }

        boolean differentPreferred = recommendation.hasOwnedChoiceAvailable()
            && recommendation.getPreferredSeedName() != null
            && !recommendation.getPreferredSeedName().equalsIgnoreCase(recommendation.getSeedName());
        String preferredLine = differentPreferred ? "\nPreferred later: " + recommendation.getPreferredSeedName() : "";

        setTextIfChanged(smartPlantingRecommendation,
            plantingLine + "\n" + stockLine + preferredLine);
        smartPlantingRecommendation.setForeground(recommendation.hasOwnedChoiceAvailable() ? GREEN : GOLD);
        smartNerButton.setText(recommendation.hasOwnedChoiceAvailable()
            ? "Open best choice in NER" : "Open preferred in NER");
        smartNerButton.setEnabled(recommendation.getNerLookupName() != null && !recommendation.getNerLookupName().isEmpty());
    }

    private static String compactFarmingAction(FarmingPatchSnapshot patch)
    {
        switch (patch.getState())
        {
            case READY:
                if (patch.getTab() == Tab.BUSH) return "harvest";
                if (patch.getTab() == Tab.FRUIT_TREE || patch.getTab() == Tab.SPECIAL) return "harvest / tend";
                return "harvest + replant";
            case DISEASED: return "cure";
            case DEAD: return "clear + replant";
            case EMPTY: return "plant";
            default: return patch.getStateLabel();
        }
    }

    private static String actionText(FarmingPatchSnapshot patch)
    {
        switch (patch.getState())
        {
            case READY:
                if (patch.getTab() == Tab.BUSH) return "harvest berries";
                if (patch.getTab() == Tab.TREE || patch.getTab() == Tab.FRUIT_TREE) return "check health, then harvest or replace tree";
                if (patch.getTab() == Tab.SPECIAL) return "check health or harvest crop";
                return "harvest and replant";
            case DISEASED: return "cure crop";
            case DEAD: return "clear and replant";
            case EMPTY: return "plant patch";
            default: return patch.getStateLabel();
        }
    }

    private static Color farmingPatchColor(FarmingPatchSnapshot patch)
    {
        switch (patch.getState())
        {
            case READY: return GREEN;
            case DISEASED:
            case DEAD: return new Color(230, 105, 95);
            case EMPTY: return GOLD;
            default: return MUTED;
        }
    }

    private JPanel buildContractCard()
    {
        JPanel card = routineCard("Farming contract", "");
        styleWrappedDynamicText(farmingContractLabel, GOLD);
        card.add(farmingContractLabel);
        card.add(Box.createVerticalStrut(4));
        farmingContractGuideButton.setFont(CompanionTheme.BODY);
        farmingContractGuideButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        farmingContractGuideButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        farmingContractGuideButton.addActionListener(e -> plugin.guideFarmingContract());
        card.add(farmingContractGuideButton);
        styleWrappedDynamicText(farmingContractDetailLabel, MUTED);
        JPanel details = new JPanel(new BorderLayout());
        details.setOpaque(false);
        details.add(farmingContractDetailLabel);
        collapsedSections.putIfAbsent("contract-details", true);
        card.add(collapsibleSection("contract-details", "Details", details));
        return card;
    }

    private void openSupplyPlans(String id, String title)
    {
        suppliesReturnToSession = false;
        detailTaskId = null;
        tabs.setSelectedIndex(0);
        supplyPlanner.open(id, title);
        planCards.show(planCenter, "supplies");
    }

    private void openSession()
    {
        detailTaskId = null;
        tabs.setSelectedIndex(0);
        sessionPlanner.open();
        planCards.show(planCenter, "session");
        renderTasks();
    }

    private void openBankedTraining()
    {
        detailTaskId = null;
        tabs.setSelectedIndex(0);
        bankedTraining.open();
        planCards.show(planCenter, "training");
    }

    private void openProduction(SessionPlan.Entry entry)
    {
        productionReturnToTraining = false;
        productionReturnToSession = entry != null;
        detailTaskId = null;
        tabs.setSelectedIndex(0);
        productionPlanner.open(entry);
        planCards.show(planCenter, "production");
    }

    void refreshSession()
    {
        renderTasks();
        if (sessionPlanner != null && (sessionPlanner.isVisible() || plugin.getPlanningProfile() == null)) sessionPlanner.refresh();
    }

    private void openSessionStep(String profile, SessionPlan.Entry entry)
    {
        try
        {
            plugin.requirePlanningProfile(profile);
            if (entry.isProduction()) { openProduction(entry); return; }
            if (entry.isDiary()) { openDiaries(entry.roadmapKey.substring(6)); return; }
            if (entry.isRoadmap()) { openRoadmap(); return; }
            SessionStepStatus state = SessionStepStatus.resolve(entry, plugin.getSessionTasks());
            if (!state.canResume()) { openSession(); return; }
            renderedDetailId = null;
            detailReturnToSlayer = false;
            detailReturnToSession = true;
            detailLoadoutId = entry.combatLoadoutId;
            renderDetail(state.task, state.method == null ? state.task.getDefaultMethod() : state.method);
            planCards.show(planCenter, "detail");
            if (entry.methodId != null && state.method == null) setStatus(state.text);
        }
        catch (RuntimeException ex) { setStatus("Account changed. Reopen your session."); }
    }

    private JPanel buildSessionSummary(String profile, SessionPlan plan)
    {
        SessionPlan.Entry next = plan.entries.get(0);
        JPanel card = section("Your session", next.title);
        if (!next.note.isEmpty()) card.add(wrappedText("Next: " + SessionPlannerPanel.compact(next.note, 90), MUTED, CompanionTheme.BODY));
        if (plan.entries.size() > 1 || next.minutes > 0)
            card.add(wrappedText((next.minutes > 0 ? next.minutes + " min budget" : "Open-ended")
                + (plan.entries.size() > 1 ? " · +" + (plan.entries.size() - 1) + " next" : ""), MUTED, CompanionTheme.BODY));
        SessionStepStatus state = SessionStepStatus.resolve(next, tasks);
        if (!state.canResume() && !next.isCustom())
            card.add(wrappedText("Review this goal in Session", GOLD, CompanionTheme.BODY));
        JPanel actions = new JPanel(new GridLayout(1, 2, 4, 4));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton resume = CompanionTheme.button(next.isProduction() ? "Recipe" : next.isDiary() ? "Diary" : next.isRoadmap() ? "Roadmap" : "Details");
        resume.setFont(CompanionTheme.BODY);
        resume.setEnabled(next.isProduction() || next.isRoadmap() || state.canResume());
        resume.addActionListener(e -> openSessionStep(profile, next));
        actions.add(resume);
        JButton edit = CompanionTheme.button("Edit session");
        edit.setFont(CompanionTheme.BODY);
        edit.addActionListener(e -> openSession());
        actions.add(edit);
        card.add(Box.createVerticalStrut(5));
        card.add(actions);
        card.add(Box.createVerticalStrut(5));
        homeSessionTimer = new SessionTimerControls(plugin, false);
        card.add(homeSessionTimer);
        return card;
    }

    private JPanel buildAutomaticFarmingCard()
    {
        JPanel card = routineCard("Farming Patch Tracker",
            "Live patch states from Time Tracking.");

        styleWrappedDynamicText(farmingSourceLabel, MUTED);
        card.add(farmingSourceLabel);
        card.add(Box.createVerticalStrut(3));

        farmingSummaryList.setLayout(new BoxLayout(farmingSummaryList, BoxLayout.Y_AXIS));
        farmingSummaryList.setOpaque(false);
        farmingSummaryList.setAlignmentX(Component.LEFT_ALIGNMENT);
        farmingSummaryList.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        card.add(farmingSummaryList);
        card.add(Box.createVerticalStrut(8));

        JLabel detailLabel = new JLabel("Patch details");
        detailLabel.setForeground(Color.WHITE);
        detailLabel.setFont(CompanionTheme.TITLE);
        detailLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(detailLabel);
        card.add(Box.createVerticalStrut(4));

        for (Tab tab : farmingTabs)
        {
            farmingCategoryChoice.addItem(plugin.getFarmingTabLabel(tab));
        }
        farmingCategoryChoice.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        farmingCategoryChoice.setAlignmentX(Component.LEFT_ALIGNMENT);
        farmingCategoryChoice.addActionListener(e -> showSelectedFarmingCategory());
        card.add(farmingCategoryChoice);
        card.add(Box.createVerticalStrut(5));

        JPanel actions = new JPanel(new GridLayout(2, 2, 4, 4));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton refresh = CompanionTheme.button("Refresh patches");
        refresh.setFont(CompanionTheme.BODY);
        refresh.setToolTipText("Reload Farming patch states from RuneLite Time Tracking");
        refresh.addActionListener(e ->
        {
            plugin.refreshFarmingHub();
            plugin.updateFarmingDetailPanel(activeFarmingPanel);
        });
        actions.add(refresh);
        JButton wiki = CompanionTheme.button("Farming Wiki");
        wiki.setFont(CompanionTheme.BODY);
        wiki.addActionListener(e -> plugin.openWikiUrl("https://oldschool.runescape.wiki/w/Farming", "Farming"));
        actions.add(wiki);
        JButton contractsWiki = CompanionTheme.button("Contracts Wiki");
        contractsWiki.setFont(CompanionTheme.BODY);
        contractsWiki.addActionListener(e -> plugin.openWikiUrl("https://oldschool.runescape.wiki/w/Farming_contracts", "Farming contracts"));
        actions.add(contractsWiki);
        card.add(actions);
        card.add(Box.createVerticalStrut(7));

        farmingDetailHolder.setOpaque(false);
        farmingDetailHolder.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, CompanionTheme.EDGE),
            BorderFactory.createEmptyBorder(5, 0, 0, 0)));
        farmingDetailHolder.setAlignmentX(Component.LEFT_ALIGNMENT);
        farmingDetailHolder.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        card.add(farmingDetailHolder);

        if (farmingTabs.length > 0)
        {
            showSelectedFarmingCategory();
        }
        return card;
    }

    private void showSelectedFarmingCategory()
    {
        int index = farmingCategoryChoice.getSelectedIndex();
        if (index < 0 || index >= farmingTabs.length)
        {
            return;
        }
        try
        {
            activeFarmingPanel = plugin.createFarmingDetailPanel(farmingTabs[index]);
            farmingDetailHolder.removeAll();
            farmingDetailHolder.add(activeFarmingPanel, BorderLayout.CENTER);
        }
        catch (RuntimeException ex)
        {
            activeFarmingPanel = null;
            farmingDetailHolder.removeAll();
            farmingDetailHolder.add(emptyMessage("Unable to open RuneLite's Farming tracker for this category. Press Refresh patches and make sure RuneLite Time Tracking is enabled."), BorderLayout.CENTER);
        }
        farmingDetailHolder.revalidate();
        farmingDetailHolder.repaint();
    }

    void farmingChanged()
    {
        lastFarmingUiRefreshAt=System.currentTimeMillis();
        if (tabs.getSelectedIndex()==1 || plugin.isFarmingPrepFocusActive()) refreshFarmingHub();
    }

    public void refreshFarmingHub()
    {
        lastFarmingUiRefreshAt = System.currentTimeMillis();
        boolean live = plugin.isTimeTrackingActive();
        setTextIfChanged(farmingSourceLabel, live
            ? "RuneLite Time Tracking: live ✓"
            : "Last saved Farming data shown. Enable RuneLite Time Tracking for live updates.");
        farmingSourceLabel.setForeground(live ? GREEN : GOLD);
        setTextIfChanged(farmingContractLabel, plugin.getFarmingContractSummary());
        setTextIfChanged(farmingContractDetailLabel, plugin.getFarmingContractDetail());
        farmingContractGuideButton.setText(plugin.getFarmingContractActionLabel());
        farmingContractGuideButton.setEnabled(plugin.isFarmingContractKnown());

        long now = System.currentTimeMillis();
        List<FarmingTimerSummary> farmingSummaries = plugin.getFarmingSummaries();
        currentFarmingSummaries = farmingSummaries;
        StringBuilder summarySignatureBuilder = new StringBuilder();
        for (FarmingTimerSummary summary : farmingSummaries)
        {
            summarySignatureBuilder.append(summary.getLabel()).append(':')
                .append(formatFarmingSummary(summary, now)).append(':').append(summary.getState()).append('|');
        }
        String nextSummarySignature = summarySignatureBuilder.toString();
        if (!nextSummarySignature.equals(farmingSummarySignature))
        {
            farmingSummarySignature = nextSummarySignature;
            farmingSummaryList.removeAll();
            for (FarmingTimerSummary summary : farmingSummaries)
            {
            JPanel row = new JPanel(new BorderLayout(5, 0));
            row.setOpaque(false);
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));

            JLabel name = new JLabel(summary.getLabel());
            name.setForeground(CompanionTheme.MUTED);
            name.setFont(CompanionTheme.BODY);
            row.add(name, BorderLayout.WEST);

            JLabel value = new JLabel(formatFarmingSummary(summary, now));
            value.setFont(CompanionTheme.BODY);
            value.setHorizontalAlignment(SwingConstants.RIGHT);
            value.setForeground(farmingSummaryColor(summary));
            row.add(value, BorderLayout.EAST);
                farmingSummaryList.add(row);
                farmingSummaryList.add(Box.createVerticalStrut(2));
            }
            farmingSummaryList.revalidate();
            farmingSummaryList.repaint();
        }

        // Do not tear down/rebuild RuneLite's embedded Farming detail panel on
        // the background timer. It is refreshed explicitly by category changes
        // or the Refresh farming button, which prevents periodic sidebar flicker.
        refreshSmartFarmingRun();
    }

    private static String formatFarmingSummary(FarmingTimerSummary summary, long now)
    {
        switch (summary.getState())
        {
            case READY:
                return "READY";
            case EMPTY:
                return "empty";
            case UNKNOWN:
                return "unknown";
            case GROWING:
                long readyAt = summary.getReadyAtMillis();
                if (readyAt <= 0)
                {
                    return "growing";
                }
                long remaining = readyAt - now;
                if (remaining <= 0)
                {
                    return "READY";
                }
                long mins = (remaining + 59999L) / 60000L;
                if (mins >= 1440L)
                {
                    return (mins / 1440L) + "d " + ((mins % 1440L) / 60L) + "h";
                }
                if (mins >= 60L)
                {
                    return (mins / 60L) + "h " + (mins % 60L) + "m";
                }
                return mins + "m";
            default:
                return "unknown";
        }
    }

    private static Color farmingSummaryColor(FarmingTimerSummary summary)
    {
        switch (summary.getState())
        {
            case READY: return GREEN;
            case GROWING: return GOLD;
            default: return MUTED;
        }
    }

    private JPanel buildBirdhouseRunCard()
    {
        JPanel card = routineCard("Birdhouse Run",
            "Uses RuneLite Time Tracking. The run is ready 50 minutes after your last birdhouse was set.");

        styleTimerLabel(birdhouseTimerLabel);
        card.add(birdhouseTimerLabel);
        card.add(Box.createVerticalStrut(4));

        JPanel actions = new JPanel(new GridLayout(1, 2, 4, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton sync = CompanionTheme.button("Sync timer");
        sync.setFont(CompanionTheme.BODY);
        sync.setToolTipText("Read the latest birdhouse planting time from RuneLite Time Tracking");
        sync.addActionListener(e -> plugin.syncBirdhouseTimer());
        actions.add(sync);

        JButton test = CompanionTheme.button("Test alert");
        test.setFont(CompanionTheme.BODY);
        test.addActionListener(e -> plugin.testBirdhouseAlert());
        actions.add(test);

        card.add(actions);
        card.add(Box.createVerticalStrut(6));
        card.add(wrappedText("Alerts use RuneLite notifications. To mute them, turn off Birdhouse ready alert in Gamerstay settings.",
            MUTED, CompanionTheme.BODY));
        JButton wiki = CompanionTheme.button("OSRS Wiki");
        wiki.setFont(CompanionTheme.BODY);
        wiki.setAlignmentX(Component.LEFT_ALIGNMENT);
        wiki.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        wiki.addActionListener(e -> plugin.openWikiUrl("https://oldschool.runescape.wiki/w/Bird_house_trapping", "birdhouse runs"));
        card.add(wiki);
        return card;
    }

    private JPanel buildHerbRunCard()
    {
        JPanel card = routineCard("Herb run",
            "After you finish planting the herb patches in your route, press Start 80m. This is a simple whole-run reminder; RuneLite Time Tracking remains the better source for individual patch states.");
        styleTimerLabel(herbTimerLabel);
        card.add(herbTimerLabel);
        card.add(Box.createVerticalStrut(6));

        JPanel actions = new JPanel(new GridLayout(1, 3, 4, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton start = CompanionTheme.button("Start 80m");
        start.setFont(CompanionTheme.BODY);
        start.addActionListener(e -> plugin.startHerbTimer());
        actions.add(start);

        JButton clear = CompanionTheme.button("Clear");
        clear.setFont(CompanionTheme.BODY);
        clear.addActionListener(e -> plugin.clearHerbTimer());
        actions.add(clear);

        JButton wiki = CompanionTheme.button("Wiki");
        wiki.setFont(CompanionTheme.BODY);
        wiki.addActionListener(e -> plugin.openWikiUrl("https://oldschool.runescape.wiki/w/Herb_patch", "herb patches"));
        actions.add(wiki);

        card.add(actions);
        return card;
    }

    private JPanel buildTreeRunCard()
    {
        JPanel card = routineCard("Tree / hardwood timer",
            "Choose what you just planted, then start a reminder. This is deliberately explicit so Gamerstay Companion never guesses which crop or patch you used.");

        treeTimerChoice.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        treeTimerChoice.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(treeTimerChoice);
        card.add(Box.createVerticalStrut(5));

        styleTimerLabel(treeTimerLabel);
        card.add(treeTimerLabel);
        card.add(Box.createVerticalStrut(6));

        JPanel actions = new JPanel(new GridLayout(1, 3, 4, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton start = CompanionTheme.button("Start");
        start.setFont(CompanionTheme.BODY);
        start.addActionListener(e -> plugin.startTreeTimer((TreeTimerOption) treeTimerChoice.getSelectedItem()));
        actions.add(start);

        JButton clear = CompanionTheme.button("Clear");
        clear.setFont(CompanionTheme.BODY);
        clear.addActionListener(e -> plugin.clearTreeTimer());
        actions.add(clear);

        JButton wiki = CompanionTheme.button("Wiki");
        wiki.setFont(CompanionTheme.BODY);
        wiki.addActionListener(e -> plugin.openWikiUrl("https://oldschool.runescape.wiki/w/Tree_patch", "tree patches"));
        actions.add(wiki);

        card.add(actions);
        return card;
    }

    private JPanel routineCard(String heading, String explanation)
    {
        return new CollapsibleRunCard(heading, explanation);
    }

    private JPanel collapsibleSection(String key, String heading, JPanel content)
    {
        boolean runSection = key.startsWith("smart-") || key.equals("contract-details");
        boolean column = runSection || key.startsWith("gear-");
        JPanel outer = column ? new RunColumn() : new JPanel();
        if (!column) outer.setLayout(new BoxLayout(outer, BoxLayout.Y_AXIS));
        outer.setOpaque(false);
        outer.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, CompanionTheme.EDGE),
            BorderFactory.createEmptyBorder(6, 0, 0, 0)));
        outer.setAlignmentX(Component.LEFT_ALIGNMENT);
        outer.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        JPanel header = new JPanel(new BorderLayout(4, 0));
        header.setOpaque(false);
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        header.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        JLabel title = new JLabel(heading);
        title.setForeground(Color.WHITE);
        title.setFont(CompanionTheme.TITLE);
        header.add(title, BorderLayout.CENTER);
        JButton toggle = CompanionTheme.button();
        toggle.setFont(CompanionTheme.BODY);
        toggle.setFocusable(false);
        toggle.setPreferredSize(new Dimension(26, 24));
        header.add(toggle, BorderLayout.EAST);
        outer.add(header);
        outer.add(Box.createVerticalStrut(4));
        outer.add(content);

        Runnable refresh = () ->
        {
            boolean collapsed = collapsedSections.getOrDefault(key, false);
            content.setVisible(!collapsed);
            toggle.setText(collapsed ? "▸" : "▾");
            toggle.setToolTipText(collapsed ? "Expand " + heading : "Minimize " + heading);
            outer.revalidate();
            outer.repaint();
        };
        toggle.addActionListener(e ->
        {
            collapsedSections.put(key, !collapsedSections.getOrDefault(key, false));
            if (runSection && runsScroll != null) runsScroll.refresh(refresh, true);
            else refresh.run();
        });
        refresh.run();
        return outer;
    }

    private final class CollapsibleRunCard extends RunColumn
    {
        private final JPanel content = new RunColumn();
        private final JButton toggle = CompanionTheme.button();
        private final String collapseKey;
        private boolean routeAddsToContent;

        private CollapsibleRunCard(String heading, String explanation)
        {
            collapseKey = "run:" + heading;
            setOpaque(true);
            setBackground(CARD);
            setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CompanionTheme.EDGE),
                BorderFactory.createEmptyBorder(7, 6, 7, 6)));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

            JPanel header = new JPanel(new BorderLayout(5, 0));
            header.setOpaque(false);
            header.setAlignmentX(Component.LEFT_ALIGNMENT);
            header.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
            JLabel title = new JLabel(heading);
            title.setForeground(Color.WHITE);
            title.setFont(CompanionTheme.TITLE);
            header.add(title, BorderLayout.CENTER);
            toggle.setFont(CompanionTheme.BODY);
            toggle.setFocusable(false);
            toggle.setPreferredSize(new Dimension(26, 24));
            header.add(toggle, BorderLayout.EAST);
            super.add(header);

            content.setOpaque(false);
            content.setAlignmentX(Component.LEFT_ALIGNMENT);
            content.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
            content.add(Box.createVerticalStrut(4));
            if (explanation != null && !explanation.isEmpty())
            {
                content.add(wrappedText(explanation, CompanionTheme.MUTED, CompanionTheme.BODY));
                content.add(Box.createVerticalStrut(7));
            }
            super.add(content);
            routeAddsToContent = true;

            toggle.addActionListener(e ->
            {
                collapsedRunCards.put(collapseKey, !collapsedRunCards.getOrDefault(collapseKey, false));
                if (runsScroll == null) refreshCollapsedState();
                else runsScroll.refresh(this::refreshCollapsedState, true);
            });
            refreshCollapsedState();
        }

        @Override
        public Component add(Component component)
        {
            if (routeAddsToContent)
            {
                return content.add(component);
            }
            return super.add(component);
        }

        private void refreshCollapsedState()
        {
            boolean collapsed = collapsedRunCards.getOrDefault(collapseKey, false);
            content.setVisible(!collapsed);
            toggle.setText(collapsed ? "▸" : "▾");
            toggle.setToolTipText(collapsed ? "Expand card" : "Minimize card");
            revalidate();
            repaint();
        }
    }

    private static void setTextIfChanged(JTextArea area, String text)
    {
        String next = text == null ? "" : text;
        if (!next.equals(area.getText()))
        {
            area.setText(next);
        }
    }

    private void styleWrappedDynamicText(JTextArea area, Color color)
    {
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setForeground(color);
        area.setFont(CompanionTheme.BODY);
        area.setBorder(BorderFactory.createEmptyBorder());
        area.setAlignmentX(Component.LEFT_ALIGNMENT);
        area.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
    }

    private void styleTimerLabel(JLabel label)
    {
        label.setForeground(GREEN);
        label.setFont(CompanionTheme.TITLE);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
    }

    private JPanel buildQuestPanel()
    {
        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.setBackground(CompanionTheme.BASE);
        roadmapPanel = new RoadmapPanel(plugin);
        questPages.add(roadmapPanel, "roadmap");
        questPages.add(buildQuestItemsPanel(), "items");
        diaryPlanner = new DiaryPlannerPanel(plugin);
        questPages.add(diaryPlanner, "diaries");
        JPanel buttons = new JPanel(new GridLayout(1, 3, 3, 0)); buttons.setOpaque(false);
        JButton roadmap = CompanionTheme.button("Roadmap"), items = CompanionTheme.button("Items"), diaries = CompanionTheme.button("Diaries");
        CompanionTheme.track(questPages, roadmap, items, diaries);
        items.setToolTipText("Quest Items");
        for (JButton button : new JButton[]{roadmap, items, diaries}) button.setMargin(new Insets(3, 2, 3, 2));
        diaries.setFont(CompanionTheme.BODY);
        diaries.addActionListener(e -> openDiaries(null));
        roadmap.setFont(CompanionTheme.BODY); items.setFont(CompanionTheme.BODY);
        roadmap.addActionListener(e -> openRoadmap());
        items.addActionListener(e -> { questCards.show(questPages, "items"); renderQuestItemPlan(); });
        buttons.add(roadmap); buttons.add(items); buttons.add(diaries);
        root.add(buttons, BorderLayout.NORTH); root.add(questPages, BorderLayout.CENTER);
        return root;
    }

    private void openRoadmap()
    {
        questCards.show(questPages, "roadmap"); tabs.setSelectedIndex(2);
        refreshRoadmap(); plugin.requestRoadmap(true);
    }
    private void openSuggestedRoadmap(String id)
    {
        openRoadmap();
        roadmapPanel.findGoal(id);
    }
    private void openDiaries(String id)
    {
        questCards.show(questPages, "diaries"); tabs.setSelectedIndex(2); diaryPlanner.open(id);
    }
    public void refreshDiaries() { if (diaryPlanner != null) diaryPlanner.refresh(); }
    public void refreshRoadmap() { if (roadmapPanel != null) roadmapPanel.refresh(); }
    public void refreshSessionFromPlugin() { refreshSession(); }

    private JPanel buildQuestItemsPanel()
    {
        ViewportWidthPanel body = new ViewportWidthPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(CompanionTheme.BASE);
        body.setBorder(BorderFactory.createEmptyBorder(2, 2, 8, 2));

        body.add(wrappedText("Quest Items", Color.WHITE, CompanionTheme.TITLE));
        body.add(Box.createVerticalStrut(3));
        body.add(wrappedText("Supplies to gather, keep or review across unfinished quests. Quantities cover a whole quest.",
            CompanionTheme.MUTED, CompanionTheme.BODY));
        body.add(Box.createVerticalStrut(8));

        questItemRefreshButton.setFont(CompanionTheme.BODY);
        questItemRefreshButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        questItemRefreshButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        questItemRefreshButton.addActionListener(e -> plugin.refreshQuestItems());
        body.add(questItemRefreshButton);
        body.add(Box.createVerticalStrut(5));

        questItemGroupStorage.setOpaque(false);
        questItemGroupStorage.setFont(CompanionTheme.BODY);
        questItemGroupStorage.setAlignmentX(Component.LEFT_ALIGNMENT);
        questItemGroupStorage.setToolTipText("Use this account's last observed shared stock. Teammates may have used it since; open Group Storage to update it.");
        questItemGroupStorage.addActionListener(e ->
        {
            try { plugin.setQuestGroupStorageIncluded(questItemProfile, questItemGroupStorage.isSelected()); }
            catch (IllegalStateException ex) { setStatus(ex.getMessage()); renderQuestItemPlan(); }
        });
        body.add(questItemGroupStorage);
        body.add(Box.createVerticalStrut(5));

        body.add(wrappedText("Find item or quest", MUTED, CompanionTheme.BODY));
        questItemSearch.setToolTipText("Search every result, including items beyond the first page.");
        questItemSearch.setAlignmentX(Component.LEFT_ALIGNMENT);
        questItemSearch.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        questItemSearch.getDocument().addDocumentListener(new javax.swing.event.DocumentListener()
        {
            public void insertUpdate(javax.swing.event.DocumentEvent event) { changed(); }
            public void removeUpdate(javax.swing.event.DocumentEvent event) { changed(); }
            public void changedUpdate(javax.swing.event.DocumentEvent event) { changed(); }
            private void changed() { questItemLimits.clear(); renderQuestItemPlan(false); }
        });
        body.add(questItemSearch);
        body.add(Box.createVerticalStrut(8));

        questKeepHighlightButton.setFont(CompanionTheme.BODY);
        questKeepHighlightButton.setToolTipText("Mark items you already own that unfinished quests still need. Missing items stay listed below because there is nothing in the bank to mark yet.");
        questKeepHighlightButton.addActionListener(e -> plugin.toggleQuestNeededHighlights());
        questKeepHighlightButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        questKeepHighlightButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, questKeepHighlightButton.getPreferredSize().height));
        body.add(questKeepHighlightButton);
        body.add(Box.createVerticalStrut(4));

        questJunkHighlightButton.setFont(CompanionTheme.BODY);
        questJunkHighlightButton.setToolTipText("Mark audited completed-quest leftovers in the bank with a red X.");
        questJunkHighlightButton.addActionListener(e -> plugin.toggleBankJunkHighlights());
        questJunkHighlightButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        questJunkHighlightButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, questJunkHighlightButton.getPreferredSize().height));
        body.add(questJunkHighlightButton);
        body.add(Box.createVerticalStrut(4));

        JTextArea markLegend = wrappedText("Green ✓ = keep for future quests  •  Red X = audited quest junk", MUTED, CompanionTheme.BODY);
        body.add(markLegend);
        body.add(Box.createVerticalStrut(5));

        JPanel secondaryButtons = new JPanel(new BorderLayout(5, 0));
        secondaryButtons.setOpaque(false);
        secondaryButtons.setAlignmentX(Component.LEFT_ALIGNMENT);
        questClearHighlightButton.setFont(CompanionTheme.BODY);
        questClearHighlightButton.addActionListener(e -> plugin.clearQuestItemHighlights());
        questGuideWikiButton.setFont(CompanionTheme.BODY);
        questGuideWikiButton.addActionListener(e -> plugin.openWikiUrl(
            "https://oldschool.runescape.wiki/w/Optimal_quest_guide/Ironman", "Ironman optimal quest guide"));
        secondaryButtons.add(questClearHighlightButton,BorderLayout.WEST);
        secondaryButtons.add(questGuideWikiButton);
        body.add(secondaryButtons);
        body.add(Box.createVerticalStrut(8));

        styleWrappedDynamicText(questItemSource, MUTED);
        body.add(questItemSource);
        body.add(Box.createVerticalStrut(7));

        questItemList.setLayout(new BoxLayout(questItemList, BoxLayout.Y_AXIS));
        questItemList.setOpaque(false);
        questItemList.setAlignmentX(Component.LEFT_ALIGNMENT);
        questItemList.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        body.add(questItemList);

        collapsedSections.putIfAbsent("quest-next", true);
        collapsedSections.putIfAbsent("quest-grab", false);
        collapsedSections.putIfAbsent("quest-keep", true);
        collapsedSections.putIfAbsent("quest-missing-later", true);
        collapsedSections.putIfAbsent("quest-stockpile", true);
        collapsedSections.putIfAbsent("quest-no-use", false);
        collapsedSections.putIfAbsent("quest-review", true);
        collapsedSections.putIfAbsent("quest-checks", true);
        renderQuestItemPlan();

        questItemScroll = new RefreshScrollPane(body);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(CompanionTheme.BASE);
        root.add(questItemScroll, BorderLayout.CENTER);
        return root;
    }

    public void setQuestItemPlan(QuestItemPlan plan)
    {
        currentQuestItemPlan = plan == null
            ? QuestItemPlan.empty("Quest-item data is not ready yet.") : plan;
        // Ammo changes can also update the inventory scan. Keep the data fresh but
        // do not lay out an offscreen quest catalogue during combat.
        if (tabs.getSelectedIndex()==2 && questItemScroll.getParent().isVisible()) renderQuestItemPlan();
    }

    private void renderQuestItemPlan()
    {
        renderQuestItemPlan(true);
    }

    private void renderQuestItemPlan(boolean preserve)
    {
        if (questItemScroll == null) renderQuestItemContents();
        else questItemScroll.refresh(this::renderQuestItemContents, preserve);
    }

    private void renderQuestItemContents()
    {
        if (questItemList == null)
        {
            return;
        }
        QuestItemPlan plan = currentQuestItemPlan == null
            ? QuestItemPlan.empty("Quest-item data is not ready yet.") : currentQuestItemPlan;
        setTextIfChanged(questItemSource, plan.getSourceStatus());
        questItemProfile = plugin.getPlanningProfile();
        questItemGroupStorage.setEnabled(questItemProfile != null);
        questItemGroupStorage.setSelected(plugin.isQuestGroupStorageIncluded());

        questKeepHighlightButton.setText(plugin.isQuestNeededHighlightActive()
            ? "Unmark needed items" : "Mark needed items");
        questJunkHighlightButton.setText(plugin.isBankJunkHighlightActive()
            ? "Unmark quest junk" : "Mark quest junk");
        questKeepHighlightButton.setEnabled(!plan.getKeep().isEmpty() || plugin.isQuestNeededHighlightActive());
        questJunkHighlightButton.setEnabled(!plan.getNoKnownUse().isEmpty() || plugin.isBankJunkHighlightActive());
        questClearHighlightButton.setVisible(plugin.isQuestNeededHighlightActive() || plugin.isBankJunkHighlightActive());

        questItemList.removeAll();
        String summary = "Missing " + plan.getGrabSoon().size()
            + " • Keep " + plan.getKeep().size()
            + " • Junk " + plan.getNoKnownUse().size();
        questItemList.add(wrappedText(summary, Color.WHITE, CompanionTheme.TITLE));
        questItemList.add(Box.createVerticalStrut(6));

        if (!plan.isCatalogueAvailable())
        {
            questItemList.add(wrappedText("Quest-item advice will appear when account and catalogue data are available.",
                GOLD, CompanionTheme.BODY));
            questItemList.add(Box.createVerticalStrut(6));
        }

        JPanel next = new JPanel();
        next.setLayout(new BoxLayout(next, BoxLayout.Y_AXIS));
        next.setOpaque(false);
        List<String> steps = plan.getNextGuideSteps();
        if (steps.isEmpty())
        {
            next.add(wrappedText("No upcoming Ironman guide steps were resolved yet.", MUTED, CompanionTheme.BODY));
        }
        else
        {
            int shown = Math.min(3, steps.size());
            for (int i = 0; i < shown; i++)
            {
                next.add(wrappedText((i + 1) + ". " + steps.get(i), CompanionTheme.MUTED, CompanionTheme.BODY));
                if (i + 1 < shown) next.add(Box.createVerticalStrut(2));
            }
            if (steps.size() > shown)
            {
                next.add(Box.createVerticalStrut(2));
                next.add(wrappedText("+" + (steps.size() - shown) + " more upcoming guide steps", MUTED, CompanionTheme.BODY));
            }
        }
        questItemList.add(questAdviceSection("quest-grab", "Missing soon", plan.getGrabSoon(), QuestItemAdviceType.GRAB_SOON,
            "No fixed quantities missing for the next few guide entries. Review conditional requirements below."));
        questItemList.add(Box.createVerticalStrut(7));
        questItemList.add(questAdviceSection("quest-checks", "Checks", plan.getChecks(), QuestItemAdviceType.CHECK,
            "No conditional, variable or alternative requirements in this scan."));
        questItemList.add(Box.createVerticalStrut(7));
        questItemList.add(questAdviceSection("quest-no-use", "No known use", plan.getNoKnownUse(), QuestItemAdviceType.NO_KNOWN_USE,
            "No audited quest leftovers with no known use were found. Lower-confidence candidates can still appear under Review cleanup."));
        questItemList.add(Box.createVerticalStrut(7));
        questItemList.add(questAdviceSection("quest-keep", "Keep for quests", plan.getKeep(), QuestItemAdviceType.KEEP,
            "No owned future quest requirements were found."));
        questItemList.add(Box.createVerticalStrut(7));
        questItemList.add(questAdviceSection("quest-stockpile", "Worth stockpiling", plan.getStockpile(), QuestItemAdviceType.STOCKPILE,
            "No current Ironman-guide stockpile callouts."));
        questItemList.add(Box.createVerticalStrut(7));
        questItemList.add(questAdviceSection("quest-missing-later", "Future quest needs", plan.getMissingLater(), QuestItemAdviceType.MISSING_LATER,
            "No additional missing requirements were found for later unfinished quests."));
        questItemList.add(Box.createVerticalStrut(7));
        questItemList.add(questAdviceSection("quest-review", "Review cleanup", plan.getReviewRemove(), QuestItemAdviceType.REVIEW_REMOVE,
            "No cleanup notes needing manual review."));
        questItemList.add(Box.createVerticalStrut(7));
        questItemList.add(collapsibleSection("quest-next", "Upcoming guide quests", next));
        questItemList.add(Box.createVerticalStrut(7));

        questItemList.revalidate();
        questItemList.repaint();
    }

    private JPanel questAdviceSection(String key, String heading, List<QuestItemAdvice> advice,
                                      QuestItemAdviceType type, String emptyText)
    {
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);
        String query = questItemSearch.getText().trim().toLowerCase(java.util.Locale.ROOT);
        List<QuestItemAdvice> matches = new ArrayList<>();
        if (advice != null) for (QuestItemAdvice item : advice)
        {
            String searchable = item.getItemName() + " " + String.join(" ", item.getQuests());
            if (query.isEmpty() || searchable.toLowerCase(java.util.Locale.ROOT).contains(query)) matches.add(item);
        }
        if (matches.isEmpty())
            content.add(wrappedText(query.isEmpty() ? emptyText : "No matching items or quests in this section.", MUTED, CompanionTheme.BODY));
        else
        {
            int limit = questItemLimits.getOrDefault(key, 10);
            int shown = Math.min(limit, matches.size());
            for (int i = 0; i < shown; i++)
            {
                content.add(questAdviceRow(matches.get(i)));
                if (i + 1 < shown) content.add(Box.createVerticalStrut(5));
            }
            if (matches.size() > shown)
            {
                JButton more = CompanionTheme.button("Show " + Math.min(25, matches.size() - shown) + " more (" + (matches.size() - shown) + " remaining)");
                more.setFont(CompanionTheme.BODY);
                more.addActionListener(event -> { questItemLimits.put(key, shown + 25); renderQuestItemPlan(); });
                content.add(Box.createVerticalStrut(4));
                content.add(more);
            }
        }
        String count = query.isEmpty() ? String.valueOf(matches.size()) : matches.size() + "/" + (advice == null ? 0 : advice.size());
        // Search opens matching groups without losing the normal collapsed-section preferences.
        return collapsibleSection(query.isEmpty() ? key : key + "-search", heading + "  " + count, content);
    }

    private JPanel questAdviceRow(QuestItemAdvice advice)
    {
        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        String line;
        Color color;
        switch (advice.getType())
        {
            case CHECK:
                line = "? " + advice.getItemName();
                color = GOLD;
                break;
            case GRAB_SOON:
                line = "⚠ " + advice.getItemName() + " ×" + advice.getMissing()
                    + "  •  have " + advice.getOwned() + "/" + advice.getTarget();
                color = GOLD;
                break;
            case KEEP:
                line = "✓ " + advice.getItemName() + " ×" + advice.getOwned() + "  •  keep";
                color = GREEN;
                break;
            case MISSING_LATER:
                line = "○ " + advice.getItemName() + " ×" + advice.getMissing()
                    + "  •  later";
                color = CompanionTheme.MUTED;
                break;
            case STOCKPILE:
                line = "+ " + advice.getItemName() + " ×" + advice.getMissing()
                    + "  •  target " + advice.getTarget();
                color = CompanionTheme.MUTED;
                break;
            case NO_KNOWN_USE:
                line = "× " + advice.getItemName() + " ×" + advice.getOwned() + "  •  no known use";
                color = MUTED;
                break;
            case REVIEW_REMOVE:
            default:
                line = "? " + advice.getItemName() + " ×" + advice.getOwned() + "  •  review";
                color = MUTED;
                break;
        }
        JTextArea title = wrappedText(line, color, CompanionTheme.BODY);
        title.setToolTipText(advice.getReason());
        row.add(title);

        String quests = compactQuestNames(advice.getQuests());
        if (!quests.isEmpty())
        {
            row.add(Box.createVerticalStrut(1));
            JTextArea questNames = wrappedText(quests, MUTED, CompanionTheme.BODY);
            questNames.setToolTipText(String.join(" • ", advice.getQuests()));
            row.add(questNames);
        }
        if ((advice.getType() == QuestItemAdviceType.STOCKPILE || advice.getType() == QuestItemAdviceType.CHECK) && !advice.getReason().isEmpty())
        {
            row.add(Box.createVerticalStrut(1));
            row.add(wrappedText(advice.getReason(), MUTED, CompanionTheme.BODY));
        }
        if (advice.getType() == QuestItemAdviceType.NO_KNOWN_USE)
        {
            row.setToolTipText("Curated cleanup rule checked against the bundled future-use catalogue. Review other uses before removing; Gamerstay Companion never drops items.");
        }
        else if (advice.getType() == QuestItemAdviceType.REVIEW_REMOVE)
        {
            row.setToolTipText(advice.getReason());
        }
        return row;
    }

    private static String compactQuestNames(List<String> quests)
    {
        if (quests == null || quests.isEmpty()) return "";
        int shown = Math.min(2, quests.size());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < shown; i++)
        {
            if (i > 0) out.append(" • ");
            out.append(quests.get(i));
        }
        if (quests.size() > shown) out.append(" • +").append(quests.size() - shown).append(" more");
        return out.toString();
    }

    private JPanel buildGearPanel()
    {
        RunColumn body = new RunColumn();
        body.setOpaque(true);
        body.setBackground(CompanionTheme.BASE);
        body.setBorder(BorderFactory.createEmptyBorder(2, 2, 8, 2));

        body.add(wrappedText("Gear upgrades", GOLD, CompanionTheme.TITLE.deriveFont(15f)));
        body.add(Box.createVerticalStrut(8));

        gearStyleChoice.setFont(CompanionTheme.BODY);
        gearStyleChoice.setAlignmentX(Component.LEFT_ALIGNMENT);
        gearStyleChoice.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        gearStyleChoice.addActionListener(e ->
        {
            plugin.updateGearHighlightStyle((GearStyle) gearStyleChoice.getSelectedItem());
            renderGearPlan();
        });
        body.add(gearStyleChoice);
        body.add(Box.createVerticalStrut(5));

        JPanel controls = new JPanel(new GridLayout(0, 1, 0, 4));
        controls.setOpaque(false);
        controls.setAlignmentX(Component.LEFT_ALIGNMENT);
        gearRefreshButton.setFont(CompanionTheme.BODY);
        gearRefreshButton.addActionListener(e -> plugin.requestRefresh());
        gearHighlightButton.setFont(CompanionTheme.BODY);
        gearHighlightButton.setToolTipText("Highlights improvements you already own from the selected style. This never equips or withdraws anything.");
        gearHighlightButton.addActionListener(e -> plugin.toggleGearUpgradeHighlights((GearStyle) gearStyleChoice.getSelectedItem()));
        controls.add(gearRefreshButton);
        controls.add(gearHighlightButton);
        body.add(controls);
        body.add(Box.createVerticalStrut(7));

        styleWrappedDynamicText(gearStatus, MUTED);
        body.add(gearStatus);
        body.add(Box.createVerticalStrut(7));

        gearUpgradeList.setOpaque(false);
        gearUpgradeList.setAlignmentX(Component.LEFT_ALIGNMENT);
        gearUpgradeList.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        body.add(gearUpgradeList);

        collapsedSections.putIfAbsent("gear-equip-now", false);
        collapsedSections.putIfAbsent("gear-next", false);
        collapsedSections.putIfAbsent("gear-later", true);
        renderGearPlan();

        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(14);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(CompanionTheme.BASE);
        root.add(scroll, BorderLayout.CENTER);
        return root;
    }

    public void refreshGearPlan()
    {
        if (tabs.getSelectedIndex()==3) renderGearPlan();
    }

    private void renderGearPlan()
    {
        if (gearUpgradeList == null)
        {
            return;
        }
        GearStyle style = (GearStyle) gearStyleChoice.getSelectedItem();
        if (style == null) style = GearStyle.MELEE;
        GearUpgradePlan plan = plugin.getGearUpgradePlan(style);
        if (plan == null)
        {
            plan = GearUpgradePlan.empty(style, "Press Refresh account to analyze your combat gear.");
        }

        boolean highlighting = plugin.isGearUpgradeHighlightActive();
        gearHighlightButton.setText(highlighting ? "Clear highlights" : "Highlight owned gear");
        gearHighlightButton.setEnabled(!plan.getEquipNow().isEmpty() || highlighting);

        // XP ticks and inventory changes often produce the very same plan.
        // Preserve the scroll position and the user's expanded sections.
        if (plan.equals(displayedGear)) return;
        displayedGear = plan;
        setTextIfChanged(gearStatus, plan.getStatus());

        gearUpgradeList.removeAll();
        if (plan.getWeaponGoal() != null)
        {
            gearUpgradeList.add(weaponGoalCard(plan.getWeaponGoal()));
            gearUpgradeList.add(Box.createVerticalStrut(7));
        }
        gearUpgradeList.add(gearUpgradeSection("gear-equip-now", "Owned upgrades", plan.getEquipNow(),
            "No clear upgrade found. Open your bank to refresh owned gear."));
        gearUpgradeList.add(Box.createVerticalStrut(7));
        gearUpgradeList.add(gearUpgradeSection("gear-next", "Other goals", plan.getNextTargets(),
            "No other nearby upgrades found."));
        gearUpgradeList.add(Box.createVerticalStrut(7));
        gearUpgradeList.add(gearUpgradeSection("gear-later", "Later upgrades", plan.getLater(),
            "No longer-term curated milestones in this style yet."));
        gearUpgradeList.add(Box.createVerticalStrut(7));
        gearUpgradeList.add(wrappedText("Only comparable items are ranked. See Slayer for task gear.",
            MUTED, CompanionTheme.BODY));
        gearUpgradeList.revalidate();
        gearUpgradeList.repaint();
    }

    private JPanel weaponGoalCard(GearUpgrade goal)
    {
        boolean complete = goal.getState() == GearUpgrade.State.PATH_COMPLETE;
        boolean locked = goal.getState() == GearUpgrade.State.OWNED_LOCKED;
        RunColumn card = new RunColumn();
        card.setOpaque(true);
        card.setBackground(CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 3, 0, 0, complete ? GREEN : GOLD),
            BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        card.add(wrappedText("WEAPON GOAL", complete ? GREEN : GOLD, CompanionTheme.LABEL));
        card.add(Box.createVerticalStrut(3));
        card.add(wrappedText(goal.getTargetItem(), CompanionTheme.TEXT, CompanionTheme.TITLE.deriveFont(14f)));
        if (complete || locked)
            card.add(wrappedText(complete ? "Owned • Path complete" : "Owned • Unlock next", complete ? GREEN : GOLD, CompanionTheme.LABEL));
        else if (!goal.getCurrentItem().isEmpty() && !goal.isComparisonUncertain())
            card.add(wrappedText("From: " + goal.getCurrentItem(), MUTED, CompanionTheme.BODY));
        card.add(Box.createVerticalStrut(5));
        card.add(wrappedText(goal.getReason(), CompanionTheme.TEXT, CompanionTheme.BODY));
        if (!complete)
        {
            String requirement = goal.isReady() ? "Wield: " + goal.getRequirement()
                : "Need: " + String.join(" • ", goal.getBlockers());
            card.add(wrappedText(requirement, goal.isReady() ? GREEN : GOLD, CompanionTheme.LABEL));
        }
        if (!goal.getSource().isEmpty())
            card.add(wrappedText("Get: " + goal.getSource(), MUTED, CompanionTheme.BODY));
        if (goal.isComparisonUncertain())
            card.add(wrappedText("Equipped weapon unranked. This is a style goal only.", MUTED, CompanionTheme.BODY));
        JButton wiki = CompanionTheme.button("Weapon guide");
        wiki.setToolTipText("Open the Old School RuneScape Wiki");
        wiki.addActionListener(e -> plugin.openWikiUrl(goal.getWikiUrl(), goal.getTargetItem()));
        card.add(Box.createVerticalStrut(6));
        card.add(wiki);
        return card;
    }

    private JPanel gearUpgradeSection(String key, String title, List<GearUpgrade> upgrades, String emptyText)
    {
        JPanel content = new RunColumn();
        content.setOpaque(false);
        if (upgrades == null || upgrades.isEmpty())
        {
            content.add(wrappedText(emptyText, MUTED, CompanionTheme.BODY));
        }
        else
        {
            int shown = Math.min(6, upgrades.size());
            for (int i = 0; i < shown; i++)
            {
                content.add(gearUpgradeRow(upgrades.get(i)));
                if (i + 1 < shown) content.add(Box.createVerticalStrut(6));
            }
            if (upgrades.size() > shown)
            {
                content.add(Box.createVerticalStrut(4));
                content.add(wrappedText("+" + (upgrades.size() - shown) + " more curated milestones", MUTED,
                    CompanionTheme.BODY));
            }
        }
        return collapsibleSection(key, title + "  " + (upgrades == null ? 0 : upgrades.size()), content);
    }

    private JPanel gearUpgradeRow(GearUpgrade upgrade)
    {
        JPanel row = new RunColumn();
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        Color headlineColor = upgrade.getState() == GearUpgrade.State.EQUIP_NOW ? GREEN
            : (upgrade.isReady() ? GOLD : CompanionTheme.MUTED);
        String headline = upgrade.getSlot() + ": " + upgrade.getTargetItem();
        if (upgrade.getState() == GearUpgrade.State.EQUIP_NOW)
        {
            headline += "  •  OWNED";
        }
        row.add(wrappedText(headline, headlineColor, CompanionTheme.TITLE));

        if (!upgrade.getCurrentItem().isEmpty())
        {
            row.add(wrappedText("Compared with: " + upgrade.getCurrentItem(), MUTED, CompanionTheme.BODY));
        }
        row.add(wrappedText(upgrade.getReason(), CompanionTheme.MUTED, CompanionTheme.BODY));
        if (upgrade.isComparisonUncertain())
        {
            row.add(wrappedText("? Your equipped item is outside this curated path. Treat this as a common milestone, not a confirmed upgrade over what you are wearing.",
                GOLD, CompanionTheme.BODY));
        }

        if (!upgrade.getBlockers().isEmpty())
        {
            row.add(wrappedText("Before chasing: " + String.join(" • ", upgrade.getBlockers()), GOLD,
                CompanionTheme.BODY));
        }
        else if (!upgrade.getRequirement().isEmpty())
        {
            row.add(wrappedText("Requirements/readiness: " + upgrade.getRequirement(), GREEN, CompanionTheme.BODY));
        }

        if (!upgrade.getSource().isEmpty())
        {
            row.add(wrappedText("Get: " + upgrade.getSource(), MUTED, CompanionTheme.BODY));
        }

        if (!upgrade.getWikiUrl().isEmpty())
        {
            JButton wiki = CompanionTheme.button("Wiki");
            wiki.setFont(CompanionTheme.BODY);
            wiki.setFocusable(false);
            wiki.setAlignmentX(Component.LEFT_ALIGNMENT);
            wiki.setMaximumSize(new Dimension(64, 24));
            wiki.addActionListener(e -> plugin.openWikiUrl(upgrade.getWikiUrl(), upgrade.getTargetItem()));
            row.add(Box.createVerticalStrut(3));
            row.add(wiki);
        }
        return row;
    }

    private JPanel buildSnapshotPanel()
    {
        JPanel root = new JPanel(new BorderLayout(0, 6));
        CardLayout cards = new CardLayout();
        JPanel content = new JPanel(cards);
        progressJournal = new ProgressJournalPanel(plugin);
        content.add(progressJournal, "journal");
        content.add(buildStoragePanel(), "storage");
        JPanel buttons = new JPanel(new GridLayout(1, 2, 4, 0));
        buttons.setOpaque(false);
        JButton journal = CompanionTheme.button("Journal");
        JButton storage = CompanionTheme.button("Storage");
        journal.setFont(CompanionTheme.BODY);
        storage.setFont(CompanionTheme.BODY);
        journal.addActionListener(e -> { cards.show(content, "journal"); refreshProgressJournal(); });
        storage.addActionListener(e -> cards.show(content, "storage"));
        CompanionTheme.track(content, journal, storage);
        buttons.add(journal);
        buttons.add(storage);
        root.add(buttons, BorderLayout.NORTH);
        root.add(content, BorderLayout.CENTER);
        root.setBackground(CompanionTheme.BASE);
        return root;
    }

    public void refreshProgressJournal()
    {
        if (progressJournal != null) progressJournal.refresh();
    }

    private JPanel buildStoragePanel()
    {
        JPanel view = new ViewportWidthPanel();
        view.setLayout(new BoxLayout(view, BoxLayout.Y_AXIS));
        view.setBackground(CompanionTheme.BASE);
        JPanel build = routineCard("Gamerstay Companion", "Build " + CompanionTheme.VERSION
            + "\nRuneLite " + net.runelite.client.RuneLiteProperties.getVersion());
        view.add(build);
        view.add(Box.createVerticalStrut(8));
        JPanel privacy = routineCard("Your data", "Your plan is built in RuneLite. Refreshing does not export your account.");
        privacy.add(wrappedText("Bank and Group Storage counts use the last scan for this character. Open each storage to update it.",
            MUTED, CompanionTheme.BODY));
        privacy.add(Box.createVerticalStrut(8));
        privacy.add(wrappedText("Profile settings can sync through RuneLite. Refresh boss KC is off by default. If enabled, it looks up your character name on Hiscores.", MUTED, CompanionTheme.BODY));
        view.add(privacy);
        view.add(Box.createVerticalStrut(8));
        JPanel upgrade = routineCard("Updating from v0.26?", "Select this character’s old task_order.json or farming_locations.json. Import each file separately. Existing choices are kept.");
        JButton restore = CompanionTheme.button("Import preferences");
        restore.setAlignmentX(Component.LEFT_ALIGNMENT);
        restore.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        restore.addActionListener(e -> plugin.importPreferences(this));
        upgrade.add(restore);
        view.add(upgrade);
        JPanel root = new JPanel(new BorderLayout());
        root.add(new RefreshScrollPane(view), BorderLayout.CENTER);
        return root;
    }

    public void setRoutineState(RoutineTimerState state)
    {
        routineState = state == null ? new RoutineTimerState() : state.copy();
        refreshRoutineLabels();
    }

    public void shutdown()
    {
        routineTicker.stop();
        cleanupTaskDragPreview();
    }

    public void clearAccount()
    {
        refreshProfit();
        clearAccount(true);
    }

    private void clearAccount(boolean clearTimers)
    {
        cleanupTaskDragPreview();
        displayedProfile = null;
        lazyPlan=null; trip=null; livePack=null; packNow.removeAll(); packNowKey="";
        fruitTrees.setSelected(false); allowPayments.setSelected(true);
        questItemProfile = null;
        currentQuestItemPlan = QuestItemPlan.empty("Log in to scan this account's quest items.");
        questItemLimits.clear();
        questItemSearch.setText("");
        renderQuestItemPlan(false);
        tasks = Collections.emptyList();
        ideaPage = 0; todayTaskIds = Collections.emptySet();
        taskScroll.getVerticalScrollBar().setValue(0);
        category.setSelectedItem(TaskCategory.TODAY);
        completed = Collections.emptySet();
        activeTaskId = null;
        activeMethodId = null;
        detailReturnToSession = false;
        suppliesReturnToSession = false;
        productionReturnToSession = false;
        productionPlanner.clear();
        productionReturnToTraining = false;
        if (bankedTraining != null) bankedTraining.clear();
        if (progressJournal != null) progressJournal.clear();
        if (roadmapPanel != null) roadmapPanel.clear();
        if (diaryPlanner != null) diaryPlanner.clear();
        accountLabel.setText("Offline");
        accountLabel.setToolTipText(null);
        collapsedTaskCards.clear();
        detailBody.removeAll();
        slayerSetup = null;
        renderedDetailId = null;
        showTaskList();
        if (clearTimers) routineState = new RoutineTimerState();
        refreshRoutineLabels();
        supplyPlanner.refresh();
        refreshSession();
        displayedGear = null;
        gearUpgradeList.removeAll();
        gearHighlightButton.setEnabled(false);
        gearHighlightButton.setText("Highlight owned gear");
        gearStatus.setText("Log in to analyze this account's gear.");
    }

    private void refreshRoutineLabels()
    {
        long now = System.currentTimeMillis();
        birdhouseTimerLabel.setText(formatTimer("Birdhouses", routineState.birdhouseReadyAtMillis, now));
        herbTimerLabel.setText(formatTimer("Herbs", routineState.herbReadyAtMillis, now));
        String treeName = routineState.treeLabel == null || routineState.treeLabel.isEmpty() ? "Tree" : routineState.treeLabel;
        treeTimerLabel.setText(formatTimer(treeName, routineState.treeReadyAtMillis, now));
    }

    private static String formatTimer(String label, long readyAt, long now)
    {
        if (readyAt <= 0)
        {
            return label + ": not set";
        }
        long remaining = readyAt - now;
        if (remaining <= 0)
        {
            return label + ": READY NOW";
        }
        long seconds = (remaining + 999L) / 1000L;
        long days = seconds / 86400L;
        seconds %= 86400L;
        long hours = seconds / 3600L;
        seconds %= 3600L;
        long minutes = seconds / 60L;
        long secs = seconds % 60L;
        if (days > 0)
        {
            return label + ": " + days + "d " + hours + "h " + minutes + "m";
        }
        if (hours > 0)
        {
            return label + ": " + hours + "h " + minutes + "m " + secs + "s";
        }
        return label + ": " + minutes + "m " + secs + "s";
    }

    public void setStatus(String text)
    {
        status.setText(text);
        status.setToolTipText(text);
    }

    public void setSnapshot(String username, int combat, int total,
                            List<TaskRecommendation> newTasks, Set<String> done,
                            String activeId, String activeMethod)
    {
        String profile = plugin.getPlanningProfile();
        if (!java.util.Objects.equals(displayedProfile, profile))
        {
            // onLoggedIn has already queued the new profile's timers before this snapshot.
            clearAccount(false);
            displayedProfile = profile;
            if (profile != null && tabs.getSelectedIndex() == 2 && roadmapPanel.isVisible())
            {
                refreshRoadmap();
                plugin.requestRoadmap(true);
            }
        }
        if (!java.util.Objects.equals(accountLabel.getText(),username)) accountLabel.setText(username);
        String accountInfo = "Combat " + combat + " · Total " + total;
        if (!accountInfo.equals(accountLabel.getToolTipText())) accountLabel.setToolTipText(accountInfo);
        setTasks(newTasks, done, activeId, activeMethod);
        if (tabs.getSelectedIndex() == 4) refreshProgressJournal();
        if (tabs.getSelectedIndex()==3) renderGearPlan();
    }

    public void setTasks(List<TaskRecommendation> newTasks, Set<String> done,
                         String activeId, String activeMethod)
    {
        tasks = newTasks == null ? Collections.emptyList() : new ArrayList<>(newTasks);
        completed = done == null ? Collections.emptySet() : done;
        activeTaskId = activeId;
        activeMethodId = activeMethod;
        refreshSession();
        if (productionPlanner.isVisible()) productionPlanner.refresh();
        if (bankedTraining.isVisible()) bankedTraining.refresh();

        if (detailTaskId != null)
        {
            TaskRecommendation task = findTask(detailTaskId);
            if (task == null)
            {
                showTaskList();
            }
            else
            {
                TaskMethod method = findMethod(task, detailMethodId);
                renderDetail(task, method == null ? task.getDefaultMethod() : method);
            }
        }
    }

    private void renderTasks()
    {
        if (!feed.isVisible() || tabs.getSelectedIndex()!=0)
        {
            feedDirty = true;
            return;
        }
        feedDirty = false;
        if (taskDragTaskId != null)
        {
            renderAfterDrag = true;
            return;
        }
        taskScroll.refresh(this::rebuildTaskCards, true);
    }

    private void rebuildTaskCards()
    {
        taskList.removeAll();
        homeSessionTimer = null;
        try
        {
            SessionPlan session = plugin.getSessionPlan();
            sessionButton.setToolTipText(session.entries.size()+" planned steps");
            if (!session.entries.isEmpty())
            {
                taskList.add(buildSessionSummary(plugin.getPlanningProfile(), session));
                taskList.add(Box.createVerticalStrut(7));
            }
        }
        catch (RuntimeException ex) { sessionButton.setToolTipText("Session unavailable"); }
        TaskCategory selected = (TaskCategory) category.getSelectedItem();
        List<TaskRecommendation> ordered = tasksInDisplayOrder();
        todayTaskIds = TodayTaskSelector.select(ordered, completed, ideaPage);
        if (selected == TaskCategory.TODAY && !tasks.isEmpty())
        {
            JPanel heading = new JPanel(new BorderLayout());
            heading.setOpaque(false);
            heading.setAlignmentX(Component.LEFT_ALIGNMENT);
            heading.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
            JLabel label = new JLabel("For you");
            label.setForeground(GOLD);
            label.setFont(CompanionTheme.TITLE);
            heading.add(label);
            JButton ideas = CompanionTheme.button("More ideas");
            ideas.setEnabled(tasks.stream().filter(t -> !completed.contains(t.getId()) && !t.getId().equals("maintenance_runs") && !t.getId().startsWith("current_slayer_task_")).count() > 5);
            ideas.setFont(CompanionTheme.BODY);
            ideas.setAlignmentX(Component.LEFT_ALIGNMENT);
            ideas.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
            ideas.setToolTipText("Cycle through the remaining account goals. All keeps the full list.");
            ideas.addActionListener(e -> { ideaPage += 5; renderTasks(); });
            if (ideas.isEnabled()) heading.add(ideas, BorderLayout.EAST);
            taskList.add(heading);
            taskList.add(Box.createVerticalStrut(7));
        }
        int visible = 0;
        for (TaskRecommendation task : ordered)
        {
            boolean isDone = completed.contains(task.getId());
            if (!matchesFilter(task, selected, isDone))
            {
                continue;
            }
            taskList.add(buildTaskCard(task, isDone));
            taskList.add(Box.createVerticalStrut(7));
            visible++;
        }

        if (visible == 0)
        {
            String message = selected == TaskCategory.TODAY
                ? "No unfinished suggestions remain today. Refresh account for current account data, or use All to reopen a card."
                : "No recommendations in this category yet.";
            taskList.add(emptyMessage(message));
        }

        taskList.revalidate();
        taskList.repaint();
    }

    private boolean matchesFilter(TaskRecommendation task, TaskCategory selected, boolean isDone)
    {
        if (selected == null || selected == TaskCategory.ALL)
        {
            return true;
        }
        if (selected == TaskCategory.TODAY)
        {
            return todayTaskIds.contains(task.getId()) && !isDone;
        }
        return task.getCategory() == selected;
    }

    private List<TaskRecommendation> tasksInDisplayOrder()
    {
        Map<String, TaskRecommendation> remaining = new LinkedHashMap<>();
        for (TaskRecommendation task : tasks)
        {
            remaining.put(task.getId(), task);
        }

        List<TaskRecommendation> ordered = new ArrayList<>();
        for (String id : plugin.getTaskDisplayOrder())
        {
            TaskRecommendation task = remaining.remove(id);
            if (task != null)
            {
                ordered.add(task);
            }
        }
        ordered.addAll(remaining.values());
        return ordered;
    }

    private void installTaskDragSurface(Component component, JPanel card, String taskId, JButton collapseButton)
    {
        if (component == null || component == collapseButton || component instanceof AbstractButton)
        {
            return;
        }

        component.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        if (component instanceof JComponent)
        {
            ((JComponent) component).setToolTipText(
                "Drag anywhere on the task header to reorder cards. This only changes display order.");
        }

        MouseAdapter dragListener = new MouseAdapter()
        {
            @Override
            public void mousePressed(MouseEvent e)
            {
                if (!SwingUtilities.isLeftMouseButton(e))
                {
                    return;
                }
                cleanupTaskDragPreview();
                taskDragTaskId = taskId;
                taskDragPressY = SwingUtilities.convertPoint(component, e.getPoint(), taskList).y;
            }

            @Override public void mouseDragged(MouseEvent e)
            {
                if (!taskId.equals(taskDragTaskId) || !SwingUtilities.isDescendingFrom(component, taskList)) return;
                Point point = SwingUtilities.convertPoint(component, e.getPoint(), taskList);
                if (!taskDragMoved && Math.abs(point.y - taskDragPressY) < 5) return;
                taskDragMoved = true;
                Rectangle visible = taskList.getVisibleRect();
                insertionY = -1;
                if (visible.contains(point))
                {
                    int margin = 30;
                    taskList.scrollRectToVisible(new Rectangle(0, Math.max(0, point.y - margin), 1, 2 * margin));
                    for (Component row : taskList.getComponents())
                    {
                        if (!(row instanceof JPanel) || row == card ||
                            ((JPanel) row).getClientProperty("ironassistant.taskId") == null) continue;
                        if (point.y < row.getY() + row.getHeight() / 2)
                        {
                            insertionY = Math.max(0, row.getY() - 2);
                            break;
                        }
                        insertionY = row.getY() + row.getHeight() - 2;
                    }
                }
                taskList.repaint();
            }

            @Override public void mouseReleased(MouseEvent e)
            {
                if (!SwingUtilities.isLeftMouseButton(e) || !taskId.equals(taskDragTaskId)) return;
                Point drop = SwingUtilities.isDescendingFrom(component, taskList)
                    ? SwingUtilities.convertPoint(component, e.getPoint(), taskList) : null;
                boolean move = taskDragMoved && drop != null && taskList.getVisibleRect().contains(drop);
                boolean refresh = renderAfterDrag;
                cleanupTaskDragPreview();
                if (move) reorderTaskAt(taskId, drop.y);
                if (refresh) renderTasks();
            }
        };
        component.addMouseListener(dragListener);
        component.addMouseMotionListener(dragListener);

        if (component instanceof Container)
        {
            for (Component child : ((Container) component).getComponents())
            {
                installTaskDragSurface(child, card, taskId, collapseButton);
            }
        }
    }

    private void cleanupTaskDragPreview()
    {
        taskDragTaskId = null;
        taskDragMoved = false;
        renderAfterDrag = false;
        insertionY = -1;
        taskList.repaint();
    }

    private void reorderTaskAt(String draggedId, int dropY)
    {
        List<String> orderedIds = new ArrayList<>();
        for (TaskRecommendation task : tasksInDisplayOrder())
        {
            orderedIds.add(task.getId());
        }
        if (!orderedIds.remove(draggedId))
        {
            return;
        }

        String targetId = null;
        boolean insertBefore = false;
        String lastVisibleId = null;
        for (Component component : taskList.getComponents())
        {
            if (!(component instanceof JPanel))
            {
                continue;
            }
            Object idValue = ((JPanel) component).getClientProperty("ironassistant.taskId");
            if (!(idValue instanceof String) || draggedId.equals(idValue))
            {
                continue;
            }
            String id = (String) idValue;
            lastVisibleId = id;
            int midpoint = component.getY() + component.getHeight() / 2;
            if (dropY < midpoint)
            {
                targetId = id;
                insertBefore = true;
                break;
            }
        }

        int insertIndex;
        if (targetId != null)
        {
            insertIndex = Math.max(0, orderedIds.indexOf(targetId));
        }
        else if (lastVisibleId != null)
        {
            int lastIndex = orderedIds.indexOf(lastVisibleId);
            insertIndex = lastIndex < 0 ? orderedIds.size() : lastIndex + 1;
        }
        else
        {
            insertIndex = orderedIds.size();
        }

        if (!insertBefore && targetId != null)
        {
            insertIndex = Math.min(orderedIds.size(), insertIndex + 1);
        }
        orderedIds.add(Math.max(0, Math.min(insertIndex, orderedIds.size())), draggedId);
        plugin.saveTaskDisplayOrder(orderedIds);
        setStatus("Task order saved. Recommendation priorities are unchanged.");
        renderTasks();
    }

    private JPanel buildTaskCard(TaskRecommendation task, boolean isDone)
    {
        if (isRunsHubTask(task))
        {
            return buildRunsShortcutCard(task, isDone);
        }

        boolean active = task.getId().equals(activeTaskId);
        JPanel card = new JPanel();
        card.putClientProperty("ironassistant.taskId", task.getId());
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(active ? CARD_ACTIVE : CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 3, 0, 0, active ? GREEN : task.getPriority()==TaskPriority.HIGH ? GOLD : CompanionTheme.EDGE),
            BorderFactory.createEmptyBorder(7, 7, 7, 7)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        JPanel top = new JPanel(new BorderLayout(5, 0));
        top.setOpaque(false);
        JTextArea title = wrappedText((isDone ? "✓ " : "") + task.getTitle(),
            isDone ? GREEN : Color.WHITE, CompanionTheme.TITLE);
        top.add(title, BorderLayout.CENTER);

        JPanel right = new JPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        right.setOpaque(false);
        JLabel priority = new JLabel(task.getPriority().getLabel());
        priority.setForeground(task.getPriority() == TaskPriority.HIGH ? GOLD : MUTED);
        priority.setFont(CompanionTheme.BODY);
        priority.setVerticalAlignment(SwingConstants.TOP);
        priority.setToolTipText("Task priority");
        JButton collapse = CompanionTheme.button();
        collapse.setFont(CompanionTheme.BODY);
        collapse.setFocusable(false);
        collapse.setPreferredSize(new Dimension(26, 24));
        right.add(collapse);
        top.add(right, BorderLayout.EAST);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        card.add(top);
        installTaskDragSurface(top, card, task.getId(), collapse);

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);
        content.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        priority.setAlignmentX(Component.LEFT_ALIGNMENT);
        priority.setText(task.getCategory().getLabel()+"  /  "+task.getPriority().getLabel()+" priority");
        content.add(priority);
        content.add(Box.createVerticalStrut(5));
        content.add(wrappedText(task.getSummary(), CompanionTheme.MUTED, CompanionTheme.BODY));
        String benefit = task.getPayoff().isEmpty() ? task.getWhyNow() : task.getPayoff();
        if (!benefit.isEmpty())
        {
            content.add(Box.createVerticalStrut(4));
            JTextArea why = wrappedText("Why: " + benefit, GOLD, CompanionTheme.BODY);
            // Some font scalings draw the first stroke of W outside its logical bounds.
            why.setBorder(BorderFactory.createEmptyBorder(1, 2, 1, 2));
            content.add(why);
        }


        if (task.hasProgress())
        {
            content.add(Box.createVerticalStrut(6));
            JProgressBar progress = new JProgressBar(0, task.getTarget());
            progress.setValue(Math.min(task.getCurrent(), task.getTarget()));
            progress.setStringPainted(true);
            progress.setForeground(new Color(0x267668));
            progress.setBackground(CompanionTheme.BASE);
            progress.setString(task.getCurrent() + " / " + task.getTarget());
            progress.setToolTipText(task.getTitle());
            progress.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
            progress.setAlignmentX(Component.LEFT_ALIGNMENT);
            content.add(progress);
        }

        if (!task.getItemHints().isEmpty())
        {
            content.add(Box.createVerticalStrut(6));
            content.add(wrappedText("Key items: " + String.join(" • ", task.getItemHints()),
                MUTED, CompanionTheme.BODY));
        }

        content.add(Box.createVerticalStrut(7));
        JPanel actions = new JPanel(new BorderLayout(4,0));
        actions.setOpaque(false);
        actions.setMaximumSize(new Dimension(Integer.MAX_VALUE,28));
        boolean assignment = task.getId().startsWith("current_slayer_task_");
        JButton details = CompanionTheme.button(assignment ? "Gear & routes" : "Details");
        details.setBackground(CompanionTheme.ACTIVE);
        details.setForeground(CompanionTheme.MINT);
        details.setFont(CompanionTheme.BODY);
        details.addActionListener(e -> openDetails(task));
        actions.add(details,BorderLayout.CENTER);
        JButton done = CompanionTheme.button(isDone ? "Undo" : "Done");
        done.setFont(CompanionTheme.BODY);
        done.setToolTipText("Done for today. Account progress is tracked separately.");
        done.addActionListener(e -> plugin.toggleTaskDone(task));
        JButton more = CompanionTheme.menuButton("•••","More actions for "+task.getTitle(), menu ->
        {
            String profile = plugin.getPlanningProfile();
            if (active) CompanionTheme.action(menu,"Clear focus",plugin::clearGuidance);
            else if (hasHighlightRules(task)) CompanionTheme.action(menu,"Highlight items",
                () -> plugin.toggleFocusTask(task,task.getDefaultMethod()));
            CompanionTheme.action(menu,"Save to session",() ->
            {
                TaskRecommendation latest = findTask(task.getId());
                if (latest == null) { setStatus("Task changed. Reopen your plan."); return; }
                try { plugin.saveSessionTask(profile,latest,latest.getDefaultMethod(),null); openSession(); }
                catch (RuntimeException ex) { setStatus(ex.getMessage()); }
            });
            TaskMethod guide = firstGuideMethod(task);
            if (guide!=null || task.getDestination()!=null)
                CompanionTheme.action(menu,"Route",() -> plugin.guideToTask(task,guide));
            if (task.getWikiUrl()!=null)
                CompanionTheme.action(menu,"OSRS Wiki",() -> plugin.openWiki(task,task.getDefaultMethod()));
            if (task.getQuestGoalId()!=null)
                CompanionTheme.action(menu,"Open roadmap",() -> openSuggestedRoadmap(task.getQuestGoalId()));
            if ("slayer_58".equals(task.getId()) && findCurrentSlayerTask()!=null)
                CompanionTheme.action(menu,"Current assignment",this::openSlayer);
        });
        JPanel secondary = new JPanel(new BorderLayout(4,0));
        secondary.setOpaque(false);
        done.setPreferredSize(new Dimension(47,28));
        more.setPreferredSize(new Dimension(28,28));
        secondary.add(done);
        secondary.add(more,BorderLayout.EAST);
        actions.add(secondary,BorderLayout.EAST);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(actions);
        card.add(content);

        Runnable refreshCollapse = () ->
        {
            boolean minimized = collapsedTaskCards.getOrDefault(task.getId(), false);
            content.setVisible(!minimized);
            collapse.setText(minimized ? "▸" : "▾");
            collapse.setToolTipText(minimized ? "Expand" : "Minimize");
            card.revalidate();
            card.repaint();
        };
        collapse.addActionListener(e ->
        {
            collapsedTaskCards.put(task.getId(), !collapsedTaskCards.getOrDefault(task.getId(), false));
            refreshCollapse.run();
        });
        refreshCollapse.run();
        return card;
    }

    private JPanel buildRunsShortcutCard(TaskRecommendation task, boolean isDone)
    {
        JPanel card = new JPanel();
        card.putClientProperty("ironassistant.taskId", task.getId());
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(CompanionTheme.EDGE, 1),
            BorderFactory.createEmptyBorder(7, 7, 7, 7)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 220));

        JPanel top = new JPanel(new BorderLayout(5, 0));
        top.setOpaque(false);
        JTextArea title = wrappedText((isDone ? "✓ " : "") + task.getTitle(),
            isDone ? GREEN : Color.WHITE, CompanionTheme.TITLE);
        top.add(title, BorderLayout.CENTER);
        JLabel priority = new JLabel(task.getPriority().getLabel());
        priority.setForeground(task.getPriority() == TaskPriority.HIGH ? GOLD : MUTED);
        priority.setFont(CompanionTheme.BODY);
        priority.setVerticalAlignment(SwingConstants.TOP);
        top.add(priority, BorderLayout.EAST);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        card.add(top);
        installTaskDragSurface(top, card, task.getId(), null);

        card.add(Box.createVerticalStrut(5));
        card.add(wrappedText(task.getSummary(), CompanionTheme.MUTED, CompanionTheme.BODY));
        card.add(Box.createVerticalStrut(7));

        JPanel actions = new JPanel(new GridLayout(1, 2, 4, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton openRuns = CompanionTheme.button("Open Runs");
        openRuns.setFont(CompanionTheme.BODY);
        openRuns.setToolTipText("Open the Runs tab for farming, contracts, birdhouses and timers");
        openRuns.addActionListener(e -> openRunsHub());
        actions.add(openRuns);

        JButton done = CompanionTheme.button(isDone ? "Undo" : "Done");
        done.setFont(CompanionTheme.BODY);
        done.setToolTipText("Done for today. Quest and level goals advance when your account actually completes them.");
        done.addActionListener(e -> plugin.toggleTaskDone(task));
        actions.add(done);

        card.add(actions);
        return card;
    }

    private static boolean isRunsHubTask(TaskRecommendation task)
    {
        return task != null && "maintenance_runs".equals(task.getId());
    }

    private void openRunsHub()
    {
        tabs.setSelectedIndex(1);
        refreshFarmingHub();
        setStatus("Opened Runs from your Plan.");
    }

    private void openDetails(TaskRecommendation task)
    {
        openDetails(task, false);
    }

    private void openDetails(TaskRecommendation task, boolean fromSlayer)
    {
        detailReturnToSlayer = fromSlayer;
        renderedDetailId = null;
        detailReturnToSession = false;
        detailTaskId = task.getId();
        TaskMethod method = task.getDefaultMethod();
        detailMethodId = method == null ? null : method.getId();
        detailLoadoutId = task.getCombatLoadouts().isEmpty() ? null : task.getCombatLoadouts().get(0).getId();
        renderDetail(task, method);
        planCards.show(planCenter, "detail");
    }

    private void renderDetail(TaskRecommendation task, TaskMethod selectedMethod)
    {
        boolean preserveScroll = task.getId().equals(renderedDetailId);
        renderedDetailId = task.getId();
        detailTaskId = task.getId();
        detailMethodId = selectedMethod == null ? null : selectedMethod.getId();
        boolean isDone = completed.contains(task.getId());
        if (task.getId().startsWith("current_slayer_task_"))
        {
            if (!preserveScroll || slayerSetup == null || !slayerSetup.matches(task))
            {
                String back = detailReturnToSlayer ? "‹ Slayer" : detailReturnToSession ? "‹ Session" : "‹ Plan";
                slayerSetup = new SlayerSetup(plugin, task, detailMethodId, detailLoadoutId, back,
                    this::backFromDetails, detailReturnToSlayer ? null : this::openSlayer, this::openSession,
                    this::openSupplyPlans, () -> findTask("slayer_58"), this::openDetails, this::setStatus);
                slayerSetup.refresh(task, activeTaskId, activeMethodId, isDone);
                showDetailBody(slayerSetup, false);
            }
            else slayerSetup.refresh(task, activeTaskId, activeMethodId, isDone);
            return;
        }
        slayerSetup = null;
        boolean active = task.getId().equals(activeTaskId)
            && ((selectedMethod == null && activeMethodId == null)
            || (selectedMethod != null && selectedMethod.getId().equals(activeMethodId)));

        ViewportWidthPanel body = new ViewportWidthPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(CompanionTheme.BASE);
        body.setBorder(BorderFactory.createEmptyBorder(2, 2, 6, 2));

        JButton back = CompanionTheme.button("← Back to tasks");
        back.setFont(CompanionTheme.BODY);
        back.setAlignmentX(Component.LEFT_ALIGNMENT);
        back.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        back.setText(detailReturnToSlayer ? "← Back to Slayer" : detailReturnToSession ? "← Back to session" : "← Back to tasks");
        back.addActionListener(e -> backFromDetails());
        body.add(back);
        body.add(Box.createVerticalStrut(8));

        body.add(wrappedText((isDone ? "✓ " : "") + task.getTitle(),
            isDone ? GREEN : Color.WHITE, CompanionTheme.TITLE));
        body.add(Box.createVerticalStrut(3));
        body.add(wrappedText(task.getCategory().getLabel() + " • " + task.getPriority().getLabel() + " priority",
            task.getPriority() == TaskPriority.HIGH ? GOLD : MUTED, CompanionTheme.BODY));

        if (task.hasProgress())
        {
            body.add(Box.createVerticalStrut(7));
            JProgressBar progress = new JProgressBar(0, task.getTarget());
            progress.setValue(Math.min(task.getCurrent(), task.getTarget()));
            progress.setStringPainted(true);
            progress.setForeground(new Color(0x267668));
            progress.setBackground(CompanionTheme.BASE);
            progress.setString(task.getCurrent() + " / " + task.getTarget());
            progress.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
            progress.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(progress);
        }

        String taskProfile = plugin.getPlanningProfile();
        JButton saveSession = CompanionTheme.button("Save to session");
        saveSession.setFont(CompanionTheme.BODY);
        saveSession.setAlignmentX(Component.LEFT_ALIGNMENT);
        saveSession.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        saveSession.setToolTipText("Remember this goal, location and combat style. Keeps your note and timer budget.");
        saveSession.addActionListener(e ->
        {
            try
            {
                plugin.saveSessionTask(taskProfile, task, selectedMethod, detailLoadoutId);
                openSession();
                setStatus("Saved goal, location and combat style to your session.");
            }
            catch (RuntimeException ex) { setStatus(ex.getMessage()); }
        });
        body.add(saveSession);
        if (task.getQuestGoalId() != null)
        {
            JButton roadmap = CompanionTheme.button("Open unlock roadmap");
            roadmap.setFont(CompanionTheme.BODY);
            roadmap.setAlignmentX(Component.LEFT_ALIGNMENT);
            roadmap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
            roadmap.addActionListener(e -> openSuggestedRoadmap(task.getQuestGoalId()));
            body.add(roadmap);
        }


        JButton planSupplies = CompanionTheme.button("Plan supplies for this task");
        planSupplies.setFont(CompanionTheme.BODY);
        planSupplies.setAlignmentX(Component.LEFT_ALIGNMENT);
        planSupplies.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        planSupplies.addActionListener(e -> openSupplyPlans(task.getId(), task.getTitle()));
        body.add(planSupplies);

        body.add(Box.createVerticalStrut(8));
        body.add(section("Goal", task.getSummary()));
        if (!task.getWhyNow().isEmpty())
        {
            body.add(Box.createVerticalStrut(6));
            body.add(section("Why now", task.getWhyNow()));
        }
        if (!task.getPayoff().isEmpty())
        {
            body.add(Box.createVerticalStrut(6));
            body.add(section("Unlocks / payoff", task.getPayoff()));
        }

        if ("slayer_58".equals(task.getId()))
        {
            body.add(Box.createVerticalStrut(7));
            TaskRecommendation currentAssignment = findCurrentSlayerTask();
            if (currentAssignment != null)
            {
                JPanel assignmentBox = section("Current Slayer task", currentAssignment.getSummary());
                JButton openAssignment = CompanionTheme.button("Open task setup");
                openAssignment.setFont(CompanionTheme.BODY);
                openAssignment.setAlignmentX(Component.LEFT_ALIGNMENT);
                openAssignment.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
                openAssignment.addActionListener(e -> openDetails(currentAssignment));
                assignmentBox.add(Box.createVerticalStrut(6));
                assignmentBox.add(openAssignment);
                body.add(assignmentBox);
            }
            else
            {
                body.add(section("Current Slayer task", "No Slayer task is active. Get an assignment, then press Refresh account to see the remaining kills, required Slayer items, and a setup based on what you own."));
            }
        }

        if (!task.getGearSuggestions().isEmpty())
        {
            body.add(Box.createVerticalStrut(7));
            JPanel gearBox = new JPanel();
            gearBox.setLayout(new BoxLayout(gearBox, BoxLayout.Y_AXIS));
            gearBox.setBackground(SECTION);
            gearBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CompanionTheme.EDGE),
                BorderFactory.createEmptyBorder(7, 7, 7, 7)));
            gearBox.setAlignmentX(Component.LEFT_ALIGNMENT);
            gearBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

            JLabel gearHeading = new JLabel("Recommended setup from your items");
            gearHeading.setForeground(Color.WHITE);
            gearHeading.setFont(CompanionTheme.TITLE);
            gearHeading.setAlignmentX(Component.LEFT_ALIGNMENT);
            gearBox.add(gearHeading);
            gearBox.add(Box.createVerticalStrut(5));

            for (GearSuggestion suggestion : task.getGearSuggestions())
            {
                String marker = suggestion.isOwned() ? "✓" : (suggestion.isRequired() ? "⚠ MISSING" : "○");
                Color color = suggestion.isOwned() ? GREEN : (suggestion.isRequired() ? GOLD : MUTED);
                String line = marker + " " + suggestion.getSlot() + ": " + suggestion.getItem() + " — " + suggestion.getReason();
                gearBox.add(wrappedText(line, color, CompanionTheme.BODY));
                gearBox.add(Box.createVerticalStrut(4));
            }
            gearBox.add(wrappedText("Based on the latest items Gamerstay Companion has seen in your bank and Group Storage. Open your bank before Refresh account for the most accurate setup.",
                MUTED, CompanionTheme.BODY));
            body.add(gearBox);
        }

        if (!task.getMethods().isEmpty())
        {
            body.add(Box.createVerticalStrut(9));
            JLabel methodLabel = new JLabel(task.getMethods().size() > 1 ? "Choose a method:" : "Method:");
            methodLabel.setForeground(Color.WHITE);
            methodLabel.setFont(CompanionTheme.TITLE);
            methodLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(methodLabel);
            body.add(Box.createVerticalStrut(4));

            JComboBox<TaskMethod> methodBox = new JComboBox<>(task.getMethods().toArray(new TaskMethod[0]));
            if (selectedMethod != null)
            {
                methodBox.setSelectedItem(selectedMethod);
            }
            methodBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
            methodBox.setAlignmentX(Component.LEFT_ALIGNMENT);
            methodBox.addActionListener(e ->
            {
                TaskMethod chosen = (TaskMethod) methodBox.getSelectedItem();
                if (chosen != null && !chosen.getId().equals(detailMethodId))
                {
                    renderDetail(task, chosen);
                }
            });
            body.add(methodBox);

            if (selectedMethod != null)
            {
                body.add(Box.createVerticalStrut(7));
                body.add(section("How it works", selectedMethod.getSummary()));
                if (selectedMethod.getGoodFor() != null && !selectedMethod.getGoodFor().isEmpty())
                {
                    body.add(Box.createVerticalStrut(5));
                    body.add(section("Best when", selectedMethod.getGoodFor()));
                }

                if (!selectedMethod.getItemHints().isEmpty())
                {
                    body.add(Box.createVerticalStrut(5));
                    body.add(section("Useful items", String.join(" • ", selectedMethod.getItemHints())));
                }

                if (!selectedMethod.getSteps().isEmpty())
                {
                    body.add(Box.createVerticalStrut(7));
                    JPanel steps = new JPanel();
                    steps.setLayout(new BoxLayout(steps, BoxLayout.Y_AXIS));
                    steps.setBackground(SECTION);
                    steps.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(CompanionTheme.EDGE),
                        BorderFactory.createEmptyBorder(7, 7, 7, 7)));
                    steps.setAlignmentX(Component.LEFT_ALIGNMENT);
                    steps.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

                    JLabel heading = new JLabel("Steps");
                    heading.setForeground(Color.WHITE);
                    heading.setFont(CompanionTheme.TITLE);
                    heading.setAlignmentX(Component.LEFT_ALIGNMENT);
                    steps.add(heading);
                    steps.add(Box.createVerticalStrut(5));
                    int n = 1;
                    for (String step : selectedMethod.getSteps())
                    {
                        steps.add(wrappedText(n + ". " + step, CompanionTheme.MUTED, CompanionTheme.BODY));
                        steps.add(Box.createVerticalStrut(4));
                        n++;
                    }
                    body.add(steps);
                }

                if (selectedMethod.getDestinationLabel() != null)
                {
                    body.add(Box.createVerticalStrut(6));
                    body.add(wrappedText("Route to: " + selectedMethod.getDestinationLabel(), GREEN, CompanionTheme.BODY));
                }
            }
        }

        body.add(Box.createVerticalStrut(9));
        JPanel actionGrid = new JPanel(new GridLayout(0, 2, 5, 5));
        actionGrid.setOpaque(false);
        actionGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        actionGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));

        JButton focus = CompanionTheme.button(active ? "Clear highlight" : "Highlight items");
        focus.setFont(CompanionTheme.BODY);
        focus.setEnabled(hasHighlightRules(task, selectedMethod));
        focus.addActionListener(e -> plugin.toggleFocusTask(task, selectedMethod));
        if (focus.isEnabled()) actionGrid.add(focus);

        JButton guide = CompanionTheme.button("Guide");
        guide.setFont(CompanionTheme.BODY);
        guide.setEnabled((selectedMethod != null && selectedMethod.getDestination() != null)
            || task.getDestination() != null);
        guide.setToolTipText(guide.isEnabled()
            ? "Route this selected method with Shortest Path"
            : "This method does not have a verified route destination yet");
        guide.addActionListener(e -> plugin.guideToTask(task, selectedMethod));
        if (guide.isEnabled()) actionGrid.add(guide);

        String wikiUrl = selectedMethod != null && selectedMethod.getWikiUrl() != null
            ? selectedMethod.getWikiUrl() : task.getWikiUrl();
        JButton wiki = CompanionTheme.button("OSRS Wiki");
        wiki.setFont(CompanionTheme.BODY);
        wiki.setEnabled(wikiUrl != null && !wikiUrl.isEmpty());
        wiki.setToolTipText("Open the contextual OSRS Wiki page in your browser");
        wiki.addActionListener(e -> plugin.openWiki(task, selectedMethod));
        if (wiki.isEnabled()) actionGrid.add(wiki);

        JButton done = CompanionTheme.button(isDone ? "Undo done" : "Mark done");
        done.setFont(CompanionTheme.BODY);
        done.setToolTipText("Done for today. Quest and level goals advance when your account actually completes them.");
        done.addActionListener(e -> plugin.toggleTaskDone(task));
        actionGrid.add(done);
        body.add(actionGrid);

        showDetailBody(body, preserveScroll);
    }

    private void showDetailBody(JPanel body, boolean preserveScroll)
    {
        // Replacing the viewport view resets its position before the next paint.
        // Keep the scroll pane and its view mounted, exchanging only their contents.
        detailScroll.refresh(() ->
        {
            detailBody.removeAll();
            detailBody.add(body, BorderLayout.CENTER);
            detailBody.revalidate();
            detailBody.repaint();
        }, preserveScroll);
    }

    private void backFromDetails()
    {
        if (detailReturnToSlayer) openSlayer();
        else if (detailReturnToSession) openSession();
        else showTaskList();
    }

    private JPanel section(String heading, String text)
    {
        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBackground(SECTION);
        box.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(CompanionTheme.EDGE),
            BorderFactory.createEmptyBorder(6, 7, 6, 7)));
        box.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        JLabel label = new JLabel(heading);
        label.setForeground(Color.WHITE);
        label.setFont(CompanionTheme.TITLE);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.add(label);
        box.add(Box.createVerticalStrut(3));
        box.add(wrappedText(text, CompanionTheme.MUTED, CompanionTheme.BODY));
        return box;
    }

    private void showTaskList()
    {
        detailTaskId = null;
        detailMethodId = null;
        detailLoadoutId = null;
        planCards.show(planCenter, "list");
        if (feedDirty) renderTasks();
    }

    private TaskRecommendation findTask(String id)
    {
        if (id == null)
        {
            return null;
        }
        for (TaskRecommendation task : tasks)
        {
            if (id.equals(task.getId()))
            {
                return task;
            }
        }
        return null;
    }

    private TaskRecommendation findCurrentSlayerTask()
    {
        for (TaskRecommendation task : tasks)
        {
            if (task.getId() != null && task.getId().startsWith("current_slayer_task_"))
            {
                return task;
            }
        }
        return null;
    }

    private TaskMethod findMethod(TaskRecommendation task, String methodId)
    {
        if (task == null || methodId == null)
        {
            return null;
        }
        for (TaskMethod method : task.getMethods())
        {
            if (methodId.equals(method.getId()))
            {
                return method;
            }
        }
        return null;
    }

    private static TaskMethod firstGuideMethod(TaskRecommendation task)
    {
        for (TaskMethod method : task.getMethods())
        {
            if (method.getDestination() != null)
            {
                return method;
            }
        }
        return null;
    }

    private static boolean hasHighlightRules(TaskRecommendation task)
    {
        if (!task.getItemMatchers().isEmpty())
        {
            return true;
        }
        for (TaskMethod method : task.getMethods())
        {
            if (!method.getItemMatchers().isEmpty())
            {
                return true;
            }
        }
        return false;
    }

    private static boolean hasHighlightRules(TaskRecommendation task, TaskMethod method)
    {
        return !task.getItemMatchers().isEmpty() || (method != null && !method.getItemMatchers().isEmpty());
    }

    private JPanel emptyMessage(String text)
    {
        JPanel box = new JPanel(new BorderLayout());
        box.setBackground(CompanionTheme.SECTION);
        box.setBorder(BorderFactory.createEmptyBorder(10, 8, 10, 8));
        box.add(wrappedText(text, CompanionTheme.MUTED, CompanionTheme.BODY), BorderLayout.CENTER);
        box.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.setMaximumSize(new Dimension(Integer.MAX_VALUE, 180));
        return box;
    }

    private static JTextArea wrappedText(String text, Color color, Font font)
    {
        JTextArea area = CompanionTheme.passiveText(text);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setForeground(color);
        area.setFont(font);
        area.setBorder(BorderFactory.createEmptyBorder());
        area.setAlignmentX(Component.LEFT_ALIGNMENT);
        area.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        return area;
    }

    private static class ViewportWidthPanel extends JPanel implements Scrollable
    {
        @Override
        public void doLayout()
        {
            super.doLayout();
            Insets insets = getInsets();
            int usableWidth = Math.max(0, getWidth() - insets.left - insets.right);
            for (Component child : getComponents())
            {
                if (!child.isVisible() || child instanceof Box.Filler)
                {
                    continue;
                }
                Rectangle bounds = child.getBounds();
                Dimension max = child.getMaximumSize();
                if (max == null || max.width >= usableWidth)
                {
                    child.setBounds(insets.left, bounds.y, usableWidth, bounds.height);
                }
            }
        }

        @Override
        public Dimension getPreferredScrollableViewportSize()
        {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction)
        {
            return 14;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction)
        {
            return Math.max(40, visibleRect.height - 40);
        }

        @Override
        public boolean getScrollableTracksViewportWidth()
        {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight()
        {
            return false;
        }
    }

    private static String escape(String text)
    {
        return text == null ? "" : text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;");
    }
}
