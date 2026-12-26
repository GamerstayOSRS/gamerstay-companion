package com.ironassistant;

import com.ironassistant.profit.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.Locale;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Compact controls plus a searchable, scroll-preserving item ledger. */
final class ProfitPanel extends JPanel
{
    private static final Color GREEN = CompanionTheme.MINT, GOLD = CompanionTheme.GOLD, RED = new Color(235,128,119);
    private final IronAssistantPlugin plugin;
    private ProfitView view = ProfitView.EMPTY;
    private final JLabel net = new JLabel("0 GP");
    private final JTextArea totals = text(""), rate = text("");
    private final JTextArea status = text("");
    private final JButton start = CompanionTheme.button("Start"), fresh = CompanionTheme.button("New session"), undo = CompanionTheme.button("Undo new session");
    private final JCheckBox overlay = new JCheckBox("Show overlay"), iron = new JCheckBox("Ironman prices");
    private final JComboBox<ProfitBasis> basis = new JComboBox<>(new ProfitBasis[]{ProfitBasis.HIGH_ALCH,ProfitBasis.SHOP});
    private final JTextField search = new JTextField();
    private final RunColumn rows = new RunColumn();
    private final RefreshScrollPane scroll = new RefreshScrollPane(rows);
    private boolean updating;
    private String signature = "";
    private int shown = 30;

