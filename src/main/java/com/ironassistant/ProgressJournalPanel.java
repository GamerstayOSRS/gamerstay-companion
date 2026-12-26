package com.ironassistant;

import com.ironassistant.progress.ProgressJournal;
import com.ironassistant.progress.ProgressJournalService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Scrollable;

/** Lives inside Data, keeping progress history out of the task list. */
final class ProgressJournalPanel extends JPanel
{
    private static final Color MUTED = CompanionTheme.MUTED;
    private static final Color GOLD = CompanionTheme.GOLD;
    private static final Color GREEN = CompanionTheme.MINT;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm").withZone(ZoneId.systemDefault());
    private final IronAssistantPlugin plugin;
    private final JComboBox<String> period = new JComboBox<>();
    private final JPanel results = column();
    private final JButton checkpoint;
    private final JButton undo;
    private final JTextArea message = text("", GOLD);
    private String profile;
    private ProgressJournal.View view;
    private boolean updating;

    ProgressJournalPanel(IronAssistantPlugin plugin)
    {
        super(new BorderLayout());
        this.plugin = plugin;
        Body body = new Body();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(CompanionTheme.BASE);
        body.setBorder(BorderFactory.createEmptyBorder(6, 4, 8, 4));
        JTextArea heading = text("Progress journal", GOLD);
        heading.setFont(CompanionTheme.TITLE.deriveFont(15f));
        body.add(heading);
        body.add(text("Compare XP, levels and quest progress.", MUTED));
        body.add(Box.createVerticalStrut(7));
        size(period);
        body.add(period);
        body.add(Box.createVerticalStrut(8));
        body.add(results);
        body.add(Box.createVerticalStrut(10));
        checkpoint = button("New checkpoint", () -> act(false));
        undo = button("Undo checkpoint", () -> act(true));
        body.add(checkpoint);
        body.add(Box.createVerticalStrut(4));
        body.add(undo);
        body.add(message);
        body.add(Box.createVerticalStrut(6));
        body.add(text("Last 5 visits saved. Hopping worlds keeps the same visit.", MUTED));
        body.add(text("Checkpoints persist across visits until replaced.", MUTED));
        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(CompanionTheme.BASE);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        add(scroll);
        period.addActionListener(e -> { if (!updating) render(); });
        clear();
    }

    void clear()
    {
        profile = null;
        view = new ProgressJournal.View();
        updating = true;
        period.removeAllItems();
        period.addItem("This visit");
        period.addItem("Since checkpoint");
        period.setSelectedIndex(0);
        updating = false;
        render();
    }

    void refresh()
    {
        String current = plugin.getPlanningProfile();
        if (!Objects.equals(profile, current)) { clear(); profile = current; }
        view = plugin.getProgressJournal();
        if (view == null) view = new ProgressJournal.View();
        if (!Objects.equals(current, view.profile)) view = new ProgressJournal.View();
        int count = 2 + view.history.size();
        if (period.getItemCount() != count)
        {
            int selected = Math.min(period.getSelectedIndex(), count - 1);
            updating = true;
            period.removeAllItems();
            period.addItem("This visit");
            period.addItem("Since checkpoint");
            for (int i = 0; i < view.history.size(); i++) period.addItem(i == 0 ? "Previous visit" : (i + 1) + " visits ago");
            period.setSelectedIndex(Math.max(0, selected));
            updating = false;
        }
        render();
    }

    private void act(boolean restore)
    {
        try
        {
            plugin.changeProgressCheckpoint(profile, restore);
            checkpoint.setEnabled(false);
            undo.setEnabled(false);
            message.setVisible(true);
            message.setText(restore ? "Restoring the previous checkpoint…" : "Saving a checkpoint…");
        }
        catch (RuntimeException ex) { message.setText(ex.getMessage()); message.setVisible(true); }
    }

    private void render()
    {
        results.removeAll();
        int selected = period.getSelectedIndex();
        ProgressJournal.Summary summary = selected == 0 ? view.current : selected == 1 ? view.checkpoint
            : selected - 2 < view.history.size() ? view.history.get(selected - 2) : null;
        checkpoint.setEnabled(view.canSetCheckpoint);
        undo.setEnabled(view.canUndo);
        period.setEnabled(view.current != null);
        message.setText(view.message);
        message.setVisible(view.message != null && !view.message.isEmpty());
        if (summary == null)
        {
            results.add(text("Your progress will appear here after your account loads.", MUTED));
        }
        else
        {
            results.add(text("+" + number(summary.totalXp()) + " XP", GREEN));
            results.add(text(summary.levels() + (summary.levels() == 1 ? " level gained · " : " levels gained · ")
                + summary.quests.size() + (summary.quests.size() == 1 ? " quest completion" : " quest completions"), MUTED));
            results.add(Box.createVerticalStrut(5));
            results.add(text("From " + date(summary.startedAt) + "\nObserved " + date(summary.observedAt), MUTED));
            if (summary.recovered) results.add(text("Recovered through the last saved observation. The client closed without ending this visit.", GOLD));
            if (summary.skills.isEmpty() && summary.quests.isEmpty())
                results.add(text("No changes observed in this period yet.", MUTED));
            if (!summary.skills.isEmpty())
            {
                results.add(Box.createVerticalStrut(8));
                results.add(text("Skill progress", Color.WHITE));
                for (ProgressJournal.SkillGain gain : summary.skills)
                {
                    String name = gain.skill.substring(0, 1).toUpperCase(Locale.ROOT) + gain.skill.substring(1).replace('_', ' ');
                    results.add(text(name + "   +" + number(gain.xp) + " XP", Color.WHITE));
                    if (gain.toLevel > gain.fromLevel)
                        results.add(text("Level " + gain.fromLevel + " → " + gain.toLevel, GREEN));
                }
            }
            if (!summary.quests.isEmpty())
            {
                results.add(Box.createVerticalStrut(8));
                results.add(text("Quests & stages completed", Color.WHITE));
                for (int id : summary.quests) results.add(text("✓ " + ProgressJournalService.questName(id), GREEN));
            }
        }
        results.revalidate();
        results.repaint();
    }

    private static String number(long value) { return String.format(Locale.US, "%,d", value); }
    private static String date(long value) { return value < 1 ? "—" : DATE.format(Instant.ofEpochMilli(value)); }
    private static JPanel column()
    {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return panel;
    }
    private static JTextArea text(String value, Color color)
    {
        JTextArea area = CompanionTheme.passiveText(value);
        area.setColumns(16);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setForeground(color);
        area.setFont(CompanionTheme.BODY);
        area.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
        area.setAlignmentX(Component.LEFT_ALIGNMENT);
        return area;
    }
    private static JButton button(String label, Runnable action)
    {
        JButton button = CompanionTheme.button(label);
        button.setFont(CompanionTheme.BODY);
        button.addActionListener(e -> action.run());
        size(button);
        return button;
    }
    private static void size(JComponent component)
    {
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        component.setPreferredSize(new Dimension(170, 28));
    }
    private static final class Body extends JPanel implements Scrollable
    {
        @Override public Dimension getPreferredScrollableViewportSize() { return new Dimension(200, 500); }
        @Override public int getScrollableUnitIncrement(java.awt.Rectangle r, int o, int d) { return 14; }
        @Override public int getScrollableBlockIncrement(java.awt.Rectangle r, int o, int d) { return Math.max(14, r.height - 14); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
