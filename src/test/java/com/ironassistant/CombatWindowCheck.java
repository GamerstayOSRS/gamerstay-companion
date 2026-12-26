package com.ironassistant;

import com.google.gson.Gson;
import com.ironassistant.profit.ProfitBasis;
import com.ironassistant.routines.FarmingPatchSnapshot;
import com.ironassistant.slayer.SlayerHunt;
import com.ironassistant.slayer.SlayerStatus;
import com.ironassistant.tasks.TaskRecommendation;
import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.*;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.config.ConfigManager;
import static com.ironassistant.FarmingRunLayoutTest.field;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/**
 * Paint on a desktop (or Xvfb in CI) and fall back to offscreen frames on
 * headless machines. Never restore a scroll position between samples.
 */
public final class CombatWindowCheck
{
    private final Client client = mock(Client.class);
    private final IronAssistantPlugin plugin = FarmingRunLayoutTest.plugin(FarmingPatchSnapshot.State.READY);
    private final SlayerHunt hunt = new SlayerHunt(mock(ConfigManager.class),new Gson());
    private final SlayerStatus status = new SlayerStatus();
    private final List<Integer> moves = new ArrayList<>();
    private final JFrame window = GraphicsEnvironment.isHeadless() ? null : new JFrame();
    private final JPanel root = new JPanel(new BorderLayout());
    private IronAssistantPanel panel;
    private SlayerPanel slayer;
    private RefreshScrollPane pane;
    private Component anchor;
    private int anchorY;
    private boolean listening;
    private int tick;

    private void open()
    {
        hunt.connect("a");
        status.taskName = "Bloodveld";
        status.initialAmount = 100;
        when(client.getLocalPlayer()).thenReturn(mock(Player.class));
        when(plugin.getHunt()).thenAnswer(i -> hunt.view());
        panel = new IronAssistantPanel(plugin);
        slayer = field(panel,"slayerPanel");
        root.add(panel.getWrappedPanel());
        if (window==null)
        {
            root.setSize(225,440);
            root.addNotify();
        }
        else
        {
            window.setContentPane(root);
            window.setSize(225,440);
            window.setVisible(true);
        }
        advance();
        button(panel,"Slayer").doClick(0);
    }

    private static JButton button(Container parent,String name)
    {
        for (Component child : parent.getComponents())
        {
            if (!child.isShowing()) continue;
            if (child instanceof JButton && name.equals(((JButton)child).getText())) return (JButton)child;
            if (child instanceof Container)
            {
                JButton found = button((Container)child,name);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void advance()
    {
        int count = 10 + tick/3;
        status.amount = 100-count;
        when(client.getVarpValue(VarPlayerID.SLAYER_COUNT)).thenReturn(status.amount);
        when(client.getSkillExperience(Skill.SLAYER)).thenReturn(100000+count*105);
        when(client.getSkillExperience(Skill.MAGIC)).thenReturn(200000+tick*60);
        hunt.tick(client,status,Collections.emptyMap(),false,ProfitBasis.GE);
        TaskRecommendation task = PlanScrollRefreshTest.assignment(count,150-tick++);
        panel.setSnapshot("Sample",85,1400,Collections.singletonList(task),Collections.emptySet(),null,null);
        if (slayer.isShowing()) slayer.refresh();
    }

    private void observe(boolean setup)
    {
        pane = setup ? field(panel,"detailScroll") : field(slayer,"scroll");
        SlayerSetup details = field(panel,"slayerSetup");
        anchor = setup ? field(details,"style") : field(slayer,"verdict");
        Rectangle bounds = SwingUtilities.convertRectangle(anchor.getParent(),anchor.getBounds(),pane.getViewport().getView());
        int position = Math.max(1, Math.min(bounds.y - 40, pane.getVerticalScrollBar().getMaximum()
            - pane.getVerticalScrollBar().getVisibleAmount()));
        pane.getVerticalScrollBar().setValue(position);
        assertEquals(position,pane.getVerticalScrollBar().getValue());
        anchorY = SwingUtilities.convertPoint(anchor,0,0,root).y;
        assertTrue("Anchor "+bounds+" not within "+pane.getViewport().getViewRect(),
            pane.getViewport().getViewRect().intersects(bounds));
        assertTrue("One-line control measured as "+bounds.height+"px",bounds.height<60);
        listening = true;
        pane.getVerticalScrollBar().addAdjustmentListener(e -> {
            if (listening && e.getSource()==pane.getVerticalScrollBar() && e.getValue()!=position)
            {
                moves.add(e.getValue());
            }
        });
    }

    private void paintFrame() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            if (window!=null) window.validate();
            else root.validate();
            java.awt.image.BufferedImage frame = new java.awt.image.BufferedImage(
                root.getWidth(),root.getHeight(),java.awt.image.BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = frame.createGraphics();
            try { root.paint(graphics); }
            finally { graphics.dispose(); }
        });
    }

    private void run() throws Exception
    {
        try
        {
            SwingUtilities.invokeAndWait(this::open);
            for (boolean setup : new boolean[]{false,true})
            {
                if (setup) SwingUtilities.invokeAndWait(() -> button(slayer,"Gear & routes").doClick(0));
                paintFrame();
                SwingUtilities.invokeAndWait(() -> observe(setup));
                for (int i=0;i<24;i++)
                {
                    SwingUtilities.invokeAndWait(this::advance);
                    paintFrame();
                    SwingUtilities.invokeAndWait(() -> {
                        assertTrue("Viewport moved: "+moves,moves.isEmpty());
                        assertTrue("Control was replaced",anchor.isShowing());
                        assertEquals("Visible row shifted",anchorY,SwingUtilities.convertPoint(anchor,0,0,root).y);
                    });
                }
                SwingUtilities.invokeAndWait(() -> listening=false);
                System.out.println((setup ? "Gear & routes" : "Slayer")+" held position through 24 painted updates.");
            }
        }
        finally
        {
            SwingUtilities.invokeAndWait(() -> {
                if (panel!=null) panel.shutdown();
                if (window!=null) window.dispose(); else root.removeNotify();
            });
        }
    }

    public static void main(String[] args) throws Exception
    {
        System.out.println(GraphicsEnvironment.isHeadless() ? "Offscreen combat replay" : "Windowed combat replay");
        com.formdev.flatlaf.FlatDarkLaf.setup();
        CombatWindowCheck[] check = new CombatWindowCheck[1];
        SwingUtilities.invokeAndWait(() -> check[0]=new CombatWindowCheck());
        check[0].run();
    }
}
