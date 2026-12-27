package com.ironassistant;

import com.ironassistant.profit.ProfitView;
import com.ironassistant.slayer.SlayerHunt;
import com.ironassistant.slayer.TaskLoot;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import static com.ironassistant.CompanionTheme.*;

/** A separate viewport keeps loot changes from moving the live combat page. */
final class SlayerLootPanel extends JPanel
{
    private final RunColumn body = new RunColumn();
    private final RefreshScrollPane scroll = new RefreshScrollPane(body);
    private final JButton switchTask = button("");
    private final RunColumn summary = new RunColumn();
    private final JTextArea context = line(summary, MINT, LABEL);
    private final JTextArea monster = line(summary, TEXT, TITLE.deriveFont(15f));
    private final JTextArea total = line(summary, GOLD, TITLE.deriveFont(18f));
    private final JTextArea caption = line(summary, MUTED, BODY);
    private final JTextArea missing = line(summary, GOLD, BODY);
    private final JTextArea empty;
    private final JTextArea source;
    private final RunColumn list = new RunColumn();
    private final List<ItemRow> rows = new ArrayList<>();
    private SlayerHunt.View hunt;
    private TaskLoot.View shown;
    private boolean previous;

    SlayerLootPanel()
    {
        super(new BorderLayout(0, 4));
        setBackground(BASE);
        switchTask.addActionListener(e -> {
            previous = !previous;
            render(true);
        });
        add(switchTask, BorderLayout.NORTH);
        scroll.getViewport().setBackground(BASE);
        scroll.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        add(scroll);
        summary.setOpaque(true);
        summary.setBackground(CARD);
        summary.setBorder(BorderFactory.createEmptyBorder(8, 9, 6, 9));
        body.add(summary);
        body.add(Box.createVerticalStrut(6));
        empty = line(body, MUTED, BODY);
        body.add(list);
        body.add(Box.createVerticalStrut(5));
        source = line(body, MUTED, BODY);
    }

    void refresh(SlayerHunt.View next)
    {
        boolean reset = next == null || hunt == null || !next.profile.equals(hunt.profile)
            || !next.prices.sessionId.equals(hunt.prices.sessionId);
        if (reset) previous = false;
        hunt = next;
        render(reset);
    }

    private void render(boolean reset)
    {
        boolean current = hunt != null && hunt.loot != null;
        boolean last = hunt != null && hunt.lastLoot != null;
        switchTask.setVisible(current && last);
        String action = previous ? "Back to current task" : "View last finish";
        if (!action.equals(switchTask.getText())) switchTask.setText(action);
        boolean history = previous || !current;
        TaskLoot.View loot = hunt == null ? null : history ? hunt.lastLoot : hunt.loot;
        String tag = history ? "LAST FINISH" : hunt.run.left == 0 ? "TASK COMPLETE"
            : hunt.paused ? "TRACKING PAUSED" : "THIS ASSIGNMENT";
        if (!history && hunt.run.left > 0) tag += "   /   " + hunt.run.left + " left";
        if (!tag.equals(context.getText())) context.setText(tag);
        boolean hasItems = loot != null && !loot.rows.isEmpty();
        if (!hasItems)
        {
            String hint = loot == null ? "No recorded assignment yet."
                : history ? "No drops were recorded on this task."
                : hunt.paused ? "Resume tracking on Live to log drops."
                : "Syncing".equals(hunt.status) ? "Waiting for the Slayer assignment to sync."
                : hunt.run.credits > 0 ? "Slayer credit detected. No matching drop reported yet."
                : "Waiting for the first kill. Drops can take a few seconds to appear.";
            if (!hint.equals(empty.getText())) empty.setText(hint);
        }
        if (!reset && shown == loot) return;
        shown = loot;
        summary.setVisible(loot != null);
        empty.setVisible(!hasItems);
        source.setVisible(hasItems);
        if (hasItems) source.setText(loot.usedNpcReport
            ? "Includes drops inferred from NPC deaths. Nearby kills can affect this estimate."
            : "Includes drops left on the ground. Live GP only tracks carried items.");
        if (loot != null)
        {
            monster.setText(loot.name);
            total.setText(ProfitView.gp(loot.value) + " gp");
            int count = loot.rows.size();
            caption.setText(loot.basis.label + "   ·   " + count + (count == 1 ? " type" : " types")
                + (loot.unpriced == 0 ? "" : "   ·   " + loot.unpriced + " unpriced"));
            missing.setVisible(loot.incomplete);
            missing.setText(loot.incomplete ? "Some drops could not be recorded." : "");
        }
        int size = hasItems ? loot.rows.size() : 0;
        while (rows.size() > size) list.remove(rows.remove(rows.size() - 1));
        for (int i = 0; i < size; i++)
        {
            if (i == rows.size())
            {
                ItemRow row = new ItemRow();
                rows.add(row);
                list.add(row);
            }
            rows.get(i).showDrop(loot.rows.get(i));
        }
        if (reset) scroll.getViewport().setViewPosition(new Point());
        body.revalidate();
        body.repaint();
    }

    private static final class ItemRow extends RunColumn
    {
        private final JTextArea name = line(this, TEXT, TITLE);
        private final JTextArea value = line(this, MUTED, BODY);
        private TaskLoot.Row displayed;

        ItemRow()
        {
            setOpaque(true);
            setBackground(SECTION);
            setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 2, 0, BASE),
                BorderFactory.createEmptyBorder(4, 8, 1, 8)));
        }

        void showDrop(TaskLoot.Row row)
        {
            if (displayed == row) return;
            displayed = row;
            name.setText(row.name);
            String qty = String.format(java.util.Locale.US, "%,d", row.quantity);
            if (row.each == null)
            {
                value.setForeground(MUTED);
                value.setText("× " + qty + "   ·   Unpriced");
            }
            else
            {
                value.setForeground(MINT);
                value.setText(qty + " × " + String.format(java.util.Locale.US, "%,d", row.each)
                    + "  =  " + ProfitView.gp(row.value()) + " gp");
            }
        }
    }

    private static JTextArea line(RunColumn parent, Color color, Font font)
    {
        JTextArea text = passiveText("");
        text.setOpaque(false);
        text.setFont(font);
        text.setForeground(color);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));
        parent.add(text);
        return text;
    }
}
