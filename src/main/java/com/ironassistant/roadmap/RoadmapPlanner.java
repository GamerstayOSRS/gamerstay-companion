package com.ironassistant.roadmap;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.roadmap.Roadmap.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Experience;

/** Dependency order and shared training targets; never treats missing data as a passed gate. */
public final class RoadmapPlanner
{
    private RoadmapPlanner() { }
    public static Plan build(List<String> targets, Map<String, Node> nodes, AccountSnapshot snapshot)
    {
        Plan plan = new Plan();
        plan.targets = new ArrayList<>(targets);
        Map<String, Set<String>> goals = new LinkedHashMap<>();
        Set<String> cycles = new HashSet<>();
        LinkedHashSet<String> ordered = new LinkedHashSet<>();
        for (String target : targets)
        {
            walk(target, target, nodes, goals, ordered, new LinkedHashSet<>(), new HashSet<>(), cycles);
            Node node = nodes.get(target);
            if (node != null && node.complete) plan.completedGoals.add(node.name);
        }
        if (!cycles.isEmpty()) plan.warnings.add("Some quest data contains a dependency loop. Those steps need review in the quest guide.");
        Map<String, Training> training = new LinkedHashMap<>();
        for (String id : ordered)
        {
            Node node = nodes.get(id);
            if (node == null) { node = new Node(id, id); node.known = false; }
            if (node.complete) { plan.completedPrerequisites++; continue; }
            Step step = new Step();
            step.quest = node;
            step.goals.addAll(goals.get(id));
            if (!node.known) step.blockers.add("Requirement data unavailable — review in the quest guide.");
            if (cycles.contains(id)) step.blockers.add("Dependency loop — review quest order.");
            for (String dependency : node.dependencies)
            {
                Node parent = nodes.get(dependency);
                if (parent == null || !parent.complete) step.blockers.add("Complete " + (parent == null ? dependency : parent.name));
            }
            for (Map.Entry<String, Integer> required : node.levels.entrySet())
            {
                String skill = required.getKey();
                int target = required.getValue();
                AccountSnapshot.SkillSnapshot stat = snapshot == null || snapshot.skills == null ? null
                    : snapshot.skills.get(skill.toLowerCase(Locale.ROOT).replace(' ', '_'));
                if (stat == null || stat.level < 1 || stat.experience < 0)
                {
                    step.blockers.add(skill + " level unknown — refresh your account.");
                    continue;
                }
                if (stat.level >= target) continue;
                step.blockers.add(skill + " " + stat.level + " → " + target + (node.boostable.contains(skill) ? " (boost allowed)" : ""));
                Training gap = training.computeIfAbsent(skill, key ->
                {
                    Training value = new Training(); value.skill = key; value.current = stat.level; value.nextLevel = 100; return value;
                });
                gap.target = Math.max(gap.target, target);
                gap.nextLevel = Math.min(gap.nextLevel, target);
                gap.quests.add(node.name);
                gap.goals.addAll(step.goals);
                gap.xpRemaining = Math.max(0L, (long) Experience.getXpForLevel(gap.target) - stat.experience);
                gap.nextXp = Math.max(0L, (long) Experience.getXpForLevel(gap.nextLevel) - stat.experience);
            }
            step.blockers.addAll(node.checks);
            plan.steps.add(step);
        }
        plan.training.addAll(training.values());
        plan.training.sort(Comparator.comparingInt((Training t) -> t.goals.size()).reversed()
            .thenComparingLong(t -> t.nextXp).thenComparing(t -> t.skill));
        plan.available = true;
        int remaining = plan.steps.size(), skills = plan.training.size();
        plan.status = remaining + (remaining == 1 ? " quest" : " quests") + " left · "
            + skills + (skills == 1 ? " skill" : " skills") + " to train";
        return plan;
    }

    private static void walk(String id, String target, Map<String, Node> nodes, Map<String, Set<String>> goals,
                             LinkedHashSet<String> order, LinkedHashSet<String> path, Set<String> visited, Set<String> cycles)
    {
        goals.computeIfAbsent(id, key -> new LinkedHashSet<>()).add(target);
        if (path.contains(id)) { cycles.addAll(path); cycles.add(id); return; }
        if (!visited.add(id)) return;
        if (path.size() >= 64 || order.size() >= 256) { cycles.add(id); order.add(id); return; }
        Node node = nodes.get(id);
        if (node != null && !node.complete)
        {
            path.add(id);
            for (String dependency : node.dependencies) walk(dependency, target, nodes, goals, order, path, visited, cycles);
            path.remove(id);
        }
        order.add(id);
    }
}
