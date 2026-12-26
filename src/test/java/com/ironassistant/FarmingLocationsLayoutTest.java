package com.ironassistant;

import com.ironassistant.routines.*;
import java.awt.*;
import java.util.*;
import javax.swing.*;
import net.runelite.client.plugins.timetracking.Tab;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static com.ironassistant.FarmingRunLayoutTest.*;

public class FarmingLocationsLayoutTest
{
    static JButton toggle(Container root, String tooltip)
    {
        for (Component c : root.getComponents())
        {
            if (c instanceof JButton && tooltip.equals(((JButton)c).getToolTipText())) return (JButton)c;
            if (c instanceof Container) { JButton found=toggle((Container)c,tooltip); if(found!=null)return found; }
        }
        return null;
    }
    static java.util.List<FarmingPatchSnapshot> locations()
    {
        java.util.List<FarmingPatchSnapshot> patches = new ArrayList<>();
        for(int i=0;i<18;i++) patches.add(new FarmingPatchSnapshot(Tab.HERB,
            "Farming Guild southern herb patch " + (i+1),"Ranarr","",FarmingPatchSnapshot.State.READY,new WorldPoint(3200+i,3200,0),""));
        return patches;
    }
    @Test public void expandingLocationsGrowsScrollRangeAndKeepsAllFollowingContentReachable() throws Exception
    {
        IronAssistantPanel[] holder=new IronAssistantPanel[1]; IronAssistantPlugin plugin=plugin(FarmingPatchSnapshot.State.READY);
        when(plugin.getFarmingPatchSnapshots(PRESET)).thenReturn(locations());
        int[] before=new int[1];
        try
        {
            SwingUtilities.invokeAndWait(()->{
                holder[0]=new IronAssistantPanel(plugin); showRuns(holder[0]);
                holder[0].setSize(225,480); for(int i=0;i<4;i++)layout(holder[0]);
                RefreshScrollPane scroll=field(holder[0],"runsScroll"); before[0]=scroll.getViewport().getView().getPreferredSize().height;
                clearInvocations(plugin);
                toggle(holder[0],"Expand Locations").doClick(0);
            });
            SwingUtilities.invokeAndWait(()->{
                IronAssistantPanel p=holder[0]; RefreshScrollPane scroll=field(p,"runsScroll");
                Component view=scroll.getViewport().getView(); JPanel list=field(p,"smartLocationList");
                assertTrue(view.getPreferredSize().height>before[0]+300);
                assertTrue("Last location fits within list", list.getComponent(list.getComponentCount()-1).getY()+list.getComponent(list.getComponentCount()-1).getHeight()<=list.getHeight());
                JButton after=toggle(p,"Expand Stops in run");
                int listBottom=SwingUtilities.convertPoint(list,0,list.getHeight(),view).y;
                assertTrue("Stops below Locations must not overlap",SwingUtilities.convertPoint(after,0,0,view).y>=listBottom);
                scroll.getVerticalScrollBar().setValue(scroll.getVerticalScrollBar().getMaximum());
                JButton contract=field(p,"farmingContractGuideButton");
                int bottom=SwingUtilities.convertPoint(contract,0,contract.getHeight(),scroll.getViewport()).y;
                assertTrue("Contract button remains reachable at bottom",bottom<=scroll.getViewport().getHeight());
                assertTrue(bottom>0);
                verify(plugin,never()).getFarmingRunPrep(any(FarmingRunPreset.class),anyList(),anyBoolean());
            });
        }
        finally { SwingUtilities.invokeAndWait(()->{if(holder[0]!=null)holder[0].shutdown();}); }
    }
    @Test public void protectionBreakdownShowsPerTreeAndMergedPackingTotalsAndClearsOnReset() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            IronAssistantPlugin plugin=plugin(FarmingPatchSnapshot.State.READY);
            java.util.List<FarmingPatchSnapshot> patches=Arrays.asList(
                FarmingProtectionIntegrationTest.tree("A",FarmingPatchSnapshot.State.READY),FarmingProtectionIntegrationTest.tree("B",FarmingPatchSnapshot.State.READY));
            FarmingProtectionPlan protection=FarmingProtectionPlan.build(patches,Arrays.asList(
                new FarmingPlantingAssignment(Tab.TREE,"A","Maple sapling","Maple",1,true,false),
                new FarmingPlantingAssignment(Tab.TREE,"B","Maple sapling","Maple",1,true,false)),false,false,n->1);
            when(plugin.getFarmingRunPrep(eq(PRESET),anyList(),anyBoolean())).thenReturn(new FarmingRunPrep(Tab.TREE,2,2,2,Collections.emptyList(),"",protection));
            IronAssistantPanel p=new IronAssistantPanel(plugin);
            try
            {
                String text=text(field(p,"smartProtectionList"));
                assertTrue(text.contains("Maple tree × 2")); assertTrue(text.contains("Each: 1 × full orange basket"));
                assertTrue(text.contains("Total: 2 × full orange basket")); assertTrue(text.contains("Pack 2  ·  Owned 1  ·  Short 1"));
                when(plugin.getFarmingRunPrep(eq(PRESET),anyList(),anyBoolean())).thenReturn(null);
                p.refreshFarmingHub(); assertFalse(text(field(p,"smartProtectionList")).contains("Maple tree"));
            } finally { p.shutdown(); }
        });
    }
    static String text(Component c)
    {
        StringBuilder b=new StringBuilder(c instanceof JTextArea ? ((JTextArea)c).getText()+"\n" : "");
        if(c instanceof Container)for(Component child:((Container)c).getComponents()) b.append(text(child));
        return b.toString();
    }
}
