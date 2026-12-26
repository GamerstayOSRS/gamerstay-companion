package com.ironassistant;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.supplies.SupplyLedger;
import com.ironassistant.supplies.SupplyPlan;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.SpinnerNumberModel;

/** Small local budget editor. Does not estimate combat consumption or move items. */
final class SupplyPlannerPanel extends JPanel
{
    private static final Color GOLD = CompanionTheme.GOLD;
    private static final Color MUTED = CompanionTheme.MUTED;
    private final IronAssistantPlugin plugin;
    private final JPanel totals = column();
    private final JPanel goals = column();
    private final JComboBox<String> goalChoice = new JComboBox<>();
    private final JComboBox<String> itemChoice = new JComboBox<>();
    private final JSpinner quantity = new JSpinner(new SpinnerNumberModel(1, 1, 1_000_000, 1));
    private final JCheckBox includeGroup = new JCheckBox("Include Group Storage scan");
    private final JTextArea message = text("", GOLD);
    private final JLabel unit = new JLabel("Quantity (items)");
    private final Map<String, String> goalIds = new LinkedHashMap<>();
    private String shownAccount;
    private String shownProfile;
    private final JButton save = CompanionTheme.button("Save budget");

    SupplyPlannerPanel(IronAssistantPlugin plugin, Runnable back, Runnable production, Runnable training)
    {
        super(new BorderLayout());
        this.plugin = plugin;
        Body body = new Body();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(CompanionTheme.BASE);
        body.setBorder(BorderFactory.createEmptyBorder(4, 4, 8, 4));
        JButton returnButton = button("← Back to tasks", back);
        body.add(returnButton);
        body.add(Box.createVerticalStrut(8));
        body.add(text("Supply plans", Color.WHITE));
        body.add(text("Set a trip budget for each goal. Shared items are counted across all goals.", MUTED));
        body.add(Box.createVerticalStrut(6));
        body.add(totals);
        body.add(button("Make supplies", production));
        body.add(button("Banked XP", training));
        body.add(button("Update totals", this::refresh));
        includeGroup.setOpaque(false);
        includeGroup.setForeground(MUTED);
        includeGroup.setFont(CompanionTheme.BODY);
        includeGroup.setToolTipText("Last-seen shared stock; teammates may use it. Budgets are local to you.");
        includeGroup.addActionListener(e -> act(() -> plugin.includeGroupSupplies(shownProfile, includeGroup.isSelected())));
        body.add(includeGroup);
        body.add(Box.createVerticalStrut(8));
        goalChoice.setEditable(true);
        itemChoice.setEditable(true);
        for (JComponent component : Arrays.asList(goalChoice, itemChoice, quantity, save))
        {
            component.setAlignmentX(Component.LEFT_ALIGNMENT);
            component.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
            component.setFont(CompanionTheme.BODY);
        }
        body.add(text("Goal / trip", MUTED));
        body.add(goalChoice);
        body.add(text("Item (exact game name)", MUTED));
        body.add(itemChoice);
        itemChoice.addActionListener(e -> updateUnit());
        unit.setForeground(MUTED);
        unit.setFont(CompanionTheme.BODY);
        body.add(unit);
        body.add(quantity);
        body.add(Box.createVerticalStrut(5));
        save.addActionListener(e -> act(() ->
        {
            quantity.commitEdit();
            String title = entry(goalChoice).trim();
            if (title.isEmpty()) throw new IllegalArgumentException("Name this goal or trip.");
            String id = goalIds.get(title);
            if (id == null) id = "custom:" + java.util.UUID.randomUUID();
            plugin.setSupplyBudget(shownProfile, id, title, entry(itemChoice), ((Number) quantity.getValue()).longValue());
        }));
        body.add(save);
        body.add(message);
        body.add(Box.createVerticalStrut(8));
        body.add(goals);
        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        add(scroll);
    }

    void open(String id, String title)
    {
        refresh();
        if (id != null && title != null)
        {
            goalIds.put(title, id);
            goalChoice.setSelectedItem(title);
        }
    }

