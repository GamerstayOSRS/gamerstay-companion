package com.ironassistant;

import java.awt.*;
import javax.swing.*;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicTabbedPaneUI;

/** Local styles only: never change the client look and feel or other plugins. */
final class CompanionTheme
{
    static final String VERSION = "0.30.0-RC7";
    static final Color BASE = new Color(0x141B23), SECTION = new Color(0x1A242F),
        CARD = new Color(0x202D39), EDGE = new Color(0x374654), CONTROL = new Color(0x2A3948),
        TEXT = new Color(0xF2F6F8), MUTED = new Color(0xB2C3D0), ACTIVE = new Color(0x183C40),
        MINT = new Color(0x65E1C4), GOLD = new Color(0xF4C773);
    static final Font BODY = new Font(Font.SANS_SERIF, Font.PLAIN, 11);
    static final Font TITLE = BODY.deriveFont(Font.BOLD, 12f);
    static final Font LABEL = BODY.deriveFont(Font.BOLD);

    private CompanionTheme() {}

    /** Read-only wrapping labels must not scroll their viewport to an invisible
     * caret when Swing delivers queued text changes after a combat refresh. */
    static JTextArea passiveText(String value)
    {
        JTextArea area = new JTextArea();
        area.setCaret(new javax.swing.text.DefaultCaret()
        {
            @Override protected void adjustVisibility(Rectangle bounds) { }
        });
        area.setEditable(false);
        area.setFocusable(false);
        area.setText(value);
        return area;
    }

    static JButton menuButton(String label, String description, java.util.function.Consumer<JPopupMenu> populate)
    {
        JButton trigger = button(label);
        trigger.setFont(BODY);
        trigger.setToolTipText(description);
        trigger.getAccessibleContext().setAccessibleName(description);
        trigger.addActionListener(e ->
        {
            JPopupMenu menu = new JPopupMenu();
            populate.accept(menu);
            if (menu.getComponentCount() > 0)
                menu.show(trigger, trigger.getWidth() - menu.getPreferredSize().width, trigger.getHeight());
        });
        return trigger;
    }

    static void action(JPopupMenu menu, String label, Runnable run)
    {
        JMenuItem item = new JMenuItem(label);
        item.addActionListener(e -> run.run());
        menu.add(item);
    }

    static JButton button() { return button(""); }

    static JButton button(String title)
    {
        JButton button = new JButton(title)
        {
            @Override protected void paintComponent(Graphics graphics)
            {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean hot = isEnabled() && getModel().isRollover();
                g.setColor(getModel().isPressed() ? EDGE : hot ? new Color(0x395263) : getBackground());
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                if (isFocusOwner() || isSelected())
                {
                    g.setColor(MINT);
                    g.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 9, 9);
                }
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setUI(new BasicButtonUI()
        {
            @Override protected void paintText(Graphics g, AbstractButton b, Rectangle rect, String text)
            {
                if (b.isEnabled()) super.paintText(g,b,rect,text);
                else
                {
                    g.setColor(new Color(0x97A8B8));
                    g.drawString(text,rect.x,rect.y+g.getFontMetrics().getAscent());
                }
            }
        });
        button.setRolloverEnabled(true);
        button.setFocusPainted(false);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setForeground(TEXT);
        button.setBackground(CONTROL);
        button.setFont(BODY);
        button.setBorder(BorderFactory.createEmptyBorder(5, 3, 5, 3));
        button.addItemListener(e -> {
            button.setBackground(button.isSelected() ? ACTIVE : CONTROL);
            button.setForeground(button.isSelected() ? MINT : TEXT);
        });
        return button;
    }

    static void inputs(Component c)
    {
        if (c instanceof JScrollPane)
        {
            JScrollPane pane=(JScrollPane)c;
            pane.getViewport().setBackground(BASE);
            inputs(pane.getViewport().getView());
        }
        else if (c instanceof JComboBox || c instanceof JTextField || c instanceof JCheckBox)
        {
            c.setBackground(CONTROL);
            c.setForeground(TEXT);
            c.setFont(BODY);
            if (c instanceof JCheckBox) ((JCheckBox)c).setOpaque(false);
        }
        else if (c instanceof JPanel || c instanceof JTabbedPane)
            for (Component child:((Container)c).getComponents()) inputs(child);
    }

    static void track(JPanel pages, JButton... buttons)
    {
        for (int i=0; i<buttons.length; i++)
        {
            JButton button = buttons[i];
            Component page = pages.getComponent(i);
            button.setSelected(page.isVisible());
            page.addComponentListener(new java.awt.event.ComponentAdapter()
            {
                @Override public void componentShown(java.awt.event.ComponentEvent e) { button.setSelected(true); }
                @Override public void componentHidden(java.awt.event.ComponentEvent e) { button.setSelected(false); }
            });
        }
    }

    static JPanel navigation(JTabbedPane tabs, JLabel account)
    {
        // Retain tab model, key bindings and lazy refresh while sharing the full width.
        tabs.setUI(new BasicTabbedPaneUI()
        {
            @Override protected int calculateTabAreaHeight(int placement, int runs, int height) { return 0; }
            @Override protected Insets getContentBorderInsets(int placement) { return new Insets(0,0,0,0); }
            @Override public void paint(Graphics g, JComponent c) {}
            @Override public int tabForCoordinate(JTabbedPane p, int x, int y) { return -1; }
        });
        tabs.setBackground(BASE);
        JPanel top = new JPanel(new BorderLayout(0,7));
        top.setOpaque(false);
        ImageIcon mascot = new ImageIcon(net.runelite.client.util.ImageUtil.resizeImage(
            net.runelite.client.util.ImageUtil.loadImageResource(IronAssistantPanel.class,"gamerstay-icon.png"),22,22));
        // Keep room for the character name in the narrow sidebar.
        JLabel title = new JLabel("Gamerstay");
        title.setFont(TITLE);
        title.setForeground(TEXT);
        JLabel subtitle = new JLabel("ASSISTANT");
        subtitle.setFont(LABEL.deriveFont(10f));
        subtitle.setForeground(MINT);
        JPanel name = new JPanel(new GridLayout(2, 1));
        name.setOpaque(false);
        name.add(title);
        name.add(subtitle);
        JPanel wordmark = new JPanel(new BorderLayout(5, 0));
        wordmark.setOpaque(false);
        wordmark.add(new JLabel(mascot), BorderLayout.WEST);
        wordmark.add(name);
        wordmark.getAccessibleContext().setAccessibleName("Gamerstay Assistant");
        account.setForeground(MUTED);
        account.setFont(BODY);
        account.setHorizontalAlignment(JLabel.RIGHT);
        JPanel brand = new JPanel(new BorderLayout(6,0));
        brand.setOpaque(false);
        brand.add(wordmark, BorderLayout.WEST);
        brand.add(account);
        top.add(brand, BorderLayout.NORTH);
        JPanel strip = new JPanel(new GridLayout(1,0,2,0));
        strip.setOpaque(false);
        for (int i=0; i<tabs.getTabCount(); i++)
        {
            int index = i;
            JButton tab = button(tabs.getTitleAt(i));
            tab.setBorder(BorderFactory.createEmptyBorder(7,0,7,0));
            tab.setSelected(tabs.getSelectedIndex()==index);
            tab.addActionListener(e -> tabs.setSelectedIndex(index));
            tabs.addChangeListener(e -> tab.setSelected(tabs.getSelectedIndex()==index));
            strip.add(tab);
        }
        top.add(strip);
        return top;
    }
}
