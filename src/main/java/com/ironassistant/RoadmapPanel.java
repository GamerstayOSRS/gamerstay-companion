package com.ironassistant;

import com.ironassistant.roadmap.Roadmap;
import com.ironassistant.roadmap.RoadmapStore;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.Locale;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

final class RoadmapPanel extends JPanel
{
    private static final Color GOLD = CompanionTheme.GOLD, GREEN = CompanionTheme.MINT, MUTED = CompanionTheme.MUTED;
    private final IronAssistantPlugin plugin;
    private final JTextField search = new JTextField();
    private final JComboBox<Roadmap.Choice> choices = new JComboBox<>();
    private final JComboBox<String> section = new JComboBox<>(new String[]{"Next steps", "All remaining quests", "Training goals"});
    private final JPanel goals = column(), results = column();
    private final JTextArea status = text("", MUTED), message = text("", GOLD);
    private final JButton add;
    private final JCheckBox hideCompleted;
    private final JTextArea pickerStatus = text("", MUTED);
    private final JTextArea progress = text("", GREEN);
    private final JProgressBar completed = new JProgressBar();
    private final JPanel picker = column();
    private final JScrollPane scroll;
    private Roadmap.Plan shown = new Roadmap.Plan();
    private String profile;
    private String suggestedGoal;

