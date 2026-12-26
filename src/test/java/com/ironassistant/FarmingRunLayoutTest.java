package com.ironassistant;

import com.ironassistant.routines.*;
import com.ironassistant.session.SessionPlan;
import com.ironassistant.supplies.SupplyPlan;
import java.awt.*;
import java.util.*;
import javax.swing.*;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.timetracking.Tab;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class FarmingRunLayoutTest
{
    static final FarmingRunPreset PRESET = FarmingRunPreset.single(Tab.HERB, "Herb run");
    static FarmingPatchSnapshot patch(FarmingPatchSnapshot.State state)
    { return new FarmingPatchSnapshot(Tab.HERB, "Catherby", "Ranarr", "35m", state, new WorldPoint(2813,3463,0), "Ultracompost"); }
    static IronAssistantPlugin plugin(FarmingPatchSnapshot.State state)
    {
        IronAssistantPlugin p = mock(IronAssistantPlugin.class);
        when(p.getPlanningProfile()).thenReturn("a"); when(p.getSessionPlan()).thenReturn(new SessionPlan());
        when(p.getSupplyPlan()).thenReturn(new SupplyPlan()); when(p.getFarmingTabs()).thenReturn(new Tab[]{Tab.HERB});
        when(p.getFarmingRunPresets()).thenReturn(new FarmingRunPreset[]{PRESET});
        when(p.getFarmingContractSummary()).thenReturn("Active contract: White lily"); when(p.getFarmingContractDetail()).thenReturn("Grow and harvest at the Farming Guild.");
        when(p.getFarmingContractActionLabel()).thenReturn("Guide contract"); when(p.isFarmingContractKnown()).thenReturn(true);
        when(p.getFarmingProtectionPayment(anyString())).thenReturn("");
        when(p.getFarmingPatchSnapshots(PRESET)).thenReturn(Collections.singletonList(patch(state)));
        when(p.isFarmingPatchIncluded(any())).thenReturn(true);
        java.util.List<FarmingRunPrepItem> items = Arrays.asList(
            new FarmingRunPrepItem("Spade", "spade", 1, 1, true, "Reusable tool"),
            new FarmingRunPrepItem("Ranarr seed", "ranarr seed", 1, 10, true, "Covers 1 herb patch"),
            new FarmingRunPrepItem("Ultracompost", "ultracompost", 1, 20, true, "Use on each patch"));
        when(p.getFarmingRunPrep(eq(PRESET), anyList(), anyBoolean())).thenReturn(new FarmingRunPrep(Tab.HERB, 1,
            state == FarmingPatchSnapshot.State.GROWING ? 0 : 1, items, "Active contract: White lily"));
        PlantingRecommendation plant = new PlantingRecommendation("Ranarr seed","Ranarr",32,1,10,0,0,"Owned","Ranarr",true,"Ranarr seed","Ranarr","Useful supplies",true);
        when(p.getPlantingRecommendation(any(FarmingPatchSnapshot.class))).thenReturn(plant);
        when(p.getPlantingRecommendation(any(Tab.class))).thenReturn(plant);
        return p;
    }
    @SuppressWarnings("unchecked") static <T> T field(Object o, String name)
    {
        try { java.lang.reflect.Field f = o.getClass().getDeclaredField(name); f.setAccessible(true); return (T)f.get(o); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    static void layout(Component c)
    { if (c instanceof Container) { ((Container)c).invalidate(); ((Container)c).doLayout(); for (Component child : ((Container)c).getComponents()) layout(child); } }
    static void showRuns(IronAssistantPanel p)
    {
        JTabbedPane tabs = field(p,"tabs");
        for (int i=0;i<tabs.getTabCount();i++) if (tabs.getTitleAt(i).equals("Runs")) tabs.setSelectedIndex(i);
        p.setSize(225,800); for(int i=0;i<8;i++)layout(p);
    }
    @Test public void narrowSidebarShowsRouteControlsBeforeOptionalPackingDetails() throws Exception
    {
        SwingUtilities.invokeAndWait(() -> {
            IronAssistantPlugin plugin = plugin(FarmingPatchSnapshot.State.READY);
            IronAssistantPanel p = new IronAssistantPanel(plugin);
            try {
                showRuns(p);
                JButton guide = field(p,"smartGuideButton"); JTextArea supplies = field(p,"smartPrepSummary");
                RefreshScrollPane scroll = field(p,"runsScroll");
                assertTrue(guide.isEnabled()); assertTrue(guide.isVisible());
                int y = SwingUtilities.convertPoint(guide,0,0,scroll.getViewport().getView()).y;
                assertTrue("Guide button should be near the top", y < 220);
                assertTrue(y < SwingUtilities.convertPoint(supplies,0,0,scroll.getViewport().getView()).y);
                assertTrue(((JTextArea)field(p,"smartPrepMissingSummary")).getText().contains("scanned items"));
                guide.doClick(); verify(plugin).toggleFarmingRoute(eq(PRESET),anyBoolean());
                p.setSize(340,800); for(int i=0;i<8;i++)layout(p);
                assertTrue("Supply highlight button must remain readable after widening", ((JButton)field(p,"smartPrepFocusButton")).getHeight() >= 24);
            } finally { p.shutdown(); }
        });
    }
    @Test public void growingCircuitDoesNotPretendFutureSuppliesMeanThereIsARunToDo() throws Exception
    {
        SwingUtilities.invokeAndWait(() -> {
            IronAssistantPanel p = new IronAssistantPanel(plugin(FarmingPatchSnapshot.State.GROWING));
            try {
                assertFalse(((JButton)field(p,"smartGuideButton")).isEnabled());
                assertTrue(((JTextArea)field(p,"smartNextAction")).getText().contains("Nothing to visit"));
                assertTrue(((JTextArea)field(p,"smartPrepSummary")).getText().contains("Planning ahead"));
            } finally { p.shutdown(); }
        });
    }
    @Test public void activeDiseasedStopSaysCureAndPreservesSkipAction() throws Exception
    {
        SwingUtilities.invokeAndWait(() -> {
            IronAssistantPlugin plugin = plugin(FarmingPatchSnapshot.State.DISEASED);
            when(plugin.getActiveFarmingRunState()).thenReturn(new FarmingRunState(PRESET,true,Collections.singletonList(patch(FarmingPatchSnapshot.State.DISEASED)),0,0));
            IronAssistantPanel p = new IronAssistantPanel(plugin);
            try {
                assertEquals("Cure crop", ((JTextArea)field(p,"smartNextAction")).getText());
                assertEquals("Stop route", ((JButton)field(p,"smartGuideButton")).getText());
                JButton skip=field(p,"smartSkipButton"); assertTrue(skip.isEnabled()); skip.doClick();
                verify(plugin).skipFarmingRouteStop();
            } finally { p.shutdown(); }
        });
    }
    @Test public void liveFarmRefreshKeepsExpandedPackingListScrollPosition() throws Exception
    {
        IronAssistantPanel[] holder = new IronAssistantPanel[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                IronAssistantPanel p = new IronAssistantPanel(plugin(FarmingPatchSnapshot.State.READY)); holder[0] = p;
                showRuns(p);
                // Show all detail sections so the actual Runs page exceeds the viewport.
                expand((Container)((RefreshScrollPane)field(p,"runsScroll")).getViewport().getView());
                p.setSize(225,430); for(int i=0;i<8;i++)layout(p);
            });
            SwingUtilities.invokeAndWait(() -> {
                RefreshScrollPane scroll = field(holder[0],"runsScroll"); scroll.getVerticalScrollBar().setValue(180);
                assertEquals(180,scroll.getVerticalScrollBar().getValue()); holder[0].refreshFarmingHub();
            });
            SwingUtilities.invokeAndWait(() -> assertEquals(180,((RefreshScrollPane)field(holder[0],"runsScroll")).getVerticalScrollBar().getValue()));
        } finally { SwingUtilities.invokeAndWait(() -> { if(holder[0]!=null)holder[0].shutdown(); }); }
    }
    private static void expand(Container root)
    {
        for(Component c:root.getComponents())
        {
            if(c instanceof JButton && "▸".equals(((JButton)c).getText())) ((JButton)c).doClick();
            if(c instanceof Container)expand((Container)c);
        }
    }
}
