package com.ironassistant.overlay;

import com.ironassistant.IronAssistantPlugin;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

/**
 * Item marker overlay for ordinary Gamerstay Companion focus plus quest-needed items.
 * Quest-needed items are intentionally visually distinct from task/farming focus.
 */
public class IronAssistantItemOverlay extends WidgetItemOverlay
{
    private static final Color FOCUS_FILL = new Color(255, 198, 58, 58);
    private static final Color FOCUS_BORDER = new Color(255, 198, 58, 225);
    private static final Color NEEDED_FILL = new Color(66, 184, 91, 62);
    private static final Color NEEDED_BORDER = new Color(101, 230, 126, 235);
    private static final Color NEEDED_CHECK = new Color(132, 255, 151, 250);

    private final IronAssistantPlugin plugin;
    private final ItemManager itemManager;

    public IronAssistantItemOverlay(IronAssistantPlugin plugin, ItemManager itemManager)
    {
        this.plugin = plugin;
        this.itemManager = itemManager;
        showOnInventory();
        showOnBank();
        showOnEquipment();
    }

    @Override
    public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem widgetItem)
    {
        String itemName = itemManager.getItemComposition(itemId).getMembersName();
        boolean needed = plugin.shouldMarkQuestNeeded(itemId, itemName);
        boolean focused = plugin.shouldHighlightItem(itemId, itemName);
        if (!needed && !focused)
        {
            return;
        }

        Rectangle bounds = widgetItem.getCanvasBounds();
        if (bounds == null)
        {
            return;
        }

        // Quest-needed state wins visually when an item also belongs to a normal task focus.
        Color fill = needed ? NEEDED_FILL : FOCUS_FILL;
        Color border = needed ? NEEDED_BORDER : FOCUS_BORDER;
        graphics.setColor(fill);
        graphics.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 6, 6);
        graphics.setColor(border);
        graphics.setStroke(new BasicStroke(2f));
        graphics.drawRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 6, 6);

        if (needed)
        {
            drawCheck(graphics, bounds);
        }
    }

    private static void drawCheck(Graphics2D graphics, Rectangle bounds)
    {
        String mark = "✓";
        int size = Math.max(13, Math.min(20, Math.min(bounds.width, bounds.height) / 2));
        Font oldFont = graphics.getFont();
        Font font = oldFont.deriveFont(Font.BOLD, (float) size);
        graphics.setFont(font);
        FontMetrics fm = graphics.getFontMetrics(font);
        int x = bounds.x + bounds.width - fm.stringWidth(mark) - 3;
        int y = bounds.y + fm.getAscent() + 1;
        graphics.setColor(NEEDED_CHECK);
        graphics.drawString(mark, x, y);
        graphics.setFont(oldFont);
    }
}