    RoadmapPanel(IronAssistantPlugin plugin)
    {
        super(new BorderLayout());
        this.plugin = plugin;
        hideCompleted = new JCheckBox("Hide completed quests", plugin.isRoadmapHideCompleted());
        hideCompleted.setOpaque(false); hideCompleted.setForeground(MUTED); size(hideCompleted);
        hideCompleted.setToolTipText("Hide finished quests without deleting saved goals. Uncheck to see and manage them.");
        hideCompleted.addActionListener(e ->
        {
            plugin.setRoadmapHideCompleted(hideCompleted.isSelected());
            render();
        });
        Body body = new Body();
        JTextArea heading = text("Quest roadmap", GOLD);
        heading.setFont(CompanionTheme.TITLE.deriveFont(15f));
        body.add(heading);
        body.add(progress);
        completed.setAlignmentX(Component.LEFT_ALIGNMENT);
        completed.setMinimumSize(new Dimension(0, 6));
        completed.setPreferredSize(new Dimension(100, 6));
        completed.setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));
        completed.setBackground(CompanionTheme.CONTROL);
        completed.setForeground(GREEN);
        completed.getAccessibleContext().setAccessibleName("Completed roadmap entries");
        body.add(completed);
        body.add(Box.createVerticalStrut(5));
        body.add(hideCompleted);
        body.add(goals);
        body.add(Box.createVerticalStrut(6));
        picker.add(text("Find a quest or miniquest", MUTED));
        size(search); size(choices); size(section);
        search.setToolTipText("Search the bundled quest catalogue.");
        picker.add(search); picker.add(Box.createVerticalStrut(4)); picker.add(choices); picker.add(pickerStatus);
        add = button("Add goal", () -> act(() ->
        {
            Roadmap.Choice selected = (Roadmap.Choice) choices.getSelectedItem();
            if (selected != null) plugin.changeRoadmapGoal(shown, selected.id, true);
        }));
        picker.add(add);
        body.add(picker);
        body.add(Box.createVerticalStrut(4));
        body.add(button("Refresh roadmap", () -> { message.setText(""); plugin.requestRoadmap(true); }));
        body.add(Box.createVerticalStrut(6));
        body.add(status);
        body.add(section);
        body.add(Box.createVerticalStrut(5));
        body.add(results);
        body.add(message);
        body.add(Box.createVerticalStrut(7));
        body.add(text("Base levels only. Boosts and future rewards are excluded. Quest data: Sep 2026.", MUTED));
        scroll = new JScrollPane(body);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setBackground(CompanionTheme.BASE);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        add(scroll);
        search.getDocument().addDocumentListener(new DocumentListener()
        {
            public void insertUpdate(DocumentEvent e) { fillChoices(); }
            public void removeUpdate(DocumentEvent e) { fillChoices(); }
            public void changedUpdate(DocumentEvent e) { fillChoices(); }
        });
        section.addActionListener(e -> renderResults());
        refresh();
    }

    void findGoal(String id)
    {
        suggestedGoal = id;
        try { search.setText(net.runelite.api.Quest.valueOf(id).getName()); }
        catch (IllegalArgumentException ex) { search.setText(""); }
        fillChoices();
    }
    void clear()
    {
        suggestedGoal = null;
        scroll.getVerticalScrollBar().setValue(0);
        profile = null; shown = new Roadmap.Plan(); search.setText(""); section.setSelectedIndex(0); message.setText(""); render();
    }
    void refresh()
    {
        String current = plugin.getPlanningProfile();
        if (!Objects.equals(profile, current)) { clear(); profile = current; }
        Roadmap.Plan next = plugin.getRoadmap();
        shown = next == null ? new Roadmap.Plan() : next;
        if (!Objects.equals(shown.profile, current)) shown = new Roadmap.Plan();
        render();
    }
    private void render()
    {
        goals.removeAll();
        Roadmap.Plan expected = shown;
        int total = shown.choices.size();
        int finished = (int) shown.choices.stream().filter(choice -> choice.complete).count();
        boolean counted = shown.available && total > 0;
        boolean allDone = counted && finished == total;
        completed.setVisible(counted);
        progress.setVisible(counted);
        completed.setMaximum(total);
        completed.setValue(finished);
        progress.setText(finished + " / " + total + " entries complete");
        progress.setToolTipText("Includes miniquests and individual quest stages, not a quest point count.");
        completed.setToolTipText(progress.getToolTipText());
        boolean allSelected = counted && hideCompleted.isSelected()
            && shown.choices.stream().allMatch(c -> c.complete || shown.targets.contains(c.id));
        picker.setVisible(!allSelected && shown.targets.size() < RoadmapStore.MAX_GOALS);
        int hiddenGoals = 0;
        for (String id : shown.targets)
        {
            if (hideCompleted.isSelected() && shown.isComplete(id)) { hiddenGoals++; continue; }
            JPanel row = column();
            row.add(text(shown.name(id), Color.WHITE));
            JButton remove = button("Remove goal", () -> act(() -> plugin.changeRoadmapGoal(expected, id, false)));
            remove.setEnabled(shown.editable); row.add(remove); goals.add(row); goals.add(Box.createVerticalStrut(5));
        }
        if (hiddenGoals > 0) goals.add(text(hiddenGoals + (hiddenGoals == 1 ? " completed goal hidden." : " completed goals hidden.")
            + " Uncheck to manage.", MUTED));
        if (allDone) goals.add(text("All quests and miniquests in this catalogue are complete. Check Plan for other goals.", GREEN));
        else if (allSelected) goals.add(text("All remaining quests are on your roadmap.", MUTED));
        else if (shown.targets.size() >= RoadmapStore.MAX_GOALS)
            goals.add(text("All three slots are full. Remove a goal to add another.", MUTED));
        status.setText(shown.status);
        status.setVisible(!allDone);
        section.setVisible(!allDone && !shown.steps.isEmpty());
        section.setEnabled(shown.available);
        fillChoices();
        renderResults();
        goals.revalidate(); goals.repaint();
    }
    private void fillChoices()
    {
        Roadmap.Choice selected = (Roadmap.Choice) choices.getSelectedItem();
        String preferredId = suggestedGoal != null ? suggestedGoal : selected == null ? null : selected.id;
        String filter = search.getText().trim().toLowerCase(Locale.ROOT);
        choices.removeAllItems();
        if (shown != null) for (Roadmap.Choice choice : shown.choices)
            if (!shown.targets.contains(choice.id) && (!hideCompleted.isSelected() || !choice.complete)
                && choice.name.toLowerCase(Locale.ROOT).contains(filter))
            {
                choices.addItem(choice);
                if (choice.id.equals(preferredId)) { choices.setSelectedItem(choice); suggestedGoal = null; }
            }
        if (add != null) add.setEnabled(shown != null && shown.editable && shown.available && shown.targets.size() < RoadmapStore.MAX_GOALS && choices.getItemCount() > 0);
        choices.setEnabled(shown != null && shown.available);
        pickerStatus.setText(shown != null && shown.available && choices.getItemCount() == 0
            ? (hideCompleted.isSelected() ? "No matching unfinished quests to add." : "No matching quests to add.") : "");
        pickerStatus.setVisible(!pickerStatus.getText().isEmpty());
    }
    private void renderResults()
    {
        results.removeAll();
        if (shown == null) return;
        for (String warning : shown.warnings) results.add(text(warning, GOLD));
        if (!hideCompleted.isSelected()) for (String goal : shown.completedGoals) results.add(text("✓ Goal complete: " + goal, GREEN));
        int selected = section.getSelectedIndex();
        if (shown.steps.isEmpty())
        {
            if (shown.available && !shown.targets.isEmpty() && !shown.choices.stream().allMatch(c -> c.complete))
                results.add(text("Your selected goals are complete.", GREEN));
        }
        else if (selected == 2)
        {
            for (Roadmap.Training training : shown.training) results.add(trainingCard(training));
            if (shown.available && !shown.targets.isEmpty() && shown.training.isEmpty()) results.add(text("No known skill gaps in the remaining chain.", MUTED));
        }
        else if (selected == 1)
        {
            for (Roadmap.Step step : shown.steps) results.add(questCard(step));
        }
        else
        {
            int ready = 0;
            for (Roadmap.Step step : shown.steps) if (step.canWorkOn() && ready++ < 2) results.add(questCard(step));
            if (ready > 2) results.add(text((ready - 2) + (ready == 3 ? " more quest meets" : " more quests meet")
                + " the checks. See All remaining quests.", MUTED));
            int count = 0;
            for (Roadmap.Training training : shown.training) if (count++ < 2) results.add(trainingCard(training));
            if (count > 2) results.add(text((count - 2) + (count == 3 ? " more skill has" : " more skills have")
                + " milestones. See Training goals.", MUTED));
            if (ready == 0 && !shown.steps.isEmpty())
            {
                results.add(text("Quest gates to resolve", GOLD));
                for (int i = 0; i < Math.min(3, shown.steps.size()); i++) results.add(questCard(shown.steps.get(i)));
            }
        }
        results.revalidate(); results.repaint();
    }
    private JPanel questCard(Roadmap.Step step)
    {
        Roadmap.Plan expected = shown;
        JPanel card = card();
        card.add(text(step.quest.name, Color.WHITE));
        card.add(text(step.canWorkOn() ? (step.quest.started ? "In progress · checked gates met" : "Checked gates met · review combat/items") : "Prerequisites / checks remaining", step.canWorkOn() ? GREEN : GOLD));
        for (int i = 0; i < Math.min(3, step.blockers.size()); i++) card.add(text("• " + step.blockers.get(i), MUTED));
        if (step.blockers.size() > 3) card.add(text("+" + (step.blockers.size() - 3) + " more checks — open quest details", MUTED));
        if (step.goals.size() > 1) card.add(text("Shared by " + step.goals.size() + " selected goals", GOLD));
        if (!step.quest.combat.isEmpty()) card.add(text("Combat: " + String.join("; ", step.quest.combat.subList(0, Math.min(2, step.quest.combat.size())))
            + (step.quest.combat.size() > 2 ? "; +" + (step.quest.combat.size() - 2) + " more — see quest info" : ""), MUTED));
        JPanel actions = new JPanel(new GridLayout(1, 2, 4, 0)); actions.setOpaque(false); size(actions);
        actions.add(button("Quest info", () -> plugin.openWikiUrl(wiki(step.quest.name), step.quest.name)));
        JButton save = button("To session", () -> act(() -> plugin.saveRoadmapStep(expected, step.quest.id, false)));
        save.setEnabled(step.quest.known); actions.add(save); card.add(actions);
        return card;
    }
    private JPanel trainingCard(Roadmap.Training gap)
    {
        Roadmap.Plan expected = shown;
        JPanel card = card();
        card.add(text(gap.skill + " " + gap.current + " → " + gap.nextLevel, Color.WHITE));
        card.add(text(number(gap.nextXp) + " XP to the next required level", GREEN));
        if (gap.target > gap.nextLevel) card.add(text("Full roadmap: " + gap.target + " · " + number(gap.xpRemaining) + " XP remaining", MUTED));
        card.add(text("Needed by " + gap.quests.size() + (gap.quests.size() == 1 ? " quest" : " quests")
            + " across " + gap.goals.size() + (gap.goals.size() == 1 ? " goal" : " goals"), GOLD));
        card.add(text(String.join(", ", gap.quests), MUTED));
        card.add(button("Add training to session", () -> act(() -> plugin.saveRoadmapStep(expected, gap.skill, true))));
        return card;
    }
    private void act(Runnable action)
    {
        try { action.run(); message.setText("Request queued."); }
        catch (RuntimeException ex) { message.setText(ex.getMessage()); }
    }
    private static String wiki(String name) { return "https://oldschool.runescape.wiki/w/" + java.net.URLEncoder.encode(name.replace(' ', '_'), java.nio.charset.StandardCharsets.UTF_8); }
    private static String number(long number) { return String.format(Locale.US, "%,d", number); }
    private static JPanel card()
    {
        JPanel panel = column(); panel.setOpaque(true); panel.setBackground(CompanionTheme.CARD);
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(4, 0, 5, 0), BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(CompanionTheme.EDGE), BorderFactory.createEmptyBorder(6, 6, 6, 6)))); return panel;
    }
    private static JPanel column()
    {
        JPanel panel = new JPanel(); panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS)); panel.setOpaque(false); panel.setAlignmentX(Component.LEFT_ALIGNMENT); return panel;
    }
    private static JTextArea text(String value, Color color)
    {
        JTextArea text = CompanionTheme.passiveText(value); text.setLineWrap(true); text.setWrapStyleWord(true);
        text.setOpaque(false); text.setForeground(color); text.setFont(CompanionTheme.BODY); text.setColumns(16);
        text.setAlignmentX(Component.LEFT_ALIGNMENT); text.setBorder(BorderFactory.createEmptyBorder(2, 0, 3, 0)); return text;
    }
    private static JButton button(String label, Runnable action)
    {
        JButton button = CompanionTheme.button(label); size(button); button.addActionListener(e -> action.run()); return button;
    }
    private static void size(JComponent c) { c.setAlignmentX(Component.LEFT_ALIGNMENT); c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28)); c.setFont(CompanionTheme.BODY); }
    private static final class Body extends JPanel implements Scrollable
    {
        Body() { setLayout(new BoxLayout(this, BoxLayout.Y_AXIS)); setBackground(CompanionTheme.BASE); setBorder(BorderFactory.createEmptyBorder(4, 4, 8, 4)); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(java.awt.Rectangle r, int o, int d) { return 14; }
        public int getScrollableBlockIncrement(java.awt.Rectangle r, int o, int d) { return r.height; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
