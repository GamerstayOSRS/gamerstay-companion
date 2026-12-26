package com.ironassistant;

import java.awt.Component;
import java.awt.Container;
import javax.swing.*;

/** Keeps a pixel position across data-driven view replacement, after Swing has laid it out. */
final class RefreshScrollPane extends JScrollPane
{

    RefreshScrollPane(Component view)
    {
        super(view);
        setBorder(BorderFactory.createEmptyBorder());
        setHorizontalScrollBarPolicy(HORIZONTAL_SCROLLBAR_NEVER);
        getVerticalScrollBar().setUnitIncrement(14);
    }

    void refresh(Runnable update, boolean preserve)
    {
        int position = preserve ? getVerticalScrollBar().getValue() : 0;
        update.run();
        // Finish the change in this EDT turn. A later callback can overwrite a wheel
        // event or expose a frame at an intermediate position. Hidden pages are laid
        // out normally when selected; never force them through a zero-sized layout.
        if (isVisible() && getWidth() > 0 && getHeight() > 0)
        {
            for (int pass = 0; pass < 3; pass++)
            {
                doLayout();
                getViewport().doLayout();
                layoutView(getViewport().getView());
            }
            getViewport().doLayout();
        }
        getVerticalScrollBar().setValue(position);
        revalidate();
        repaint();
    }

    private static void layoutView(Component component)
    {
        if (component == null || !component.isVisible() || !(component instanceof Container)) return;
        Container container = (Container) component;
        container.invalidate();
        container.doLayout();
        for (Component child : container.getComponents()) layoutView(child);
    }
}
