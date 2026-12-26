package com.ironassistant;

import com.ironassistant.slayer.SlayerTarget;
import com.ironassistant.tasks.CombatLoadout;
import com.ironassistant.tasks.GearSuggestion;
import com.ironassistant.tasks.TaskMethod;
import com.ironassistant.tasks.TaskRecommendation;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import javax.swing.*;
import static com.ironassistant.CompanionTheme.*;

/** One component tree per open assignment. Actions resolve the latest snapshot,
 * even when a spell cast or kill arrives while a picker or menu is open. */
final class SlayerSetup extends RunColumn
{
    private final IronAssistantPlugin plugin;
    private final String profile;
    private final String assignmentId;
    private final Runnable openSession;
    private final BiConsumer<String,String> supplies;
    private final Supplier<TaskRecommendation> levelGoal;
    private final java.util.function.Consumer<TaskRecommendation> openGoal;
    private final java.util.function.Consumer<String> message;
    private final JTextArea title, summary, weakness, readiness, spell, notes, routeText, hints;
    private final JProgressBar progress = new JProgressBar();
    private final JComboBox<SlayerTarget> variant = new JComboBox<>();
    private final JComboBox<CombatLoadout> style = new JComboBox<>();
    private final JComboBox<TaskMethod> location = new JComboBox<>();
    private final RunColumn gear = new RunColumn();
    private final List<JTextArea> slots = new ArrayList<>();
    private final JButton toggle = button("Combat notes ▸");
    private final JButton highlight = button("Highlight gear");
    private final JButton route = button("Route");

    private TaskRecommendation current;
    private TaskMethod method;
    private CombatLoadout loadout;
    private String selectedMethod, selectedStyle, markedTask, markedMethod;
    private boolean updating, expanded;

    SlayerSetup(IronAssistantPlugin plugin, TaskRecommendation task, String methodId, String styleId,
                String backLabel, Runnable back, Runnable live, Runnable openSession,
                BiConsumer<String,String> supplies, Supplier<TaskRecommendation> levelGoal,
                java.util.function.Consumer<TaskRecommendation> openGoal, java.util.function.Consumer<String> message)
    {
        this.plugin = plugin;
        this.profile = plugin.getPlanningProfile();
        this.assignmentId = task.getId();
        this.openSession = openSession;
        this.supplies = supplies;
        this.levelGoal = levelGoal;
        this.openGoal = openGoal;
        this.message = message;
        selectedMethod = methodId;
        selectedStyle = styleId;

        JPanel nav = new JPanel(new BorderLayout(5,0));
        nav.setOpaque(false);
        JButton close = button(backLabel);
        close.addActionListener(e -> back.run());
        nav.add(close,BorderLayout.WEST);
        if (live != null)
        {
            JButton stats = button("Live stats");
            stats.setForeground(MINT);
            stats.addActionListener(e -> live.run());
            nav.add(stats);
        }
        nav.add(menuButton("More ▾","More assignment actions",this::menu),BorderLayout.EAST);
        add(nav);

        RunColumn overview = card();
        title = line(overview,TEXT,TITLE.deriveFont(15f));
        summary = line(overview,MUTED,BODY);
        progress.setPreferredSize(new Dimension(80,6));
        progress.setForeground(MINT);
        progress.setBackground(EDGE);
        progress.setBorderPainted(false);
        overview.add(progress);
        overview.add(Box.createVerticalStrut(6));
        variant.setToolTipText("Creature variant for this assignment");
        variant.addActionListener(e -> {
            SlayerTarget selected = (SlayerTarget) variant.getSelectedItem();
            if (updating || selected == null || current == null) return;
            String id = Integer.toString(selected.npcId);
            if (!id.equals(current.getCombatTargetId()))
            {
                try { plugin.selectSlayerTarget(profile,current,id); }
                catch (RuntimeException ex) { message.accept(ex.getMessage()); }
            }
        });
        overview.add(variant);
        weakness = line(overview,TEXT,BODY);

        RunColumn travel = card();
        line(travel,MINT,LABEL).setText("LOCATION");
        location.addActionListener(e -> {
            if (updating || location.getSelectedItem()==null) return;
            selectedMethod = ((TaskMethod) location.getSelectedItem()).getId();
            updateSelection();
        });
        travel.add(location);
        routeText = line(travel,TEXT,BODY);
        hints = line(travel,GOLD,BODY);
        JPanel actions = new JPanel(new BorderLayout(4,0));
        actions.setOpaque(false);
        route.setFont(BODY);
        route.setPreferredSize(new Dimension(66,28));
        route.setBackground(ACTIVE);
        route.setForeground(MINT);
        route.addActionListener(e -> plugin.guideToTask(current,method));
        highlight.setFont(BODY);
        highlight.addActionListener(e -> plugin.toggleFocusTask(current,method,loadout));
        actions.add(route,BorderLayout.WEST);
        actions.add(highlight,BorderLayout.CENTER);
        travel.add(actions);

        RunColumn equipment = card();
        line(equipment,MINT,LABEL).setText("LOADOUT");
        style.addActionListener(e -> {
            if (updating || style.getSelectedItem()==null) return;
            selectedStyle = ((CombatLoadout) style.getSelectedItem()).getId();
            updateSelection();
        });
        equipment.add(style);
        readiness = line(equipment,GOLD,BODY);
        spell = line(equipment,MINT,BODY);
        toggle.addActionListener(e -> {
            expanded = !expanded;
            toggle.setText(expanded ? "Combat notes ▾" : "Combat notes ▸");
            updateSelection();
        });
        toggle.setFont(BODY);
        equipment.add(toggle);
        notes = line(equipment,MUTED,BODY);
        equipment.add(Box.createVerticalStrut(5));
        equipment.add(gear);
        inputs(this);
    }

