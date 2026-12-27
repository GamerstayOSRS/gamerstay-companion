package com.ironassistant.roadmap;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.tasks.TaskCategory;
import com.ironassistant.tasks.TaskMethod;
import com.ironassistant.tasks.TaskPriority;
import com.ironassistant.tasks.TaskRecommendation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.runelite.api.Experience;
import net.runelite.api.Quest;

/** Finds the next unfinished prerequisite for useful unlocks, using the same data as Quest Roadmap. */
public final class AccountQuestGoals
{
    private AccountQuestGoals() { }
    private static final String[][] GOALS = {
        {"DRUIDIC_RITUAL", "Unlock Herblore so you can make your own potions."},
        {"ANIMAL_MAGNETISM", "Unlock Ava's devices for ammunition recovery."},
        {"BONE_VOYAGE", "Open Fossil Island, including birdhouse and hardwood-tree training."},
        {"FAIRYTALE_I__GROWING_PAINS", "Progress toward magic secateurs and the start of Fairytale II for fairy-ring access."},
        {"FAIRYTALE_II__CURE_A_QUEEN", "Complete the next fairy quest and a prerequisite for later quests. Fairy rings can be unlocked partway through, before its full skill requirements."},
        {"RECIPE_FOR_DISASTER", "Progress toward purchasing Barrows gloves from the Culinaromancer's Chest."},
        {"DESERT_TREASURE_I", "Unlock Ancient Magicks for more combat spell options."},
        {"LUNAR_DIPLOMACY", "Unlock the Lunar spellbook and its utility spells; each spell has its own level requirement."},
        {"DREAM_MENTOR", "Expand Lunar spell options, including Superglass Make at the required Magic level."},
        {"PERILOUS_MOONS", "Open repeatable Moons of Peril encounters for combat practice and equipment."},
        {"A_KINGDOM_DIVIDED", "Unlock additional Arceuus spells, including thralls at their required Magic levels."},
        {"SINS_OF_THE_FATHER", "Open Darkmeyer and its high-level training options."},
        {"SONG_OF_THE_ELVES", "Open Prifddinas, the Gauntlet and more training options."},
        {"BENEATH_CURSED_SANDS", "Unlock access to Tombs of Amascut; prepare gear and learn mechanics before raiding."},
        {"DRAGON_SLAYER_II", "Progress toward Vorkath and Ava's assembler; the assembler requires further Vorkath kills."},
        {"MONKEY_MADNESS_II", "Open post-quest demonic gorillas and their zenyte drop table."},
        {"DESERT_TREASURE_II__THE_FALLEN_EMPIRE", "Open the repeatable Desert Treasure II bosses for later gear progression."}
    };

    public static List<TaskRecommendation> recommend(AccountSnapshot account)
    {
        Map<String, TaskRecommendation> result = new LinkedHashMap<>();
        if (account == null || account.quests == null || account.skills == null) return new ArrayList<>();
        Map<String, Roadmap.Node> nodes = RoadmapCatalog.nodes();
        for (Roadmap.Node n : nodes.values())
        {
            n.name = Quest.valueOf(n.id).getName();
            n.complete = contains(account.quests.finished, n.name);
            n.started = contains(account.quests.inProgress, n.name);
            n.known = n.complete || n.started || contains(account.quests.notStarted, n.name);
        }
        for (String[] goal : GOALS)
        {
            Roadmap.Node target = nodes.get(goal[0]);
            if (target == null || !target.known || target.complete) continue;
            Roadmap.Plan plan = RoadmapPlanner.build(Arrays.asList(goal[0]), nodes, account);
            List<Roadmap.Node> frontier = new ArrayList<>();
            for (Roadmap.Step step : plan.steps)
            {
                Roadmap.Node n = step.quest;
                if (n.known && n.dependencies.stream().allMatch(id -> nodes.containsKey(id) && nodes.get(id).complete)) frontier.add(n);
            }
            frontier.sort(Comparator.comparing((Roadmap.Node n) -> !n.started)
                .thenComparingLong(n -> trainingXp(n, account)));
            if (frontier.isEmpty()) continue;
            Roadmap.Node next = frontier.get(0);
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
            if (target.started)
            {
                if (goal[0].equals("RECIPE_FOR_DISASTER")) id = "quest_rfd";
                else if (goal[0].equals("PERILOUS_MOONS")) id = "quest_perilous_moons";
                else if (goal[0].equals("FAIRYTALE_II__CURE_A_QUEEN")) id = "quest_fairytale_2";
            }
            if (result.containsKey(id)) continue;
            String url = "https://oldschool.runescape.wiki/w/" + target.name.replace(' ', '_');
            List<String> checks = new ArrayList<>(next.checks);
            if (next.questPoints > 0) checks.add("Check " + next.questPoints + " quest points in the live roadmap.");
            if (next.combatLevel > 0) checks.add("Combat level requirement: " + next.combatLevel + ".");
            if (!next.startedQuests.isEmpty()) checks.add("The roadmap also checks partial quest starts.");
            if (next.spellbook != null) checks.add("Check the required spellbook in the roadmap.");
            checks.add("Review remaining skills, items, combat and access in the roadmap and quest guide before starting.");
            String title = training ? skill + " " + required + " for " + next.name : (next.started ? "Continue " : "Work toward ") + next.name;
            TaskRecommendation.Builder task = TaskRecommendation.builder(id, title, training ? TaskCategory.SKILLING : TaskCategory.QUESTING)
                .summary(training ? skill + " " + current + " → " + required + ". Clear this skill requirement for " + next.name + "."
                    : next == target ? (next.started ? "Already started. Check your next step in the roadmap."
                        : "Quest prerequisites met. Check the roadmap for other requirements.")
                    : "Complete this step toward " + target.name + ". Check the roadmap for remaining requirements.")
                .whyNow(next.started ? "You have already started " + next.name + "."
                    : "The recorded quest prerequisites for " + next.name + " are complete; this step moves you toward " + target.name + ".")
                .payoff(goal[1]).wiki(url).questGoal(goal[0]).today(true)
                .priority(training ? TaskPriority.MEDIUM : TaskPriority.HIGH)
                .method(TaskMethod.builder("roadmap", "Next step toward " + target.name)
                    .summary(goal[1]).wiki(url).steps(checks.toArray(new String[0])).build());
            if (training) task.progress(key(skill), current, required);
            result.put(id, task.build());
        }
        return new ArrayList<>(result.values());
    }
    private static long trainingXp(Roadmap.Node node, AccountSnapshot a)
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
    private static boolean contains(List<String> list, String name) { return list != null && list.contains(name); }
    private static String key(String name) { return name.toLowerCase(Locale.ROOT).replace(' ', '_'); }
}
