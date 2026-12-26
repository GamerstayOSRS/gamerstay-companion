package com.ironassistant;

import com.ironassistant.production.ProductionPlan;
import com.ironassistant.production.ProductionRecipe;
import com.ironassistant.supplies.SupplyLedger;
import com.ironassistant.training.BankedTraining;
import java.awt.*;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.*;

/** Overview and an ordered forecast; recipe editing stays in the existing Make supplies screen. */
final class BankedTrainingPanel extends JPanel
{
    static final class Batch
    {
        final String profile;
        final BankedTraining.Forecast forecast;
        final BankedTraining.Step step;
        Batch(String profile, BankedTraining.Forecast forecast, BankedTraining.Step step)
        { this.profile = profile; this.forecast = forecast; this.step = step; }
    }
    private static final Color GOLD = CompanionTheme.GOLD, MUTED = CompanionTheme.MUTED;
    private final IronAssistantPlugin plugin;
    private final Consumer<Batch> openBatch;
    private final JComboBox<String> skill = new JComboBox<>(new String[]{"Herblore", "Crafting"});
    private final JComboBox<Object> priority = new JComboBox<>();
    private final JCheckBox group = new JCheckBox("Include Group Storage scan");
    private final JCheckBox budgets = new JCheckBox("Keep supply budgets", true);
    private final JComboBox<BankedTraining.Step> steps = new JComboBox<>();
    private final JComboBox<BankedTraining.Opportunity> leftovers = new JComboBox<>();
    private final JTextArea summary = text("", Color.WHITE), detail = text("", MUTED), remainder = text("", MUTED), message = text("", GOLD);
    private final JButton review;
    private final RefreshScrollPane scroll;
    private String profile, fingerprint;
    private boolean updating;
    private BankedTraining.Forecast shown;

