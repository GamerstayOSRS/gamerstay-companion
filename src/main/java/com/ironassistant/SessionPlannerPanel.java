package com.ironassistant;

import com.ironassistant.session.SessionPlan;
import com.ironassistant.session.SessionStepStatus;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.util.Objects;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SpinnerNumberModel;

/** Editors are separate from live task updates so refreshed snapshots cannot erase a draft. */
final class SessionPlannerPanel extends JPanel
{
    private static final Color GOLD = CompanionTheme.GOLD;
    private static final Color MUTED = CompanionTheme.MUTED;
    private final IronAssistantPlugin plugin;
    private final Runnable changed;
    private final BiConsumer<String, SessionPlan.Entry> openTask;
    private final BiConsumer<String, String> openSupplies;
    private final CardLayout pages = new CardLayout();
    private final JPanel content = new JPanel(pages);
    private final JPanel list = column();
    private final JTextArea message = text("", GOLD);
    private final JTextField customTitle = new JTextField();
    private final JTextArea note = new JTextArea(5, 16);
    private final JSpinner minutes = new JSpinner(new SpinnerNumberModel(0, 0, 480, 5));
    private final JTextArea editTitle = text("", Color.WHITE);
    private final SessionTimerControls timerControls;
    private final RefreshScrollPane listScroll;
    private String shownProfile;
    private String editingId;
    private String editingProfile;

    SessionPlannerPanel(IronAssistantPlugin plugin, Runnable back, Runnable changed,
                        BiConsumer<String, SessionPlan.Entry> openTask, BiConsumer<String, String> openSupplies)
    {
        super(new BorderLayout(0, 6));
        this.plugin = plugin;
        this.changed = changed;
        this.openTask = openTask;
        this.openSupplies = openSupplies;
        setBackground(CompanionTheme.BASE);
        JPanel header = column();
        JPanel links = new JPanel(new BorderLayout(5,0));
        links.setOpaque(false);
        links.setAlignmentX(Component.LEFT_ALIGNMENT);
        links.add(button("← Back to tasks", back));
        links.add(button("Supplies", () ->
        {
            try { plugin.requirePlanningProfile(shownProfile); openSupplies.accept(null, null); }
            catch (IllegalStateException ex) { message.setText(ex.getMessage()); }
        }), BorderLayout.EAST);
        header.add(links);
        timerControls = new SessionTimerControls(plugin, true);
        header.add(timerControls);
        add(header, BorderLayout.NORTH);
        Body body = new Body();
        body.add(list);
        listScroll = new RefreshScrollPane(body);
        content.add(listScroll, "list");
        content.add(buildEditor(), "edit");
        add(content);
        add(message, BorderLayout.SOUTH);
    }

    void open()
    {
        editingId = null;
        message.setText("");
        pages.show(content, "list");
        refresh();
    }

    /** Called for new account snapshots; a same-account edit remains untouched. */
    void refresh()
    {
        refreshTimer();
        String profile = plugin.getPlanningProfile();
        boolean sameProfile = Objects.equals(profile, shownProfile);
        if (!sameProfile)
        {
            shownProfile = profile;
            editingId = null;
            editingProfile = null;
            note.setText("");
            customTitle.setText("");
            message.setText("");
            pages.show(content, "list");
        }
        if (editingId != null) return;
        listScroll.refresh(() -> rebuildList(profile), sameProfile);
    }

    private void rebuildList(String profile)
    {
        list.removeAll();
        list.add(text("Your session", Color.WHITE));
        if (profile == null)
        {
            list.add(text("Log in to load your saved session.", MUTED));
        }
        else
        {
            try { renderPlan(profile, plugin.getSessionPlan()); }
            catch (RuntimeException ex)
            {
                list.add(text("Could not read your session. Saved data was kept.", GOLD));
            }
        }
        list.revalidate();
        list.repaint();
    }

    void refreshTimer() { timerControls.refresh(); }

    private void renderPlan(String profile, SessionPlan plan)
    {
        int untimed = (int) plan.entries.stream().filter(entry -> entry.minutes == 0).count();
        String summary = plan.entries.size() + " / 8 goals";
        if (plan.plannedMinutes() > 0) summary += " · " + plan.plannedMinutes() + " min planned";
        if (untimed > 0) summary += " · " + untimed + " without a time budget";
        list.add(text(summary, MUTED));
        if (plan.entries.isEmpty()) list.add(text("Open a task's Details and Save to session, or add your own goal below.", MUTED));
        list.add(Box.createVerticalStrut(6));
        for (int i = 0; i < plan.entries.size(); i++)
        {
            list.add(stepCard(profile, plan.entries.get(i), i, plan.entries.size(), plan.timer != null));
            list.add(Box.createVerticalStrut(7));
        }
        if (plan.lastRemoved != null)
        {
            JButton undo = button("Undo last finished step", () -> act(() -> plugin.undoSessionStep(profile)));
            undo.setToolTipText(plan.lastRemoved.title);
            list.add(undo);
        }
        list.add(text("Add a personal goal", Color.WHITE));
        sizeInput(customTitle);
        customTitle.setToolTipText("For goals outside the current recommendations. Up to 80 characters.");
        list.add(customTitle);
        JButton add = button("Add goal", () -> act(() ->
        {
            plugin.addCustomSessionGoal(profile, customTitle.getText());
            customTitle.setText("");
        }));
        add.setEnabled(plan.entries.size() < 8);
        list.add(add);
        list.add(Box.createVerticalStrut(5));
        list.add(text("Finish starts the next task. Time reaching zero waits for you. Account goals and supply budgets stay separate.", MUTED));
    }

