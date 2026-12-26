package com.ironassistant.overlay;

import com.ironassistant.IronAssistantPlugin;
import com.ironassistant.profit.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ProfitOverlayTest
{
    @Test public void toggleLoginAndUnstartedSessionHideOverlayAndFramesDoNotAccumulate()
    {
        IronAssistantPlugin p=mock(IronAssistantPlugin.class);GamerstayProfitOverlay overlay=new GamerstayProfitOverlay(p);
        Graphics2D g=new BufferedImage(500,500,BufferedImage.TYPE_INT_ARGB).createGraphics();
        try
        {
            when(p.getProfitView()).thenReturn(ProfitView.EMPTY);assertNull(overlay.render(g));
            ProfitState s=new ProfitState();when(p.getProfitView()).thenReturn(new ProfitView("a",s,false,"Ready"));assertNull(overlay.render(g));
            s.session.startedAt=1;s.session.elapsedMillis=60000;
            ProfitState.Adjustment cost=new ProfitState.Adjustment();cost.note="Weapon charges";cost.amount=new BigDecimal("-12000");s.session.adjustments.add(cost);
            when(p.getProfitView()).thenReturn(new ProfitView("a",s,true,"Transfers ignored"));
            overlay.render(g);Dimension size=overlay.render(g);assertEquals(size,overlay.render(g));
            assertTrue(size.width>=200);assertTrue(size.height>100);assertTrue(overlay.getPanelComponent().getChildren().isEmpty());
            s.overlay=false;when(p.getProfitView()).thenReturn(new ProfitView("a",s,true,""));assertNull(overlay.render(g));
        } finally {g.dispose();}
    }
}
