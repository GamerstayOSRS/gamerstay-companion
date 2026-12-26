package com.ironassistant;

import com.ironassistant.diary.DiaryPlan;
import com.ironassistant.diary.DiaryPlan.Row;
import com.ironassistant.diary.DiaryPlanner;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.util.LinkBrowser;

/** One optional Quest page; no new reminders or main tabs. */
final class DiaryPlannerPanel extends JPanel
{
    private static final Color MUTED = CompanionTheme.MUTED, GOLD = CompanionTheme.GOLD, GREEN = CompanionTheme.MINT;
    private final IronAssistantPlugin plugin;
    private final JComboBox<String> filter = new JComboBox<>(new String[]{"Next tier in each area", "All unfinished tiers", "All tiers"});
    private final JTextField search = new JTextField();
    private final JComboBox<Row> choices = new JComboBox<>();
    private final JComboBox<String> section = new JComboBox<>(new String[]{"Remaining requirements", "Rewards", "All requirements"});
    private final JPanel details = column();
    private final JTextArea status = text("", MUTED), message = text("", GOLD);
    private final RefreshScrollPane scroll;
    private DiaryPlan shown = new DiaryPlan();
    private boolean updating;
    private String pendingSelection;
    private String profile;

    DiaryPlannerPanel(IronAssistantPlugin plugin)
    {
        super(new BorderLayout()); this.plugin = plugin;
        Body body = new Body();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(CompanionTheme.BASE);
        body.setBorder(BorderFactory.createEmptyBorder(6, 4, 8, 4));
        body.add(text("Diary unlock planner", Color.WHITE));
        body.add(text("Compare whole-tier requirements and rewards. Finished individual tasks can still appear.", MUTED));
        body.add(status);
        size(filter); size(search); size(choices); size(section);
        search.setToolTipText("Search an area, skill, requirement or reward.");
        body.add(filter); body.add(text("Find an area or unlock", MUTED)); body.add(search); body.add(choices);
        choices.setToolTipText("Ordered by missing listed base XP; quests and manual checks still need review.");
        body.add(button("Refresh diaries", () -> { message.setText(""); plugin.requestDiaries(); }));
        body.add(Box.createVerticalStrut(6)); body.add(section); body.add(details); body.add(message);
        body.add(Box.createVerticalStrut(8));
        body.add(text("Training XP includes unclaimed lower tiers. Boosts, alternatives and quest rewards are not subtracted. This is a comparison, not a time estimate.", MUTED));
        scroll = new RefreshScrollPane(body);
        scroll.getViewport().setBackground(CompanionTheme.BASE);
        add(scroll);
        filter.addActionListener(e -> { if (!updating) refill(false); });
        choices.addActionListener(e -> { if (!updating) render(false); });
        section.addActionListener(e -> { if (!updating) render(false); });
        search.getDocument().addDocumentListener(new DocumentListener()
        {
            public void insertUpdate(DocumentEvent e) { changed(); }
            public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) { changed(); }
            private void changed() { if (!updating) refill(false); }
        });
        clear();
    }

    void clear()
    {
        shown = new DiaryPlan(); profile = null; pendingSelection = null; updating = true;
        search.setText(""); filter.setSelectedIndex(0); section.setSelectedIndex(0); message.setText("");
        updating = false; refill(false);
    }

    void open(String id)
    {
        refresh();
        if (id != null)
        {
            pendingSelection = id; updating = true;
            filter.setSelectedIndex(2); search.setText(""); updating = false; refill(false);
        }
        plugin.requestDiaries();
    }

    void refresh()
    {
        String current = plugin.getPlanningProfile();
        if (!Objects.equals(current, profile)) { clear(); profile = current; }
        DiaryPlan next = plugin.getDiaryPlan();
        if (next == null || !Objects.equals(current, next.profile)) next = new DiaryPlan();
        if (Objects.equals(next.profile, shown.profile) && next.signature.equals(shown.signature) && next.status.equals(shown.status)) return;
        shown = next; refill(true);
    }

    private void refill(boolean preserve)
    {
        Row selected = (Row) choices.getSelectedItem();
        String id = pendingSelection != null ? pendingSelection : selected == null ? null : selected.tier.id;
        String query = search.getText().trim().toLowerCase(Locale.ROOT);
        updating = true; choices.removeAllItems();
        for (Row row : shown.rows)
        {
            if (filter.getSelectedIndex() == 0 && !row.next || filter.getSelectedIndex() == 1 && Boolean.TRUE.equals(row.claimed)) continue;
            String searchable = row.tier.name + " " + String.join(" ", row.tier.rewards);
            for (DiaryPlan.Line line : row.requirements) searchable += " " + line.text;
            if (!searchable.toLowerCase(Locale.ROOT).contains(query)) continue;
            choices.addItem(row);
            if (row.tier.id.equals(id)) choices.setSelectedItem(row);
        }
        if (pendingSelection != null && shown.find(pendingSelection) != null) pendingSelection = null;
        updating = false; status.setText(shown.status); render(preserve);
    }

    private void render(boolean preserve)
    {
        scroll.refresh(() ->
        {
            details.removeAll();
            Row row = (Row) choices.getSelectedItem();
            if (row == null)
            {
                details.add(text(shown.rows.isEmpty() ? shown.status : "No matching tiers. Change the filter or search.", MUTED));
                return;
            }
            details.add(Box.createVerticalStrut(7)); details.add(text(row.tier.name, Color.WHITE));
            if (Boolean.TRUE.equals(row.claimed)) details.add(text("Reward claimed", GREEN));
            else
            {
                details.add(text(row.claimed == null ? "Reward status unknown" : "Reward not yet claimed", GOLD));
                details.add(text(row.skillGaps + " skill gaps · " + row.questGaps + " quest gaps · " + row.checks() + " checks", MUTED));
                details.add(text(row.xpKnown ? DiaryPlanner.number(row.trainingXp) + " base XP to listed skill levels"
                    : "Refresh missing skill data to compare XP", MUTED));
                if (row.skillGaps == 0 && row.questGaps == 0)
                    details.add(text("Listed skills and quests met. Review diary tasks, items and checks before starting.", GREEN));
            }
            DiaryPlan expected = shown;
            JPanel actions = new JPanel(new GridLayout(1, 2, 4, 0)); actions.setOpaque(false); size(actions);
            JButton save = button("To session", () ->
            {
                try { plugin.saveDiarySession(expected, row.tier.id); message.setText("Diary saved to Session. Set its time budget there."); }
                catch (RuntimeException ex) { message.setText(ex.getMessage()); }
            });
            save.setEnabled(shown.profile != null && !Boolean.TRUE.equals(row.claimed));
            actions.add(save);
            actions.add(button("Wiki", () -> LinkBrowser.browse("https://oldschool.runescape.wiki/w/"
                + URLEncoder.encode(row.tier.region.replace(" & Draynor", "_&_Draynor")
                    .replace("Kourend & Kebos", "Kourend_&_Kebos").replace(' ', '_') + "_Diary", StandardCharsets.UTF_8))));
            details.add(actions); details.add(Box.createVerticalStrut(8));
            if (section.getSelectedIndex() == 1)
            {
                for (String reward : row.tier.rewards) { details.add(text("• " + reward, MUTED)); details.add(Box.createVerticalStrut(5)); }
            }
            else if (Boolean.TRUE.equals(row.claimed)) details.add(text("This tier's reward is already claimed. Choose Rewards to review its unlocks.", MUTED));
            else
            {
                for (DiaryPlan.Line line : row.requirements)
                    if (!line.met || section.getSelectedIndex() == 2)
                    {
                        details.add(text((line.met ? "✓ " : line.manual ? "Check: " : "• ") + line.text, line.met ? GREEN : line.manual ? GOLD : MUTED));
                        details.add(Box.createVerticalStrut(5));
                    }
                details.add(text("Items and task completion are checked in the in-game diary or guide.", MUTED));
            }
            details.revalidate(); details.repaint();
        }, preserve);
    }

    private static JPanel column()
    {
        JPanel panel = new JPanel(); panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false); panel.setAlignmentX(Component.LEFT_ALIGNMENT); return panel;
    }
    private static void size(JComponent component)
    {
        component.setFont(CompanionTheme.BODY); component.setAlignmentX(Component.LEFT_ALIGNMENT);
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
    }
    private static JButton button(String label, Runnable action)
    {
        JButton button = CompanionTheme.button(label); size(button); button.addActionListener(e -> action.run()); return button;
    }
    private static JTextArea text(String value, Color color)
    {
        JTextArea text = CompanionTheme.passiveText(value); text.setLineWrap(true); text.setWrapStyleWord(true);
        text.setOpaque(false); text.setForeground(color); text.setFont(CompanionTheme.BODY);
        text.setAlignmentX(Component.LEFT_ALIGNMENT); return text;
    }

    private static final class Body extends JPanel implements Scrollable
    {
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) { return 14; }
        public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) { return Math.max(14, visible.height - 14); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
