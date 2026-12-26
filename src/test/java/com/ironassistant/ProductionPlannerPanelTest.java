package com.ironassistant;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.session.SessionPlan;
import com.ironassistant.supplies.SupplyPlan;
import java.awt.Component;
import java.awt.Container;
import javax.swing.JButton;
import javax.swing.JSpinner;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class ProductionPlannerPanelTest
{
    private IronAssistantPlugin plugin(SupplyPlan budgets)
    {
        IronAssistantPlugin plugin = mock(IronAssistantPlugin.class);
        when(plugin.getPlanningProfile()).thenReturn("rsprofile.a");
        when(plugin.getSupplyPlan()).thenReturn(budgets);
        AccountSnapshot snapshot = new AccountSnapshot();
        snapshot.skills.put("herblore", new AccountSnapshot.SkillSnapshot(38, 38, 30288));
        when(plugin.getSupplySnapshot()).thenReturn(snapshot);
        return plugin;
    }

    @Test public void supplyShortageOpensTheMatchingRecipeWithTheCorrectDoseConversion() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            SupplyPlan budget = new SupplyPlan();
            SupplyPlan.Goal trip = new SupplyPlan.Goal("trip", "Trip");
            trip.items.put("prayer potion", 10L); budget.goals.add(trip);
            IronAssistantPlugin plugin = plugin(budget);
            ProductionPlannerPanel panel = new ProductionPlannerPanel(plugin, () -> {}, () -> {});
            panel.open(null);
            button(panel, "Save to session").doClick();
            verify(plugin).saveProductionTask("rsprofile.a", "prayer", 4, false, true);
        });
    }

    @Test public void savedProductionTasksRestoreOptionsAndLiveRefreshPreservesInputDrafts() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = plugin(new SupplyPlan());
            ProductionPlannerPanel panel = new ProductionPlannerPanel(plugin, () -> {}, () -> {});
            SessionPlan.Entry entry = new SessionPlan.Entry();
            entry.productionRecipeId = "unpowered_orb"; entry.productionBatches = 120;
            entry.productionIncludeGroup = true; entry.productionRespectBudgets = false;
            panel.open(entry);
            JSpinner spinner = firstSpinner(panel);
            JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();
            editor.getTextField().setText("250");
            panel.refresh();
            assertEquals("250", editor.getTextField().getText());
            button(panel, "Save to session").doClick();
            verify(plugin).saveProductionTask("rsprofile.a", "unpowered_orb", 250, true, false);
            assertNotNull(button(panel, "← Back to session"));
        });
    }

    @Test public void accountSwitchDisablesOldProductionActions() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = plugin(new SupplyPlan());
            ProductionPlannerPanel panel = new ProductionPlannerPanel(plugin, () -> {}, () -> {});
            panel.open(null);
            when(plugin.getPlanningProfile()).thenReturn("rsprofile.b");
            panel.refresh();
            assertFalse(button(panel, "Save to session").isEnabled());
            button(panel, "Save to session").doClick();
            verify(plugin, never()).saveProductionTask(any(), any(), anyInt(), anyBoolean(), anyBoolean());
        });
    }

    @Test public void anUnknownSavedRecipeCannotSilentlyTurnIntoAnotherBatch() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = plugin(new SupplyPlan());
            ProductionPlannerPanel panel = new ProductionPlannerPanel(plugin, () -> {}, () -> {});
            SessionPlan.Entry entry = new SessionPlan.Entry(); entry.productionRecipeId = "future_recipe"; entry.productionBatches = 20;
            panel.open(entry);
            assertFalse(button(panel, "Save to session").isEnabled());
        });
    }

    private JButton button(Container root, String text)
    {
        for (Component component : root.getComponents())
        {
            if (component instanceof JButton && text.equals(((JButton) component).getText())) return (JButton) component;
            if (component instanceof Container) { JButton found = button((Container) component, text); if (found != null) return found; }
        }
        return null;
    }
    private JSpinner firstSpinner(Container root)
    {
        for (Component component : root.getComponents())
        {
            if (component instanceof JSpinner) return (JSpinner) component;
            if (component instanceof Container) { JSpinner found = firstSpinner((Container) component); if (found != null) return found; }
        }
        return null;
    }
}
