package com.ironassistant.roadmap;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.tasks.TaskCategory;
import com.ironassistant.tasks.TaskMethod;
import com.ironassistant.tasks.TaskPriority;
import com.ironassistant.tasks.TaskRecommendation;
import java.util.ArrayList;
import com.google.gson.JsonObject;
import com.ironassistant.Catalog;
import net.runelite.api.Skill;
import java.util.HashSet;
import java.util.Set;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.runelite.api.Experience;
import net.runelite.api.Quest;

/** The catalogue contains facts only; never attach player state to its shared nodes. */
public final class AccountQuestGoals
{
    private AccountQuestGoals() { }
    private static final Map<String, String> GOALS = new LinkedHashMap<>();
    private static final Map<String, Node> NODES = new LinkedHashMap<>();

    private static final class Node
    {
        final String id, name;
        final List<String> dependencies, checks;
        final Map<String, Integer> levels = new LinkedHashMap<>();

        Node(String id, JsonObject row)
        {
            this.id = id;
            name = Quest.valueOf(id).getName();
            dependencies = Catalog.strings(row, "requires");
            checks = new ArrayList<>(Catalog.strings(row, "checks"));
            for (String start : Catalog.strings(row, "start"))
                checks.add("Start " + Quest.valueOf(start).getName() + " first.");
            if (row.has("levels")) row.getAsJsonObject("levels").entrySet().forEach(e ->
                levels.put(Skill.valueOf(e.getKey()).getName(), e.getValue().getAsInt()));
        }
    }

    static
    {
        JsonObject data = Catalog.read("roadmap/goals.json");
        data.getAsJsonObject("goals").entrySet().forEach(e -> GOALS.put(e.getKey(), e.getValue().getAsString()));
        data.getAsJsonObject("quests").entrySet().forEach(e -> NODES.put(e.getKey(), new Node(e.getKey(), e.getValue().getAsJsonObject())));
    }

    // Visit unfinished prerequisites in catalogue order. A missing state cannot unlock a child.
    private static void collect(Node node, Set<String> done, Set<String> known, Set<Node> seen, List<Node> ready)
    {
        if (node == null || done.contains(node.name) || !seen.add(node)) return;
        boolean met = true;
        for (String id : node.dependencies)
        {
            Node parent = NODES.get(id);
            if (parent == null || !done.contains(parent.name))
            {
                met = false;
                collect(parent, done, known, seen, ready);
            }
        }
        if (met && known.contains(node.name)) ready.add(node);
    }

    public static List<TaskRecommendation> recommend(AccountSnapshot account)
    {
        Map<String, TaskRecommendation> result = new LinkedHashMap<>();
        if (account == null || account.quests == null || account.skills == null) return new ArrayList<>();
        Set<String> done = names(account.quests.finished);
        Set<String> started = names(account.quests.inProgress);
        Set<String> known = names(account.quests.notStarted);
        known.addAll(started);
        for (Map.Entry<String, String> goal : GOALS.entrySet())
        {
            Node target = NODES.get(goal.getKey());
            if (target == null || !known.contains(target.name) || done.contains(target.name)) continue;
            List<Node> frontier = new ArrayList<>();
            collect(target, done, known, new HashSet<>(), frontier);
            Node next = frontier.stream().min(Comparator.comparing((Node n) -> !started.contains(n.name))
                .thenComparingLong(n -> trainingXp(n, account))).orElse(null);
            if (next == null) continue;
            String skill = null;
            int required = 0, current = 0;
            long smallest = Long.MAX_VALUE;
            for (Map.Entry<String, Integer> requirement : next.levels.entrySet())
            {
                AccountSnapshot.SkillSnapshot stat = account.skills.get(key(requirement.getKey()));
                if (stat == null || stat.level < 1 || stat.level >= requirement.getValue()) continue;
                long xp = Math.max(0L, (long) Experience.getXpForLevel(requirement.getValue()) - stat.experience);
                if (xp < smallest) { skill = requirement.getKey(); required = requirement.getValue(); current = stat.level; smallest = xp; }
            }
            boolean training = skill != null;
            String id = training ? "account_quest_skill_" + key(skill) + "_" + required : "account_quest_" + next.id;
            // Retain the three previously published generic quest IDs for existing Session bookmarks.
            if (started.contains(target.name))
            {
                if (goal.getKey().equals("RECIPE_FOR_DISASTER")) id = "quest_rfd";
                else if (goal.getKey().equals("PERILOUS_MOONS")) id = "quest_perilous_moons";
                else if (goal.getKey().equals("FAIRYTALE_II__CURE_A_QUEEN")) id = "quest_fairytale_2";
            }
            if (result.containsKey(id)) continue;
            String url = "https://oldschool.runescape.wiki/w/" + next.name.replace(' ', '_');
            List<String> checks = new ArrayList<>(next.checks);
            checks.add("Review remaining skills, items, combat and access in the quest guide before starting.");
            String title = training ? skill + " " + required + " for " + next.name : (started.contains(next.name) ? "Continue " : "Work toward ") + next.name;
            TaskRecommendation.Builder task = TaskRecommendation.builder(id, title, training ? TaskCategory.SKILLING : TaskCategory.QUESTING)
                .summary(training ? skill + " " + current + " → " + required + ". Clear this skill requirement for " + next.name + "."
                    : next == target ? (started.contains(next.name) ? "Already started. Check your next step in the quest guide."
                        : "Quest prerequisites met. Check the quest guide for other requirements.")
                    : "Complete this step toward " + target.name + ". Check the quest guide for remaining requirements.")
                .whyNow(started.contains(next.name) ? "You have already started " + next.name + "."
                    : "The recorded quest prerequisites for " + next.name + " are complete; this step moves you toward " + target.name + ".")
                .payoff(goal.getValue()).wiki(url).questGoal(goal.getKey())
                .priority(training ? TaskPriority.MEDIUM : TaskPriority.HIGH)
                .method(TaskMethod.builder("roadmap", "Next step toward " + target.name)
                    .summary(goal.getValue()).wiki(url).steps(checks.toArray(new String[0])).build());
            if (training) task.progress(key(skill), current, required);
            result.put(id, task.build());
        }
        return new ArrayList<>(result.values());
    }
    private static long trainingXp(Node node, AccountSnapshot a)
    {
        long total = 0;
        for (Map.Entry<String, Integer> requirement : node.levels.entrySet())
        {
            AccountSnapshot.SkillSnapshot stat = a.skills.get(key(requirement.getKey()));
            if (stat == null || stat.level < 1) return Long.MAX_VALUE;
            if (stat.level < requirement.getValue()) total += Math.max(0L, (long) Experience.getXpForLevel(requirement.getValue()) - stat.experience);
        }
        return total;
    }
    private static Set<String> names(List<String> list) { return list == null ? new HashSet<>() : new HashSet<>(list); }
    private static String key(String name) { return name.toLowerCase(Locale.ROOT).replace(' ', '_'); }
}
