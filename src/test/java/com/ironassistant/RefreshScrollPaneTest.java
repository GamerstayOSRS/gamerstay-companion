package com.ironassistant;

import java.awt.Dimension;
import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class RefreshScrollPaneTest
{
    private RefreshScrollPane pane;
    private JPanel view(int height)
    {
        JPanel view = new JPanel(); view.setPreferredSize(new Dimension(200, height)); return view;
    }
    private void setup() throws Exception
    {
        SwingUtilities.invokeAndWait(() -> {
            pane = new RefreshScrollPane(view(1800)); pane.setSize(225, 400);
            pane.doLayout(); pane.getViewport().doLayout(); pane.getVerticalScrollBar().setValue(600);
            assertEquals(600, pane.getVerticalScrollBar().getValue());
        });
    }
    private void flush() throws Exception { SwingUtilities.invokeAndWait(() -> {}); }
    @Test public void replacingDetailsPreservesScrolledPositionAfterLayout() throws Exception
    {
        setup(); SwingUtilities.invokeAndWait(() -> pane.refresh(() -> pane.setViewportView(view(2000)), true));
        flush(); assertEquals(600, pane.getVerticalScrollBar().getValue());
    }
    @Test public void consecutiveRefreshesKeepOriginalPosition() throws Exception
    {
        setup(); SwingUtilities.invokeAndWait(() -> {
            pane.refresh(() -> pane.setViewportView(view(1700)), true);
            pane.refresh(() -> pane.setViewportView(view(1900)), true);
        }); flush(); assertEquals(600, pane.getVerticalScrollBar().getValue());
    }
    @Test public void navigationCancelsOldDeferredRestore() throws Exception
    {
        setup(); SwingUtilities.invokeAndWait(() -> {
            pane.refresh(() -> pane.setViewportView(view(1700)), true);
            pane.refresh(() -> pane.setViewportView(view(1700)), false);
        }); flush(); assertEquals(0, pane.getVerticalScrollBar().getValue());
    }
    @Test public void shorterContentClampsToItsNewEnd() throws Exception
    {
        setup(); SwingUtilities.invokeAndWait(() -> pane.refresh(() -> pane.setViewportView(view(450)), true));
        flush(); assertEquals(pane.getVerticalScrollBar().getMaximum()-pane.getVerticalScrollBar().getVisibleAmount(),
            pane.getVerticalScrollBar().getValue());
    }
    @Test public void rebuildingSameListPreservesPosition() throws Exception
    {
        setup(); SwingUtilities.invokeAndWait(() -> pane.refresh(() -> {
            JPanel current = (JPanel)pane.getViewport().getView(); current.removeAll();
            current.setPreferredSize(new Dimension(200, 2200)); current.revalidate();
        }, true)); flush(); assertEquals(600, pane.getVerticalScrollBar().getValue());
    }
}