    BankedTrainingPanel(IronAssistantPlugin plugin, Runnable back, Consumer<Batch> openBatch)
    {
        super(new BorderLayout()); this.plugin = plugin; this.openBatch = openBatch;
        Body body = new Body(); body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(CompanionTheme.BASE); body.setBorder(BorderFactory.createEmptyBorder(4, 4, 8, 4));
        body.add(button("← Back to supplies", back)); body.add(Box.createVerticalStrut(8));
        body.add(text("Banked XP", Color.WHITE));
        body.add(text("An ordered training forecast from your carried items and last storage scans. Covers supported potions and glassblowing.", MUTED));
        body.add(skill); body.add(text("Use these materials first", MUTED)); body.add(priority);
        body.add(group); body.add(budgets); body.add(button("Update forecast", this::refresh));
        body.add(Box.createVerticalStrut(6)); body.add(summary);
        body.add(Box.createVerticalStrut(8)); body.add(text("Training order", Color.WHITE)); body.add(steps); body.add(detail);
        review = button("Review selected batch", this::review); body.add(review);
        body.add(Box.createVerticalStrut(8)); body.add(text("Unused materials", Color.WHITE)); body.add(leftovers); body.add(remainder);
        body.add(Box.createVerticalStrut(8));
        body.add(text("Follow the steps in order. This is a priority-based forecast, not a maximum-XP guarantee. Base recipe XP only; herb-cleaning XP, bonuses and future purchases are excluded. Alternative uses below are not added to the total.", MUTED));
        body.add(message);
        for (JComponent component : new JComponent[]{skill, priority, group, budgets, steps, leftovers})
        { component.setAlignmentX(Component.LEFT_ALIGNMENT); component.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28)); component.setFont(CompanionTheme.BODY); }
        for (JCheckBox check : new JCheckBox[]{group, budgets}) { check.setOpaque(false); check.setForeground(MUTED); check.addActionListener(e -> refresh()); }
        group.setToolTipText("Optional shared stock can change when teammates use it. No team reservation is made.");
        priority.setToolTipText("Prefer this recipe when usable; other supported recipes can train toward its level first.");
        scroll = new RefreshScrollPane(body); add(scroll);
        skill.addActionListener(e -> { if (!updating) { fillPriorities(); steps.setSelectedIndex(-1); refresh(); } });
        priority.addActionListener(e -> { if (!updating) refresh(); });
        steps.addActionListener(e -> { if (!updating) showStep(); });
        leftovers.addActionListener(e -> { if (!updating) showOpportunity(); });
        fillPriorities(); review.setEnabled(false);
    }

    void open() { refresh(); }
    void clear()
    {
        updating = true;
        try
        {
            profile = null; shown = null; fingerprint = null; skill.setSelectedIndex(0); fillPriorities();
            group.setSelected(false); budgets.setSelected(true); steps.removeAllItems(); leftovers.removeAllItems();
            summary.setText("Log in and refresh your account to forecast training."); detail.setText(""); remainder.setText(""); message.setText(""); review.setEnabled(false);
        }
        finally { updating = false; }
    }
    private void fillPriorities()
    {
        boolean before = updating; updating = true;
        priority.removeAllItems(); priority.addItem("Highest base XP first");
        for (ProductionRecipe recipe : ProductionRecipe.ALL) if (recipe.skill.equals(skill.getSelectedItem())) priority.addItem(recipe);
        updating = before;
    }
    private String priorityId() { Object value = priority.getSelectedItem(); return value instanceof ProductionRecipe ? ((ProductionRecipe)value).id : BankedTraining.AUTO; }
    private BankedTraining.Forecast calculate()
    { return BankedTraining.calculate(plugin.getSupplySnapshot(), plugin.getSupplyPlan(), (String)skill.getSelectedItem(), priorityId(), group.isSelected(), budgets.isSelected()); }

    void refresh()
    {
        if (updating || priority.isPopupVisible() || steps.isPopupVisible() || leftovers.isPopupVisible()) return;
        String current = plugin.getPlanningProfile();
        if (!Objects.equals(current, profile)) { clear(); profile = current; }
        if (profile == null) { clear(); return; }
        try
        {
            BankedTraining.Forecast next = calculate();
            String scan = SupplyLedger.scanSummary(plugin.getSupplySnapshot(), next.includeGroup);
            String key = signature(next) + scan;
            if (key.equals(fingerprint)) return;
            fingerprint = key;
            scroll.refresh(() -> render(next, scan), true);
        }
        catch (RuntimeException ex)
        { shown = null; fingerprint = null; summary.setText("Could not calculate training: " + ex.getMessage()); detail.setText(""); remainder.setText(""); steps.removeAllItems(); leftovers.removeAllItems(); review.setEnabled(false); }
    }
    private static String signature(BankedTraining.Forecast forecast)
    {
        StringBuilder value = new StringBuilder(forecast.skill).append(forecast.priority).append(forecast.includeGroup).append(forecast.respectBudgets).append(forecast.completeScan)
            .append(forecast.blocked).append(forecast.currentXp).append(forecast.gainedXp).append(forecast.reserved).append(forecast.limited).append(forecast.xpCapped);
        for (BankedTraining.Step step : forecast.steps) value.append(step.recipe.id).append(step.batches).append(step.ingredients);
        for (BankedTraining.Opportunity item : forecast.opportunities) value.append(item.recipe.id).append(item.primary).append(item.missing).append(item.gate);
        return value.toString();
    }
    private void render(BankedTraining.Forecast next, String scan)
    {
        int selected = steps.getSelectedIndex();
        BankedTraining.Opportunity old = (BankedTraining.Opportunity)leftovers.getSelectedItem();
        updating = true; shown = next;
        try
        {
            StringBuilder text = new StringBuilder(scan).append('\n');
            if (!next.blocked.isEmpty()) text.append(next.blocked);
            else
            {
                text.append(ProductionPlan.number(next.gainedXp)).append(" base ").append(next.skill).append(" XP\n")
                    .append("Level ").append(next.currentLevel).append(" → ").append(next.projectedLevel).append(" with this order\n");
                if (next.projectedLevel < 99) text.append(ProductionPlan.number(next.xpToNextLevel())).append(" XP still needed for level ").append(next.projectedLevel + 1).append('\n');
                text.append(next.steps.size()).append(" training steps");
                if (next.steps.isEmpty()) text.append(" · no usable batch in the selected scans");
            }
            if (!next.completeScan) text.append("\nOpen unscanned storage to confirm available materials.");
            if (next.includeGroup) text.append("\nIncludes shared stock; recheck before using it.");
            if (!next.reserved.isEmpty()) text.append("\nProtected ingredient budgets: ").append(next.reserved.size()).append(" item types");
            if (next.xpCapped) text.append("\nStops at the 200m XP cap.");
            if (next.limited) text.append("\nForecast capped at 1,000,000 items per recipe.");
            summary.setText(text.toString());
            steps.removeAllItems(); for (BankedTraining.Step step : next.steps) steps.addItem(step);
            if (!next.steps.isEmpty()) steps.setSelectedIndex(Math.max(0, Math.min(selected, next.steps.size() - 1)));
            leftovers.removeAllItems();
            for (BankedTraining.Opportunity item : next.opportunities)
            { leftovers.addItem(item); if (old != null && old.recipe.id.equals(item.recipe.id)) leftovers.setSelectedItem(item); }
            steps.setVisible(!next.steps.isEmpty()); leftovers.setVisible(!next.opportunities.isEmpty());
            review.setEnabled(!next.steps.isEmpty());
        }
        finally { updating = false; }
        showStep(); showOpportunity(); revalidate();
    }
    private void showStep()
    {
        BankedTraining.Step step = (BankedTraining.Step)steps.getSelectedItem();
        if (step == null) { detail.setText(""); return; }
        StringBuilder text = new StringBuilder("Step ").append(steps.getSelectedIndex() + 1).append(" · ").append(ProductionPlan.number(step.xp))
            .append(" XP\nLevel ").append(step.fromLevel).append(" → ").append(step.toLevel);
        if (shown != null && step.recipe.level > shown.currentLevel) text.append("\nUnlocks after earlier steps; needs level ").append(step.recipe.level);
        step.ingredients.forEach((item, count) -> text.append('\n').append(count).append(" × ").append(item));
        detail.setText(text.toString());
    }
    private void showOpportunity()
    {
        BankedTraining.Opportunity item = (BankedTraining.Opportunity)leftovers.getSelectedItem();
        if (item == null) { remainder.setText("No unused primary materials for supported recipes."); return; }
        StringBuilder text = new StringBuilder().append(item.primary).append(" remaining primary materials for ").append(item.recipe.name);
        if (!item.gate.isEmpty()) text.append('\n').append(item.gate);
        item.missing.forEach((name, count) -> text.append("\nNeed ").append(count).append(" × ").append(name).append(" to use them all"));
        if (item.gate.isEmpty() && item.missing.isEmpty()) text.append("\nRemaining stock exceeds this forecast's batch limit.");
        text.append("\nAlternatives can share these same materials."); remainder.setText(text.toString());
    }
    private void review()
    {
        try
        {
            plugin.requirePlanningProfile(profile);
            int index = steps.getSelectedIndex();
            if (shown == null || index < 0) return;
            BankedTraining.Forecast fresh = calculate();
            if (!signature(shown).equals(signature(fresh))) { refresh(); message.setText("Materials or XP changed. Review the updated forecast first."); return; }
            openBatch.accept(new Batch(profile, shown, shown.steps.get(index))); message.setText("");
        }
        catch (RuntimeException ex) { message.setText(ex.getMessage()); }
    }
    private static JButton button(String label, Runnable action)
    { JButton button = CompanionTheme.button(label); button.setFont(CompanionTheme.BODY); button.setAlignmentX(Component.LEFT_ALIGNMENT); button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28)); button.addActionListener(e -> action.run()); return button; }
    private static JTextArea text(String value, Color color)
    { JTextArea text = CompanionTheme.passiveText(value); text.setLineWrap(true); text.setWrapStyleWord(true); text.setOpaque(false); text.setForeground(color); text.setFont(CompanionTheme.BODY); text.setAlignmentX(Component.LEFT_ALIGNMENT); return text; }
    private static final class Body extends JPanel implements Scrollable
    {
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 14; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(40, r.height - 40); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
