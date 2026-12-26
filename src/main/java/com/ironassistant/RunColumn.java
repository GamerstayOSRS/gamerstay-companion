package com.ironassistant;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import javax.swing.JPanel;
import javax.swing.Scrollable;

/** A vertical sidebar column which measures wrapped text at the viewport width.
 * BoxLayout caches heights before a collapsed section has received its width.
 * Measuring width first keeps expanded sections inside the scrollable content.
 */
class RunColumn extends JPanel implements Scrollable
{
    RunColumn()
    {
        setLayout(new ColumnLayout());
        setOpaque(false);
        setAlignmentX(Component.LEFT_ALIGNMENT);
    }

    private static final class ColumnLayout implements LayoutManager
    {
        public void addLayoutComponent(String name, Component component) { }
        public void removeLayoutComponent(Component component) { }
        public Dimension minimumLayoutSize(Container parent) { return new Dimension(0, 0); }

        public Dimension preferredLayoutSize(Container parent)
        {
            return arrange(parent, false);
        }

        public void layoutContainer(Container parent) { arrange(parent, true); }

        private Dimension arrange(Container parent, boolean place)
        {
            Insets insets = parent.getInsets();
            int width = Math.max(1, (parent.getWidth() > 0 ? parent.getWidth() : 225) - insets.left - insets.right);
            int y = insets.top;
            for (Component child : parent.getComponents())
            {
                if (!child.isVisible()) continue;
                // Never stretch height to fill a viewport or ask a wrapped text area
                // for its height before it knows the space available for each line.
                // BasicTextUI ignores the width when its content height is zero.
                // Seed one usable pixel on the first measure, or a new label can
                // wrap one character per line until the next XP update.
                int measuredHeight = child.getHeight();
                if (child instanceof javax.swing.JTextArea)
                {
                    Insets padding = ((javax.swing.JTextArea)child).getInsets();
                    measuredHeight = Math.max(measuredHeight, padding.top + padding.bottom + 1);
                }
                child.setSize(width, measuredHeight);
                if (child instanceof Container && !(child instanceof RunColumn))
                    ((Container) child).doLayout();
                int height = child.getPreferredSize().height;
                if (place) child.setBounds(insets.left, y, width, height);
                y += height;
            }
            return new Dimension(width + insets.left + insets.right, y + insets.bottom);
        }
    }

    public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 14; }
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) { return Math.max(40, visible.height - 40); }
    public boolean getScrollableTracksViewportWidth() { return true; }
    public boolean getScrollableTracksViewportHeight() { return false; }
}