    void refresh()
    {
        try
        {
            SupplyPlan plan = plugin.getSupplyPlan();
            AccountSnapshot snapshot = plugin.getSupplySnapshot();
            String profile = plugin.getSupplyProfileId();
            String account = snapshot == null ? null : snapshot.account.username + ":" + plugin.getSupplyProfileId();
            if (!java.util.Objects.equals(shownAccount, account))
            {
                goalIds.clear();
                goalChoice.setSelectedItem("");
                itemChoice.setSelectedItem("");
                shownAccount = account;
                shownProfile = profile;
                quantity.setValue(1);
                message.setText("");
            }
            save.setEnabled(snapshot != null);
            includeGroup.setEnabled(snapshot != null);
            includeGroup.setSelected(plan.includeGroupStorage);
            String selectedGoal = entry(goalChoice);
            String selectedItem = entry(itemChoice);
            goalChoice.removeAllItems();
            // Preserve an opened task's identity until its first budget is saved.
            Map<String, String> previousIds = new LinkedHashMap<>(goalIds);
            goalIds.clear();
            for (SupplyPlan.Goal goal : plan.goals)
            {
                goalIds.put(goal.title, goal.id);
                goalChoice.addItem(goal.title);
            }
            if (previousIds.containsKey(selectedGoal) && !goalIds.containsKey(selectedGoal))
                goalIds.put(selectedGoal, previousIds.get(selectedGoal));
            goalChoice.setSelectedItem(selectedGoal);
            TreeSet<String> items = new TreeSet<>(SupplyLedger.stock(snapshot, plan.includeGroupStorage).keySet());
            items.addAll(Arrays.asList("prayer potion", "super restore", "shark", "lobster", "broad bolts", "death rune"));
            for (SupplyPlan.Goal goal : plan.goals) items.addAll(goal.items.keySet());
            itemChoice.removeAllItems();
            for (String item : items) itemChoice.addItem(item);
            itemChoice.setSelectedItem(selectedItem);
            totals.removeAll();
            totals.add(text(SupplyLedger.scanSummary(snapshot, plan.includeGroupStorage), MUTED));
            boolean complete = SupplyLedger.hasCompleteScan(snapshot, plan.includeGroupStorage);
            if (!complete) totals.add(text("Open unscanned storage to confirm shortages.", GOLD));
            int shown = 0;
            java.util.List<SupplyLedger.Row> ledger = SupplyLedger.analyze(snapshot, plan);
            for (SupplyLedger.Row row : ledger)
            {
                if (row.missing() == 0) continue;
                if (++shown > 3) continue;
                totals.add(text((complete ? "Short " : "Uncovered ") + row.missing() + " " + SupplyLedger.label(row.item), GOLD));
            }
            if (shown > 3) totals.add(text("+" + (shown - 3) + " more in totals below", MUTED));
            if (shown == 0) totals.add(text(plan.goals.isEmpty() ? "No supply budgets yet."
                : "Planned quantities covered by the last scan.", MUTED));

            goals.removeAll();
            if (!plan.goals.isEmpty())
            {
                goals.add(text("Combined totals", Color.WHITE));
                for (SupplyLedger.Row row : ledger)
                {
                    JTextArea line = text(SupplyLedger.label(row.item) + "\nSeen " + row.owned + " · Planned " + row.planned
                        + (row.missing() > 0 ? (complete ? " · Short " : " · Uncovered ") + row.missing() : " · Spare " + row.spare()), MUTED);
                    line.setToolTipText(String.join("; ", row.goals));
                    goals.add(line);
                    goals.add(Box.createVerticalStrut(4));
                }
                goals.add(text("Budgets stay until you edit or remove them.", MUTED));
            }
            for (SupplyPlan.Goal goal : plan.goals)
            {
                goals.add(Box.createVerticalStrut(8));
                goals.add(text(goal.title, Color.WHITE));
                for (Map.Entry<String, Long> item : goal.items.entrySet())
                {
                    JPanel row = new JPanel(new BorderLayout(3, 0));
                    row.setOpaque(false);
                    row.setAlignmentX(Component.LEFT_ALIGNMENT);
                    JButton edit = button(item.getValue() + " " + SupplyLedger.label(item.getKey()), () ->
                    {
                        goalChoice.setSelectedItem(goal.title);
                        itemChoice.setSelectedItem(item.getKey());
                        quantity.setValue(item.getValue().intValue());
                    });
                    edit.setToolTipText("Edit this budget");
                    row.add(edit);
                    JButton remove = button("×", () -> act(() -> plugin.removeSupplyBudget(profile, goal.id, item.getKey())));
                    remove.setToolTipText("Remove this item from the goal");
                    row.add(remove, BorderLayout.EAST);
                    row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
                    goals.add(row);
                }
                goals.add(button("Finish / remove this plan", () -> act(() -> plugin.removeSupplyBudget(profile, goal.id, null))));
            }
            revalidate();
            repaint();
        }
        catch (RuntimeException ex) { message.setText("Could not load supply plans. Saved data was kept."); }
    }

    private void updateUnit() { unit.setText(SupplyLedger.inDoses(entry(itemChoice)) ? "Quantity (doses)" : "Quantity (items)"); }
    private static String entry(JComboBox<String> combo)
    {
        Object value = combo.getEditor().getItem();
        return value == null ? "" : value.toString();
    }
    private interface Action { void run() throws Exception; }
    private void act(Action action)
    {
        try { action.run(); message.setText(""); refresh(); }
        catch (Exception ex) { message.setText(ex instanceof IllegalArgumentException ? ex.getMessage() : "Could not save supply plans. Try refreshing your account."); }
    }
    private static JPanel column()
    {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return panel;
    }
    private static JButton button(String name, Runnable action)
    {
        JButton button = CompanionTheme.button(name);
        button.setFont(CompanionTheme.BODY);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        button.addActionListener(e -> action.run());
        return button;
    }
    private static JTextArea text(String value, Color color)
    {
        JTextArea text = CompanionTheme.passiveText(value);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setOpaque(false);
        text.setForeground(color);
        text.setFont(CompanionTheme.BODY);
        text.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.setColumns(18);
        return text;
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
