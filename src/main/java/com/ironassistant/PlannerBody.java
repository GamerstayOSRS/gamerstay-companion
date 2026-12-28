package com.ironassistant;

import java.awt.Dimension;
import java.awt.Rectangle;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.Scrollable;

/** Keep planner content at the viewport width, even when a scrollbar appears. */
final class PlannerBody extends JPanel implements Scrollable
{
    PlannerBody()
    {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBackground(CompanionTheme.BASE);
        setBorder(BorderFactory.createEmptyBorder(4, 4, 8, 4));
    }

    public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 14; }
    public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(40, r.height - 40); }
    public boolean getScrollableTracksViewportWidth() { return true; }
    public boolean getScrollableTracksViewportHeight() { return false; }
}
