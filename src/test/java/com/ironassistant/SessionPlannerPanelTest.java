package com.ironassistant;

import com.ironassistant.session.SessionPlan;
import com.ironassistant.supplies.SupplyPlan;
import com.ironassistant.routines.FarmingRunPreset;
import com.ironassistant.routines.RoutineTimerState;
import java.awt.Component;
import java.awt.Container;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import net.runelite.client.plugins.timetracking.Tab;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class SessionPlannerPanelTest
{
    private IronAssistantPlugin plugin(SessionPlan plan)
    {
        IronAssistantPlugin plugin = mock(IronAssistantPlugin.class);
        when(plugin.getPlanningProfile()).thenReturn("rsprofile.a");
        when(plugin.getSessionPlan()).thenReturn(plan);
        when(plugin.getSessionTasks()).thenReturn(Collections.emptyList());
        return plugin;
    }

    private SessionPlan plan()
    {
        SessionPlan plan = new SessionPlan();
        SessionPlan.Entry entry = new SessionPlan.Entry();
        entry.id = "session:custom";
        entry.title = "Restock supplies";
        entry.note = "Original note";
        plan.entries.add(entry);
        return plan;
    }

    @Test public void liveRefreshDoesNotEraseAnUnsavedReminder() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = plugin(plan());
            SessionPlannerPanel panel = new SessionPlannerPanel(plugin, () -> {}, () -> {}, (p, e) -> {}, (id, title) -> {});
            panel.open();
            button(panel, "Edit step").doClick();
            JTextArea editor = editor(panel);
            editor.setText("New reminder still being typed");
            panel.refreshTimer();
            panel.refresh();
            assertEquals("New reminder still being typed", editor.getText());
            button(panel, "Save step").doClick();
            verify(plugin).editSessionStep("rsprofile.a", "session:custom", "New reminder still being typed", 0);
        });
    }

    @Test public void switchingAccountClearsTheEditorWithoutSavingTheOldDraft() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = plugin(plan());
            SessionPlannerPanel panel = new SessionPlannerPanel(plugin, () -> {}, () -> {}, (p, e) -> {}, (id, title) -> {});
            panel.open();
            button(panel, "Edit step").doClick();
            editor(panel).setText("Old account draft");
            when(plugin.getPlanningProfile()).thenReturn("rsprofile.b");
            when(plugin.getSessionPlan()).thenReturn(new SessionPlan());
            panel.refresh();
            assertEquals("", editor(panel).getText());
            verify(plugin, never()).editSessionStep(any(), any(), any(), anyInt());
        });
    }

    @Test public void staleSessionCardCannotOpenABudgetForAnotherAccount() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = plugin(plan());
            AtomicInteger opened = new AtomicInteger();
            SessionPlannerPanel panel = new SessionPlannerPanel(plugin, () -> {}, () -> {}, (p, e) -> {}, (id, title) -> opened.incrementAndGet());
            panel.open();
            doThrow(new IllegalStateException("Account changed")).when(plugin).requirePlanningProfile("rsprofile.a");
            button(panel, "Supplies").doClick();
            assertEquals(0, opened.get());
        });
    }

    @Test public void firstSnapshotKeepsTheNewAccountsAlreadyLoadedTimers() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = plugin(new SessionPlan());
            when(plugin.getSupplyPlan()).thenReturn(new SupplyPlan());
            when(plugin.getFarmingTabs()).thenReturn(new Tab[0]);
            when(plugin.getFarmingRunPresets()).thenReturn(new FarmingRunPreset[0]);
            when(plugin.getFarmingContractSummary()).thenReturn("No active contract");
            when(plugin.getFarmingContractDetail()).thenReturn("");
            IronAssistantPanel panel = new IronAssistantPanel(plugin);
            try
            {
                RoutineTimerState timers = new RoutineTimerState();
                timers.birdhouseReadyAtMillis = System.currentTimeMillis() + 600_000L;
                panel.setRoutineState(timers);
                panel.setSnapshot("Account A", 90, 1500, Collections.emptyList(), Collections.emptySet(), null, null);
                assertFalse(hasLabel(panel, "Birdhouses: not set"));
                panel.clearAccount();
                assertTrue(hasLabel(panel, "Birdhouses: not set"));
            }
            finally { panel.shutdown(); }
        });
    }

    private boolean hasLabel(Container root, String value)
    {
        for (Component c : root.getComponents())
        {
            if (c instanceof JLabel && value.equals(((JLabel) c).getText())) return true;
            if (c instanceof Container && hasLabel((Container) c, value)) return true;
        }
        return false;
    }

    private JButton button(Container root, String name)
    {
        for (Component c : root.getComponents())
        {
            if (c instanceof JButton && name.equals(((JButton) c).getText())) return (JButton) c;
            if (c instanceof Container) { JButton found = button((Container) c, name); if (found != null) return found; }
        }
        return null;
    }

    private JTextArea editor(Container root)
    {
        for (Component c : root.getComponents())
        {
            if (c instanceof JTextArea && ((JTextArea) c).isEditable()) return (JTextArea) c;
            if (c instanceof Container) { JTextArea found = editor((Container) c); if (found != null) return found; }
        }
        return null;
    }
}
