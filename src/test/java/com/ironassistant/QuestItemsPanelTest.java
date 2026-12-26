package com.ironassistant;

import com.ironassistant.questitems.*;
import com.ironassistant.routines.FarmingRunPreset;
import com.ironassistant.session.SessionPlan;
import com.ironassistant.supplies.SupplyPlan;
import java.awt.*;
import java.util.*;
import javax.swing.*;
import net.runelite.client.plugins.timetracking.Tab;
import org.junit.After;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class QuestItemsPanelTest
{
    private IronAssistantPanel panel;
    private static <T> T field(Object owner, String name)
    {
        try { java.lang.reflect.Field f = owner.getClass().getDeclaredField(name); f.setAccessible(true); return (T) f.get(owner); }
        catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }
    private static void layout(Component component)
    {
        if (component instanceof Container) {
            ((Container) component).invalidate(); ((Container) component).doLayout();
            for (Component child : ((Container) component).getComponents()) layout(child);
        }
    }
    private static JButton more(Container container)
    {
        for (Component child : container.getComponents()) {
            if (child instanceof JButton && ((JButton)child).getText().startsWith("Show ")) return (JButton)child;
            if (child instanceof Container) { JButton found = more((Container)child); if (found != null) return found; }
        }
        return null;
    }
    private static boolean contains(Container container, String value)
    {
        for (Component child : container.getComponents()) {
            if (child instanceof JTextArea && ((JTextArea)child).getText().contains(value)) return true;
            if (child instanceof Container && contains((Container) child, value)) return true;
        }
        return false;
    }
    private void open()
    {
        IronAssistantPlugin plugin = mock(IronAssistantPlugin.class);
        when(plugin.getPlanningProfile()).thenReturn("account.a"); when(plugin.getSessionPlan()).thenReturn(new SessionPlan());
        when(plugin.getSupplyPlan()).thenReturn(new SupplyPlan()); when(plugin.getFarmingTabs()).thenReturn(new Tab[0]);
        when(plugin.getFarmingRunPresets()).thenReturn(new FarmingRunPreset[0]);
        when(plugin.getFarmingContractSummary()).thenReturn(""); when(plugin.getFarmingContractDetail()).thenReturn("");
        panel = new IronAssistantPanel(plugin);
        ((JTabbedPane)field(panel, "tabs")).setSelectedIndex(2);
        ((CardLayout)field(panel, "questCards")).show(field(panel, "questPages"), "items");
        panel.setQuestItemPlan(plan());
        panel.setSize(225, 650); for (int i = 0; i < 8; i++) layout(panel);
    }
    private QuestItemPlan plan()
    {
        java.util.List<QuestItemAdvice> rows = new ArrayList<>();
        for (int i = 0; i < 60; i++) rows.add(new QuestItemAdvice(QuestItemAdviceType.GRAB_SOON, "Quest supply " + i, 0, i + 1,
            Collections.singletonList(1000 + i), Collections.singletonList(i == 55 ? "Needle quest" : "Cook's Assistant"), "Whole-quest budget", "Test", null));
        return new QuestItemPlan(true, "Whole-quest budgets using your last bank scan.", Collections.emptyList(), Collections.emptyList(), rows,
            Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), rows.size());
    }
    @After public void close() throws Exception { SwingUtilities.invokeAndWait(() -> { if (panel != null) panel.shutdown(); }); }
    @Test public void liveRefreshKeepsScrollAndAccountResetClearsSearchAndAdvice() throws Exception
    {
        SwingUtilities.invokeAndWait(this::open);
        SwingUtilities.invokeAndWait(() -> {
            RefreshScrollPane scroll = field(panel, "questItemScroll");
            scroll.getVerticalScrollBar().setValue(350); assertEquals(350, scroll.getVerticalScrollBar().getValue());
            panel.setQuestItemPlan(plan());
        });
        SwingUtilities.invokeAndWait(() -> {
            RefreshScrollPane scroll = field(panel, "questItemScroll"); assertEquals(350, scroll.getVerticalScrollBar().getValue());
            ((JTextField)field(panel, "questItemSearch")).setText("Needle");
            panel.clearAccount();
            assertEquals("", ((JTextField)field(panel, "questItemSearch")).getText());
            assertFalse(contains(field(panel, "questItemList"), "Quest supply"));
        });
        SwingUtilities.invokeAndWait(() -> assertEquals(0, ((RefreshScrollPane)field(panel, "questItemScroll")).getVerticalScrollBar().getValue()));
    }
    @Test public void searchFindsAQuestBeyondTheFirstPageAndShowMoreIsReachable() throws Exception
    {
        SwingUtilities.invokeAndWait(this::open);
        SwingUtilities.invokeAndWait(() -> {
            JPanel list = field(panel, "questItemList");
            assertFalse(contains(list, "Quest supply 20")); assertNotNull(more(list)); more(list).doClick();
            assertTrue(contains(list, "Quest supply 20"));
            ((JTextField)field(panel, "questItemSearch")).setText("Needle");
            assertTrue(contains(list, "Quest supply 55")); assertFalse(contains(list, "Quest supply 20"));
        });
    }
}
