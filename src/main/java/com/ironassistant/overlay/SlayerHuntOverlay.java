package com.ironassistant.overlay;

import com.ironassistant.IronAssistantPlugin;
import com.ironassistant.profit.ProfitView;
import com.ironassistant.slayer.SlayerHunt;
import java.awt.*;
import net.runelite.client.ui.overlay.*;
import net.runelite.client.ui.overlay.components.*;

public final class SlayerHuntOverlay extends OverlayPanel
{
    private final IronAssistantPlugin plugin;
    public SlayerHuntOverlay(IronAssistantPlugin plugin)
    {
        this.plugin=plugin;
        setPosition(OverlayPosition.TOP_LEFT);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setMovable(true);
        setResizable(true);
        panelComponent.setBackgroundColor(new Color(20,27,35,220));
        panelComponent.setPreferredSize(new Dimension(200,0));
    }

    @Override public Dimension render(Graphics2D graphics)
    {
        SlayerHunt.View v=plugin.getHunt();
        if (v==null || !v.overlay || v.run==null) return null;
        SlayerHunt.Result r=v.run;
        panelComponent.getChildren().add(TitleComponent.builder().text(r.name).color(new Color(0x65E1C4)).build());
        boolean showEta="Tracking".equals(v.status) || "Waiting for combat".equals(v.status) && r.ready();
        line(r.left+" / "+r.total+" left", showEta ? (r.ready() ? "ETA "+r.eta() : r.eta()) : v.status);
        line(r.ready() ? r.hourly(r.xp)+" XP/h" : "Active "+SlayerHunt.duration(r.active),
            ProfitView.compact(v.prices.net)+" GP"+(v.prices.unknownItems>0 ? "*" : ""));
        return super.render(graphics);
    }

    private void line(String a, String b)
    {
        panelComponent.getChildren().add(LineComponent.builder().left(a).right(b).build());
    }
}
