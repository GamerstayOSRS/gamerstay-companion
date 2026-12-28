package com.ironassistant.overlay;

import com.ironassistant.IronAssistantPlugin;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

public class IronAssistantItemOverlay extends WidgetItemOverlay
{
    private static final Color FOCUS_FILL = new Color(255, 198, 58, 58);
    private static final Color FOCUS_BORDER = new Color(255, 198, 58, 225);
    private final IronAssistantPlugin plugin;
    private static final BasicStroke OUTLINE = new BasicStroke(2f);

    public IronAssistantItemOverlay(IronAssistantPlugin plugin)
    {
        this.plugin = plugin;
        showOnInventory();
        showOnBank();
        showOnEquipment();
    }

    @Override
    public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem widgetItem)
    {
        if (!plugin.shouldMarkItem(itemId)) return;
        Rectangle bounds = widgetItem.getCanvasBounds();
        if (bounds == null)
        {
            return;
        }

        graphics.setColor(FOCUS_FILL);
        graphics.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 6, 6);
        graphics.setColor(FOCUS_BORDER);
        graphics.setStroke(OUTLINE);
        graphics.drawRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 6, 6);
    }
}
