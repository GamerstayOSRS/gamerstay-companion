package com.ironassistant;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.production.ProductionPlan;
import com.ironassistant.production.ProductionPlanner;
import com.ironassistant.production.ProductionRecipe;
import com.ironassistant.session.SessionPlan;
import com.ironassistant.supplies.SupplyLedger;
import com.ironassistant.supplies.SupplyPlan;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.SpinnerNumberModel;
import net.runelite.client.util.LinkBrowser;

/** One recipe at a time; account refreshes update the result without rewriting input drafts. */
final class ProductionPlannerPanel extends JPanel
{
    private static final Color GOLD = CompanionTheme.GOLD, MUTED = CompanionTheme.MUTED, GREEN = CompanionTheme.MINT;
    private final IronAssistantPlugin plugin;
    private final Runnable saved;
    private final JComboBox<String> skill = new JComboBox<>(new String[]{"Herblore", "Crafting"});
    private final JComboBox<ProductionRecipe> recipe = new JComboBox<>();
    private final JSpinner quantity = new JSpinner(new SpinnerNumberModel(100, 1, ProductionPlanner.MAX_BATCH, 1));
    private final JSpinner target = new JSpinner(new SpinnerNumberModel(50, 1, 99, 1));
    private final JCheckBox group = new JCheckBox("Include Group Storage scan");
    private final JCheckBox budgets = new JCheckBox("Keep other supply budgets", true);
    private final JPanel result = column();
    private final JTextArea message = text("", GOLD);
    private final JButton save, highlight, ready;
    private final JButton back;
    private String profile;
    private boolean updating;
    private ProductionPlan shown;

    ProductionPlannerPanel(IronAssistantPlugin plugin, Runnable backAction, Runnable saved)
    {
        super(new BorderLayout());
        this.plugin = plugin;
        this.saved = saved;
        Body body = new Body();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(CompanionTheme.BASE);
        body.setBorder(BorderFactory.createEmptyBorder(4, 4, 8, 4));
        back = button("← Back to supplies", backAction);
        body.add(back);
        body.add(Box.createVerticalStrut(8));
        body.add(text("Make supplies", Color.WHITE));
        body.add(text("Turn stored materials into useful items and skill progress.", MUTED));
        body.add(skill);
        body.add(recipe);
        body.add(text("Batch to make", MUTED));
        body.add(quantity);
        ready = button("Use available materials", () -> act(() ->
        {
            ProductionPlan plan = currentPlan();
            if (!plan.requirements.isEmpty()) throw new IllegalArgumentException(String.join("; ", plan.requirements));
            if (plan.selectedCapacity < 1) throw new IllegalArgumentException("No complete set of ingredients in the selected scans.");
            quantity.setValue((int) Math.min(ProductionPlanner.MAX_BATCH, plan.selectedCapacity));
        }));
        body.add(ready);
        JPanel levelRow = new JPanel(new GridLayout(1, 2, 4, 0));
        levelRow.setOpaque(false);
        levelRow.add(target);
        levelRow.add(button("Plan to level", () -> act(() ->
        {
            target.commitEdit();
            int count = ProductionPlanner.batchesForLevel(plugin.getSupplySnapshot(), selected(), ((Number) target.getValue()).intValue());
            if (count == 0) throw new IllegalArgumentException("You have already reached that level.");
            quantity.setValue(count);
        })));
        target.setToolTipText("Use this recipe's base XP to calculate a batch for the target level.");
        body.add(text("Or choose a level goal", MUTED));
        body.add(levelRow);
        for (JCheckBox check : new JCheckBox[]{group, budgets})
        {
            check.setOpaque(false);
            check.setForeground(MUTED);
            check.addActionListener(e -> refresh());
            body.add(check);
        }
        group.setToolTipText("Last-seen shared stock. Other players may have used it; no team reservation is made.");
        budgets.setToolTipText("Subtract ingredient quantities budgeted across all your saved supply plans.");
        body.add(button("Update from scans", () -> act(() -> quantity.commitEdit())));
        body.add(Box.createVerticalStrut(6));
        body.add(result);
        body.add(Box.createVerticalStrut(6));
        highlight = button("Highlight ingredients", () -> act(() -> plugin.toggleProductionHighlights(profile, selected().id)));
        save = button("Save to session", () -> act(() ->
        {
            quantity.commitEdit();
            plugin.saveProductionTask(profile, selected().id, ((Number) quantity.getValue()).intValue(), group.isSelected(), budgets.isSelected());
            saved.run();
            message.setText("Batch saved. Open its recipe from Session; set a timer with Edit step.");
        }));
        body.add(highlight);
        body.add(save);
        body.add(button("Recipe on Wiki", () -> LinkBrowser.browse(selected().wikiUrl())));
        body.add(message);
        for (JComponent component : new JComponent[]{skill, recipe, quantity, target, group, budgets, levelRow}) size(component);
        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        add(scroll);
        skill.addActionListener(e -> { if (!updating) { fillRecipes(); resetTargetLevel(); refresh(); } });
        recipe.addActionListener(e -> { if (!updating) refresh(); });
        quantity.addChangeListener(e -> { if (!updating) refresh(); });
        fillRecipes();
    }

