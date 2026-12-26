package com.ironassistant.overlay;

import com.ironassistant.IronAssistantPlugin;
import com.ironassistant.profit.ProfitView;
import java.awt.*;
import net.runelite.client.ui.overlay.*;
import net.runelite.client.ui.overlay.components.*;

public final class GamerstayProfitOverlay extends OverlayPanel
{
    private final IronAssistantPlugin plugin;
    public GamerstayProfitOverlay(IronAssistantPlugin plugin)
    {
        this.plugin = plugin; setPosition(OverlayPosition.TOP_LEFT); setLayer(OverlayLayer.ABOVE_WIDGETS);
        setMovable(true); setResizable(true); panelComponent.setBackgroundColor(new Color(20,27,35,220));
        panelComponent.setPreferredSize(new Dimension(220,0));
    }
    @Override public Dimension render(Graphics2D graphics)
    {
        ProfitView v = plugin.getProfitView();
        if (v == null || v.profile == null || !v.overlay || !v.started) return null;
        panelComponent.getChildren().add(TitleComponent.builder().color(new Color(0x65E1C4)).text("Gamerstay · Profit").build());
        line(v.modeLabel(), "", Color.LIGHT_GRAY);
        line("Net",ProfitView.compact(v.net) + " GP",v.net.signum() < 0 ? new Color(235,128,119) : new Color(0x65E1C4));
        line("Gained",ProfitView.gp(v.gained),Color.LIGHT_GRAY); line("Used",ProfitView.gp(v.spent),Color.LIGHT_GRAY);
        line("GP/hour",ProfitView.compact(v.perHour),Color.LIGHT_GRAY); line(v.duration(),v.running ? "Recording" : "Paused",Color.LIGHT_GRAY);
        if (v.running && !v.status.equals("Tracking carried items")) line(v.status,"",new Color(0xF4C773));
        if (v.unknownItems > 0) line(v.unknownItems + " item(s) unpriced · see Profit","",new Color(0xF4C773));
        return super.render(graphics);
    }
    private void line(String left, String right, Color color)
    { panelComponent.getChildren().add(LineComponent.builder().left(left).right(right).leftColor(color).rightColor(color).build()); }
}
