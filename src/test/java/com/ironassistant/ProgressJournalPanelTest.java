package com.ironassistant;

import com.ironassistant.progress.ProgressJournal;
import java.awt.Component;
import java.awt.Container;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class ProgressJournalPanelTest
{
    private ProgressJournal.View view()
    {
        ProgressJournal.View view = new ProgressJournal.View();
        view.profile = "a";
        view.message = "";
        view.current = new ProgressJournal.Summary();
        view.checkpoint = new ProgressJournal.Summary();
        view.canSetCheckpoint = true;
        view.history.add(new ProgressJournal.Summary());
        return view;
    }

    @Test public void aLiveRefreshPreservesTheSelectedVisitAndCheckpointUsesDisplayedAccount() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = mock(IronAssistantPlugin.class);
            when(plugin.getPlanningProfile()).thenReturn("a");
            when(plugin.getProgressJournal()).thenReturn(view());
            ProgressJournalPanel panel = new ProgressJournalPanel(plugin);
            panel.refresh();
            JComboBox<?> period = combo(panel);
            period.setSelectedIndex(2);
            panel.refresh();
            assertEquals("Previous visit", period.getSelectedItem());
            button(panel, "New checkpoint").doClick();
            verify(plugin).changeProgressCheckpoint("a", false);
            assertFalse(button(panel, "New checkpoint").isEnabled());
        });
    }

    @Test public void accountSwitchClearsHistorySelectionAndDisablesStaleActions() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = mock(IronAssistantPlugin.class);
            when(plugin.getPlanningProfile()).thenReturn("a");
            when(plugin.getProgressJournal()).thenReturn(view());
            ProgressJournalPanel panel = new ProgressJournalPanel(plugin);
            panel.refresh();
            combo(panel).setSelectedIndex(2);
            when(plugin.getPlanningProfile()).thenReturn("b");
            panel.refresh(); // an old view must not leak into B, even before B has loaded
            assertEquals("This visit", combo(panel).getSelectedItem());
            assertEquals(2, combo(panel).getItemCount());
            assertFalse(button(panel, "New checkpoint").isEnabled());
            assertFalse(button(panel, "Undo checkpoint").isEnabled());
            button(panel, "New checkpoint").doClick();
            verify(plugin, never()).changeProgressCheckpoint(any(), anyBoolean());
        });
    }

    private static JButton button(Container root, String name)
    {
        for (Component child : root.getComponents())
        {
            if (child instanceof JButton && name.equals(((JButton) child).getText())) return (JButton) child;
            if (child instanceof Container) { JButton result = button((Container) child, name); if (result != null) return result; }
        }
        return null;
    }
    private static JComboBox<?> combo(Container root)
    {
        for (Component child : root.getComponents())
        {
            if (child instanceof JComboBox) return (JComboBox<?>) child;
            if (child instanceof Container) { JComboBox<?> result = combo((Container) child); if (result != null) return result; }
        }
        return null;
    }
}
