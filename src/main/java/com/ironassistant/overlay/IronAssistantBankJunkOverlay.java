package com.ironassistant.overlay;

import com.ironassistant.IronAssistantPlugin;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

/**
 * Bank-only marker for audited quest leftovers with no known remaining use.
 * This overlay is informational only: it never clicks, withdraws, drops, or destroys items.
 */
public class IronAssistantBankJunkOverlay extends WidgetItemOverlay
{
    private static final Color FILL = new Color(188, 63, 63, 58);
    private static final Color BORDER = new Color(235, 92, 92, 230);
    private static final Color CROSS = new Color(255, 120, 120, 245);

    private final IronAssistantPlugin plugin;
    private final ItemManager itemManager;

    public IronAssistantBankJunkOverlay(IronAssistantPlugin plugin, ItemManager itemManager)
    {
        this.plugin = plugin;
        this.itemManager = itemManager;
        showOnBank();
    }

    @Override
    public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem widgetItem)
    {
        String itemName = itemManager.getItemComposition(itemId).getMembersName();
        if (!plugin.shouldMarkBankJunk(itemId, itemName))
        {
            return;
        }

        Rectangle bounds = widgetItem.getCanvasBounds();
        if (bounds == null)
        {
            return;
        }

        graphics.setColor(FILL);
        graphics.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 6, 6);

        graphics.setStroke(new BasicStroke(2f));
        graphics.setColor(BORDER);
        graphics.drawRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 6, 6);

        int inset = Math.max(5, Math.min(bounds.width, bounds.height) / 5);
        graphics.setColor(CROSS);
        graphics.drawLine(bounds.x + inset, bounds.y + inset,
            bounds.x + bounds.width - inset, bounds.y + bounds.height - inset);
        graphics.drawLine(bounds.x + bounds.width - inset, bounds.y + inset,
            bounds.x + inset, bounds.y + bounds.height - inset);
    }
}
