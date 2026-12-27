package com.ironassistant;

import com.ironassistant.profit.ProfitView;
import com.ironassistant.slayer.*;
import com.ironassistant.tasks.TaskRecommendation;
import java.awt.*;
import java.util.Locale;
import java.util.function.*;
import javax.swing.*;
import static com.ironassistant.CompanionTheme.*;
import static com.ironassistant.slayer.SlayerHunt.*;

final class SlayerPanel extends JPanel
{
    private final IronAssistantPlugin plugin;
    private final Supplier<TaskRecommendation> current;
    private final DefaultComboBoxModel<Focus> goals=new DefaultComboBoxModel<>(Focus.values());
    private final JComboBox<Focus> focus=new JComboBox<>(goals);
    private final JButton details=button("Gear & routes"), pause=button("Pause");
    private final JCheckBox overlay=new JCheckBox("Overlay");
    private final RunColumn content=new RunColumn();
    private final RefreshScrollPane scroll=new RefreshScrollPane(content);
    private final CardLayout pages=new CardLayout();
    private final JPanel views=new JPanel(pages);
    private final SlayerLootPanel taskLoot=new SlayerLootPanel();
    private final JButton livePage=button("Live"), lootPage=button("Task loot");
    private View shown;
    private TaskRecommendation shownTask;
    private boolean updating;
    private JLabel status, remaining, estimate, active, dropValue;
    private JTextArea points, totals, unknown;
    private JTextArea verdict, reason, note, comparison, target, weakness, setup, fallback;
    private JButton useTarget;
    private String suggestedId;
    private JProgressBar progress;
    private JLabel xpRate, creditRate, combatRate, net, loot, used;

    SlayerPanel(IronAssistantPlugin plugin, Runnable back, Supplier<TaskRecommendation> current,
                Consumer<TaskRecommendation> open)
    {
        super(new BorderLayout(0,7));
        this.plugin=plugin;
        this.current=current;
        setBackground(BASE);
        JPanel head=new JPanel(new BorderLayout(4,5));
        head.setOpaque(false);
        JButton close=button("‹ Plan");
        close.addActionListener(e->back.run());
        head.add(close,BorderLayout.WEST);
        JLabel title=new JLabel("Slayer",JLabel.CENTER);
        title.setForeground(TEXT);
        title.setFont(TITLE);
        head.add(title);
        head.add(details,BorderLayout.EAST);
        details.addActionListener(e->{
            TaskRecommendation task=current.get();
            if (valid(task)) open.accept(task);
        });
        overlay.setOpaque(false);
        overlay.setForeground(TEXT);
        overlay.setFont(BODY);
        JPanel settings=new JPanel(new BorderLayout(3,0));
        settings.setOpaque(false);
        focus.setFont(BODY);
        focus.setToolTipText("What do you want from this assignment?");
        settings.add(focus);
        settings.add(overlay,BorderLayout.EAST);
        focus.addActionListener(e->{
            if (!updating && shown!=null) plugin.huntSettings(shown.profile,(Focus)focus.getSelectedItem(),null,null);
        });
        overlay.addActionListener(e->{
            if (shown!=null) plugin.huntSettings(shown.profile,null,overlay.isSelected(),null);
        });
        pause.addActionListener(e->{
            if (shown!=null) plugin.huntSettings(shown.profile,null,null,!shown.paused);
        });
        JPanel navigation=new JPanel(new GridLayout(2,1,0,4));
        navigation.setOpaque(false);
        navigation.add(settings);
        JPanel strip=new JPanel(new GridLayout(1,2,3,0));
        strip.setOpaque(false);
        strip.add(livePage);
        strip.add(lootPage);
        navigation.add(strip);
        head.add(navigation,BorderLayout.SOUTH);
        add(head,BorderLayout.NORTH);
        scroll.getViewport().setBackground(BASE);
        scroll.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        views.add(scroll,"live");
        views.add(taskLoot,"loot");
        add(views);
        livePage.addActionListener(e->showLoot(false));
        lootPage.addActionListener(e->showLoot(true));
        showLoot(false);
    }

    private void showLoot(boolean visible)
    {
        livePage.setSelected(!visible);
        lootPage.setSelected(visible);
        if (visible) taskLoot.refresh(shown);
        pages.show(views,visible ? "loot" : "live");
    }

    private boolean valid(TaskRecommendation task)
    {
        return task!=null && shown!=null && shown.run!=null && shown.run.left>0 &&
            shown.run.name.equalsIgnoreCase(task.getCombatTargetGroup());
    }

