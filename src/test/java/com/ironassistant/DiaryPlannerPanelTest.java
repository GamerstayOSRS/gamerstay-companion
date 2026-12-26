package com.ironassistant;

import com.ironassistant.diary.*;
import com.ironassistant.model.AccountSnapshot;
import java.awt.Component;
import java.awt.Container;
import java.util.HashMap;
import java.util.Map;
import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class DiaryPlannerPanelTest
{
    private static DiaryPlan plan(String profile)
    {
        DiaryCatalog catalog = new DiaryCatalog(); Map<String, Boolean> claimed = new HashMap<>();
        for (DiaryCatalog.Tier tier : catalog.tiers()) claimed.put(tier.id, false);
        return DiaryPlanner.build(profile, new AccountSnapshot(), catalog.tiers(), claimed);
    }
    private static <T> T field(Object owner, String name)
    {
        try { java.lang.reflect.Field f = owner.getClass().getDeclaredField(name); f.setAccessible(true); return (T) f.get(owner); }
        catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }
    private static JButton button(Container owner, String label)
    {
        for (Component child : owner.getComponents())
        {
            if (child instanceof JButton && label.equals(((JButton) child).getText())) return (JButton) child;
            if (child instanceof Container) { JButton result = button((Container) child, label); if (result != null) return result; }
        }
        return null;
    }
    private static void layout(Component c)
    {
        if (c instanceof Container) { ((Container)c).invalidate(); ((Container)c).doLayout(); for (Component child : ((Container)c).getComponents()) layout(child); }
    }

    @Test public void sessionBookmarkWaitsForFirstReadAndSelectsTheSavedTier() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = mock(IronAssistantPlugin.class); when(plugin.getPlanningProfile()).thenReturn("a");
            when(plugin.getDiaryPlan()).thenReturn(new DiaryPlan());
            DiaryPlannerPanel panel = new DiaryPlannerPanel(plugin); panel.open("MORYTANIA_HARD");
            DiaryPlan next = plan("a"); when(plugin.getDiaryPlan()).thenReturn(next); panel.refresh();
            JComboBox<DiaryPlan.Row> choices = field(panel, "choices");
            assertEquals("MORYTANIA_HARD", ((DiaryPlan.Row) choices.getSelectedItem()).tier.id);
            button(panel, "To session").doClick(0); verify(plugin).saveDiarySession(next, "MORYTANIA_HARD");
            verify(plugin).requestDiaries();
        });
    }

    @Test public void searchFindsRewardsAndAccountChangeClearsPreviousResults() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            IronAssistantPlugin plugin = mock(IronAssistantPlugin.class); when(plugin.getPlanningProfile()).thenReturn("a");
            DiaryPlan old = plan("a"); when(plugin.getDiaryPlan()).thenReturn(old);
            DiaryPlannerPanel panel = new DiaryPlannerPanel(plugin); panel.refresh();
            JTextField search = field(panel, "search"); search.setText("monastery");
            JComboBox<DiaryPlan.Row> choices = field(panel, "choices");
            assertTrue(choices.getItemCount() > 0);
            assertEquals("ARDOUGNE_EASY", ((DiaryPlan.Row)choices.getSelectedItem()).tier.id);
            when(plugin.getPlanningProfile()).thenReturn("b"); panel.refresh();
            assertEquals("", search.getText()); assertEquals(0, choices.getItemCount());
            assertNull(button(panel, "To session"));
        });
    }

    @Test public void refreshPreservesTierSectionAndScrollAtSidebarWidth() throws Exception
    {
        IronAssistantPlugin plugin = mock(IronAssistantPlugin.class); when(plugin.getPlanningProfile()).thenReturn("a");
        when(plugin.getDiaryPlan()).thenReturn(plan("a"));
        DiaryPlannerPanel[] panels = new DiaryPlannerPanel[1];
        SwingUtilities.invokeAndWait(() ->
        {
            DiaryPlannerPanel panel = panels[0] = new DiaryPlannerPanel(plugin); panel.open("MORYTANIA_HARD");
            JComboBox<String> section = field(panel, "section"); section.setSelectedIndex(1);
            panel.setSize(225, 500); for (int i = 0; i < 8; i++) layout(panel);
        });
        SwingUtilities.invokeAndWait(() ->
        {
            DiaryPlannerPanel panel = panels[0]; RefreshScrollPane scroll = field(panel, "scroll");
            scroll.getVerticalScrollBar().setValue(100); assertEquals(100, scroll.getVerticalScrollBar().getValue());
            DiaryPlan updated = plan("a"); updated.signature += "changed"; when(plugin.getDiaryPlan()).thenReturn(updated); panel.refresh();
        });
        SwingUtilities.invokeAndWait(() ->
        {
            assertEquals(100, ((RefreshScrollPane) field(panels[0], "scroll")).getVerticalScrollBar().getValue());
            assertEquals(1, ((JComboBox<?>) field(panels[0], "section")).getSelectedIndex());
            assertEquals("MORYTANIA_HARD", ((DiaryPlan.Row)((JComboBox<?>)field(panels[0], "choices")).getSelectedItem()).tier.id);
        });
    }
}
