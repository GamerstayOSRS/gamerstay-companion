package com.ironassistant.tasks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.runelite.api.coords.WorldPoint;

@lombok.Getter
public class TaskRecommendation
{
    private final String id;
    private final String title;
    private final String summary;
    private final String whyNow;
    private final String payoff;
    private final String wikiUrl;
    private final TaskCategory category;
    private final TaskPriority priority;
    private final int current;
    private final int target;
    private final WorldPoint destination;
    private final String destinationLabel;
    private final List<String> itemMatchers;
    private final List<String> itemHints;
    private final List<TaskMethod> methods;
    private final List<GearSuggestion> gearSuggestions;
    private final List<CombatLoadout> combatLoadouts;
    private final String combatStyle;
    private final String weakness;
    private final String combatTargetGroup, combatTargetId;
    private final String questGoalId;
    private final String progressSkill;

    private TaskRecommendation(Builder b)
    {
        id = b.id;
        title = b.title;
        summary = b.summary;
        whyNow = b.whyNow;
        payoff = b.payoff;
        wikiUrl = b.wikiUrl;
        category = b.category;
        priority = b.priority;
        current = b.current;
        target = b.target;
        destination = b.destination;
        destinationLabel = b.destinationLabel;
        itemMatchers = Collections.unmodifiableList(new ArrayList<>(b.itemMatchers));
        itemHints = Collections.unmodifiableList(new ArrayList<>(b.itemHints));
        methods = Collections.unmodifiableList(new ArrayList<>(b.methods));
        gearSuggestions = Collections.unmodifiableList(new ArrayList<>(b.gearSuggestions));
        combatLoadouts = Collections.unmodifiableList(new ArrayList<>(b.combatLoadouts));
        combatStyle = b.combatStyle;
        weakness = b.weakness;
        combatTargetGroup = b.combatTargetGroup; combatTargetId = b.combatTargetId;
        questGoalId = b.questGoalId;
        progressSkill = b.progressSkill;
    }

    public boolean hasProgress() { return target > 0; }

    public TaskMethod getDefaultMethod()
    {
        return methods.isEmpty() ? null : methods.get(0);
    }

    public static Builder builder(String id, String title, TaskCategory category)
    {
        return new Builder(id, title, category);
    }

    public static class Builder
    {
        private final String id;
        private final String title;
        private final TaskCategory category;
        private String summary = "";
        private String whyNow = "";
        private String payoff = "";
        private String wikiUrl;
        private TaskPriority priority = TaskPriority.MEDIUM;
        private int current = -1;
        private int target = -1;
        private WorldPoint destination;
        private String destinationLabel;
        private final List<String> itemMatchers = new ArrayList<>();
        private final List<String> itemHints = new ArrayList<>();
        private final List<TaskMethod> methods = new ArrayList<>();
        private final List<GearSuggestion> gearSuggestions = new ArrayList<>();
        private final List<CombatLoadout> combatLoadouts = new ArrayList<>();
        private String combatStyle = "";
        private String weakness = "";
        private String combatTargetGroup = "", combatTargetId = "";
        private String questGoalId;
        private String progressSkill;

        private Builder(String id, String title, TaskCategory category)
        {
            this.id = id;
            this.title = title;
            this.category = category;
        }

        public Builder summary(String value) { summary = value; return this; }
        public Builder whyNow(String value) { whyNow = value; return this; }
        public Builder payoff(String value) { payoff = value; return this; }
        public Builder wiki(String value) { wikiUrl = value; return this; }
        public Builder priority(TaskPriority value) { priority = value; return this; }
        public Builder questGoal(String value) { questGoalId = value; return this; }
        public Builder progress(int value, int goal) { current = value; target = goal; return this; }
        public Builder progress(String skill, int value, int goal) { progressSkill = skill; return progress(value, goal); }
        public Builder destination(WorldPoint point, String label) { destination = point; destinationLabel = label; return this; }
        public Builder items(String... matchers) { itemMatchers.addAll(Arrays.asList(matchers)); return this; }
        public Builder itemHints(String... hints) { itemHints.addAll(Arrays.asList(hints)); return this; }
        public Builder method(TaskMethod method) { if (method != null) methods.add(method); return this; }
        public Builder gear(GearSuggestion suggestion) { if (suggestion != null) gearSuggestions.add(suggestion); return this; }
        public Builder loadout(CombatLoadout loadout) { if (loadout != null) combatLoadouts.add(loadout); return this; }
        public Builder combatTarget(String group, String id)
        { combatTargetGroup = group; combatTargetId = id; return this; }
        public Builder combat(String style, String targetWeakness)
        {
            combatStyle = style == null ? "" : style;
            weakness = targetWeakness == null ? "" : targetWeakness;
            return this;
        }
        public TaskRecommendation build() { return new TaskRecommendation(this); }
    }
}
