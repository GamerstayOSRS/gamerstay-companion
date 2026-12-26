package com.ironassistant.overlay;

import com.ironassistant.IronAssistantPlugin;
import com.ironassistant.routines.FarmingPatchSnapshot;
import com.ironassistant.routines.FarmingPlantingAssignment;
import com.ironassistant.routines.FarmingPlantingBudget;
import com.ironassistant.routines.FarmingRunState;
import com.ironassistant.routines.FarmStep;
import com.ironassistant.routines.FarmTrip;
import com.ironassistant.routines.FarmPacking;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import net.runelite.client.plugins.timetracking.Tab;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.ProgressBarComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/** Movable, read-only guidance for the current stop in an active farming route. */
public class IronAssistantFarmingRunOverlay extends OverlayPanel
{
    private static final Color GREEN = new Color(0x65E1C4);
    private static final Color GOLD = new Color(0xF4C773);
    private final IronAssistantPlugin plugin;

    public IronAssistantFarmingRunOverlay(IronAssistantPlugin plugin)
    {
        this.plugin = plugin;
        setPosition(OverlayPosition.TOP_LEFT);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setMovable(true);
        setResizable(true);
        panelComponent.setBackgroundColor(new Color(20,27,35,220));
        panelComponent.setPreferredSize(new Dimension(225, 0));
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!plugin.shouldShowFarmingRunOverlay()) return null;
        FarmingRunState run = plugin.getActiveFarmingRunState();
        if (run == null || run.getCurrentStop() == null) return null;
        FarmingPatchSnapshot current = run.getCurrentStop();
        int number = run.getCurrentIndex() + 1;
        int total = run.getStops().size();
        panelComponent.getChildren().add(TitleComponent.builder().color(new Color(0x65E1C4)).text("Farming · stop " + number + " / " + total).build());
        ProgressBarComponent progress = new ProgressBarComponent();
        progress.setMaximum(total);
        progress.setValue(run.getCurrentIndex());
        progress.setForegroundColor(GREEN);
        progress.setLabelDisplayMode(ProgressBarComponent.LabelDisplayMode.TEXT_ONLY);
        progress.setCenterLabel(run.getCompleted()+" done"+(run.getSkipped()>0 ? "  ·  "+run.getSkipped()+" skipped" : ""));
        panelComponent.getChildren().add(progress);
        if (run.isBanking())
        {
            line("Bank · trip "+run.getTripNumber(),GOLD);
            FarmTrip trip=plugin.getFarmBankTrip();
            if (trip!=null)
            {
                line(trip.freeUp>0 ? trip.spaceHint() : "Deposit harvests · "+trip.pack.summary(),GOLD);
                int shown=0;
                for (FarmPacking.Line item:trip.pack.lines)
                {
                    if (!item.required || item.held && !item.check) continue;
                    if (shown++==3) { line("More in Runs",ColorScheme.LIGHT_GRAY_COLOR); break; }
                    line(item.check ? item.label() : (item.needed-item.packed)+" × "+item.name,Color.WHITE);
                }
            }
            line("Runs → Resume: "+current.getTitle(),GREEN);
            return super.render(graphics);
        }
        line(current.getTitle()+(run.isMixed() ? current.getTab()==Tab.HERB ? " · Herb" :
            current.getTab()==Tab.FRUIT_TREE ? " · Fruit tree" : " · Tree" : ""), Color.WHITE);
        FarmStep step=plugin.getActiveFarmStep();
        if (step==null) line(actionFor(current),stateColor(current));
        else line(step.prompt,step.done ? GREEN : GOLD);

        boolean planting = FarmingPlantingBudget.needsPlanting(current);
        FarmingPlantingAssignment assignment = plugin.getActiveFarmingPlantingAssignment();
        if (planting && (step==null || !step.planted && !step.prompt.startsWith("Plant ")) && assignment != null && assignment.getQuantity() > 0 && !assignment.getPlantingItem().isEmpty())
        {
            line((assignment.isContractReserved() ? "Contract: " : "Plant: ") + assignment.getQuantity() + " × " + assignment.getPlantingItem(),
                assignment.isAvailable() ? GREEN : GOLD);
            if (!assignment.isAvailable()) line("Sapling / seed still needed", GOLD);
        }
        String payment = plugin.getActiveFarmingProtectionPayment();
        if (planting && payment != null && !payment.isEmpty()) line("Protection (optional): " + payment, ColorScheme.LIGHT_GRAY_COLOR);

        String status = plugin.getActiveFarmingPatchConfirmationStatus();
        if (step==null && status != null && !status.isEmpty() && !status.equals("Go to the patch") && !status.equals("Continue to the patch"))
            line(status, ColorScheme.LIGHT_GRAY_COLOR);
        String compost = plugin.getActiveFarmingCompostStatus();
        if (planting && compost != null && !compost.isEmpty()) line(compost, compost.startsWith("⚠") ? GOLD : GREEN);
        if (run.bankNext()) line("Next: bank to restock",GOLD);
        else line(number < total ? "Next: " + run.getStops().get(number).getTitle() : "Final stop", ColorScheme.LIGHT_GRAY_COLOR);
        if (!plugin.isFarmingRouteAutoAdvanceEnabled()) line(step!=null && step.done ? "Use Next stop" : "Manual advance", GOLD);
        return super.render(graphics);
    }

    private void line(String text, Color color)
    {
        // One full-width column lets long patch names and compound payments wrap.
        panelComponent.getChildren().add(LineComponent.builder().left(text).leftColor(color).build());
    }

    private static String actionFor(FarmingPatchSnapshot patch)
    {
        switch (patch.getState())
        {
            case READY:
                if (patch.getTab() == Tab.BUSH) return "Harvest berries";
                if (patch.getTab() == Tab.TREE || patch.getTab() == Tab.FRUIT_TREE
                    || patch.getTab() == Tab.SPECIAL && FarmingPlantingBudget.needsPlanting(patch))
                    return "Check health; harvest or replace";
                if (patch.getTab() == Tab.SPECIAL) return "Check health / harvest";
                return "Harvest and replant";
            case DISEASED: return "Cure crop";
            case DEAD: return "Clear and replant";
            case EMPTY: return "Plant patch";
            default: return patch.getStateLabel();
        }
    }

    private static Color stateColor(FarmingPatchSnapshot patch)
    {
        switch (patch.getState())
        {
            case READY: return GREEN;
            case DISEASED: case DEAD: return new Color(230, 105, 95);
            case EMPTY: return GOLD;
            default: return ColorScheme.LIGHT_GRAY_COLOR;
        }
    }
}
