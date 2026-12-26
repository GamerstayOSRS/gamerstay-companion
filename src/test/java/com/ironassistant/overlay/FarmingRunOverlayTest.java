package com.ironassistant.overlay;

import com.ironassistant.IronAssistantPlugin;
import com.ironassistant.routines.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.*;
import net.runelite.client.plugins.timetracking.Tab;
import net.runelite.client.ui.overlay.components.LineComponent;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class FarmingRunOverlayTest
{
    private static FarmingPatchSnapshot patch(FarmingPatchSnapshot.State state)
    { return new FarmingPatchSnapshot(Tab.TREE,"Tree Gnome Stronghold","Maple","",state,null,""); }
    private static IronAssistantPlugin plugin(FarmingPatchSnapshot.State state)
    {
        IronAssistantPlugin p=mock(IronAssistantPlugin.class);
        when(p.shouldShowFarmingRunOverlay()).thenReturn(true);
        when(p.isFarmingRouteAutoAdvanceEnabled()).thenReturn(true);
        when(p.getActiveFarmingRunState()).thenReturn(new FarmingRunState(FarmingRunPreset.single(Tab.TREE,"Trees"),false,
            Arrays.asList(patch(state),patch(state)),1,0));
        when(p.getActiveFarmingPlantingAssignment()).thenReturn(new FarmingPlantingAssignment(Tab.TREE,"Tree Gnome Stronghold","Maple sapling","Maple",1,true,false));
        when(p.getActiveFarmingProtectionPayment()).thenReturn("1 × full orange basket");
        return p;
    }
    private static String lines(IronAssistantFarmingRunOverlay overlay)
    {
        StringBuilder out=new StringBuilder();
        overlay.getPanelComponent().getChildren().forEach(c->{
            if(c instanceof LineComponent)try {Field f=LineComponent.class.getDeclaredField("left");f.setAccessible(true);out.append(f.get(c)).append('\n');}
            catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
        });
        return out.toString();
    }
    @Test public void activeStopShowsAssignedSaplingAndPaymentWithNoAlternativeRecommendationClutter()
    {
        IronAssistantPlugin p=plugin(FarmingPatchSnapshot.State.READY);
        IronAssistantFarmingRunOverlay overlay=new IronAssistantFarmingRunOverlay(p); overlay.setClearChildren(false);
        Graphics2D g=new BufferedImage(400,500,BufferedImage.TYPE_INT_ARGB).createGraphics();
        try
        {
            assertNotNull(overlay.render(g)); String text=lines(overlay);
            assertTrue(text.contains("Tree Gnome Stronghold")); assertTrue(text.contains("Plant: 1 × Maple sapling"));
            assertTrue(text.contains("Protection (optional): 1 × full orange basket")); assertTrue(text.contains("Final stop"));
            verify(p,never()).getActiveFarmingPlantingRecommendation();
        } finally {g.dispose();}
    }
    @Test public void diseasedStopDoesNotSuggestReplantingOrAnotherPayment()
    {
        IronAssistantFarmingRunOverlay overlay=new IronAssistantFarmingRunOverlay(plugin(FarmingPatchSnapshot.State.DISEASED)); overlay.setClearChildren(false);
        Graphics2D g=new BufferedImage(400,500,BufferedImage.TYPE_INT_ARGB).createGraphics();
        try {overlay.render(g);String text=lines(overlay);assertTrue(text.contains("Cure crop"));assertFalse(text.contains("Plant:"));assertFalse(text.contains("Protection"));}
        finally {g.dispose();}
    }
    @Test public void bankBreakReplacesPlantingPromptUntilResume()
    {
        IronAssistantPlugin p=plugin(FarmingPatchSnapshot.State.READY);
        FarmingRunState run=new FarmingRunState(FarmingRunPreset.treesAndHerbs(false),false,
            java.util.List.of(patch(FarmingPatchSnapshot.State.READY)),0,0).atBank();
        when(p.getActiveFarmingRunState()).thenReturn(run);
        IronAssistantFarmingRunOverlay overlay=new IronAssistantFarmingRunOverlay(p);
        overlay.setClearChildren(false);
        Graphics2D g=new BufferedImage(300,400,BufferedImage.TYPE_INT_ARGB).createGraphics();
        try
        {
            overlay.render(g);
            String text=lines(overlay);
            assertTrue(text.contains("Bank · trip 2"));
            assertTrue(text.contains("Resume"));
            assertFalse(text.contains("Plant:"));
            assertFalse(text.contains("Protection"));
        }
        finally { g.dispose(); }
    }

    @Test public void repeatedFramesClearTheirRowsAndDisabledOrFinishedRunsHide()
    {
        IronAssistantPlugin p=plugin(FarmingPatchSnapshot.State.EMPTY);
        IronAssistantFarmingRunOverlay overlay=new IronAssistantFarmingRunOverlay(p);
        Graphics2D g=new BufferedImage(400,500,BufferedImage.TYPE_INT_ARGB).createGraphics();
        try
        {
            overlay.render(g);Dimension first=overlay.render(g);assertEquals(first,overlay.render(g));assertTrue(first.width >= 200 && first.height > 80);assertTrue(overlay.getPanelComponent().getChildren().isEmpty());
            when(p.shouldShowFarmingRunOverlay()).thenReturn(false);assertNull(overlay.render(g));
            when(p.shouldShowFarmingRunOverlay()).thenReturn(true);when(p.getActiveFarmingRunState()).thenReturn(null);assertNull(overlay.render(g));
        } finally {g.dispose();}
    }
}