    private RunColumn card()
    {
        add(Box.createVerticalStrut(6));
        RunColumn card = new RunColumn();
        card.setOpaque(true);
        card.setBackground(CARD);
        card.setBorder(BorderFactory.createEmptyBorder(7,8,7,8));
        add(card);
        return card;
    }

    private static JTextArea line(RunColumn parent, Color color, Font font)
    {
        JTextArea area = passiveText("");
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setFont(font);
        area.setForeground(color);
        area.setBorder(BorderFactory.createEmptyBorder(3,0,4,0));
        parent.add(area);
        return area;
    }

    private static void show(JTextArea field, String value)
    {
        boolean visible = value != null && !value.isEmpty();
        if (visible && !value.equals(field.getText())) field.setText(value);
        field.setVisible(visible);
    }

    private void menu(JPopupMenu menu)
    {
        CompanionTheme.action(menu,"Save to session",() -> {
            try
            {
                plugin.saveSessionTask(profile,current,method,selectedStyle);
                openSession.run();
                message.accept("Saved this setup to Session.");
            }
            catch (RuntimeException ex) { message.accept(ex.getMessage()); }
        });
        CompanionTheme.action(menu,"Plan supplies",() -> supplies.accept(current.getId(),current.getTitle()));
        if (current.getWikiUrl()!=null || method!=null && method.getWikiUrl()!=null)
            CompanionTheme.action(menu,"OSRS Wiki",() -> plugin.openWiki(current,method));
        if (levelGoal.get()!=null)
            CompanionTheme.action(menu,"Slayer level goal",() -> {
                TaskRecommendation goal = levelGoal.get();
                if (goal!=null) openGoal.accept(goal);
            });
    }

    boolean matches(TaskRecommendation task)
    {
        return assignmentId.equals(task.getId()) && java.util.Objects.equals(profile,plugin.getPlanningProfile());
    }

    void refresh(TaskRecommendation task, String activeTask, String activeMethod, boolean done)
    {
        current = task;
        markedTask = activeTask;
        markedMethod = activeMethod;
        show(title,(done ? "✓ " : "")+task.getTitle());
        show(summary,task.getSummary());
        progress.setVisible(task.hasProgress());
        if (task.hasProgress())
        {
            progress.setMaximum(task.getTarget());
            progress.setValue(Math.min(task.getTarget(),task.getCurrent()));
        }
        show(weakness,task.getWeakness());
        updating = true;
        try
        {
            List<SlayerTarget> choices = SlayerTarget.choices(task.getCombatTargetGroup());
            if (variant.getItemCount()!=choices.size())
            {
                variant.removeAllItems();
                for (SlayerTarget t:choices) variant.addItem(t);
            }
            variant.setVisible(choices.size()>1);
            SlayerTarget target = SlayerTarget.find(task.getCombatTargetGroup(),task.getCombatTargetId());
            if (!variant.isPopupVisible() && target!=null && target!=variant.getSelectedItem()) variant.setSelectedItem(target);
            selectedMethod = select(location,task.getMethods(),selectedMethod,TaskMethod::getId);
            selectedStyle = select(style,task.getCombatLoadouts(),selectedStyle,CombatLoadout::getId);
        }
        finally { updating = false; }
        updateSelection();
    }