    void refresh()
    {
        View v=plugin.getHunt();
        TaskRecommendation task=current.get();
        if (shown==v && shownTask==task && content.getComponentCount()>0) return;
        // A hunt has its own ledger session, even for consecutive tasks of the same type.
        boolean sameRun=shown!=null && v!=null && shown.profile.equals(v.profile) &&
            shown.prices.sessionId.equals(v.prices.sessionId) && shown.run!=null && v.run!=null;
        boolean rebuild=!sameRun || (shown.run.left==0)!=(v.run.left==0);
        boolean profileChanged=shown!=null && (v==null || !shown.profile.equals(v.profile));
        shownTask=task;
        shown=v;
        if (profileChanged) showLoot(false);
        if (profileChanged || lootPage.isSelected()) taskLoot.refresh(v);
        boolean hasLoot=v!=null && (v.loot!=null || v.lastLoot!=null);
        lootPage.setEnabled(hasLoot);
        if (!hasLoot && lootPage.isSelected()) showLoot(false);
        String label=v!=null && v.loot==null && v.lastLoot!=null ? "Last loot" : "Task loot";
        if (!label.equals(lootPage.getText())) lootPage.setText(label);
        updating=true;
        focus.setEnabled(v!=null);
        overlay.setEnabled(v!=null);
        boolean showPrayer=v==null || !v.prayerGoalComplete;
        boolean hasPrayer=goals.getIndexOf(Focus.PRAYER)>=0;
        if (hasPrayer!=showPrayer)
        {
            focus.hidePopup();
            if (showPrayer) focus.insertItemAt(Focus.PRAYER,1);
            else focus.removeItem(Focus.PRAYER);
        }
        Focus next=v==null ? Focus.AUTO : v.focus;
        if (!focus.isPopupVisible() && focus.getSelectedItem()!=next) focus.setSelectedItem(next);
        overlay.setSelected(v!=null && v.overlay);
        updating=false;
        details.setEnabled(valid(task));
        if (rebuild)
        {
            content.removeAll();
            if (v==null || v.run==null)
            {
                RunColumn empty=card("SLAYER ASSISTANT");
                text(empty,v==null ? "Waiting for your account" : "No current assignment",TEXT,TITLE);
                text(empty,"Enable RuneLite’s Slayer plugin and check your enchanted gem or Slayer helm to sync a task.",MUTED,BODY);
            }
            else buildRun(v);
            if (v!=null && !v.history.isEmpty())
            {
                RunColumn recent=card("RECENT FINISHES");
                for (Result past:v.history)
                {
                    text(recent,past.name+" · "+duration(past.active),TEXT,LABEL);
                    text(recent,past.credits+" credits · "+number(past.xp)+" XP",MUTED,BODY);
                    text(recent,past.net,GOLD,BODY);
                    if (past.monster!=null) text(recent,"Last fought: "+past.monster,MUTED,BODY);
                    recent.add(Box.createVerticalStrut(6));
                }
            }
            if (!sameRun) scroll.getViewport().setViewPosition(new Point());
            content.revalidate();
            content.repaint();
        }
        if (v!=null && v.run!=null) updateRun(v,valid(task) ? task : null);
    }

    private void buildRun(View v)
    {
        RunColumn main=card(null);
        status=counter(main,MINT);
        text(main,v.run.name,TEXT,TITLE.deriveFont(16f));
        remaining=counter(main,TEXT);
        progress=new JProgressBar(0,v.run.total);
        progress.setPreferredSize(new Dimension(80,6));
        progress.setForeground(MINT);
        progress.setBackground(EDGE);
        progress.setBorderPainted(false);
        main.add(progress);
        main.add(Box.createVerticalStrut(5));
        estimate=counter(main,MINT);
        dropValue=counter(main,GOLD);
        points=text(main,"",MUTED,BODY);
        if (v.run.left>0)
        {
            RunColumn advice=card("RECOMMENDATION");
            verdict=text(advice,"",GOLD,TITLE);
            reason=text(advice,"",TEXT,BODY);
            note=text(advice,"",GOLD,BODY);
            comparison=text(advice,"",MUTED,BODY);
            target=text(advice,"",MINT,LABEL);
            weakness=text(advice,"",MUTED,BODY);
            useTarget=button("Use this target");
            useTarget.addActionListener(e->{
                TaskRecommendation task=current.get();
                String clickedId=suggestedId;
                if (task!=shownTask) refresh();
                if (!valid(task) || task!=shownTask || clickedId==null || !clickedId.equals(suggestedId) || !useTarget.isVisible()) return;
                try { plugin.selectSlayerTarget(shown.profile,task,suggestedId); }
                catch (IllegalStateException ex) { refresh(); }
            });
            advice.add(useTarget);
            setup=text(advice,"",MUTED,BODY);
            fallback=text(advice,"",MUTED,BODY);
        }
        RunColumn stats=card(null);
        active=counter(stats,MINT);
        JPanel grid=new JPanel(new GridLayout(0,2,3,3));
        grid.setOpaque(false);
        xpRate=metric(grid,"Slayer XP/h");
        creditRate=metric(grid,"Credits/h");
        combatRate=metric(grid,"Combat XP/h");
        net=metric(grid,"Net GP");
        loot=metric(grid,"Carried gains");
        used=metric(grid,"Used");
        stats.add(grid);
        stats.add(Box.createVerticalStrut(5));
        totals=text(stats,"",TEXT,BODY);
        estimate.setToolTipText("ETA needs 3 credits and 30 active seconds.");
        text(stats,v.prices.basis.label+" · Carried items during combat and shortly after.",MUTED,BODY);
        unknown=text(stats,"",GOLD,BODY);
        stats.add(pause);
    }