    void open(SessionPlan.Entry entry)
    {
        clear();
        profile = plugin.getPlanningProfile();
        back.setText(entry == null ? "← Back to supplies" : "← Back to session");
        if (profile == null) { refresh(); return; }
        updating = true;
        try
        {
            SupplyPlan plan = plugin.getSupplyPlan();
            group.setSelected(entry == null ? plan.includeGroupStorage : entry.productionIncludeGroup);
            budgets.setSelected(entry == null || entry.productionRespectBudgets);
            ProductionRecipe choice = entry == null ? null : ProductionRecipe.find(entry.productionRecipeId);
            int count = entry == null ? 100 : entry.productionBatches;
            if (entry == null)
                for (SupplyLedger.Row row : SupplyLedger.analyze(plugin.getSupplySnapshot(), plan))
                {
                    ProductionRecipe match = ProductionPlanner.forProduct(row.item);
                    if (row.missing() > 0 && match != null)
                    {
                        choice = match;
                        count = ProductionPlanner.batchesForShortage(match, row.missing());
                        break;
                    }
                }
            if (choice == null) choice = ProductionRecipe.find("prayer");
            skill.setSelectedItem(choice.skill);
            fillRecipes();
            recipe.setSelectedItem(choice);
            quantity.setValue(count);
            resetTargetLevel();
        }
        catch (RuntimeException ex)
        {
            clear();
            message.setText("Could not open this recipe. Your saved session was kept.");
            return;
        }
        finally { updating = false; }
        refresh();
    }

    void openTrainingBatch(String recipeId, int count, boolean includeGroup, boolean respectBudgets)
    {
        SessionPlan.Entry preview = new SessionPlan.Entry();
        preview.productionRecipeId = recipeId; preview.productionBatches = count;
        preview.productionIncludeGroup = includeGroup; preview.productionRespectBudgets = respectBudgets;
        open(preview);
        back.setText("← Back to banked XP");
    }

    void clear()
    {
        updating = true;
        profile = null;
        shown = null;
        group.setSelected(false);
        budgets.setSelected(true);
        quantity.setValue(100);
        target.setValue(50);
        message.setText("");
        result.removeAll();
        updating = false;
        save.setEnabled(false);
        highlight.setEnabled(false);
        ready.setEnabled(false);
    }

