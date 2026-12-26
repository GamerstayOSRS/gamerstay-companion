package com.ironassistant;

import com.ironassistant.session.SessionTimerView;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Insets;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextArea;

/** Repaints only the clock/buttons; it never rebuilds a reminder editor on a one-second tick. */
final class SessionTimerControls extends JPanel
{
    private final IronAssistantPlugin plugin;
    private final boolean expanded;
    private final JTextArea task = CompanionTheme.passiveText("");
    private final JTextArea clock = CompanionTheme.passiveText("");
    private final JButton primary = CompanionTheme.button();
    private final JButton finish = CompanionTheme.button("Finish →");
    private final JButton extra = CompanionTheme.button("+5 min");
    private final JButton stop = CompanionTheme.button("Stop");
    private SessionTimerView shown = SessionTimerView.EMPTY;
    private SessionTimerView.Action primaryAction = SessionTimerView.Action.START;

    SessionTimerControls(IronAssistantPlugin plugin, boolean expanded)
    {
        this.plugin = plugin;
        this.expanded = expanded;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);
        setAlignmentX(Component.LEFT_ALIGNMENT);
        for (JTextArea text : new JTextArea[]{task, clock})
        {
            text.setEditable(false);
            text.setLineWrap(true);
            text.setWrapStyleWord(true);
            text.setOpaque(false);
            text.setColumns(16);
            text.setAlignmentX(Component.LEFT_ALIGNMENT);
            text.setFont(CompanionTheme.BODY);
        }
        task.setForeground(Color.WHITE);
        if (expanded) add(task);
        add(clock);
        JPanel row = row();
        row.add(primary);
        row.add(finish);
        add(row);
        if (expanded)
        {
            JPanel more = row();
            more.add(extra);
            more.add(stop);
            add(more);
        }
        primary.addActionListener(e -> plugin.sessionTimerAction(shown, primaryAction));
        finish.addActionListener(e -> plugin.sessionTimerAction(shown, SessionTimerView.Action.FINISH));
        extra.addActionListener(e -> plugin.sessionTimerAction(shown, SessionTimerView.Action.ADD_FIVE));
        stop.addActionListener(e -> plugin.sessionTimerAction(shown, SessionTimerView.Action.STOP));
        finish.setToolTipText("Finish the current step and start the next one. Its saved time budget starts immediately.");
        extra.setToolTipText("Add five minutes to this countdown. A reached timer starts again; a paused timer stays paused.");
        stop.setToolTipText("Stop this session's clock and keep the queued goals. Start begins with the full saved budget.");
        for (JButton button : new JButton[]{primary, finish, extra, stop})
        {
            button.setFont(CompanionTheme.BODY);
            button.setMargin(new Insets(3, 5, 3, 5));
        }
        refresh();
    }

    void refresh()
    {
        SessionTimerView current = plugin.getSessionTimerView();
        shown = current == null ? SessionTimerView.EMPTY : current;
        setVisible(shown.hasTask());
        task.setText((shown.isStarted() ? "Current: " : "Next: ") + shown.title);
        clock.setText(shown.label());
        clock.setToolTipText(shown.pauseReason.isEmpty() ? shown.title : shown.pauseReason);
        clock.setForeground(shown.phase() == SessionTimerView.Phase.TIME_UP ? new Color(235, 169, 97)
            : shown.isRunning() ? CompanionTheme.MINT : CompanionTheme.MUTED);
        primary.setEnabled(shown.hasTask());
        switch (shown.phase())
        {
            case RUNNING:
            case UNTIMED: primary.setText("Pause"); primaryAction = SessionTimerView.Action.PAUSE; break;
            case PAUSED: primary.setText("Resume"); primaryAction = SessionTimerView.Action.RESUME; break;
            case TIME_UP:
                primary.setText(expanded ? "Time reached" : "+5 min");
                primary.setEnabled(!expanded);
                primaryAction = SessionTimerView.Action.ADD_FIVE;
                break;
            default: primary.setText("Start"); primaryAction = SessionTimerView.Action.START;
        }
        finish.setEnabled(shown.hasTask());
        extra.setEnabled(shown.isStarted() && shown.durationMillis > 0);
        stop.setEnabled(shown.isStarted());
    }

    private static JPanel row()
    {
        JPanel row = new JPanel(new GridLayout(1, 2, 4, 3));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 27));
        return row;
    }
}