    // XP drops and the clock update values, never replace the scrollable component tree.
    private void updateRun(View v, TaskRecommendation task)
    {
        Result r=v.run;
        update(status,v.status.toUpperCase(Locale.ROOT));
        update(remaining,r.left+" left of "+r.total);
        progress.setMaximum(r.total);
        progress.setValue(r.total-r.left);
        update(estimate,r.left==0 ? "Done" : "ETA  ·  "+r.eta());
        if (v.loot!=null)
        {
            int types=v.loot.rows.size();
            String amount=types>0 && v.loot.value.signum()==0
                ? types+(types==1 ? " item type" : " item types")
                : ProfitView.compact(v.loot.value).replace("+","")+" gp";
            update(dropValue,"Task drops  ·  "+amount+(v.loot.unpriced>0 || v.loot.incomplete ? "*" : ""));
            dropValue.setToolTipText("Open Task loot for items and prices. * Partial value; includes drops left on the ground.");
        }
        update(points,v.points+" points  ·  "+v.streak+" standard streak");
        if (r.left>0)
        {
            SlayerAdvice a=new SlayerAdvice(v,plugin.getSupplySnapshot(),task);
            update(verdict,a.verdict);
            update(reason,a.reason);
            update(note,a.note);
            update(comparison,a.comparison);
            boolean suggest=a.target!=null && task!=null;
            update(target,suggest ? a.target.label : null);
            update(weakness,suggest ? a.target.weaknessText() : null);
            suggestedId=suggest ? Integer.toString(a.target.npcId) : null;
            useTarget.setVisible(suggest && !suggestedId.equals(task.getCombatTargetId()));
            boolean selected=task!=null && task.getCombatStyle()!=null;
            update(setup,selected ? "Selected setup: "+task.getCombatStyle() : null);
            update(fallback,selected && a.target==null ? task.getWeakness() : null);
        }
        update(active,"ACTIVE  /  "+duration(r.active));
        update(xpRate,rate(r,r.xp));
        update(creditRate,rate(r,r.credits));
        update(combatRate,rate(r,r.combat));
        update(net,ProfitView.compact(v.prices.net));
        update(loot,ProfitView.compact(v.prices.gained));
        update(used,ProfitView.compact(v.prices.spent));
        update(totals,number(r.xp)+" Slayer XP · "+r.credits+" credits");
        update(unknown,v.prices.unknownItems>0 ? v.prices.unknownItems+" unpriced items excluded." : null);
        String pauseLabel=v.paused ? "Resume tracking" : "Pause tracking";
        if (!pauseLabel.equals(pause.getText())) pause.setText(pauseLabel);
    }

    private static void update(JTextArea field, String value)
    {
        boolean visible=value!=null && !value.isEmpty();
        if (visible && !value.equals(field.getText())) field.setText(value);
        field.setVisible(visible);
    }

    private void update(JLabel figure, String value)
    {
        if (value.equals(figure.getText())) return;
        figure.setText(value);
        if (figure!=estimate) figure.setToolTipText(value);
    }

    private RunColumn card(String heading)
    {
        RunColumn card=new RunColumn();
        card.setOpaque(true);
        card.setBackground(CARD);
        card.setBorder(BorderFactory.createEmptyBorder(8,9,6,9));
        if (heading!=null) text(card,heading,MINT,LABEL);
        content.add(card);
        content.add(Box.createVerticalStrut(7));
        return card;
    }

    private static JTextArea text(JPanel parent,String value,Color color,Font font)
    {
        JTextArea text=passiveText(value);
        text.setOpaque(false);
        text.setFont(font);
        text.setForeground(color);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setBorder(BorderFactory.createEmptyBorder(0,0,4,0));
        parent.add(text);
        return text;
    }

    // The clock and count always occupy one line. Changing their digits must
    // never invalidate the wrapped text layout or move anything below them.
    private static JLabel counter(JPanel parent, Color color)
    {
        JLabel label=new JLabel(" ");
        label.setFont(LABEL);
        label.setForeground(color);
        label.setBorder(BorderFactory.createEmptyBorder(0,0,4,0));
        label.setPreferredSize(new Dimension(80,label.getPreferredSize().height));
        parent.add(label);
        return label;
    }

    private static JLabel metric(JPanel grid,String name)
    {
        JPanel cell=new JPanel(new GridLayout(2,1));
        cell.setBackground(BASE);
        cell.setBorder(BorderFactory.createEmptyBorder(5,4,5,2));
        JLabel label=new JLabel(name), figure=new JLabel();
        label.setFont(BODY);
        label.setForeground(MUTED);
        figure.setFont(TITLE);
        figure.setPreferredSize(new Dimension(70,figure.getFontMetrics(TITLE).getHeight()));
        figure.setForeground(TEXT);
        cell.add(label); cell.add(figure); grid.add(cell);
        return figure;
    }

    private static String rate(Result r,long n) { return r.ready() ? number(r.hourly(n)) : "—"; }
    private static String number(long n) { return String.format(Locale.US,"%,d",n); }
}
