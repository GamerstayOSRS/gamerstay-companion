package com.ironassistant.roadmap;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Detached planning data. No live client objects are exposed to Swing. */
public final class Roadmap
{
    private Roadmap() { }
    public static final class Choice
    {
        public final String id;
        public final String name;
        public final boolean complete;
        public Choice(String id, String name) { this(id, name, false); }
        public Choice(String id, String name, boolean complete) { this.id = id; this.name = name; this.complete = complete; }
        @Override public String toString() { return name; }
    }
    public static final class Node
    {
        public String id;
        public String name;
        public boolean complete;
        public boolean started;
        public boolean known = true;
        public int questPoints, combatLevel;
        public Integer spellbook;
        public final List<String> startedQuests = new ArrayList<>();
        public final List<String> dependencies = new ArrayList<>();
        public final Map<String, Integer> levels = new LinkedHashMap<>();
        public final Set<String> boostable = new LinkedHashSet<>();
        public final List<String> checks = new ArrayList<>();
        public final List<String> combat = new ArrayList<>();
        public Node(String id, String name) { this.id = id; this.name = name; }
    }
    public static final class Step
    {
        public Node quest;
        public final Set<String> goals = new LinkedHashSet<>();
        public final List<String> blockers = new ArrayList<>();
        public boolean canWorkOn() { return blockers.isEmpty() && quest.known; }
    }
    public static final class Training
    {
        public String skill;
        public int current;
        public int target;
        public int nextLevel;
        public long xpRemaining;
        public long nextXp;
        public final Set<String> quests = new LinkedHashSet<>();
        public final Set<String> goals = new LinkedHashSet<>();
        public String title() { return "Train " + skill + " to " + nextLevel; }
    }
    public static final class Plan
    {
        public String profile;
        public String status = "Log in, then open the roadmap.";
        public List<Choice> choices = new ArrayList<>();
        public List<String> targets = new ArrayList<>();
        public final List<Step> steps = new ArrayList<>();
        public final List<Training> training = new ArrayList<>();
        public final List<String> warnings = new ArrayList<>();
        public final List<String> completedGoals = new ArrayList<>();
        public boolean editable;
        public boolean available;
        public int completedPrerequisites;
        public Step findStep(String id)
        {
            for (Step step : steps) if (step.quest.id.equals(id)) return step;
            return null;
        }
        public Training findTraining(String skill)
        {
            for (Training value : training) if (value.skill.equals(skill)) return value;
            return null;
        }
        public boolean isComplete(String id)
        {
            for (Choice choice : choices) if (choice.id.equals(id)) return choice.complete;
            return false;
        }
        public String name(String id)
        {
            for (Choice choice : choices) if (choice.id.equals(id)) return choice.name;
            Step step = findStep(id);
            return step == null ? id : step.quest.name;
        }
    }
}
