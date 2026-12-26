package com.ironassistant;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.routines.FarmingRunPreset;
import com.ironassistant.session.SessionPlan;
import com.ironassistant.supplies.SupplyPlan;
import java.awt.Component;
import java.awt.Container;
import java.util.Collections;
import javax.swing.JButton;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import net.runelite.client.plugins.timetracking.Tab;
import org.junit.After;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class SupplyNoticeScopeTest
{
    private static final String SHORTAGE = "Short 5 Banana sapling";
    private IronAssistantPanel panel;

    @After public void close() throws Exception
    {
        SwingUtilities.invokeAndWait(() -> { if (panel != null) panel.shutdown(); });
    }

    @Test public void savedShortagesOnlyAppearWhenReviewingSupplies() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            SupplyPlan plan = new SupplyPlan();
            SupplyPlan.Goal goal = new SupplyPlan.Goal("farming:fruit", "Fruit tree planting");
            goal.items.put("banana sapling", 5L);
            plan.goals.add(goal);
            AccountSnapshot snapshot = new AccountSnapshot();
            snapshot.bank = new ContainerSnapshot("bank", "2026-09-29T16:00:00Z");

            IronAssistantPlugin plugin = mock(IronAssistantPlugin.class);
            when(plugin.getPlanningProfile()).thenReturn("account.a");
            when(plugin.getSupplyProfileId()).thenReturn("account.a");
            when(plugin.getSupplyPlan()).thenReturn(plan);
            when(plugin.getSupplySnapshot()).thenReturn(snapshot);
            when(plugin.getSessionPlan()).thenReturn(new SessionPlan());
            when(plugin.getFarmingTabs()).thenReturn(new Tab[0]);
            when(plugin.getFarmingRunPresets()).thenReturn(new FarmingRunPreset[0]);
            when(plugin.getFarmingContractSummary()).thenReturn("");
            when(plugin.getFarmingContractDetail()).thenReturn("");
            panel = new IronAssistantPanel(plugin);

            refresh();
            assertEquals("Task list should not show saved item shortages", 0, visibleShortages(panel));
            click("Session");
            refresh();
            assertEquals("Session should not inherit supply notices", 0, visibleShortages(panel));
            click("Supplies");
            assertEquals("Show the shortage once in its own planner", 1, visibleShortages(panel));

            JTabbedPane tabs = find(panel, JTabbedPane.class, null);
            assertNotNull(tabs);
            for (int i = 1; i < tabs.getTabCount(); i++)
            {
                tabs.setSelectedIndex(i);
                refresh();
                assertEquals(tabs.getTitleAt(i) + " should not show another view's shortage", 0, visibleShortages(panel));
            }
            tabs.setSelectedIndex(0);
            assertEquals("Returning to Supplies should retain the useful warning", 1, visibleShortages(panel));
            click("← Back to tasks");
            refresh();
            assertEquals("Leaving Supplies should clear the warning from view", 0, visibleShortages(panel));
            assertEquals("Keep the saved farming budget", Long.valueOf(5L), goal.items.get("banana sapling"));
            assertEquals(1, plan.goals.size());
        });
    }

    private void refresh()
    {
        panel.setTasks(Collections.emptyList(), Collections.emptySet(), null, null);
    }

    private void click(String text)
    {
        JButton button = find(panel, JButton.class, text);
        assertNotNull("Missing visible button: " + text, button);
        button.doClick(0);
    }

    private static int visibleShortages(Component component)
    {
        if (!component.isVisible()) return 0;
        int count = component instanceof JTextArea && ((JTextArea) component).getText().contains(SHORTAGE) ? 1 : 0;
        if (component instanceof Container)
            for (Component child : ((Container) component).getComponents()) count += visibleShortages(child);
        return count;
    }

    private static <T extends Component> T find(Component component, Class<T> type, String text)
    {
        if (!component.isVisible()) return null;
        if (type.isInstance(component) && (text == null || component instanceof JButton
            && text.equals(((JButton) component).getText()))) return type.cast(component);
        if (component instanceof Container)
            for (Component child : ((Container) component).getComponents())
            {
                T result = find(child, type, text);
                if (result != null) return result;
            }
        return null;
    }
}