    void refresh()
    {
        if (updating) return;
        if (profile == null || !Objects.equals(profile, plugin.getPlanningProfile()))
        {
            clear();
            result.add(text("Open Make supplies after your account has loaded.", MUTED));
            revalidate(); repaint();
            return;
        }
        try
        {
            shown = currentPlan();
            result.removeAll();
            result.add(text(shown.outputLabel(), Color.WHITE));
            result.add(text("Stock covers " + Math.min(shown.batches, shown.selectedCapacity) + " / " + shown.batches,
                shown.ready() == shown.batches ? GREEN : GOLD));
            for (String requirement : shown.requirements) result.add(text(requirement, GOLD));
            result.add(text("Full batch: " + shown.xpLabel(), Color.WHITE));
            if (shown.projectedLevel > 0) result.add(text("Level " + shown.currentLevel + " → " + shown.projectedLevel + " after full batch", MUTED));
            for (ProductionPlan.Material material : shown.materials)
            {
                result.add(Box.createVerticalStrut(4));
                result.add(text(material.name + (material.reusable ? " (tool)" : ""), Color.WHITE));
                result.add(text("Need " + material.needed + " · Available " + material.available
                    + (material.missing() > 0 ? " · Short " + material.missing() : ""), material.missing() > 0 ? GOLD : MUTED));
                if (material.budgeted > 0) result.add(text(material.budgeted + " budgeted elsewhere · " + material.seen + " seen", MUTED));
            }
            if (shown.grimyToClean > 0) result.add(text("Clean " + shown.grimyToClean + " grimy herbs first.", MUTED));
            result.add(Box.createVerticalStrut(6));
            result.add(text(SupplyLedger.scanSummary(plugin.getSupplySnapshot(), group.isSelected()), MUTED));
            if (!shown.completeScan) result.add(text("Open unscanned storage to confirm these totals.", GOLD));
            if (group.isSelected()) result.add(text("Personal materials: " + shown.personalCapacity + " batches. Shared stock may have changed.", MUTED));
            result.add(text("Members' recipes. Base XP only; cleaning, boosts and bonus doses excluded. Materials are not reserved by this preview.", MUTED));
            save.setEnabled(true);
            highlight.setEnabled(true);
            ready.setEnabled(shown.requirements.isEmpty() && shown.selectedCapacity > 0);
            highlight.setText(plugin.isProductionHighlighted(profile, selected().id) ? "Clear ingredient highlights" : "Highlight ingredients");
            revalidate(); repaint();
        }
        catch (RuntimeException ex)
        {
            shown = null;
            save.setEnabled(false); highlight.setEnabled(false); ready.setEnabled(false);
            message.setText("Could not read production data. Refresh your account.");
        }
    }

    private ProductionPlan currentPlan()
    {
        plugin.requirePlanningProfile(profile);
        return ProductionPlanner.calculate(plugin.getSupplySnapshot(), plugin.getSupplyPlan(), selected(),
            ((Number) quantity.getValue()).intValue(), group.isSelected(), budgets.isSelected());
    }

    private ProductionRecipe selected() { return (ProductionRecipe) recipe.getSelectedItem(); }
    private void resetTargetLevel()
    {
        AccountSnapshot snapshot = plugin.getSupplySnapshot();
        AccountSnapshot.SkillSnapshot current = snapshot == null ? null : snapshot.skills.get(selected().skill.toLowerCase(java.util.Locale.ROOT));
        target.setValue(current == null ? 50 : Math.max(1, Math.min(99, current.level + 1)));
    }
    private void fillRecipes()
    {
        boolean previous = updating;
        updating = true;
        recipe.removeAllItems();
        for (ProductionRecipe candidate : ProductionRecipe.ALL)
            if (candidate.skill.equals(skill.getSelectedItem())) recipe.addItem(candidate);
        updating = previous;
    }
    private interface Action { void run() throws Exception; }
    private void act(Action action)
    {
        try { plugin.requirePlanningProfile(profile); message.setText(""); action.run(); refresh(); }
        catch (Exception ex) { message.setText(ex.getMessage() == null ? "Reopen Make supplies for this account." : ex.getMessage()); }
    }
    private static void size(JComponent component)
    {
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        component.setFont(CompanionTheme.BODY);
    }
    private static JPanel column()
    {
        JPanel panel = new JPanel(); panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false); panel.setAlignmentX(Component.LEFT_ALIGNMENT); return panel;
    }
    private static JButton button(String label, Runnable action)
    {
        JButton button = CompanionTheme.button(label); size(button); button.addActionListener(e -> action.run()); return button;
    }
    private static JTextArea text(String value, Color color)
    {
        JTextArea text = CompanionTheme.passiveText(value); text.setLineWrap(true); text.setWrapStyleWord(true);
        text.setOpaque(false); text.setForeground(color); text.setFont(CompanionTheme.BODY);
        text.setAlignmentX(Component.LEFT_ALIGNMENT); text.setColumns(16); return text;
    }
    private static final class Body extends JPanel implements Scrollable
    {
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 14; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