    private JPanel stepCard(String profile, SessionPlan.Entry entry, int index, int count, boolean started)
    {
        JPanel card = column();
        card.setOpaque(true);
        card.setBackground(CompanionTheme.CARD);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(CompanionTheme.EDGE),
            BorderFactory.createEmptyBorder(7, 7, 7, 7)));
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(text(index == 0 ? (started ? "Current" : "Next") : "Then · " + (index + 1), GOLD));
        JPanel moves = new JPanel(new GridLayout(1, 2, 3, 0));
        moves.setOpaque(false);
        JButton up = button("↑", () -> act(() -> plugin.moveSessionStep(profile, entry.id, -1)));
        up.setEnabled(index > (started ? 1 : 0));
        up.setToolTipText("Move this goal earlier");
        JButton down = button("↓", () -> act(() -> plugin.moveSessionStep(profile, entry.id, 1)));
        down.setEnabled(index + 1 < count && (!started || index > 0));
        down.setToolTipText("Move this goal later");
        moves.add(up);
        moves.add(down);
        top.add(moves, BorderLayout.EAST);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        card.add(top);
        card.add(text(entry.title, Color.WHITE));
        if (entry.methodTitle != null) card.add(text(entry.methodTitle, MUTED));
        SessionStepStatus state = SessionStepStatus.resolve(entry, plugin.getSessionTasks());
        card.add(text(state.text, state.canResume() || entry.isCustom() ? MUTED : GOLD));
        if (!entry.note.isEmpty()) card.add(text("Next: " + compact(entry.note, 100), Color.WHITE));
        if (entry.minutes > 0) card.add(text(entry.minutes + " min budget", MUTED));
        card.add(Box.createVerticalStrut(5));
        JPanel actions = new JPanel(new GridLayout(2, 2, 4, 4));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton details = button(entry.isProduction() ? "Open recipe" : entry.isDiary() ? "Open diary" : entry.isRoadmap() ? "Open roadmap" : "Details", () -> openTask.accept(profile, entry));
        details.setEnabled(entry.isProduction() || entry.isRoadmap() || state.canResume());
        details.setToolTipText("Open the saved method using the latest account data");
        actions.add(details);
        actions.add(button("Edit step", () -> edit(profile, entry)));
        actions.add(button("Supplies", () ->
        {
            try { plugin.requirePlanningProfile(profile); openSupplies.accept(entry.id, entry.title); }
            catch (RuntimeException ex) { message.setText(ex.getMessage()); }
        }));
        actions.add(button("Finish", () -> act(() -> plugin.finishSessionStep(profile, entry.id))));
        card.add(actions);
        return card;
    }

    private JScrollPane buildEditor()
    {
        Body body = new Body();
        body.add(editTitle);
        body.add(text("Next step / reminder", MUTED));
        note.setLineWrap(true);
        note.setWrapStyleWord(true);
        note.setFont(CompanionTheme.BODY);
        JScrollPane noteScroll = new JScrollPane(note);
        noteScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        noteScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 108));
        body.add(noteScroll);
        body.add(text("Up to 240 characters", MUTED));
        body.add(Box.createVerticalStrut(8));
        body.add(text("Time budget in minutes", MUTED));
        sizeInput(minutes);
        body.add(minutes);
        body.add(text("0 means untimed. Editing a running budget keeps time already used. Turning timing on starts a fresh budget.", MUTED));
        body.add(Box.createVerticalStrut(8));
        body.add(button("Save step", () -> act(() ->
        {
            minutes.commitEdit();
            plugin.editSessionStep(editingProfile, editingId, note.getText(), ((Number) minutes.getValue()).intValue());
            editingId = null;
            pages.show(content, "list");
        })));
        body.add(button("Cancel", () ->
        {
            editingId = null;
            message.setText("");
            pages.show(content, "list");
            refresh();
        }));
        return scroll(body);
    }

    private void edit(String profile, SessionPlan.Entry entry)
    {
        try { plugin.requirePlanningProfile(profile); }
        catch (RuntimeException ex) { message.setText(ex.getMessage()); return; }
        editingProfile = profile;
        editingId = entry.id;
        editTitle.setText(entry.title);
        note.setText(entry.note);
        minutes.setValue(entry.minutes);
        message.setText("");
        pages.show(content, "edit");
        note.requestFocusInWindow();
    }

    private interface Action { void run() throws Exception; }
    private void act(Action action)
    {
        try
        {
            action.run();
            message.setText("");
            refresh();
            changed.run();
        }
        catch (Exception ex)
        {
            message.setText(ex instanceof IllegalArgumentException || ex instanceof IllegalStateException
                ? ex.getMessage() : "Could not save your session. Reopen it and try again.");
        }
    }

    static String compact(String value, int limit)
    {
        String singleLine = value.replaceAll("\\s+", " ").trim();
        return singleLine.length() <= limit ? singleLine : singleLine.substring(0, limit - 1) + "…";
    }

    private static void sizeInput(JComponent input)
    {
        input.setFont(CompanionTheme.BODY);
        input.setAlignmentX(Component.LEFT_ALIGNMENT);
        input.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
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
        sizeInput(button);
        button.setMargin(new Insets(3, 6, 3, 6));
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
        text.setColumns(16);
        return text;
    }

    private static JScrollPane scroll(JComponent body)
    {
        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        return scroll;
    }

    private static final class Body extends JPanel implements Scrollable
    {
        Body()
        {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBackground(CompanionTheme.BASE);
            setBorder(BorderFactory.createEmptyBorder(4, 4, 8, 4));
        }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 14; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
