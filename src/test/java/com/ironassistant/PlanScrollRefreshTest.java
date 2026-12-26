package com.ironassistant;

import com.ironassistant.tasks.*;
import com.ironassistant.session.SessionPlan;
import com.ironassistant.supplies.SupplyPlan;
import com.ironassistant.routines.FarmingRunPreset;
import java.awt.*;
import java.util.*;
import javax.swing.*;
import net.runelite.client.plugins.timetracking.Tab;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PlanScrollRefreshTest
{
    private IronAssistantPanel panel;
    private TaskRecommendation task;
    private static <T> T field(Object owner, String name)
    {
        try { java.lang.reflect.Field f = owner.getClass().getDeclaredField(name); f.setAccessible(true); return (T)f.get(owner); }
        catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }
    private static void layout(Component c)
    {
        if (c instanceof Container) { ((Container)c).invalidate(); ((Container)c).doLayout(); for (Component child : ((Container)c).getComponents()) layout(child); }
    }
    @Test public void newAccountShowsItsOwnTodayCardsAndProfitSurvivesAnExpiredGoal() throws Exception
    {
        SwingUtilities.invokeAndWait(() -> {
            IronAssistantPlugin plugin = FarmingRunLayoutTest.plugin(
                com.ironassistant.routines.FarmingPatchSnapshot.State.READY);
            IronAssistantPanel view = new IronAssistantPanel(plugin);
            try
            {
                TaskRecommendation goal = TaskRecommendation.builder("goal", "Training", TaskCategory.PVM)
                    .summary("One task").build();
                TaskRecommendation other = TaskRecommendation.builder("other", "New goal", TaskCategory.SKILLING)
                    .summary("Another task").build();
                view.setSnapshot("First", 65, 900, Arrays.asList(goal, other), Set.of("other"), null, null);
                assertEquals(Set.of("goal"), field(view, "todayTaskIds"));
                JComboBox<?> filter = field(view, "category");
                filter.setSelectedItem(TaskCategory.PVM);
                java.lang.reflect.Method open = IronAssistantPanel.class.getDeclaredMethod("openDetails", TaskRecommendation.class);
                open.setAccessible(true); open.invoke(view, goal);
                view.openProfit();
                view.setTasks(Collections.singletonList(other), Set.of(), null, null);
                ProfitPanel profit = field(view, "profitPanel");
                assertTrue(profit.isVisible());
                when(plugin.getPlanningProfile()).thenReturn("b");
                view.setSnapshot("Second", 44, 600, Collections.singletonList(other), Set.of(), null, null);
                assertEquals(TaskCategory.TODAY, filter.getSelectedItem());
                assertEquals(Set.of("other"), field(view, "todayTaskIds"));
                assertFalse(profit.isVisible());
            }
            catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            finally { view.shutdown(); }
        });
    }

    @Test public void dragCancelsOutsideTheListAndCommitsOnAnInsideDrop() throws Exception
    {
        SwingUtilities.invokeAndWait(() -> {
            IronAssistantPlugin plugin = FarmingRunLayoutTest.plugin(
                com.ironassistant.routines.FarmingPatchSnapshot.State.READY);
            IronAssistantPanel view = new IronAssistantPanel(plugin);
            try
            {
                JComboBox<?> category = field(view, "category");
                category.setSelectedItem(TaskCategory.ALL);
                java.util.List<TaskRecommendation> items = Arrays.asList(
                    TaskRecommendation.builder("a", "First", TaskCategory.PVM).summary("Training").build(),
                    TaskRecommendation.builder("b", "Second", TaskCategory.PVM).summary("Supplies").build());
                view.setTasks(items, Collections.emptySet(), null, null);
                JPanel list = field(view, "taskList");
                // The client's outer PluginPanel wrapper has no window in a headless test.
                // Host the real scroll pane in a sized sidebar so its viewport clips real drops.
                JPanel sidebar = new JPanel(new BorderLayout());
                JScrollPane scroller = field(view, "taskScroll");
                sidebar.add(scroller);
                sidebar.setSize(225, 530);
                for (int j = 0; j < 6; j++) layout(sidebar);
                java.util.List<JPanel> cards = new ArrayList<>();
                for (Component row : list.getComponents())
                    if (row instanceof JPanel && ((JPanel)row).getClientProperty("ironassistant.taskId") != null)
                        cards.add((JPanel)row);
                assertEquals(2, cards.size());
                Component header = cards.get(0).getComponent(0);
                int y = cards.get(1).getY() + cards.get(1).getHeight() - 2;
                Point inside = SwingUtilities.convertPoint(list, 24, y, header);
                assertTrue("list " + list.getBounds() + " visible " + list.getVisibleRect() + " drop " + y, list.getVisibleRect().contains(24, y));
                drag(header, new Point(-100, inside.y));
                verify(plugin, never()).saveTaskDisplayOrder(anyList());
                drag(header, inside);
                verify(plugin).saveTaskDisplayOrder(Arrays.asList("b","a"));
            }
            finally { view.shutdown(); }
        });
    }

    private static void drag(Component source, Point target)
    {
        long time = System.currentTimeMillis();
        java.util.function.BiConsumer<Integer, Point> send = (type, pt) -> source.dispatchEvent(
            new java.awt.event.MouseEvent(source, type, time, java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                pt.x, pt.y, 1, false, 1));
        send.accept(java.awt.event.MouseEvent.MOUSE_PRESSED, new Point(4, 4));
        send.accept(java.awt.event.MouseEvent.MOUSE_DRAGGED, target);
        send.accept(java.awt.event.MouseEvent.MOUSE_RELEASED, target);
    }

    @Test public void combatRefreshKeepsOneViewportAndUpdatesTheSameBar() throws Exception
    {
        final JProgressBar[] bar = new JProgressBar[1];
        final java.util.List<Integer> jumps = new ArrayList<>();
        try
        {
            SwingUtilities.invokeAndWait(() -> {
                IronAssistantPlugin plugin = FarmingRunLayoutTest.plugin(
                    com.ironassistant.routines.FarmingPatchSnapshot.State.READY);
                com.ironassistant.slayer.SlayerHunt hunt = new com.ironassistant.slayer.SlayerHunt(
                    mock(net.runelite.client.config.ConfigManager.class), new com.google.gson.Gson());
                hunt.connect("a");
                net.runelite.api.Client client = mock(net.runelite.api.Client.class);
                when(client.getLocalPlayer()).thenReturn(mock(net.runelite.api.Player.class));
                com.ironassistant.slayer.SlayerStatus status = new com.ironassistant.slayer.SlayerStatus();
                status.taskName = "Blue dragons";
                status.initialAmount = 100;
                when(plugin.getHunt()).thenAnswer(i -> hunt.view());
                panel = new IronAssistantPanel(plugin);
                SlayerPanel page = field(panel, "slayerPanel");
                JPanel center = field(panel,"planCenter");
                ((CardLayout)center.getLayout()).show(center, "slayer");
                RefreshScrollPane scroll = field(page, "scroll");
                JPanel root = panel.getWrappedPanel();
                root.setSize(225,410);
                for(int left=90;left>=87;left--)
                {
                    status.amount=left;
                    when(client.getVarpValue(net.runelite.api.gameval.VarPlayerID.SLAYER_COUNT)).thenReturn(left);
                    hunt.tick(client,status,Collections.emptyMap(),false,com.ironassistant.profit.ProfitBasis.GE);
                    page.refresh();
                    for(int j=0;j<5;j++) layout(root);
                    JProgressBar current=progress(page);
                    assertNotNull(current);
                    assertEquals(100-left,current.getValue());
                    if (bar[0]==null)
                    {
                        bar[0]=current;
                        scroll.getVerticalScrollBar().setValue(155);
                        assertEquals("The Slayer pane must own vertical scrolling",155,scroll.getVerticalScrollBar().getValue());
                        scroll.getVerticalScrollBar().addAdjustmentListener(e -> {
                            if(e.getValue()!=155) jumps.add(e.getValue());
                        });
                    }
                    else assertSame("Combat must not replace the bar",bar[0],current);
                }
            });
            SwingUtilities.invokeAndWait(() -> assertTrue("Intermediate positions: "+jumps,jumps.isEmpty()));
        }
        finally { SwingUtilities.invokeAndWait(() -> { if(panel!=null)panel.shutdown(); }); }
    }

    static TaskRecommendation assignment(int count, int casts)
    {
        java.util.List<GearSuggestion> gear=new ArrayList<>();
        for (int i=0; i<13; i++)
            gear.add(new GearSuggestion("Slot "+i, "Long equipment name "+i, "Reason", true, false));
        return TaskRecommendation.builder("current_slayer_task_bloodveld_12_100", "Slayer: Bloodveld", TaskCategory.PVM)
            .summary((100-count)+" remaining · Streak 12 • 120 pts").progress(count,100)
            .combatTarget("Bloodveld","484").combat("Magic","Fire")
            .loadout(new CombatLoadout("magic","Magic","Magic",gear,casts+" casts","Fire wave"))
            .method(TaskMethod.builder("a","Tower").build()).method(TaskMethod.builder("b","Catacombs").build()).build();
    }

    private static JComboBox<?> location(Container c)
    {
        for (Component child:c.getComponents())
        {
            if (child instanceof JComboBox && "Tower".equals(String.valueOf(((JComboBox<?>)child).getItemAt(0))))
                return (JComboBox<?>)child;
            if (child instanceof Container)
            {
                JComboBox<?> found=location((Container)child);
                if (found!=null) return found;
            }
        }
        return null;
    }

    @Test public void combatSnapshotsCannotReplaceControlsOrOverrideManualScroll() throws Exception
    {
        IronAssistantPlugin plugin=FarmingRunLayoutTest.plugin(com.ironassistant.routines.FarmingPatchSnapshot.State.READY);
        final JComboBox<?>[] selector = new JComboBox<?>[1];
        try
        {
            SwingUtilities.invokeAndWait(() -> {
                panel=new IronAssistantPanel(plugin);
                task=assignment(10,100);
                panel.setSnapshot("Account",85,1400,Collections.singletonList(task),Collections.emptySet(),null,null);
                try {
                    java.lang.reflect.Method open=IronAssistantPanel.class.getDeclaredMethod("openDetails",TaskRecommendation.class);
                    open.setAccessible(true); open.invoke(panel,task);
                } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
                panel.getWrappedPanel().setSize(225,490);
                for (int i=0;i<6;i++) layout(panel.getWrappedPanel());
                RefreshScrollPane pane=field(panel,"detailScroll");
                location(pane).setSelectedIndex(1);
            });
            SwingUtilities.invokeAndWait(() -> {
                RefreshScrollPane pane=field(panel,"detailScroll");
                selector[0]=location(pane);
                pane.getVerticalScrollBar().setValue(140);
                for (int i=1;i<=5;i++)
                    panel.setSnapshot("Account",85,1400,Collections.singletonList(assignment(10+i,100-i)),Collections.emptySet(),null,null);
                pane.getVerticalScrollBar().setValue(240);
            });
            SwingUtilities.invokeAndWait(() -> {
                RefreshScrollPane pane=field(panel,"detailScroll");
                assertEquals("Do not replay an older position after a wheel event",240,pane.getVerticalScrollBar().getValue());
                assertSame("A new snapshot must not close the location picker",selector[0],location(pane));
                assertEquals(1,location(pane).getSelectedIndex());
                assertEquals(15,progress(pane).getValue());
                SlayerSetup details=field(panel,"slayerSetup");
                assertEquals("95 casts",((JTextArea)field(details,"readiness")).getText());
                ((JButton)field(details,"highlight")).doClick(0);
                verify(plugin).toggleFocusTask(argThat(t -> t.getCurrent()==15),
                    argThat(m -> "b".equals(m.getId())),argThat(l -> "95 casts".equals(l.getReadiness())));
            });
        }
        finally { SwingUtilities.invokeAndWait(() -> { if(panel!=null)panel.shutdown(); }); }
    }

    private static JProgressBar progress(Container c)
    {
        for(Component child:c.getComponents())
        {
            if(child instanceof JProgressBar) return (JProgressBar) child;
            if(child instanceof Container)
            {
                JProgressBar found=progress((Container)child);
                if(found!=null) return found;
            }
        }
        return null;
    }

    @Test public void slayerDataRefreshPreservesActualWrappedDetailsAndNewTaskStartsAtTop() throws Exception
    {
        final java.util.List<Integer> jumps = new ArrayList<>();
        try
        {
            SwingUtilities.invokeAndWait(() -> {
                IronAssistantPlugin plugin = mock(IronAssistantPlugin.class);
                when(plugin.getPlanningProfile()).thenReturn("a"); when(plugin.getSessionPlan()).thenReturn(new SessionPlan());
                when(plugin.getSupplyPlan()).thenReturn(new SupplyPlan()); when(plugin.getFarmingTabs()).thenReturn(new Tab[0]);
                when(plugin.getFarmingRunPresets()).thenReturn(new FarmingRunPreset[0]);
                when(plugin.getFarmingContractSummary()).thenReturn(""); when(plugin.getFarmingContractDetail()).thenReturn("");
                java.util.List<GearSuggestion> gear = new ArrayList<>();
                for(int i=0;i<20;i++) gear.add(new GearSuggestion("Slot", "Long recommended equipment name "+i, "Reason", true, false));
                task = TaskRecommendation.builder("current_slayer_task_preview", "Slayer test", TaskCategory.SKILLING)
                    .summary("A task with enough wrapped detail to scroll through during combat.")
                    .loadout(new CombatLoadout("melee", "Melee", "Melee", gear, "Review your setup", ""))
                    .method(TaskMethod.builder("cave", "Cave").build()).build();
                panel = new IronAssistantPanel(plugin);
                panel.setTasks(Collections.singletonList(task), Collections.emptySet(), null, null);
                try {
                    java.lang.reflect.Method open = IronAssistantPanel.class.getDeclaredMethod("openDetails", TaskRecommendation.class);
                    open.setAccessible(true); open.invoke(panel, task);
                } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
                panel.setSize(225,650); for(int i=0;i<8;i++) layout(panel);
            });
            SwingUtilities.invokeAndWait(() -> {
                RefreshScrollPane scroll = field(panel, "detailScroll");
                scroll.getVerticalScrollBar().setValue(350); assertEquals(350, scroll.getVerticalScrollBar().getValue());
                scroll.getVerticalScrollBar().addAdjustmentListener(e -> {
                    if (e.getValue()!=350) jumps.add(e.getValue());
                });
                panel.setTasks(Collections.singletonList(task), Collections.emptySet(), null, null);
            });
            SwingUtilities.invokeAndWait(() -> {
                RefreshScrollPane scroll = field(panel, "detailScroll"); assertEquals(350, scroll.getVerticalScrollBar().getValue());
                assertTrue("Detail jumps: "+jumps,jumps.isEmpty());
                try {
                    java.lang.reflect.Method open = IronAssistantPanel.class.getDeclaredMethod("openDetails", TaskRecommendation.class);
                    open.setAccessible(true); open.invoke(panel, task);
                } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
            });
            SwingUtilities.invokeAndWait(() -> { RefreshScrollPane scroll = field(panel, "detailScroll"); assertEquals(0, scroll.getVerticalScrollBar().getValue()); });
        }
        finally { SwingUtilities.invokeAndWait(() -> { if(panel!=null)panel.shutdown(); }); }
    }
}
