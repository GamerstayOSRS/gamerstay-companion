package com.ironassistant.overlay;

import com.ironassistant.IronAssistantPlugin;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

public class IronAssistantLocationOverlay extends Overlay
{
    private static final Color FILL = new Color(68, 214, 120, 55);
    private static final Color BORDER = new Color(68, 214, 120, 220);

    private final Client client;
    private final IronAssistantPlugin plugin;

    public IronAssistantLocationOverlay(Client client, IronAssistantPlugin plugin)
    {
        this.client = client;
        this.plugin = plugin;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        WorldPoint destination = plugin.getActiveDestination();
        if (destination == null || client.getTopLevelWorldView() == null)
        {
            return null;
        }

        LocalPoint local = LocalPoint.fromWorld(client.getTopLevelWorldView(), destination);
        if (local == null)
        {
            return null;
        }

        Polygon polygon = Perspective.getCanvasTilePoly(client, local);
        if (polygon == null)
        {
            return null;
        }

        graphics.setColor(FILL);
        graphics.fill(polygon);
        graphics.setColor(BORDER);
        graphics.setStroke(new BasicStroke(2f));
        graphics.draw(polygon);
        return null;
    }
}
