package com.ironassistant.tasks;

import com.ironassistant.Catalog;
import com.google.gson.JsonObject;
import com.ironassistant.model.AccountSnapshot;
import java.util.ArrayList;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** Continuing, authored milestones. Only the next unmet base-level goal in each track is emitted. */
final class ProgressionGoals
{
    private static final String WIKI = "https://oldschool.runescape.wiki/w/";
    private static final Map<String, Track> TRACKS = new LinkedHashMap<>();

    static
    {
        Catalog.read("tasks/milestones.json").entrySet().forEach(e ->
            TRACKS.put(e.getKey(), new Track(e.getValue().getAsJsonObject())));
    }

    private ProgressionGoals() { }

    static List<TaskRecommendation> recommend(AccountSnapshot a)
    {
        List<TaskRecommendation> out = new ArrayList<>();
        TRACKS.forEach((skill, track) -> track(out, a, skill, track));
        return out;
    }

    private static void track(List<TaskRecommendation> out, AccountSnapshot a, String skill, Track track)
    {
        AccountSnapshot.SkillSnapshot stat = a.skills == null ? null : a.skills.get(skill);
        if (stat == null || stat.level < track.fromLevel) return;
        String method = track.method;
        for (Goal goal : track.goals)
        {
            if (stat.level >= goal.level) continue;
            String name = display(skill);
            out.add(TaskRecommendation.builder("progress_" + skill + "_" + goal.level,
                    name + " " + goal.level + " · " + goal.name, TaskCategory.SKILLING)
                .summary(name + " " + stat.level + " → " + goal.level + ". " + method)
                .whyNow("Your base " + name + " is " + stat.level + "; " + goal.level + " is the next suggested milestone in this track.")
                .payoff(goal.benefit).wiki(WIKI + name + "_training")
                .priority(goal.level - stat.level <= 5 ? TaskPriority.HIGH : TaskPriority.MEDIUM)
                .progress(skill, stat.level, goal.level)
                .method(TaskMethod.builder("progress", "A manageable training session")
                    .summary(method).wiki(WIKI + name + "_training")
                    .steps("Choose supplies and a method appropriate to your current level.",
                        "Add a timed block to Session if you want a stopping point.",
                        "The next milestone replaces this goal when your base level reaches " + goal.level + ".").build())
                .build());
            return;
        }
    }
    private static String display(String skill) { return skill.substring(0, 1).toUpperCase(Locale.ROOT) + skill.substring(1); }

    private static final class Track
    {
        final int fromLevel;
        final String method;
        final List<Goal> goals = new ArrayList<>();

        Track(JsonObject row)
        {
            fromLevel = row.get("fromLevel").getAsInt();
            method = row.get("method").getAsString();
            row.getAsJsonArray("goals").forEach(g -> goals.add(new Goal(g.getAsJsonObject())));
        }
    }

    private static final class Goal
    {
        final int level;
        final String name, benefit;

        Goal(JsonObject row)
        {
            level = row.get("level").getAsInt();
            name = row.get("name").getAsString();
            benefit = row.get("benefit").getAsString();
        }
    }
}