    ProfitPanel(IronAssistantPlugin plugin, Runnable back)
    {
        super(new BorderLayout(0,5)); this.plugin = plugin; setBackground(CompanionTheme.BASE);
        RunColumn top = new RunColumn();
        JButton returnButton = CompanionTheme.button("‹ Plan"); returnButton.addActionListener(e -> back.run());
        JPanel heading = new JPanel(new BorderLayout(7,0));
        heading.setOpaque(false);
        heading.add(returnButton, BorderLayout.WEST);
        JLabel title = new JLabel("Profit tracker"); title.setFont(CompanionTheme.TITLE); title.setForeground(CompanionTheme.GOLD); heading.add(title); top.add(heading);
        top.add(Box.createVerticalStrut(5));
        net.setFont(CompanionTheme.TITLE.deriveFont(20f)); top.add(net); top.add(totals); top.add(rate); top.add(status);
        JPanel controls = new JPanel(new GridLayout(1,2,4,0)); controls.setOpaque(false); controls.add(start); controls.add(fresh); top.add(controls);
        start.addActionListener(e -> act(view.needsRecovery ? "retry" : "toggle", ""));
        fresh.addActionListener(e -> act(view.needsRecovery ? "recover" : "new", ""));
        undo.addActionListener(e -> act("undo", ""));
        top.add(Box.createVerticalStrut(4));
        top.add(undo);
        for (JCheckBox check : new JCheckBox[]{overlay,iron}) { check.setOpaque(false); check.setForeground(CompanionTheme.MUTED); top.add(check); }
        overlay.addActionListener(e -> { if (!updating) act("overlay",Boolean.toString(overlay.isSelected())); });
        iron.addActionListener(e -> { if (!updating) act("ironman",Boolean.toString(iron.isSelected())); });
        basis.addActionListener(e -> { if (!updating) act("basis",((ProfitBasis)basis.getSelectedItem()).name()); }); top.add(basis);
        top.add(Box.createVerticalStrut(7));
        heading.add(CompanionTheme.menuButton("More ▾","Profit tracker options",menu ->
        {
            if (view.profile != null && !view.needsRecovery)
            {
                CompanionTheme.action(menu,"Adjust GP",this::adjustment);
                CompanionTheme.action(menu,"Update prices",() -> act("refreshPrices",""));
            }
            CompanionTheme.action(menu,"What is counted?",this::showHelp);
        }), BorderLayout.EAST);
        search.setToolTipText("Filter changed items or manual adjustments"); top.add(new JLabel("Item breakdown")); top.add(search);
        search.getDocument().addDocumentListener(new DocumentListener()
        {
            public void insertUpdate(DocumentEvent e) { changed(); } public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) { changed(); }
            private void changed() { shown = 30; signature = ""; renderRows(false); }
        });
        for (Component c : top.getComponents()) c.setFont(CompanionTheme.BODY);
        title.setFont(CompanionTheme.TITLE); net.setFont(CompanionTheme.TITLE.deriveFont(20f));
        for (JButton button : new JButton[]{start,fresh,undo,returnButton}) button.setFont(CompanionTheme.BODY);
        add(top,BorderLayout.NORTH); add(scroll,BorderLayout.CENTER);
        refresh();
    }
    private void showHelp()
    {
        JOptionPane.showMessageDialog(this,
            "Tracks picked-up loot, crafted items, consumed supplies and carried coin changes.\n"
            + "Inventory, equipment and rune-pouch contents are counted together.\n"
            + "Bank, storage, GE and trade transfers are ignored.\n"
            + "Internal weapon charges, hidden bags and direct-bank fees may need Adjust GP.\n"
            + "GE uses captured guide prices. Update prices revalues the whole session.\n"
            + "Ironman: High Alch or a shop buyback estimate (40% base value).\n"
            + "Shop stocks, special shops and untradeable items vary; edit unit prices as needed.\n"
            + "Potion values are divided into doses. Quoted alch values exclude future rune costs.\n"
            + "Logout pauses tracking; world hops keep the same session.", "Profit tracking", JOptionPane.INFORMATION_MESSAGE);
    }
    private void act(String action, String value) { plugin.profitAction(view.profile,view.sessionId,action,value); }
    void refresh()
    {
        ProfitView next = plugin.getProfitView(); if (next == null) next = ProfitView.EMPTY;
        boolean changedSession = !java.util.Objects.equals(view.profile,next.profile) || !view.sessionId.equals(next.sessionId);
        view = next;
        if (changedSession) { shown = 30; signature = ""; search.setText(""); }
        updating = true;
        try
        {
            net.setText(ProfitView.compact(view.net) + " GP"); net.setToolTipText(ProfitView.signed(view.net) + " GP"); net.setForeground(view.net.signum() < 0 ? RED : GREEN);
            totals.setText("Gained " + ProfitView.gp(view.gained) + " · Used " + ProfitView.gp(view.spent));
            rate.setText(ProfitView.signed(view.perHour) + " GP/h · " + view.duration());
            status.setText(view.status + (view.unknownItems > 0 ? "\n" + view.unknownItems + " item(s) need a price." : ""));
            fresh.setText(view.needsRecovery ? "Start fresh" : "New session");
            start.setText(view.needsRecovery ? "Retry load" : view.running ? "Pause" : view.started ? "Resume" : "Start");
            start.setEnabled(view.profile != null); fresh.setEnabled(view.profile != null);
            undo.setVisible(view.canUndo); overlay.setSelected(view.overlay); iron.setSelected(view.ironman);
            boolean editable = view.profile != null && !view.needsRecovery;
            overlay.setEnabled(editable); iron.setEnabled(editable);
            basis.setSelectedItem(view.ironBasis); basis.setEnabled(editable && view.ironman); basis.setVisible(view.ironman);
        }
        finally { updating = false; }
        renderRows(!changedSession);
    }
    private void renderRows(boolean preserve)
    {
        String query = search.getText().trim().toLowerCase(Locale.ROOT);
        StringBuilder key = new StringBuilder(view.sessionId).append(view.basis).append(query).append(shown);
        for (ProfitView.Row row : view.rows) key.append('|').append(row.id).append(':').append(row.gained).append(':').append(row.spent).append(':').append(row.unitPrice).append(':').append(row.known).append(':').append(row.custom);
        for (ProfitView.Adjustment a : view.adjustments) key.append(a.id).append(a.amount);
        if (signature.equals(key.toString())) return;
        signature = key.toString();
        scroll.refresh(() ->
        {
            rows.removeAll(); int matches = 0;
            for (ProfitView.Row row : view.rows)
            {
                if (!row.name.toLowerCase(Locale.ROOT).contains(query)) continue;
                if (++matches > shown) continue;
                RunColumn card = card();
                JTextArea title = text(row.name); title.setFont(CompanionTheme.TITLE); card.add(title);
                card.add(text("+" + row.gained + " / −" + row.spent + " " + (row.unit.equals("dose") ? "doses" : "items")));
                card.add(text(row.known ? ProfitView.price(row.unitPrice) + " GP/" + row.unit + (row.custom ? " · Custom" : " · " + view.basis.label) : "No price · enter one below"));
                JTextArea value = text(ProfitView.signed(row.net) + " GP net"); value.setForeground(!row.known ? GOLD : row.net.signum() < 0 ? RED : GREEN); card.add(value);
                JButton edit = CompanionTheme.button("Edit unit price"); edit.setFont(CompanionTheme.BODY);
                String profile = view.profile, session = view.sessionId; ProfitBasis displayedBasis = view.basis;
                edit.addActionListener(e ->
                {
                    String price = JOptionPane.showInputDialog(this,"GP per " + row.unit + " · " + displayedBasis.label + "\nBlank restores default; 0 excludes its value.",row.known ? ProfitView.price(row.unitPrice) : "");
                    if (price != null) plugin.profitPrice(profile,session,displayedBasis,row.id,price);
                });
                card.add(edit); rows.add(card);
            }
            if (matches > shown)
            {
                JButton more = CompanionTheme.button("Show more (" + (matches-shown) + ")"); more.addActionListener(e -> { shown += 30; signature = ""; renderRows(true); }); rows.add(more);
            }
            for (ProfitView.Adjustment a : view.adjustments)
            {
                if (!a.note.toLowerCase(Locale.ROOT).contains(query)) continue;
                RunColumn card = card(); card.add(text(a.note + " · " + ProfitView.signed(a.amount) + " GP"));
                JButton remove = CompanionTheme.button("Remove adjustment"); remove.setFont(CompanionTheme.BODY);
                String profile = view.profile, session = view.sessionId;
                remove.addActionListener(e -> plugin.profitAction(profile,session,"removeAdjustment",a.id)); card.add(remove); rows.add(card);
            }
            if (rows.getComponentCount() == 0) rows.add(text(query.isEmpty() ? "Item gains and supplies used will appear here after you start." : "No matching items."));
        },preserve);
    }
    private void adjustment()
    {
        if (view.profile == null) return;
        String profile = view.profile, session = view.sessionId;
        JTextField note = new JTextField(), amount = new JTextField();
        JComboBox<String> type = new JComboBox<>(new String[]{"Expense","Gain"});
        JPanel fields = new JPanel(new GridLayout(0,1,0,4)); fields.add(new JLabel("Label (e.g. weapon charges)")); fields.add(note);
        fields.add(type); fields.add(new JLabel("GP amount")); fields.add(amount);
        if (JOptionPane.showConfirmDialog(this,fields,"Adjust profit",JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try
        {
            BigDecimal number = ProfitLedger.checkedPrice(amount.getText());
            if (number.signum() <= 0) throw new IllegalArgumentException("Use a positive amount and choose Expense or Gain.");
            plugin.profitAdjustment(profile,session,note.getText(),(type.getSelectedIndex() == 0 ? number.negate() : number).toPlainString());
        }
        catch (IllegalArgumentException ex) { JOptionPane.showMessageDialog(this,ex.getMessage()); }
    }
    private static RunColumn card()
    {
        RunColumn card = new RunColumn(); card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0,0,1,0,CompanionTheme.EDGE),BorderFactory.createEmptyBorder(6,3,7,3))); return card;
    }
    private static JTextArea text(String value)
    {
        JTextArea area = CompanionTheme.passiveText(value); area.setLineWrap(true); area.setWrapStyleWord(true); area.setEditable(false); area.setFocusable(false);
        area.setOpaque(false); area.setForeground(CompanionTheme.MUTED); area.setFont(CompanionTheme.BODY); return area;
    }
}