    // Combo labels can stay put while the underlying counts, prices and gear change.
    // Resolve actions by ID against current, never against a stale combo item.
    private static <T> String select(JComboBox<T> box, List<T> choices, String id,
                                     java.util.function.Function<T,String> key)
    {
        boolean changed = box.getItemCount()!=choices.size();
        int index = 0;
        for (int i=0; i<choices.size(); i++)
        {
            T item = choices.get(i);
            if (key.apply(item).equals(id)) index = i;
            if (!changed && (!key.apply(item).equals(key.apply(box.getItemAt(i))) ||
                !item.toString().equals(box.getItemAt(i).toString()))) changed = true;
        }
        if (changed)
        {
            DefaultComboBoxModel<T> model = new DefaultComboBoxModel<>();
            for (T item:choices) model.addElement(item);
            box.setModel(model);
        }
        box.setVisible(!choices.isEmpty());
        if (choices.isEmpty()) return null;
        if (box.getSelectedIndex()!=index && !box.isPopupVisible()) box.setSelectedIndex(index);
        return key.apply(choices.get(index));
    }

    private void updateSelection()
    {
        method = current.getMethods().stream().filter(m -> m.getId().equals(selectedMethod)).findFirst().orElse(null);
        loadout = current.getCombatLoadouts().stream().filter(l -> l.getId().equals(selectedStyle)).findFirst().orElse(null);
        show(routeText,method==null ? "No verified location for this assignment." : method.getSummary());
        show(hints,method==null ? null : String.join(" • ",method.getItemHints()));
        boolean active = assignmentId.equals(markedTask) && java.util.Objects.equals(markedMethod,selectedMethod)
            && java.util.Objects.equals(plugin.getActiveSlayerLoadoutId(), selectedStyle);
        String label = active ? "Clear marks" : "Highlight gear";
        if (!label.equals(highlight.getText())) highlight.setText(label);
        boolean canRoute = method!=null && method.getDestination()!=null;
        route.setVisible(canRoute);
        if (!canRoute && method!=null && method.getSummary().isEmpty())
            show(routeText,"Manual travel · no verified route for this location.");
        highlight.setVisible(active || !current.getItemMatchers().isEmpty() ||
            method!=null && !method.getItemMatchers().isEmpty() || loadout!=null && !loadout.getGear().isEmpty());
        route.getParent().setVisible(route.isVisible() || highlight.isVisible());

        show(readiness,loadout==null ? current.getCombatStyle() : loadout.getReadiness());
        String advice = loadout==null ? "" : loadout.getAdvice();
        boolean magic = loadout!=null && "Magic".equals(loadout.getStyle());
        int split = advice.indexOf('\n');
        show(spell,magic ? (split<0 ? advice : advice.substring(0,split)) : null);
        String more = magic ? (split<0 ? "" : advice.substring(split+1)) : advice;
        toggle.setVisible(!more.isEmpty());
        show(notes,expanded ? more : null);

        List<GearSuggestion> items = loadout==null ? current.getGearSuggestions() : loadout.getGear();
        while (slots.size()<items.size()) slots.add(line(gear,TEXT,BODY));
        for (int i=0; i<slots.size(); i++)
        {
            JTextArea row = slots.get(i);
            if (i>=items.size()) { row.setVisible(false); continue; }
            GearSuggestion item = items.get(i);
            String marker = item.isOwned() ? "✓ " : item.isRequired() ? "Missing · " : "○ ";
            show(row,marker+item.getSlot()+": "+item.getItem());
            row.setForeground(item.isOwned() ? MINT : item.isRequired() ? GOLD : MUTED);
            if (!java.util.Objects.equals(item.getReason(),row.getToolTipText())) row.setToolTipText(item.getReason());
        }
    }
}
