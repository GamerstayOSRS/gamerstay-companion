package com.ironassistant;

import com.ironassistant.profit.*;
import java.awt.*;
import java.math.BigDecimal;
import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static com.ironassistant.FarmingRunLayoutTest.*;

public class ProfitPanelTest
{
    @Test public void recoveryButtonsAreReachableAndAddressOnlyTheFailedSession() throws Exception
    {
        net.runelite.client.config.ConfigManager config = mock(net.runelite.client.config.ConfigManager.class);
        when(config.getConfiguration("ironassistant", "a", "profitTrackerV1")).thenReturn("{");
        ProfitService service = new ProfitService(config, new com.google.gson.Gson());
        service.connect("a");
        IronAssistantPlugin plugin = mock(IronAssistantPlugin.class);
        when(plugin.getProfitView()).thenAnswer(i -> service.view());
        SwingUtilities.invokeAndWait(() -> {
            ProfitPanel panel = new ProfitPanel(plugin, () -> {});
            fit(panel,225,525);
            JButton retry = field(panel,"start"), fresh = field(panel,"fresh");
            assertEquals("Retry load",retry.getText()); assertEquals("Start fresh",fresh.getText());
            assertTrue(retry.isEnabled()); assertTrue(fresh.isEnabled());
            retry.doClick(0); fresh.doClick(0);
            verify(plugin).profitAction("a",service.view().sessionId,"retry","");
            verify(plugin).profitAction("a",service.view().sessionId,"recover","");
            service.action("a",service.view().sessionId,"recover","");
            panel.refresh();
            assertEquals("Pause",retry.getText()); assertEquals("New session",fresh.getText());
        });
    }

    static ProfitState sample(int count)
    {
        ProfitState s=new ProfitState();s.ironman=false;s.session.startedAt=1;s.session.elapsedMillis=720000;
        for(int i=0;i<count;i++)
        {
            ProfitState.Entry e=new ProfitState.Entry();e.quote=new ProfitState.Quote();
            e.quote.id=1000+i;e.quote.name=i==0?"Prayer potion":"Sample item with a longer name "+i;
            e.quote.ge=4000+i;e.quote.highAlch=2400;e.quote.shop=1600;e.quote.cashValueKnown=true;
            e.gained=i==0?0:2;e.spent=i==0?3:0;
            if(i==0){e.quote.divisor=4;e.quote.unit="dose";}
            s.session.items.put(e.quote.id,e);
        }
        return s;
    }
    private static void fit(JComponent panel,int width,int height)
    {panel.setSize(width,height);for(int i=0;i<4;i++)layout(panel);}

    @Test public void narrowPanelKeepsControlsAndBottomItemsReachableAndTickRefreshKeepsScroll() throws Exception
    {
        IronAssistantPlugin p=mock(IronAssistantPlugin.class);ProfitState s=sample(40);
        when(p.getProfitView()).thenReturn(new ProfitView("a",s,true,"Tracking carried items"));
        ProfitPanel[] holder=new ProfitPanel[1];
        SwingUtilities.invokeAndWait(()->{holder[0]=new ProfitPanel(p,()->{});fit(holder[0],225,580);});
        SwingUtilities.invokeAndWait(()->{
            RefreshScrollPane scroll=field(holder[0],"scroll");assertTrue(scroll.getViewport().getHeight()>100);
            scroll.getVerticalScrollBar().setValue(350);assertEquals(350,scroll.getVerticalScrollBar().getValue());
            s.session.items.get(1000).spent++;s.session.elapsedMillis+=600;
            when(p.getProfitView()).thenReturn(new ProfitView("a",s,true,"Tracking carried items"));holder[0].refresh();
        });
        SwingUtilities.invokeAndWait(()->{
            RefreshScrollPane scroll=field(holder[0],"scroll");assertEquals(350,scroll.getVerticalScrollBar().getValue());
            RunColumn rows=field(holder[0],"rows");
            scroll.getVerticalScrollBar().setValue(scroll.getVerticalScrollBar().getMaximum());
            Component last=rows.getComponent(rows.getComponentCount()-1);
            assertTrue(last instanceof JButton);assertTrue(((JButton)last).getText().startsWith("Show more"));
            int bottom=SwingUtilities.convertPoint(last,0,last.getHeight(),scroll.getViewport()).y;
            assertTrue(bottom>0);assertTrue(bottom<=scroll.getViewport().getHeight());
            fit(holder[0],340,580);
        });
    }
    @Test public void controlsUseCurrentAccountAndChangingAccountsClearsSearchAndOldRows() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            IronAssistantPlugin p=mock(IronAssistantPlugin.class);ProfitState s=sample(3);
            when(p.getProfitView()).thenReturn(new ProfitView("a",s,true,"Tracking carried items"));
            ProfitPanel panel=new ProfitPanel(p,()->{});
            JButton start=field(panel,"start");start.doClick(0);verify(p).profitAction("a",s.session.id,"toggle","");
            JCheckBox overlay=field(panel,"overlay");overlay.doClick(0);verify(p).profitAction("a",s.session.id,"overlay","false");
            JTextField search=field(panel,"search");search.setText("Prayer");
            RunColumn rows=field(panel,"rows");assertEquals(1,rows.getComponentCount());
            when(p.getProfitView()).thenReturn(ProfitView.EMPTY);panel.refresh();
            assertEquals("",search.getText());assertFalse(start.isEnabled());
            assertFalse(FarmingLocationsLayoutTest.text(rows).contains("Prayer potion"));
        });
    }
}
