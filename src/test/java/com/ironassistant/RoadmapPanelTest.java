package com.ironassistant;

import com.ironassistant.roadmap.Roadmap;
import java.awt.*;
import java.util.Arrays;
import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class RoadmapPanelTest
{
    private Roadmap.Plan plan()
    {
        Roadmap.Plan p = new Roadmap.Plan(); p.profile = "a"; p.available = p.editable = true;
        p.choices.add(new Roadmap.Choice("LEGENDS_QUEST", "Legends' Quest"));
        p.choices.add(new Roadmap.Choice("RECIPE_FOR_DISASTER", "Recipe for Disaster"));
        p.status = "Choose a goal"; return p;
    }
    @Test public void refreshPreservesSearchAndTheChosenQuest() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = mock(IronAssistantPlugin.class); when(plugin.getPlanningProfile()).thenReturn("a");
            Roadmap.Plan data = plan(); when(plugin.getRoadmap()).thenReturn(data);
            RoadmapPanel panel = new RoadmapPanel(plugin);
            find(panel, JTextField.class).setText("recipe");
            panel.refresh(); assertEquals("recipe", find(panel, JTextField.class).getText());
            button(panel, "Add goal").doClick(); verify(plugin).changeRoadmapGoal(data, "RECIPE_FOR_DISASTER", true);
        });
    }
    @Test public void accountSwitchClearsSearchAndDisablesStaleGoals() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = mock(IronAssistantPlugin.class); when(plugin.getPlanningProfile()).thenReturn("a");
            when(plugin.getRoadmap()).thenReturn(plan()); RoadmapPanel panel = new RoadmapPanel(plugin);
            find(panel, JTextField.class).setText("legends");
            when(plugin.getPlanningProfile()).thenReturn("b"); panel.refresh();
            assertEquals("", find(panel, JTextField.class).getText()); assertFalse(button(panel, "Add goal").isEnabled());
            button(panel, "Add goal").doClick(); verify(plugin, never()).changeRoadmapGoal(any(), anyString(), anyBoolean());
        });
    }
    @Test public void unavailableAccountDataStillAllowsRemovingSavedGoals() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = mock(IronAssistantPlugin.class); when(plugin.getPlanningProfile()).thenReturn("a");
            Roadmap.Plan data = plan(); data.available = false; data.targets = Arrays.asList("LEGENDS_QUEST");
            when(plugin.getRoadmap()).thenReturn(data); RoadmapPanel panel = new RoadmapPanel(plugin);
            assertFalse(button(panel, "Add goal").isEnabled()); button(panel, "Remove goal").doClick();
            verify(plugin).changeRoadmapGoal(data, "LEGENDS_QUEST", false);
        });
    }
    private static <T> T find(Container c, Class<T> type)
    {
        for (Component x : c.getComponents())
        { if (type.isInstance(x)) return type.cast(x); if (x instanceof Container) { T found = find((Container)x, type); if (found != null) return found; } }
        return null;
    }
    private static JButton button(Container c, String text)
    {
        for (Component x : c.getComponents())
        { if (x instanceof JButton && text.equals(((JButton)x).getText())) return (JButton)x; if (x instanceof Container) { JButton found = button((Container)x, text); if (found != null) return found; } }
        return null;
    }
}
